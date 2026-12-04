package com.soulinchains.arcaneartifacts.phenomena;

import com.soulinchains.arcaneartifacts.geo.StoneHoard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/**
 * What heavy magic leaves on the land. An anvil from the sky tramples the ground flat; a black hole eats the world around
 * its core. Both spare whatever Cataclysm spares ({@link StoneHoard#destructible}: bedrock, obsidian and their like, the
 * {@code stone_proof} tag, fluids) and claims the caster may not break in.
 */
public final class WorldScars {
    /** Worked masonry cracks under a blow. */
    private static final Map<Block, Block> CRACKS = Map.of(
            Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
            Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS,
            Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES,
            Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS,
            Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS,
            Blocks.INFESTED_STONE_BRICKS, Blocks.INFESTED_CRACKED_STONE_BRICKS);

    private WorldScars() {
    }

    /**
     * A heavy blow from above flattens the ground within the radius (at least the block struck and its neighbours): turf -
     * grass, mycelium, podzol, moss, farmland, paths - is trodden into dirt or coarse dirt, grass and flowers on it are
     * crushed, masonry cracks; right under the blow plain dirt turns coarse and stone breaks to cobblestone. Returns how
     * many blocks changed.
     */
    public static int trample(ServerLevel level, LivingEntity caster, Vec3 center, double radius) {
        double reach = Math.max(1.5, radius);
        int r = (int) Math.ceil(reach);
        BlockPos base = BlockPos.containing(center.x, center.y - 0.5, center.z);
        int changed = 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > reach) {
                    continue;
                }
                BlockPos top = surface(level, base.offset(dx, 0, dz));
                if (top == null) {
                    continue;
                }
                BlockPos above = top.above();
                BlockState plant = level.getBlockState(above);
                if (!plant.isAir() && plant.getCollisionShape(level, above).isEmpty() && plant.getFluidState().isEmpty()
                        && StoneHoard.destructible(level, above, caster)) {
                    level.destroyBlock(above, true, caster);
                    changed++;
                }
                if (!StoneHoard.destructible(level, top, caster)) {
                    continue;
                }
                BlockState state = level.getBlockState(top);
                BlockState trodden = trodden(state, d <= 1.2, level.random.nextFloat());
                if (trodden != null) {
                    level.setBlock(top, trodden, 3);
                    level.levelEvent(2001, top, Block.getId(state));
                    changed++;
                }
            }
        }
        return changed;
    }

    /** What a block becomes under a heavy blow ({@code under}: right beneath it), or null if it stands it. */
    static BlockState trodden(BlockState state, boolean under, float roll) {
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM) || state.is(Blocks.PODZOL) || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.ROOTED_DIRT)) {
            return (under ? roll < 0.7F : roll < 0.4F) ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT.defaultBlockState();
        }
        if (under && state.is(Blocks.DIRT)) {
            return roll < 0.6F ? Blocks.COARSE_DIRT.defaultBlockState() : null;
        }
        if (under && state.is(Blocks.STONE)) {
            return Blocks.COBBLESTONE.defaultBlockState();
        }
        Block cracked = CRACKS.get(state.getBlock());
        return cracked != null ? cracked.defaultBlockState() : null;
    }

    /** The topmost solid block of a column near a height (a little above to a little below), or null. */
    private static BlockPos surface(ServerLevel level, BlockPos near) {
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos p = near.offset(0, dy, 0);
            BlockState state = level.getBlockState(p);
            if (!state.isAir() && !state.getCollisionShape(level, p).isEmpty() && state.getFluidState().isEmpty()) {
                BlockPos upPos = p.above();
                if (level.getBlockState(upPos).getCollisionShape(level, upPos).isEmpty()) {
                    return p;
                }
            }
        }
        return null;
    }

    /**
     * A black hole eats the world: each call tears out up to {@code bites} blocks around its core and grinds them to dust
     * that streams into it. The hollow grows from the core outwards as the hole lives on ({@code grown}, 0 to 1), never wider
     * than {@code maxRadius}. Returns how many went.
     */
    public static int devour(ServerLevel level, LivingEntity caster, Vec3 core, double maxRadius, double grown, int bites) {
        double reach = Math.max(1.0, maxRadius * Math.min(1, grown));
        int eaten = 0;
        for (int tries = 0; tries < bites * 4 && eaten < bites; tries++) {
            // nearer blocks first: the distance is drawn towards the core
            double dist = reach * Math.sqrt(level.random.nextDouble());
            Vec3 dir = new Vec3(level.random.nextGaussian(), level.random.nextGaussian(), level.random.nextGaussian());
            if (dir.lengthSqr() < 1.0E-6) {
                continue;
            }
            Vec3 at = core.add(dir.normalize().scale(dist));
            BlockPos pos = BlockPos.containing(at);
            if (!StoneHoard.destructible(level, pos, caster)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            Vec3 from = Vec3.atCenterOf(pos);
            Vec3 pull = core.subtract(from).normalize();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), from.x, from.y, from.z, 0, pull.x, pull.y, pull.z, 0.6);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), from.x, from.y, from.z, 6, 0.3, 0.3, 0.3, 0.05);
            eaten++;
        }
        return eaten;
    }
}
