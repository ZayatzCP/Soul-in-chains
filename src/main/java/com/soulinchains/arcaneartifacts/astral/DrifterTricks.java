package com.soulinchains.arcaneartifacts.astral;

import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.registry.ModEntities;
import com.soulinchains.arcaneartifacts.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The Drifter's bag of tricks. It comes out of the mist with its pack stuffed with odds and ends of this mod and useful
 * stuff, and in a fight it rummages in it every few seconds and uses whatever comes to hand - each thing in its own way:
 * eats food, drinks good potions and throws bad ones, wields weapons, raises shields, fires guns, rattles chains, lets souls
 * out of lanterns, flies up on a broom, and every other odd trinket of the mod does its own little spell.
 */
public final class DrifterTricks {
    /** Items of the mod it never carries. */
    public static final TagKey<Item> NEVER = TagKey.create(Registries.ITEM, ArcaneArtifacts.id("drifter_never"));

    public enum Trick {
        EAT, DRINK, SPLASH, WIELD, SHIELD, HURL, BLINK, GUNSHOT, CHAINS, ROOTS, SOULS, REVEAL, LEAP, MEND, TRINKET,
        SPARK, FROST, GUST, DARK, VOLLEY, VEIL;

        /** The tricks a nameless trinket of the mod may do (always the same one for the same item). */
        static final Trick[] ARCANE = {SPARK, FROST, GUST, DARK, VOLLEY, VEIL};

        public String key() {
            return "arcane_artifacts.drifter.trick." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** The mod's own goods it stocks up on: an item and how many, at least and at most. */
    private record Ware(Supplier<? extends Item> item, int min, int max) {
    }

    private static final List<Ware> MOD_WARES = List.of(
            new Ware(ModItems.SILVER_INGOT, 4, 12), new Ware(ModItems.SILVER_NUGGET, 8, 24), new Ware(ModItems.SILVER_DUST, 4, 12),
            new Ware(ModItems.RAW_SILVER, 3, 8), new Ware(ModItems.DEADSKIN, 2, 6), new Ware(ModItems.AMETHYST_DUST, 4, 12),
            new Ware(ModItems.ROSE_GOLD_INGOT, 2, 6), new Ware(ModItems.BOTTLE_OF_SOURCE, 1, 3), new Ware(ModItems.SILVER_ARROW, 8, 16),
            new Ware(ModItems.WHITE_CHALK, 1, 4), new Ware(ModItems.CINNABAR_CHALK, 1, 4), new Ware(ModItems.BONE_CHALK, 1, 4),
            new Ware(ModItems.AMETHYST_CHALK, 1, 4), new Ware(ModItems.OLD_PARCHMENT, 2, 6));
    private static final List<Ware> COMMON_WARES = List.of(
            new Ware(() -> Items.ENDER_PEARL, 1, 3), new Ware(() -> Items.GOLDEN_APPLE, 1, 2), new Ware(() -> Items.COOKED_BEEF, 3, 8),
            new Ware(() -> Items.IRON_INGOT, 3, 9), new Ware(() -> Items.GOLD_INGOT, 2, 6), new Ware(() -> Items.LAPIS_LAZULI, 4, 12),
            new Ware(() -> Items.COBBLED_DEEPSLATE, 8, 24), new Ware(() -> Items.OBSIDIAN, 2, 5));

    private DrifterTricks() {
    }

    // ------------------------------------------------------------------ the pack

    /** Every item of the mod it may carry: no spawn eggs, nothing tagged {@code drifter_never}. */
    public static List<Item> modGoods() {
        List<Item> out = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
            if (key.getNamespace().equals(ArcaneArtifacts.MODID) && !(item instanceof SpawnEggItem)
                    && !item.builtInRegistryHolder().is(NEVER)) {
                out.add(item);
            }
        }
        return out;
    }

    /** What it comes out of the mist with: 6-9 random things of the mod, 4-6 of the mod's goods, 2-3 common ones, a potion. */
    public static List<ItemStack> stock(RandomSource random) {
        List<ItemStack> out = new ArrayList<>();
        List<Item> goods = modGoods();
        int things = 6 + random.nextInt(4);
        for (int i = 0; i < things && !goods.isEmpty(); i++) {
            Item item = goods.get(random.nextInt(goods.size()));
            int max = new ItemStack(item).getMaxStackSize();
            out.add(new ItemStack(item, max <= 1 ? 1 : 1 + random.nextInt(Math.min(8, max))));
        }
        pick(out, MOD_WARES, 4 + random.nextInt(3), random);
        pick(out, COMMON_WARES, 2 + random.nextInt(2), random);
        Holder<net.minecraft.world.item.alchemy.Potion> potion = switch (random.nextInt(4)) {
            case 0 -> Potions.STRONG_HEALING;
            case 1 -> Potions.STRONG_HARMING;
            case 2 -> Potions.LONG_SLOWNESS;
            default -> Potions.STRONG_REGENERATION;
        };
        out.add(PotionContents.createItemStack(random.nextBoolean() ? Items.POTION : Items.SPLASH_POTION, potion));
        return out;
    }

    private static void pick(List<ItemStack> out, List<Ware> wares, int count, RandomSource random) {
        List<Ware> left = new ArrayList<>(wares);
        for (int i = 0; i < count && !left.isEmpty(); i++) {
            Ware ware = left.remove(random.nextInt(left.size()));
            out.add(new ItemStack(ware.item().get(), ware.min() + random.nextInt(ware.max() - ware.min() + 1)));
        }
    }

    // ------------------------------------------------------------------ what each thing is good for

    /** What it would do with a thing, or null if the thing is good for nothing in a fight. */
    @Nullable
    public static Trick trickFor(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Item item = stack.getItem();
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        boolean mod = BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(ArcaneArtifacts.MODID);
        if (stack.has(DataComponents.FOOD)) {
            return Trick.EAT;
        }
        PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion != null && potion.hasEffects()) {
            boolean good = true;
            for (MobEffectInstance e : potion.getAllEffects()) {
                good &= e.getEffect().value().isBeneficial();
            }
            return good ? Trick.DRINK : Trick.SPLASH;
        }
        if (item == Items.ENDER_PEARL) {
            return Trick.BLINK;
        }
        if (mod) {
            if (path.contains("revolver") || path.contains("sawn_off") || path.contains("cartridge") || path.equals("bullet")) {
                return Trick.GUNSHOT;
            }
            if (path.contains("chain") || path.contains("shackle") || path.contains("flail") || path.equals("jailer_notes")) {
                return Trick.CHAINS;
            }
            if (path.contains("druid") || path.contains("root") || path.contains("herbarium") || path.contains("moss")) {
                return Trick.ROOTS;
            }
            if (path.contains("lantern") || path.contains("soul") || path.contains("phylactery") || path.contains("caged_heart")) {
                return Trick.SOULS;
            }
            if (path.contains("crystal_ball") || path.contains("goggles") || path.contains("eye")) {
                return Trick.REVEAL;
            }
            if (path.contains("broom") || path.contains("slippers")) {
                return Trick.LEAP;
            }
            if (path.contains("source") || path.contains("mana")) {
                return Trick.MEND;
            }
        }
        if (item instanceof ShieldItem) {
            return Trick.SHIELD;
        }
        if (weapon(stack)) {
            return Trick.WIELD;
        }
        if (item instanceof BlockItem) {
            return Trick.HURL;
        }
        if (mod) {
            if (path.contains("ring") || path.contains("amulet") || path.contains("charm") || path.contains("crown") || path.contains("necklace")
                    || path.contains("pendant") || path.contains("hat") || path.contains("mantle") || path.contains("boots") || path.contains("gloves")
                    || path.contains("belt") || path.contains("mask") || path.contains("robe") || path.contains("sandals") || path.contains("wreath")) {
                return Trick.TRINKET;
            }
            return Trick.ARCANE[Math.floorMod(path.hashCode(), Trick.ARCANE.length)];
        }
        return null;
    }

    /** Whether a thing is a weapon: it adds to the damage of a blow when held. */
    public static boolean weapon(ItemStack stack) {
        var modifiers = stack.getAttributeModifiers();
        for (var entry : modifiers.modifiers()) {
            if (entry.attribute().equals(Attributes.ATTACK_DAMAGE)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ doing it

    /**
     * Uses a thing from the pack on {@code target} (may be null for what it does to itself). Uses up what is used up (food,
     * potions, pearls, blocks, stacks of goods), keeps its gear. Returns the trick done, or null if nothing could be done.
     */
    @Nullable
    public static Trick perform(Drifter drifter, ItemStack stack, @Nullable LivingEntity target) {
        Trick trick = trickFor(stack);
        if (trick == null || !(drifter.level() instanceof ServerLevel level)) {
            return null;
        }
        boolean needsTarget = switch (trick) {
            case SPLASH, HURL, BLINK, GUNSHOT, CHAINS, ROOTS, REVEAL, LEAP, SPARK, FROST, GUST, DARK, VOLLEY -> true;
            default -> false;
        };
        if (needsTarget && (target == null || !target.isAlive())) {
            return null;
        }
        if (target instanceof net.minecraft.server.level.ServerPlayer seen) {
            com.soulinchains.arcaneartifacts.advancement.Achievements.fire(seen, "drifter_trick", com.soulinchains.arcaneartifacts.advancement.Achievements.collect(seen, "drifter_tricks", trick.name()));
        }
        ItemStack shown = stack.copyWithCount(1);
        RandomSource random = drifter.getRandom();
        switch (trick) {
            case EAT -> {
                FoodProperties food = stack.get(DataComponents.FOOD);
                drifter.heal(food.nutrition() * 3F + 4F);
                for (FoodProperties.PossibleEffect e : food.effects()) {
                    if (random.nextFloat() < e.probability()) {
                        drifter.addEffect(new MobEffectInstance(e.effect()));
                    }
                }
                burst(level, drifter, new ItemParticleOption(ParticleTypes.ITEM, shown), 16);
                sound(level, drifter, SoundEvents.GENERIC_EAT, 0.6F);
            }
            case DRINK -> {
                stack.get(DataComponents.POTION_CONTENTS).forEachEffect(drifter::addEffect);
                sound(level, drifter, SoundEvents.GENERIC_DRINK, 0.6F);
            }
            case SPLASH -> {
                ThrownPotion potion = new ThrownPotion(level, drifter);
                ItemStack thrown = new ItemStack(Items.SPLASH_POTION);
                thrown.set(DataComponents.POTION_CONTENTS, stack.get(DataComponents.POTION_CONTENTS));
                potion.setItem(thrown);
                aim(drifter, potion, target, 0.85F, 0.22);
                level.addFreshEntity(potion);
                sound(level, drifter, SoundEvents.WITCH_THROW, 0.5F);
            }
            case WIELD -> {
                drifter.setItemSlot(EquipmentSlot.MAINHAND, shown);
                drifter.wieldFor(Drifter.WIELD_TICKS);
                sound(level, drifter, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6F);
            }
            case SHIELD -> {
                drifter.shieldFor(Drifter.SHIELD_TICKS);
                sound(level, drifter, SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.5F);
            }
            case HURL -> drifter.hurl(target, ((BlockItem) stack.getItem()).getBlock().defaultBlockState());
            case BLINK -> {
                Vec3 behind = target.position().subtract(target.getLookAngle().multiply(1, 0, 1).normalize().scale(3));
                burst(level, drifter, ParticleTypes.PORTAL, 40);
                drifter.teleportTo(behind.x, target.getY(), behind.z);
                burst(level, drifter, ParticleTypes.PORTAL, 40);
                sound(level, drifter, SoundEvents.ENDERMAN_TELEPORT, 0.6F);
            }
            case GUNSHOT -> {
                if (!drifter.hasLineOfSight(target)) {
                    return null;
                }
                for (int i = 0; i < 3; i++) {
                    target.invulnerableTime = 0;
                    target.hurt(drifter.damageSources().mobAttack(drifter), 6F);
                }
                line(level, drifter, target, ParticleTypes.SMOKE);
                sound(level, drifter, SoundEvents.GENERIC_EXPLODE.value(), 1.8F);
            }
            case CHAINS -> {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3), drifter);
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), drifter);
                line(level, drifter, target, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CHAIN.defaultBlockState()));
                sound(level, drifter, SoundEvents.CHAIN_PLACE, 0.5F);
            }
            case ROOTS -> {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 8), drifter);
                target.hurt(drifter.damageSources().magic(), 4F);
                burst(level, target, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState()), 30);
                sound(level, target, SoundEvents.ROOTS_PLACE, 0.5F);
            }
            case SOULS -> {
                for (int i = 0; i < 2; i++) {
                    var ghost = ModEntities.RESTLESS.get().create(level);
                    if (ghost != null) {
                        ghost.shortLived();
                        ghost.moveTo(drifter.getX() + random.nextGaussian(), drifter.getY() + 2, drifter.getZ() + random.nextGaussian(), 0F, 0F);
                        if (target != null) {
                            ghost.setTarget(target);
                        }
                        level.addFreshEntity(ghost);
                    }
                }
                burst(level, drifter, ParticleTypes.SOUL, 30);
                sound(level, drifter, SoundEvents.SOUL_ESCAPE.value(), 0.6F);
            }
            case REVEAL -> {
                target.removeEffect(MobEffects.INVISIBILITY);
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0), drifter);
                drifter.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 0));
                burst(level, target, ParticleTypes.ENCHANT, 40);
                sound(level, drifter, SoundEvents.AMETHYST_BLOCK_RESONATE, 1F);
            }
            case LEAP -> {
                Vec3 to = target.position().subtract(drifter.position()).multiply(1, 0, 1).scale(0.12);
                drifter.setDeltaMovement(to.x, 1.4, to.z);
                drifter.hurtMarked = true;
                drifter.slamOnLanding();
                burst(level, drifter, ParticleTypes.CLOUD, 30);
                sound(level, drifter, SoundEvents.PHANTOM_FLAP, 0.5F);
            }
            case MEND -> {
                drifter.heal(30F);
                drifter.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                burst(level, drifter, ParticleTypes.HAPPY_VILLAGER, 30);
                sound(level, drifter, SoundEvents.BREWING_STAND_BREW, 0.6F);
            }
            case TRINKET -> {
                List<Holder<MobEffect>> boons = List.of(MobEffects.MOVEMENT_SPEED, MobEffects.DAMAGE_RESISTANCE, MobEffects.DAMAGE_BOOST,
                        MobEffects.REGENERATION, MobEffects.FIRE_RESISTANCE, MobEffects.ABSORPTION);
                Holder<MobEffect> boon = boons.get(Math.floorMod(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().hashCode(), boons.size()));
                drifter.addEffect(new MobEffectInstance(boon, 240, 1));
                burst(level, drifter, ParticleTypes.WAX_ON, 24);
                sound(level, drifter, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 0.7F);
            }
            case SPARK -> {
                target.hurt(drifter.damageSources().indirectMagic(drifter, drifter), 8F);
                line(level, drifter, target, ParticleTypes.END_ROD);
                sound(level, target, SoundEvents.AMETHYST_BLOCK_BREAK, 1.3F);
            }
            case FROST -> {
                target.setTicksFrozen(Math.max(target.getTicksFrozen(), 300));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2), drifter);
                burst(level, target, ParticleTypes.SNOWFLAKE, 40);
                sound(level, target, SoundEvents.POWDER_SNOW_STEP, 0.6F);
            }
            case GUST -> {
                target.setDeltaMovement(target.getDeltaMovement().add(0, 1.15, 0));
                target.hurtMarked = true;
                burst(level, target, ParticleTypes.GUST, 3);
                sound(level, target, SoundEvents.WIND_CHARGE_BURST.value(), 0.8F);
            }
            case DARK -> {
                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0), drifter);
                target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120, 0), drifter);
                burst(level, target, ParticleTypes.SQUID_INK, 30);
                sound(level, target, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.8F);
            }
            case VOLLEY -> {
                for (int i = 0; i < 3; i++) {
                    drifter.hurl(target, Blocks.SNOW_BLOCK.defaultBlockState());
                }
            }
            case VEIL -> {
                drifter.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 80, 0));
                drifter.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 1));
                burst(level, drifter, ParticleTypes.LARGE_SMOKE, 30);
                sound(level, drifter, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.7F);
            }
        }
        boolean spent = switch (trick) {
            case EAT, DRINK, SPLASH, BLINK, HURL -> true;
            case WIELD, SHIELD -> false;
            default -> stack.getMaxStackSize() > 1;
        };
        if (spent) {
            ItemStack container = stack.getItem().getCraftingRemainingItem(stack);
            stack.shrink(1);
            if (trick == Trick.DRINK && !container.isEmpty()) {
                drifter.stow(container);
            }
        }
        drifter.show(shown);
        announce(level, drifter, trick, shown);
        return trick;
    }

    /** Tells the travellers nearby what came out of the pack. */
    private static void announce(ServerLevel level, Drifter drifter, Trick trick, ItemStack shown) {
        Component line = Component.translatable(trick.key(), shown.getHoverName());
        for (Player p : level.getEntitiesOfClass(Player.class, drifter.getBoundingBox().inflate(32))) {
            p.displayClientMessage(line, true);
        }
    }

    private static void aim(Drifter drifter, net.minecraft.world.entity.projectile.Projectile projectile, LivingEntity target, float speed, double arc) {
        Vec3 hand = drifter.position().add(0, drifter.getBbHeight() * 0.8, 0);
        projectile.setPos(hand.x, hand.y, hand.z);
        double dx = target.getX() - hand.x;
        double dz = target.getZ() - hand.z;
        double dy = target.getY(0.5) - hand.y;
        projectile.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * arc, dz, speed, 4F);
    }

    private static void burst(ServerLevel level, LivingEntity at, ParticleOptions particle, int count) {
        level.sendParticles(particle, at.getX(), at.getY() + at.getBbHeight() * 0.6, at.getZ(), count, at.getBbWidth() / 2, at.getBbHeight() / 3, at.getBbWidth() / 2, 0.05);
    }

    private static void line(ServerLevel level, LivingEntity from, LivingEntity to, ParticleOptions particle) {
        Vec3 a = from.position().add(0, from.getBbHeight() * 0.7, 0);
        Vec3 b = to.position().add(0, to.getBbHeight() * 0.6, 0);
        int steps = (int) Math.max(4, a.distanceTo(b) * 3);
        for (int i = 0; i <= steps; i++) {
            Vec3 p = a.lerp(b, i / (double) steps);
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    private static void sound(ServerLevel level, LivingEntity at, SoundEvent sound, float pitch) {
        level.playSound(null, BlockPos.containing(at.position()), sound, SoundSource.HOSTILE, 1.5F, pitch);
    }
}
