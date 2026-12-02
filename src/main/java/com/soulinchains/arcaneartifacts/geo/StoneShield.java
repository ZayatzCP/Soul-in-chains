package com.soulinchains.arcaneartifacts.geo;

import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.phenomena.Phenomena;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Stone Shield: blocks of the hoard gather in front of the caster into a round, spinning shield - concentric rings of
 * stone turning against each other - and the shield swings round by itself to face whatever threatens: the last one to
 * strike, the nearest creature hunting the caster, or else where the caster looks. A blow or a shot from the shield's side
 * is stopped; it costs the shield a block, which bursts. Projectiles that fly into the disc crumble against it. When time
 * runs out the blocks that are left go back to the hoard.
 */
@EventBusSubscriber(modid = ArcaneArtifacts.MODID)
public final class StoneShield implements Phenomena.Phenomenon, Phenomena.Located {
    /** Blocks the shield takes at most, and at least to be raised. */
    public static final int BLOCKS = 24;
    public static final int MIN_BLOCKS = 6;
    /** How far in front of the caster the disc stands, and how wide is the cone of attacks it stops (cosine). */
    public static final double DISTANCE = 1.6;
    public static final double COVER = 0.35;
    /** How long it remembers who struck last, and how far it looks for hunters. */
    public static final int GRUDGE = 100;
    public static final double WATCH = 16;
    private static final float CUBE = 0.55F;
    private static final Map<UUID, StoneShield> BY_OWNER = new HashMap<>();

    private final ServerLevel level;
    private final UUID owner;
    private final WeakReference<Player> keeper;
    private final List<BlockState> blocks;
    private final List<Display.BlockDisplay> shown = new ArrayList<>();
    private final int life;
    private int ticks;
    private int absorbed;
    private Vec3 facing;
    private boolean over;

    private StoneShield(ServerLevel level, Player player, List<BlockState> blocks, int life) {
        this.level = level;
        this.owner = player.getUUID();
        this.keeper = new WeakReference<>(player);
        this.blocks = new ArrayList<>(blocks);
        this.life = life;
        this.facing = flat(player.getLookAngle());
    }

    /** Raises a shield for the player from up to {@code count} hoard blocks; a shield already up is refreshed. */
    @Nullable
    public static StoneShield raise(ServerLevel level, Player player, int count, int life) {
        StoneShield old = BY_OWNER.get(player.getUUID());
        if (old != null && !old.over) {
            old.ticks = 0;
            int more = Math.min(count - old.blocks.size(), StoneHoard.count(player));
            if (more > 0) {
                old.blocks.addAll(StoneHoard.take(player, more));
            }
            return old;
        }
        int take = Math.min(count, StoneHoard.count(player));
        if (take < MIN_BLOCKS) {
            return null;
        }
        StoneShield shield = new StoneShield(level, player, StoneHoard.take(player, take), life);
        BY_OWNER.put(player.getUUID(), shield);
        Phenomena.add(shield);
        level.playSound(null, player.blockPosition(), SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 1.4F, 0.6F);
        level.playSound(null, player.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.7F, 0.5F);
        return shield;
    }

    @Nullable
    public static StoneShield of(Player player) {
        StoneShield shield = BY_OWNER.get(player.getUUID());
        return shield == null || shield.over ? null : shield;
    }

    public int blocks() {
        return blocks.size();
    }

    /** Ticks it has stood. */
    public int age() {
        return ticks;
    }

    public Vec3 facing() {
        return facing;
    }

    /** Whether something coming from {@code from} meets the shield first. */
    public boolean covers(Player player, Vec3 from) {
        Vec3 to = flat(from.subtract(player.position()));
        return to.lengthSqr() > 1.0E-6 && to.dot(facing) >= COVER;
    }

    /** How fast the shield swings round, radians per tick. */
    public static final double TURN = 0.35;

    /** Turns a flat direction toward another by at most {@code step} radians (also when the two are exactly opposite). */
    static Vec3 turn(Vec3 from, Vec3 to, double step) {
        double a = Math.atan2(from.z, from.x);
        double b = Math.atan2(to.z, to.x);
        double d = Math.atan2(Math.sin(b - a), Math.cos(b - a));
        double r = a + Math.max(-step, Math.min(step, d == Math.PI || d == -Math.PI ? step : d));
        return new Vec3(Math.cos(r), 0, Math.sin(r));
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 f = new Vec3(v.x, 0, v.z);
        return f.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : f.normalize();
    }

    /** What the shield turns to: the last attacker, else the nearest creature hunting the caster, else nothing. */
    @Nullable
    static Entity threat(Player player) {
        LivingEntity last = player.getLastHurtByMob();
        if (last != null && last.isAlive() && player.tickCount - player.getLastHurtByMobTimestamp() < GRUDGE && last.distanceTo(player) < WATCH * 2) {
            return last;
        }
        Mob best = null;
        double bestD = WATCH * WATCH;
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(WATCH), m -> m.isAlive() && m.getTarget() == player)) {
            double d = mob.distanceToSqr(player);
            if (d < bestD) {
                bestD = d;
                best = mob;
            }
        }
        return best;
    }

    /** Takes a hit: one block bursts out of the disc. Returns false if there was nothing left to take it. */
    public boolean absorb(@Nullable Vec3 from) {
        if (blocks.isEmpty()) {
            return false;
        }
        absorbed++;
        com.soulinchains.arcaneartifacts.advancement.Achievements.fire(keeper.get(), "stone_shield_absorb", absorbed);
        BlockState lost = blocks.remove(blocks.size() - 1);
        if (!shown.isEmpty()) {
            Display.BlockDisplay d = shown.remove(shown.size() - 1);
            Vec3 at = d.position();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, lost), at.x, at.y + 1, at.z, 24, 0.4, 0.4, 0.4, 0.15);
            d.discard();
        }
        Player player = keeper.get();
        if (player != null) {
            level.playSound(null, player.blockPosition(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1.4F, 0.7F);
            level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1F, 0.6F);
        }
        return true;
    }

    // ------------------------------------------------------------------ the disc

    /** Where block {@code i} of {@code n} sits in the disc: concentric rings (1, 6, 12, 18...), each turning its own way. */
    static Vector3f place(int i, int n, double time) {
        if (i == 0) {
            return new Vector3f();
        }
        int ring = 1;
        int start = 1;
        while (i >= start + 6 * ring) {
            start += 6 * ring;
            ring++;
        }
        int onRing = Math.min(6 * ring, n - start);
        double spin = (ring % 2 == 0 ? -1 : 1) * time * (0.09 / ring);
        double angle = Math.PI * 2 * (i - start) / Math.max(1, onRing) + spin;
        float r = ring * 0.52F;
        return new Vector3f((float) (Math.cos(angle) * r), (float) (Math.sin(angle) * r), (float) (ring % 2 == 0 ? 0.06 : -0.06));
    }

    private void draw(Player player) {
        Vec3 anchor = player.position();
        while (shown.size() < blocks.size()) {
            Display.BlockDisplay d = StonePhenomena.display(level, blocks.get(shown.size()), new Vector3f(1, 1, 1), false, anchor);
            if (d == null) {
                break;
            }
            shown.add(d);
        }
        while (shown.size() > blocks.size()) {
            shown.remove(shown.size() - 1).discard();
        }
        // the disc's frame: z out toward the threat, y up, x across
        Vector3f z = new Vector3f((float) facing.x, 0, (float) facing.z).normalize();
        Vector3f y = new Vector3f(0, 1, 0);
        Vector3f x = new Vector3f(y).cross(z).normalize();
        Quaternionf frame = new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
        Vector3f center = new Vector3f(0, (float) (player.getBbHeight() * 0.9), 0).add(new Vector3f(z).mul((float) DISTANCE));
        double time = level.getGameTime();
        for (int i = 0; i < shown.size(); i++) {
            Display.BlockDisplay d = shown.get(i);
            d.setPos(anchor.x, anchor.y, anchor.z);
            Vector3f local = place(i, shown.size(), time);
            // each stone lies along its ring (the rings read as rings), tilted a little so the disc looks hewn, not tiled
            float along = (float) Math.atan2(local.y, local.x);
            Quaternionf q = new Quaternionf(frame).rotateZ(along).rotateX((float) Math.sin(i * 1.7) * 0.18F).rotateY((float) Math.cos(i * 2.3) * 0.18F);
            Vector3f corner = new Vector3f(-CUBE / 2, -CUBE / 2, -CUBE / 2).rotate(q);
            Vector3f at = new Vector3f(local).rotate(frame).add(center).add(corner);
            com.soulinchains.arcaneartifacts.mixin.DisplayAccessor accessor = (com.soulinchains.arcaneartifacts.mixin.DisplayAccessor) d;
            accessor.arcaneArtifacts$setTransformation(new com.mojang.math.Transformation(at, q, new Vector3f(CUBE, CUBE, CUBE), null));
            accessor.arcaneArtifacts$setInterpolationDuration(2);
            accessor.arcaneArtifacts$setInterpolationDelay(0);
        }
    }

    /** Projectiles flying into the disc crumble against it. */
    private void stopShots(Player player) {
        Vec3 center = player.position().add(0, player.getBbHeight() * 0.9, 0).add(facing.scale(DISTANCE));
        double radius = 0.6 + Math.sqrt(blocks.size() / 3.0) * 0.52;
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, new AABB(center, center).inflate(radius + 1),
                p -> p.isAlive() && p.getOwner() != player)) {
            Vec3 v = shot.getDeltaMovement();
            if (v.dot(facing) >= 0 || !covers(player, shot.position())) {
                continue;
            }
            if (absorb(shot.position())) {
                level.sendParticles(ParticleTypes.CRIT, shot.getX(), shot.getY(), shot.getZ(), 8, 0.2, 0.2, 0.2, 0.1);
                shot.discard();
            }
        }
    }

    @Override
    public boolean tick() {
        Player player = keeper.get();
        ticks++;
        if (player == null || !player.isAlive() || player.level() != level || ticks >= life || blocks.isEmpty()) {
            end(player);
            return false;
        }
        Entity threat = threat(player);
        Vec3 want = threat != null ? flat(threat.position().subtract(player.position())) : flat(player.getLookAngle());
        facing = turn(facing, want, TURN);
        stopShots(player);
        draw(player);
        return !over;
    }

    private void end(@Nullable Player player) {
        if (over) {
            return;
        }
        over = true;
        shown.forEach(Display.BlockDisplay::discard);
        shown.clear();
        if (player != null) {
            for (BlockState state : blocks) {
                StoneHoard.add(player, state);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.STONE_HIT, SoundSource.PLAYERS, 1F, 0.6F);
        }
        blocks.clear();
        BY_OWNER.remove(owner, this);
    }

    @Override
    public void cancelled() {
        end(keeper.get());
    }

    @Override
    public ServerLevel level() {
        return level;
    }

    @Override
    public UUID owner() {
        return owner;
    }

    @Override
    public Vec3 center() {
        Player player = keeper.get();
        return player != null ? player.position() : Vec3.ZERO;
    }

    /** A blow from the shield's side is stopped and costs it a block. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) {
            return;
        }
        StoneShield shield = of(player);
        DamageSource source = event.getSource();
        Vec3 from = source.getSourcePosition();
        if (shield == null || from == null || source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !shield.covers(player, from)) {
            return;
        }
        if (shield.absorb(from)) {
            event.setCanceled(true);
            if (source.getDirectEntity() instanceof LivingEntity attacker && attacker != player) {
                Vec3 push = flat(attacker.position().subtract(player.position()));
                attacker.knockback(0.6, -push.x, -push.z);
            }
        }
    }
}
