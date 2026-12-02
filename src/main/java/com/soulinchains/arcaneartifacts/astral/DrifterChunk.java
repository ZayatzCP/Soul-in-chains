package com.soulinchains.arcaneartifacts.astral;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A block the Drifter hurls out of its pack: it flies in an arc, tumbling, and bursts on whatever it hits. */
public class DrifterChunk extends ThrowableProjectile {
    public static final float DAMAGE = 10F;
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(DrifterChunk.class, EntityDataSerializers.BLOCK_STATE);

    public DrifterChunk(EntityType<? extends DrifterChunk> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BLOCK, Blocks.SNOW_BLOCK.defaultBlockState());
    }

    public BlockState block() {
        return entityData.get(BLOCK);
    }

    public void setBlock(BlockState state) {
        entityData.set(BLOCK, state);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > 200) {
            discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        Entity target = hit.getEntity();
        Entity owner = getOwner();
        if (target == owner) {
            return;
        }
        target.hurt(damageSources().thrown(this, owner), DAMAGE);
        if (owner instanceof Drifter drifter && drifter.pickedFrom.contains(target.getUUID())) {
            com.soulinchains.arcaneartifacts.advancement.Achievements.fire(target, "drifter_own_block");
        }
        if (target instanceof LivingEntity living) {
            Vec3 push = getDeltaMovement().multiply(1, 0, 1).normalize();
            living.knockback(1.2, -push.x, -push.z);
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !(entity instanceof Drifter);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block()), getX(), getY(), getZ(), 40, 0.4, 0.4, 0.4, 0.15);
            server.playSound(null, getX(), getY(), getZ(), block().getSoundType().getBreakSound(), SoundSource.HOSTILE, 1.5F, 0.6F);
            discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("Block", NbtUtils.writeBlockState(block()));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Block")) {
            setBlock(NbtUtils.readBlockState(level().holderLookup(net.minecraft.core.registries.Registries.BLOCK), tag.getCompound("Block")));
        }
    }
}
