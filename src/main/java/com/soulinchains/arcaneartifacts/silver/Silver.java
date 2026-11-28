package com.soulinchains.arcaneartifacts.silver;

import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.registry.ModComponents;
import com.soulinchains.arcaneartifacts.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Silver (1.46): an ore of the caves of the overworld, and three virtues.
 * <ul>
 *     <li><b>Purification</b> - silver weapons, silvered weapons and silver arrows wound the undead and the creatures from
 *     beyond (entity tag {@code arcane_artifacts:silver_bane}) half again as hard, and 2 more.</li>
 *     <li><b>Repulsion</b> - some of them (tag {@code arcane_artifacts:silver_repelled}) will not stay near a block of silver
 *     (block tag {@code arcane_artifacts:repels_unclean}).</li>
 *     <li><b>Alchemical conductivity</b> - silver goes into the Cultist's vestments and the mod's magic recipes.</li>
 * </ul>
 */
@EventBusSubscriber(modid = ArcaneArtifacts.MODID)
public final class Silver {
    public static final TagKey<EntityType<?>> BANE = TagKey.create(Registries.ENTITY_TYPE, ArcaneArtifacts.id("silver_bane"));
    public static final TagKey<EntityType<?>> REPELLED = TagKey.create(Registries.ENTITY_TYPE, ArcaneArtifacts.id("silver_repelled"));
    public static final TagKey<Block> REPELS = TagKey.create(Registries.BLOCK, ArcaneArtifacts.id("repels_unclean"));
    /** Silver held in the off hand wards off the unclean like a block of silver does. */
    public static final TagKey<net.minecraft.world.item.Item> WARDS = TagKey.create(Registries.ITEM, ArcaneArtifacts.id("repels_unclean"));
    /** Alchemical conductivity: each block of silver in a rite's circle, and the cap. */
    public static final float CONDUCT_PER_BLOCK = 2F;
    public static final float CONDUCT_MAX = 10F;
    /** A silver arrow in flight carries this tag. */
    public static final String ARROW_TAG = ArcaneArtifacts.MODID + ".silver_arrow";
    /** When a creature was last wounded by silver (game time): its wounds do not close (werewolves). */
    public static final String SILVER_HURT = ArcaneArtifacts.MODID + ":silver_hurt";
    public static final float MULTIPLIER = 1.5F;
    public static final float BONUS = 2F;

    private Silver() {
    }

    public static boolean silvered(ItemStack stack) {
        return Boolean.TRUE.equals(stack.get(ModComponents.SILVERED.get()));
    }

    /** A weapon of silver, or one silvered on the anvil. */
    public static boolean silverWeapon(ItemStack stack) {
        return stack.is(ModItems.SILVER_SWORD.get()) || stack.is(ModItems.SILVER_DAGGER.get()) || silvered(stack);
    }

    /** What may be silvered: swords, axes, the trident and the mace. */
    public static boolean silverable(ItemStack stack) {
        return !stack.isEmpty() && !silverWeapon(stack)
                && (stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(Items.TRIDENT) || stack.is(Items.MACE));
    }

    public static ItemStack silver(ItemStack weapon) {
        ItemStack out = weapon.copy();
        out.set(ModComponents.SILVERED.get(), true);
        return out;
    }

    /** Whether a blow is struck with silver: a silver arrow, or a silver weapon in the striker's hand. */
    public static boolean silverBlow(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof AbstractArrow arrow) {
            return arrow.getTags().contains(ARROW_TAG);
        }
        return direct != null && direct == source.getEntity() && direct instanceof LivingEntity living && silverWeapon(living.getMainHandItem());
    }

    public static boolean bane(Entity entity) {
        return entity.getType().is(BANE);
    }

    /** Whether silver wounded this creature within the last {@code ticks} ticks (its wounds then do not close). */
    public static boolean woundedBySilver(LivingEntity entity, int ticks) {
        var data = entity.getPersistentData();
        return data.contains(SILVER_HURT) && entity.level().getGameTime() - data.getLong(SILVER_HURT) <= ticks;
    }

    /** Purification: what the blow does to an unclean creature. */
    public static float purified(float amount) {
        return amount * MULTIPLIER + BONUS;
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!bane(target) || !silverBlow(event.getSource())) {
            return;
        }
        event.setAmount(purified(event.getAmount()));
        target.getPersistentData().putLong(SILVER_HURT, target.level().getGameTime());
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 8, 0.25, 0.3, 0.25, 0.04);
            level.playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.2F, 1.6F);
        }
    }

    /** Silvering on the anvil: a weapon and silver dust. */
    @SubscribeEvent
    public static void onAnvil(AnvilUpdateEvent event) {
        if (silverable(event.getLeft()) && event.getRight().is(ModItems.SILVER_DUST.get())) {
            event.setOutput(silver(event.getLeft()));
            event.setCost(4);
            event.setMaterialCost(1);
        }
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (silvered(event.getItemStack())) {
            event.getToolTip().add(1, Component.translatable("arcane_artifacts.silver.silvered").withStyle(ChatFormatting.WHITE));
        }
    }

    /** Repulsion: the creatures that fear silver learn to keep off silver blocks. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof PathfinderMob mob && mob.getType().is(REPELLED)) {
            mob.goalSelector.addGoal(1, new AvoidSilverGoal(mob));
        }
    }

    /** Alchemical conductivity: +2% to a rite's starting quality for every block of silver in and around its circle, up to +10%. */
    public static float conductivity(Level level, BlockPos heart, int half) {
        int found = 0;
        for (BlockPos p : BlockPos.betweenClosed(heart.offset(-half - 1, -1, -half - 1), heart.offset(half + 1, 2, half + 1))) {
            if (level.getBlockState(p).is(REPELS)) {
                found++;
            }
        }
        return Math.min(CONDUCT_MAX, found * CONDUCT_PER_BLOCK);
    }

    /** Whether a creature holds silver in its off hand to ward the unclean away. */
    public static boolean warding(LivingEntity entity) {
        return entity.getOffhandItem().is(WARDS);
    }

    /** What an unclean creature near {@code mob} flees from: a block of silver, or someone warding with silver; null if nothing. */
    @Nullable
    public static net.minecraft.world.phys.Vec3 repeller(PathfinderMob mob, int radius) {
        BlockPos block = nearestSilver(mob.level(), mob.blockPosition(), radius);
        if (block != null) {
            return net.minecraft.world.phys.Vec3.atCenterOf(block);
        }
        for (net.minecraft.world.entity.player.Player p : mob.level().getEntitiesOfClass(net.minecraft.world.entity.player.Player.class,
                mob.getBoundingBox().inflate(radius - 1), p -> !p.isSpectator() && warding(p))) {
            return p.position();
        }
        return null;
    }

    /** The nearest block that repels the unclean within {@code radius} of a point, or null. */
    @Nullable
    public static BlockPos nearestSilver(Level level, BlockPos center, int radius) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -2, -radius), center.offset(radius, 2, radius))) {
            if (level.getBlockState(p).is(REPELS)) {
                double d = p.distSqr(center);
                if (d < bestD) {
                    bestD = d;
                    best = p.immutable();
                }
            }
        }
        return best;
    }
}
