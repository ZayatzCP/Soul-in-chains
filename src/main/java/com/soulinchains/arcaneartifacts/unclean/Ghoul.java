package com.soulinchains.arcaneartifacts.unclean;

import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * The Ghoul (Carrion-eater): a grey, long-armed thing of the deep caves that hunts in packs. Its bite carries the corpse
 * poison (Hunger). It cannot pass by carrion: throw it rotten flesh or raw meat and it drops everything - even a fight - to
 * eat, and comes back healed and stronger.
 */
public class Ghoul extends Monster {
    /** What it eats off the ground (rotten flesh and raw meat). */
    public static final TagKey<Item> CARRION = TagKey.create(Registries.ITEM, ArcaneArtifacts.id("carrion"));
    /** Ghouls rise only below this height. */
    public static final int MAX_Y = 40;
    public static final float FEAST_HEAL = 6F;
    public static final int SMELL = 10;

    public Ghoul(EntityType<? extends Ghoul> type, Level level) {
        super(type, level);
        xpReward = 6;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 26)
                .add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 24);
    }

    /** Dark places deep under the ground. */
    public static boolean checkSpawnRules(EntityType<Ghoul> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return (reason != MobSpawnType.NATURAL || pos.getY() < MAX_Y) && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new CarrionGoal(this));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.15, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 1), this);
        }
        return hit;
    }

    /** The nearest carrion on the ground it can smell, or null. */
    @Nullable
    public ItemEntity smell() {
        List<ItemEntity> found = level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(SMELL), e -> e.isAlive() && e.getItem().is(CARRION));
        ItemEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (ItemEntity e : found) {
            double d = distanceToSqr(e);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    /** Eats one piece of carrion: heals and grows stronger for a while. */
    public void feast(ItemEntity food) {
        if (getTarget() instanceof net.minecraft.world.entity.player.Player hunter && hunter.getUUID().equals(com.soulinchains.arcaneartifacts.advancement.Achievements.thrower(food))) {
            com.soulinchains.arcaneartifacts.advancement.Achievements.fire(hunter, "ghoul_distracted");
        }
        if (level() instanceof ServerLevel server) {
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food.getItem()), getX(), getEyeY() - 0.2, getZ(), 10, 0.2, 0.1, 0.2, 0.05);
            server.playSound(null, blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 1F, 0.7F);
        }
        food.getItem().shrink(1);
        if (food.getItem().isEmpty()) {
            food.discard();
        }
        heal(FEAST_HEAL);
        addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 0));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.HUSK_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.HUSK_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.HUSK_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.3F;
    }

    /** Carrion first, whatever else it was doing. */
    static final class CarrionGoal extends Goal {
        private final Ghoul ghoul;
        @Nullable
        private ItemEntity food;

        CarrionGoal(Ghoul ghoul) {
            this.ghoul = ghoul;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (ghoul.tickCount % 10 != 0) {
                return false;
            }
            food = ghoul.smell();
            return food != null;
        }

        @Override
        public boolean canContinueToUse() {
            return food != null && food.isAlive();
        }

        @Override
        public void start() {
            if (food != null) {
                ghoul.getNavigation().moveTo(food, 1.3);
            }
        }

        @Override
        public void stop() {
            food = null;
        }

        @Override
        public void tick() {
            if (food == null) {
                return;
            }
            ghoul.getLookControl().setLookAt(food);
            if (ghoul.distanceToSqr(food) < 2.5) {
                ghoul.feast(food);
                food = null;
            } else if (ghoul.getNavigation().isDone()) {
                ghoul.getNavigation().moveTo(food, 1.3);
            }
        }
    }
}
