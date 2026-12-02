package com.soulinchains.arcaneartifacts.unclean;

import com.soulinchains.arcaneartifacts.silver.Silver;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Vampire (Upyr): a pale night-walker. Every bite heals it by half the wound it gave. The sun sets it alight. Brought
 * low, it bursts into a swarm of bats and comes down again a dozen blocks away - unless silver wounded it just now:
 * silver holds it in its body.
 */
public class Vampire extends Monster {
    /** How much of the damage it deals comes back as health. */
    public static final float LIFESTEAL = 0.5F;
    /** Below this share of its health it turns to bats - once in {@link #MIST_COOLDOWN} ticks. */
    public static final float MIST_AT = 0.4F;
    public static final int MIST_COOLDOWN = 600;
    /** For this long after a silver wound it cannot turn to bats. */
    public static final int SILVER_HOLD = 100;
    private int mistCooldown;

    public Vampire(EntityType<? extends Vampire> type, Level level) {
        super(type, level);
        xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40)
                .add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.ARMOR, 2)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new RestrictSunGoal(this));
        goalSelector.addGoal(3, new FleeSunGoal(this, 1.2));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.15, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
    }

    public boolean canMist() {
        return mistCooldown <= 0 && !Silver.woundedBySilver(this, SILVER_HOLD);
    }

    @Override
    public void aiStep() {
        if (isAlive() && isSunBurnTick() && getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            igniteForSeconds(8);
        }
        super.aiStep();
    }

    @Override
    public void tick() {
        super.tick();
        if (mistCooldown > 0) {
            mistCooldown--;
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            heal((float) getAttributeValue(Attributes.ATTACK_DAMAGE) * LIFESTEAL);
            if (level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 4, 0.2, 0.2, 0.2, 0.1);
            }
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && isAlive() && !level().isClientSide && getHealth() < getMaxHealth() * MIST_AT && canMist()) {
            mist(source.getEntity() != null ? source.getEntity().position() : position());
        }
        return hurt;
    }

    /** Bursts into bats and comes down somewhere away from {@code danger}. */
    public boolean mist(Vec3 danger) {
        if (!(level() instanceof ServerLevel server)) {
            return false;
        }
        Vec3 from = position();
        Vec3 to = DefaultRandomPos.getPosAway(this, 14, 6, danger);
        if (to == null || !randomTeleport(to.x, to.y, to.z, false)) {
            return false;
        }
        mistCooldown = MIST_COOLDOWN;
        getPersistentData().putBoolean(com.soulinchains.arcaneartifacts.advancement.Achievements.MISTED, true);
        setTarget(null);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y + 1, from.z, 24, 0.4, 0.6, 0.4, 0.05);
        server.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1, getZ(), 16, 0.3, 0.6, 0.3, 0.03);
        server.playSound(null, from.x, from.y, from.z, SoundEvents.BAT_TAKEOFF, SoundSource.HOSTILE, 1.4F, 0.8F);
        server.playSound(null, blockPosition(), SoundEvents.BAT_AMBIENT, SoundSource.HOSTILE, 1F, 0.7F);
        return true;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITCH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BAT_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("MistCooldown", mistCooldown);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        mistCooldown = tag.getInt("MistCooldown");
    }
}
