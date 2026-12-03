package com.soulinchains.arcaneartifacts.advancement;

import com.hollingsworth.arsnouveau.api.event.EffectResolveEvent;
import com.hollingsworth.arsnouveau.api.event.SpellCastEvent;
import com.hollingsworth.arsnouveau.api.spell.AbstractSpellPart;
import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.accessory.ArcaneSets;
import com.soulinchains.arcaneartifacts.registry.ModEffects;
import com.soulinchains.arcaneartifacts.registry.ModEntities;
import com.soulinchains.arcaneartifacts.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Where the mod tells the advancements what happened. {@link #fire} sends an event to the {@code arcane_artifacts:event}
 * trigger; {@link #count} and {@link #collect} keep running totals and sets in the player's persistent data (they survive
 * death and logging out). Most events are fired by the mechanics themselves; the rest are noticed here: glyph hits and
 * kills, silver kills, pickups, an effect running out, and a look at the player's state every two seconds.
 */
@EventBusSubscriber(modid = ArcaneArtifacts.MODID)
public final class Achievements {
    private static final String ROOT = ArcaneArtifacts.MODID + ":adv";
    private static final String GLYPH = ArcaneArtifacts.MODID + ":adv_glyph";
    private static final String GLYPH_BY = ArcaneArtifacts.MODID + ":adv_glyph_by";
    private static final String GLYPH_AT = ArcaneArtifacts.MODID + ":adv_glyph_at";
    /** A Vampire that turned to bats at least once. */
    public static final String MISTED = ArcaneArtifacts.MODID + ":adv_misted";
    /** How long a glyph's mark on a creature counts for a kill. */
    static final int GLYPH_WINDOW = 200;
    static final int POLL = 40;

    private Achievements() {
    }

    // ------------------------------------------------------------------ firing

    public static void fire(@Nullable Entity player, String event) {
        fire(player, event, 0, "");
    }

    public static void fire(@Nullable Entity player, String event, int value) {
        fire(player, event, value, "");
    }

    public static void fire(@Nullable Entity player, String event, String detail) {
        fire(player, event, 0, detail);
    }

    public static void fire(@Nullable Entity player, String event, int value, String detail) {
        if (player instanceof ServerPlayer sp) {
            ModTriggers.EVENT.get().trigger(sp, event, value, detail == null ? "" : detail);
        }
    }

    private static CompoundTag data(Player player) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag root = persisted.getCompound(ROOT);
        persisted.put(ROOT, root);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return root;
    }

    /** Adds to a running total and returns it. */
    public static int count(Player player, String key, int delta) {
        CompoundTag root = data(player);
        int total = root.getInt(key) + delta;
        root.putInt(key, total);
        return total;
    }

    /** Adds a member to a remembered set and returns how many members it has. */
    public static int collect(Player player, String key, String member) {
        CompoundTag root = data(player);
        ListTag list = root.getList(key, Tag.TAG_STRING);
        boolean known = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.getString(i).equals(member)) {
                known = true;
                break;
            }
        }
        if (!known) {
            list.add(StringTag.valueOf(member));
            root.put(key, list);
        }
        return list.size();
    }

    /** Remembers that a glyph of {@code player} hit {@code target}, so a kill soon after counts for it. */
    public static void markGlyph(LivingEntity target, @Nullable Entity player, String glyph) {
        if (player instanceof ServerPlayer) {
            CompoundTag tag = target.getPersistentData();
            tag.putString(GLYPH, glyph);
            tag.putUUID(GLYPH_BY, player.getUUID());
            tag.putLong(GLYPH_AT, target.level().getGameTime());
        }
    }

    /** A research reached its principle: counts it, and the last one completes the notebook. */
    public static void research(Player player, int completed, int total) {
        fire(player, "research_completed", completed);
        if (total > 0 && completed >= total) {
            fire(player, "research_all");
        }
    }

    // ------------------------------------------------------------------ noticed here

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEffectResolve(EffectResolveEvent.Pre event) {
        if (!(event.shooter instanceof ServerPlayer player) || event.resolveEffect == null) {
            return;
        }
        String effect = event.resolveEffect.getRegistryName().toString();
        fire(player, "glyph_resolve", effect);
        if (event.rayTraceResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity target && target != player) {
            fire(player, "glyph_hit", effect);
            markGlyph(target, player, effect);
            if (event.context != null && event.context.getSpell() != null) {
                for (AbstractSpellPart part : event.context.getSpell().recipe()) {
                    fire(player, "glyph_hit", part.getRegistryName().toString());
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSpellCast(SpellCastEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.spell == null) {
            return;
        }
        for (AbstractSpellPart part : event.spell.recipe()) {
            fire(player, "glyph_cast", part.getRegistryName().toString());
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level)) {
            return;
        }
        CompoundTag tag = dead.getPersistentData();
        if (tag.hasUUID(GLYPH_BY) && level.getGameTime() - tag.getLong(GLYPH_AT) <= GLYPH_WINDOW) {
            Entity by = level.getEntity(tag.getUUID(GLYPH_BY));
            fire(by, "glyph_kill", (int) dead.getMaxHealth(), tag.getString(GLYPH));
        }
        Entity killer = event.getSource().getEntity();
        if (killer instanceof ServerPlayer player) {
            String type = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString();
            if (com.soulinchains.arcaneartifacts.silver.Silver.silverBlow(event.getSource())) {
                fire(player, "silver_kill", type);
                if (dead.getType() == ModEntities.VAMPIRE.get() && !tag.getBoolean(MISTED)) {
                    fire(player, "vampire_silver_kill");
                }
            }
            if (dead.getType() == ModEntities.WEREWOLF.get() && level.getMoonPhase() == 0) {
                fire(player, "werewolf_full_moon_kill");
            }
        }
        // a Catto saving its master
        if (killer instanceof com.soulinchains.arcaneartifacts.catto.Catto cat && dead instanceof Mob mob) {
            ServerPlayer owner = cat.ownerPlayer();
            if (owner != null && mob.getTarget() == owner && owner.getHealth() < owner.getMaxHealth() / 3F) {
                fire(owner, "catto_rescue");
            }
        }
    }

    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Post event) {
        ItemStack stack = event.getOriginalStack();
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) {
                if (line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().startsWith("arcane_artifacts.forgotten")) {
                    fire(event.getPlayer(), "forgotten_item");
                    return;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onEffectExpired(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().getEffect().value() == ModEffects.SPORE_INFECTION.get() && event.getEntity().isAlive()) {
            fire(event.getEntity(), "spore_infection_survived");
        }
        if (event.getEffectInstance() != null && event.getEffectInstance().getEffect().value() == ModEffects.BATTLE_RUSH.get() && event.getEntity().isAlive()) {
            fire(event.getEntity(), "wreath_rush_survived");
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % POLL != 0 || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        for (ArcaneSets.Set set : ArcaneSets.Set.values()) {
            if (set.complete(player)) {
                fire(player, "set_complete", set.id);
            }
        }
        // the White Abyss
        CompoundTag root = data(player);
        if (com.soulinchains.arcaneartifacts.astral.Astral.isAstral(level)) {
            int streak = root.getInt("astral_streak") + POLL;
            root.putInt("astral_streak", streak);
            fire(player, "astral_time", streak);
            BlockPos under = player.blockPosition().below();
            if (level.getBlockState(under).is(com.soulinchains.arcaneartifacts.registry.ModBlocks.ASTRAL_MONOLITH.get()) && level.canSeeSky(player.blockPosition())) {
                fire(player, "monolith_top");
            }
            for (var drifter : com.soulinchains.arcaneartifacts.astral.AstralEvents.drifters(level)) {
                if (drifter.distanceTo(player) < 64) {
                    fire(player, "drifter_seen");
                    break;
                }
            }
        } else {
            root.putInt("astral_streak", 0);
        }
        // stone, souls and corruption
        int hoard = com.soulinchains.arcaneartifacts.geo.StoneHoard.count(player);
        if (hoard >= com.soulinchains.arcaneartifacts.geo.StoneHoard.MAX) {
            fire(player, "hoard_full");
        }
        fire(player, "corruption", (int) com.soulinchains.arcaneartifacts.necro.Corruption.get(player));
        if (com.soulinchains.arcaneartifacts.necro.Corruption.isLich(player)) {
            fire(player, "became_lich");
        }
        fire(player, "rank", com.soulinchains.arcaneartifacts.necro.Necro.rank(player));
        Set<String> kinds = new HashSet<>();
        for (var servant : com.soulinchains.arcaneartifacts.necro.Servant.of(player.getUUID())) {
            kinds.add(servant.kind().name());
        }
        fire(player, "servants_kinds", kinds.size());
        if (com.soulinchains.arcaneartifacts.necro.Servant.boundCount(player.getUUID()) > 0) {
            fire(player, "servant_eternal");
        }
        // the Thicket Lights in jars
        Set<String> colours = new HashSet<>();
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(ModItems.LIGHT_JAR.get())) {
                var state = stack.get(DataComponents.BLOCK_STATE);
                if (state != null && state.properties().containsKey("color")) {
                    colours.add(state.properties().get("color"));
                }
            }
        }
        fire(player, "light_jars", colours.size());
        // a potion of the Alchemical Distiller: three effects and more in one bottle
        for (ItemStack stack : player.getInventory().items) {
            var contents = stack.get(DataComponents.POTION_CONTENTS);
            if (contents != null) {
                int effects = 0;
                for (var ignored : contents.getAllEffects()) {
                    effects++;
                }
                if (effects >= 3) {
                    fire(player, "distiller_brew", effects);
                    break;
                }
            }
        }
        // the Brotherhood of the Four Suits
        Set<String> suits = new HashSet<>();
        for (Player other : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(16))) {
            for (var charm : new net.minecraft.world.item.Item[]{ModItems.HEART_CHARM.get(), ModItems.DIAMOND_CHARM.get(), ModItems.CLUB_CHARM.get(),
                    ModItems.SPADE_CHARM.get()}) {
                if (ArcaneSets.has(other, charm)) {
                    suits.add(BuiltInRegistries.ITEM.getKey(charm).getPath() + other.getUUID());
                }
            }
        }
        if (suits.stream().map(s -> s.substring(0, s.indexOf("charm"))).distinct().count() >= 4
                && suits.stream().map(s -> s.substring(s.indexOf("charm") + 5)).distinct().count() >= 4) {
            fire(player, "brotherhood_assembled");
        }
        // the Catto
        for (var cat : level.getEntitiesOfClass(com.soulinchains.arcaneartifacts.catto.Catto.class, player.getBoundingBox().inflate(32),
                c -> player.getUUID().equals(c.getOwnerUUID()))) {
            fire(player, "catto_bonded");
            if (cat.hasCustomName()) {
                fire(player, "catto_named");
            }
            if (!cat.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && !cat.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) {
                fire(player, "catto_dressed");
            }
        }
        // a village with a Catto stall: a Catto Cushion close by, inside a village
        if (player.tickCount % (POLL * 5) == 0) {
            level.getPoiManager().findClosest(poi -> poi.is(com.soulinchains.arcaneartifacts.catto.CattoVillage.CUSHION_POI.getKey()),
                            player.blockPosition(), 10, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY)
                    .filter(pos -> level.structureManager().getStructureWithPieceAt(pos, net.minecraft.tags.StructureTags.VILLAGE).isValid())
                    .ifPresent(pos -> fire(player, "catto_village_seen"));
        }
        // walking past an Amanitoid that holds nothing against you
        for (var guard : level.getEntitiesOfClass(com.soulinchains.arcaneartifacts.entity.Amanitoid.class, player.getBoundingBox().inflate(4))) {
            if (guard.getTarget() != player && !player.isSpectator()) {
                fire(player, "amanitoid_passed");
                break;
            }
        }
    }

    /** A projectile turned back by the Mantle of Reflection hits the one who launched it. */
    @SubscribeEvent
    public static void onImpact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event) {
        var projectile = event.getProjectile();
        CompoundTag tag = projectile.getPersistentData();
        if (event.getRayTraceResult() instanceof EntityHitResult hit && tag.hasUUID(REFLECTED_AT)
                && hit.getEntity().getUUID().equals(tag.getUUID(REFLECTED_AT))) {
            fire(projectile.getOwner(), "reflect_hit_owner");
        }
    }

    public static final String REFLECTED_AT = ArcaneArtifacts.MODID + ":adv_reflected_at";

    /** The UUID of whoever threw an item entity, if a player did. */
    @Nullable
    public static UUID thrower(net.minecraft.world.entity.item.ItemEntity item) {
        Entity owner = item.getOwner();
        return owner instanceof Player ? owner.getUUID() : null;
    }
}
