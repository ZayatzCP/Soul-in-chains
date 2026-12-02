package com.soulinchains.arcaneartifacts.geo;

import com.mojang.math.Transformation;
import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The hoard made visible: blocks circling their owner in two slow rings, each tumbling as it goes (block displays, moved
 * on the server, eased on the client). While Stone Wings hold, the rings are gone into two great wings of long stone
 * feathers, some fifteen blocks from tip to shoulder, slowly beating; the owner flies, faster than usual. The displays are
 * never saved.
 */
@EventBusSubscriber(modid = ArcaneArtifacts.MODID)
public final class HoardVisuals {
    public static final String TAG = "arcane_artifacts.hoard";
    /** At most this many blocks are drawn around a player. */
    static final int SHOWN = 32;
    static final float SCALE = 0.7F;
    /** The wings: built like a bird's (see {@link BirdWing}). */
    /** Flight with the wings is faster than walking flight. */
    static final float WING_SPEED = 0.09F;
    static final float NORMAL_SPEED = 0.05F;
    public static final int WING_BLOCKS = 12;
    private static final String WINGS = ArcaneArtifacts.MODID + ":stone_wings_until";
    private static final String WINGS_FLIGHT = ArcaneArtifacts.MODID + ":stone_wings_flight";

    private static final Map<UUID, List<Display.BlockDisplay>> SHOWN_BY = new HashMap<>();
    private static final Map<UUID, List<BlockState>> STATES_BY = new HashMap<>();
    private static final Map<UUID, List<Display.BlockDisplay>> WINGS_BY = new HashMap<>();

    private HoardVisuals() {
    }

    /** A small block display, eased between server moves. */
    @Nullable
    public static Display.BlockDisplay display(ServerLevel level, BlockState state, float scale, Vec3 at) {
        Display.BlockDisplay entity = EntityType.BLOCK_DISPLAY.create(level);
        if (entity == null) {
            return null;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("block_state", NbtUtils.writeBlockState(state));
        Transformation transformation = new Transformation(new Vector3f(-scale / 2, -scale / 2, -scale / 2), null, new Vector3f(scale, scale, scale), null);
        tag.put("transformation", Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE, transformation).getOrThrow());
        tag.putInt("teleport_duration", 2);
        entity.load(tag);
        entity.addTag(TAG);
        entity.setPos(at.x, at.y, at.z);
        level.addFreshEntity(entity);
        return entity;
    }

    // ------------------------------------------------------------------ Stone Wings

    /** Whether the creature is under Stone Wings (an effect, so the client knows it too and may start the glide). */
    public static boolean wings(net.minecraft.world.entity.LivingEntity entity) {
        return entity.hasEffect(com.soulinchains.arcaneartifacts.registry.ModEffects.STONE_WINGS);
    }

    public static void grantWings(Player player, int ticks) {
        player.getPersistentData().remove(WINGS);
        if (ticks <= 0) {
            player.removeEffect(com.soulinchains.arcaneartifacts.registry.ModEffects.STONE_WINGS);
            return;
        }
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.soulinchains.arcaneartifacts.registry.ModEffects.STONE_WINGS,
                ticks, 0, false, false, true));
    }

    /** The longest charge of a wing dash, in ticks (5 seconds), and the smallest that does anything. */
    public static final int DASH_MAX = 100;
    public static final int DASH_MIN = 8;
    private static final String DASH = ArcaneArtifacts.MODID + ":wing_dash";

    public static int dashCharge(Player player) {
        return player.getPersistentData().getInt(DASH);
    }

    /**
     * The glide, as on an elytra (the elytra checks let Stone Wings through, see ItemStackElytraMixin): jump in the air to
     * spread the wings. The wings fold once the hoard drops below twelve and never let the fall hurt. Gliding, Shift
     * charges a dash (up to five seconds); let go, and the wings beat once and throw you along your gaze, the harder the
     * longer you held.
     */
    public static void wingFlight(ServerPlayer player) {
        // the creative-style flight of 1.43-1.45.1, if a player still has it from then
        if (player.getPersistentData().getBoolean(WINGS_FLIGHT)) {
            player.getPersistentData().remove(WINGS_FLIGHT);
            if (!player.isCreative() && !player.isSpectator()) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.getAbilities().setFlyingSpeed(NORMAL_SPEED);
                player.onUpdateAbilities();
            }
        }
        if (!wings(player)) {
            player.getPersistentData().remove(DASH);
            return;
        }
        if (StoneHoard.count(player) < WING_BLOCKS) {
            grantWings(player, 0);
            return;
        }
        player.fallDistance = 0;
        if (player.isFallFlying()) {
            float moved = (float) player.getDeltaMovement().length();
            CompoundTagHolder.add(player, moved);
        }
        int charge = dashCharge(player);
        if (player.isFallFlying() && player.isShiftKeyDown()) {
            charge = Math.min(DASH_MAX, charge + 1);
            player.getPersistentData().putInt(DASH, charge);
            if (charge % 10 == 0) {
                player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.ELYTRA_FLYING,
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.4F, 0.6F + charge / (float) DASH_MAX);
            }
            int bars = charge * 20 / DASH_MAX;
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("arcane_artifacts.stone.dash",
                    "|".repeat(bars) + ".".repeat(20 - bars), String.format(java.util.Locale.ROOT, "%.1f", charge / 20F)), true);
        } else {
            if (charge >= DASH_MIN && player.isFallFlying()) {
                dash(player, charge);
            }
            player.getPersistentData().remove(DASH);
        }
    }

    /** The dash: speed along the gaze, from about one and a half to over three blocks a tick. Returns the new motion. */
    /** Keeps the distance flown on stone wings for the advancements, in whole blocks. */
    static final class CompoundTagHolder {
        private static final String KEY = "arcane_artifacts:adv_wing_flown";

        static void add(ServerPlayer player, float moved) {
            float total = player.getPersistentData().getFloat(KEY) + moved;
            if ((int) total > (int) (total - moved)) {
                com.soulinchains.arcaneartifacts.advancement.Achievements.fire(player, "stone_wings_distance", com.soulinchains.arcaneartifacts.advancement.Achievements.count(player, "wing_blocks", (int) total - (int) (total - moved)));
            }
            player.getPersistentData().putFloat(KEY, total);
        }
    }

    public static Vec3 dash(ServerPlayer player, int charge) {
        if (charge >= DASH_MAX) {
            com.soulinchains.arcaneartifacts.advancement.Achievements.fire(player, "wing_dash_full");
        }
        double power = 0.8 + 2.6 * Math.min(1, charge / (double) DASH_MAX);
        Vec3 look = player.getLookAngle();
        Vec3 motion = player.getDeltaMovement().scale(0.4).add(look.scale(power));
        player.setDeltaMovement(motion);
        player.hurtMarked = true;
        if (player.level() instanceof ServerLevel level) {
            level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.PHANTOM_FLAP, net.minecraft.sounds.SoundSource.PLAYERS, 1.5F, 0.6F);
            level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.STONE_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 1F, 0.5F);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, player.getX(), player.getY() + 1, player.getZ(), 16, 0.6, 0.3, 0.6, 0.05);
        }
        return motion;
    }

    // ------------------------------------------------------------------ the rings

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        wingFlight(player);
        update(level, player);
        updateWings(level, player);
    }

    /** Brings the displays around a player in line with the hoard and moves them along their rings (or wings). */
    public static void update(ServerLevel level, Player player) {
        List<BlockState> hoard = StoneHoard.of(player);
        // while the wings are open the hoard is in them: no ring
        int n = player.isAlive() && !player.isSpectator() && !wings(player) ? Math.min(SHOWN, hoard.size()) : 0;
        List<Display.BlockDisplay> shown = SHOWN_BY.computeIfAbsent(player.getUUID(), k -> new ArrayList<>());
        List<BlockState> states = STATES_BY.computeIfAbsent(player.getUUID(), k -> new ArrayList<>());
        // a display left in another level, or removed, starts the set again
        if (shown.stream().anyMatch(d -> d.isRemoved() || d.level() != level)) {
            clear(player.getUUID());
            shown = SHOWN_BY.computeIfAbsent(player.getUUID(), k -> new ArrayList<>());
            states = STATES_BY.computeIfAbsent(player.getUUID(), k -> new ArrayList<>());
        }
        while (shown.size() > n) {
            shown.remove(shown.size() - 1).discard();
            states.remove(states.size() - 1);
        }
        for (int i = 0; i < n; i++) {
            BlockState state = hoard.get(i);
            if (i < shown.size() && states.get(i) != state) {
                shown.get(i).discard();
                Display.BlockDisplay replaced = display(level, state, SCALE, slot(player, i, n));
                if (replaced == null) {
                    return;
                }
                shown.set(i, replaced);
                states.set(i, state);
            } else if (i >= shown.size()) {
                Display.BlockDisplay added = display(level, state, SCALE, slot(player, i, n));
                if (added == null) {
                    return;
                }
                shown.add(added);
                states.add(state);
            }
        }
        long time = player.level().getGameTime();
        for (int i = 0; i < shown.size(); i++) {
            Vec3 at = slot(player, i, n);
            Display.BlockDisplay d = shown.get(i);
            d.setPos(at.x, at.y, at.z);
            // each stone lies askew in the heap and shifts a little, as if the heap were settling
            d.setYRot((float) ((i * 47 + time * 0.6) % 360));
            d.setXRot((float) (Math.sin(i * 2.3) * 25 + Math.sin((time + i * 11) * 0.04) * 8));
        }
    }

    // ------------------------------------------------------------------ the wings

    /** Spreads (or folds) the great wings of a player: bird wings of hoard stone, slowly beating. */
    public static void updateWings(ServerLevel level, Player player) {
        boolean open = wings(player) && StoneHoard.count(player) >= WING_BLOCKS && player.isAlive() && !player.isSpectator();
        List<Display.BlockDisplay> feathers = WINGS_BY.get(player.getUUID());
        if (feathers != null && (!open || feathers.stream().anyMatch(d -> d.isRemoved() || d.level() != level))) {
            feathers.forEach(Display.BlockDisplay::discard);
            WINGS_BY.remove(player.getUUID());
            feathers = null;
        }
        if (!open) {
            return;
        }
        Vec3 anchor = player.position();
        if (feathers == null) {
            feathers = new ArrayList<>();
            List<BlockState> hoard = StoneHoard.of(player);
            for (int i = 0; i < BirdWing.COUNT * 2; i++) {
                BlockState state = hoard.get((i / 2) % hoard.size());
                Display.BlockDisplay feather = StonePhenomena.display(level, state, new org.joml.Vector3f(1, 1, 1), false, anchor);
                if (feather != null) {
                    feathers.add(feather);
                }
            }
            WINGS_BY.put(player.getUUID(), feathers);
        }
        boolean turn = player.level().getGameTime() % 2 == 0;
        List<BirdWing.Feather> right = BirdWing.wing(player, 1);
        List<BirdWing.Feather> left = BirdWing.wing(player, -1);
        for (int i = 0; i < feathers.size(); i++) {
            Display.BlockDisplay d = feathers.get(i);
            d.setPos(anchor.x, anchor.y, anchor.z);
            if (turn) {
                BirdWing.Feather f = (i % 2 == 0 ? right : left).get(i / 2);
                pose(d, f, anchor);
            }
        }
    }

    /** Turns a display into a feather: a thin stone plate with its root at the feather's root, pointing along it. */
    static void pose(Display.BlockDisplay display, BirdWing.Feather f, Vec3 anchor) {
        org.joml.Vector3f z = new org.joml.Vector3f((float) f.dir().x, (float) f.dir().y, (float) f.dir().z);
        org.joml.Vector3f y = new org.joml.Vector3f((float) f.normal().x, (float) f.normal().y, (float) f.normal().z);
        org.joml.Vector3f x = new org.joml.Vector3f(y).cross(z).normalize();
        org.joml.Quaternionf q = new org.joml.Quaternionf().setFromNormalized(new org.joml.Matrix3f(x, y, z));
        // the plate's corner, so that its root edge (middle of the width) sits at the feather's root
        org.joml.Vector3f corner = new org.joml.Vector3f(-f.width() / 2, -f.thick() / 2, 0).rotate(q);
        org.joml.Vector3f translation = new org.joml.Vector3f((float) (f.root().x - anchor.x), (float) (f.root().y - anchor.y), (float) (f.root().z - anchor.z)).add(corner);
        com.soulinchains.arcaneartifacts.mixin.DisplayAccessor accessor = (com.soulinchains.arcaneartifacts.mixin.DisplayAccessor) display;
        accessor.arcaneArtifacts$setTransformation(new com.mojang.math.Transformation(translation, q,
                new org.joml.Vector3f(f.width(), f.thick(), f.length()), null));
        accessor.arcaneArtifacts$setInterpolationDuration(2);
        accessor.arcaneArtifacts$setInterpolationDelay(0);
    }

    /** How high the bottom of the heap floats over the player's head, and how much flatter than round it is. */
    static final double HEAP_LIFT = 0.45;
    static final double HEAP_FLAT = 0.8;
    private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));

    /** The radius of a heap of {@code n} blocks: packed loosely in a flattened ball. */
    static double heapRadius(int n) {
        return Math.cbrt(Math.max(1, n) * 0.2);
    }

    /**
     * Where block {@code i} of {@code n} floats: a place in a heap of stone hanging over the player's head - a low dome on a
     * flat bottom, like a pile poured out on the ground, only in the air. The blocks fill it from the middle outward (so a small hoard is a small, dense heap), the heap turns slowly and
     * rises and sinks a little, and every stone keeps a small jitter of its own so the heap never looks laid out.
     */
    public static Vec3 slot(Player player, int i, int n) {
        double time = player.level().getGameTime();
        double radius = heapRadius(n);
        double r = radius * Math.cbrt((i + 0.5) / Math.max(1, n));
        // a Fibonacci half-sphere gives every block its own direction, evenly spread: a dome on a flat bottom
        double y = (i * 0.618034) % 1.0;
        double ring = Math.sqrt(Math.max(0, 1 - y * y));
        double angle = i * GOLDEN + time * 0.012;
        double jitter = Math.sin(time * 0.06 + i * 1.7) * 0.05;
        double x = Math.cos(angle) * ring * (r + jitter);
        double z = Math.sin(angle) * ring * (r + jitter);
        double up = y * r * HEAP_FLAT;
        double base = player.getBbHeight() + HEAP_LIFT + Math.sin(time * 0.05) * 0.08;
        return player.position().add(x, base + up, z);
    }

    public static void clear(UUID player) {
        List<Display.BlockDisplay> wings = WINGS_BY.remove(player);
        if (wings != null) {
            wings.forEach(Display.BlockDisplay::discard);
        }
        List<Display.BlockDisplay> shown = SHOWN_BY.remove(player);
        if (shown != null) {
            shown.forEach(Display.BlockDisplay::discard);
        }
        STATES_BY.remove(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        clear(event.getEntity().getUUID());
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.isCanceled()) {
            StoneHoard.spill(player);
            clear(player.getUUID());
            player.getPersistentData().remove(WINGS);
        }
    }

    /** Hoard displays left in a saved world are dropped when it loads. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().getTags().contains(TAG)) {
            event.setCanceled(true);
        }
    }
}
