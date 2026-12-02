package com.soulinchains.arcaneartifacts.astral;

import com.soulinchains.arcaneartifacts.registry.ModEntities;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/**
 * The Drifter (Sborshchik): the one living thing of the White Abyss. A huge, fat, slow wanderer with a pack of everything it
 * ever picked up on its back. It minds its own business - it is the Abyss's dummy, its cannon fodder - but strike it and it
 * strikes back: heavy blows that throw you off your feet, a slam that shakes the ground, and blocks out of its pack hurled
 * at whoever keeps their distance. It gathers what lies about and gives it all back when it falls, with its own hoard.
 */
public class Drifter extends PathfinderMob {
    public static final int PACK = 27;
    /** The slam: how often, how far, how hard. */
    public static final int SLAM_EVERY = 160;
    public static final int SLAM_WINDUP = 20;
    public static final double SLAM_RADIUS = 5;
    public static final float SLAM_DAMAGE = 12F;
    /** The throw: how often and how far. */
    public static final int THROW_EVERY = 90;
    public static final double THROW_MIN = 6;
    public static final double THROW_MAX = 32;
    public static final float BLOW_KNOCKBACK = 2.2F;

    private final ServerBossEvent bossBar = new ServerBossEvent(Component.translatable("entity.arcane_artifacts.drifter"),
            BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final NonNullList<ItemStack> pack = NonNullList.withSize(PACK, ItemStack.EMPTY);
    private int slamCooldown = SLAM_EVERY / 2;
    private int slamWindup = -1;
    private int throwCooldown = THROW_EVERY;
    /** The bag of tricks ({@link DrifterTricks}): how often it rummages in its pack in a fight, and how long things last. */
    public static final int RUMMAGE_EVERY = 100;
    public static final int WIELD_TICKS = 300;
    public static final int SHIELD_TICKS = 100;
    public static final int SHOW_TICKS = 30;
    /** A raised shield lets through this much of a blow. */
    public static final float SHIELDED = 0.4F;
    private boolean stocked;
    private int rummageCooldown = 40;
    private int wieldLeft;
    private int shieldLeft;
    private int showLeft;
    private boolean leaping;
    private boolean leftGround;

    public Drifter(EntityType<? extends Drifter> type, Level level) {
        super(type, level);
        xpReward = 120;
        setPersistenceRequired();
        setDropChance(EquipmentSlot.MAINHAND, 0F);
        setDropChance(EquipmentSlot.OFFHAND, 0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 400)
                .add(Attributes.ATTACK_DAMAGE, 16)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5)
                .add(Attributes.ARMOR, 10)
                .add(Attributes.ARMOR_TOUGHNESS, 4)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.STEP_HEIGHT, 1.6);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new SlamGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(5, new GatherGoal(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6, 0.02F));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        // it never starts a fight; it only answers one
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    // ------------------------------------------------------------------ the pack

    public List<ItemStack> pack() {
        return pack;
    }

    /** Puts a stack into its pack; returns what did not fit. */
    public ItemStack stow(ItemStack stack) {
        ItemStack rest = stack.copy();
        for (int i = 0; i < PACK && !rest.isEmpty(); i++) {
            ItemStack slot = pack.get(i);
            if (slot.isEmpty()) {
                pack.set(i, rest.copy());
                rest = ItemStack.EMPTY;
            } else if (ItemStack.isSameItemSameComponents(slot, rest) && slot.getCount() < slot.getMaxStackSize()) {
                int moved = Math.min(rest.getCount(), slot.getMaxStackSize() - slot.getCount());
                slot.grow(moved);
                rest.shrink(moved);
            }
        }
        return rest;
    }

    /** Whose dropped things it has picked up (for the advancement of being hit by one's own block). */
    public final java.util.Set<java.util.UUID> pickedFrom = new java.util.HashSet<>();

    /** Takes in the items lying within reach. Returns how many stacks it took. */
    public int gather() {
        int taken = 0;
        for (ItemEntity item : level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(2.5), e -> e.isAlive() && !e.hasPickUpDelay())) {
            ItemStack rest = stow(item.getItem());
            if (rest.getCount() != item.getItem().getCount()) {
                taken++;
                java.util.UUID from = com.soulinchains.arcaneartifacts.advancement.Achievements.thrower(item);
                if (from != null) {
                    pickedFrom.add(from);
                }
                take(item, item.getItem().getCount() - rest.getCount());
                if (rest.isEmpty()) {
                    item.discard();
                } else {
                    item.setItem(rest);
                }
            }
        }
        return taken;
    }

    /** What it throws next: a block out of its pack if it has one, else a lump of the Abyss's snow. */
    public BlockState missile() {
        for (int i = PACK - 1; i >= 0; i--) {
            ItemStack stack = pack.get(i);
            if (stack.getItem() instanceof BlockItem block && random.nextInt(2) == 0) {
                stack.shrink(1);
                return block.getBlock().defaultBlockState();
            }
        }
        return random.nextInt(3) == 0 ? Blocks.GRAY_CONCRETE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState();
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        for (int i = 0; i < PACK; i++) {
            if (!pack.get(i).isEmpty()) {
                spawnAtLocation(pack.get(i));
                pack.set(i, ItemStack.EMPTY);
            }
        }
    }

    // ------------------------------------------------------------------ fighting back

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            Vec3 away = living.position().subtract(position()).multiply(1, 0, 1).normalize();
            living.knockback(BLOW_KNOCKBACK, -away.x, -away.z);
            living.setDeltaMovement(living.getDeltaMovement().add(0, 0.55, 0));
            living.hurtMarked = true;
            playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.6F, 0.5F);
        }
        return hit;
    }

    /** The slam: every living thing but itself within {@link #SLAM_RADIUS} is hurt and thrown up and away. */
    public int slam() {
        if (!(level() instanceof ServerLevel server)) {
            return 0;
        }
        int struck = 0;
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SLAM_RADIUS, 2, SLAM_RADIUS),
                e -> e != this && e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            double d = victim.distanceTo(this);
            if (d > SLAM_RADIUS + getBbWidth() / 2) {
                continue;
            }
            victim.hurt(damageSources().mobAttack(this), SLAM_DAMAGE);
            Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
            victim.setDeltaMovement(away.x * 1.4, 0.85, away.z * 1.4);
            victim.hurtMarked = true;
            struck++;
        }
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), getX(), getY() + 0.2, getZ(),
                120, SLAM_RADIUS / 2, 0.2, SLAM_RADIUS / 2, 0.2);
        server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 4, 1.5, 0.2, 1.5, 0);
        server.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4F, 0.5F);
        server.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 0.6F, 0.4F);
        return struck;
    }

    /** Hurls a block from its pack at {@code target}. */
    public DrifterChunk hurl(LivingEntity target) {
        return hurl(target, missile());
    }

    /** Hurls the given block at {@code target}. */
    public DrifterChunk hurl(LivingEntity target, BlockState block) {
        DrifterChunk chunk = new DrifterChunk(ModEntities.DRIFTER_CHUNK.get(), level());
        chunk.setOwner(this);
        chunk.setBlock(block);
        Vec3 hand = position().add(0, getBbHeight() * 0.85, 0);
        chunk.setPos(hand.x, hand.y, hand.z);
        double dx = target.getX() - hand.x;
        double dz = target.getZ() - hand.z;
        double dy = target.getY(0.5) - hand.y;
        double flat = Math.sqrt(dx * dx + dz * dz);
        chunk.shoot(dx, dy + flat * 0.18, dz, 1.35F, 3F);
        level().addFreshEntity(chunk);
        playSound(SoundEvents.WITCH_THROW, 1.5F, 0.4F);
        return chunk;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (slamCooldown > 0) {
            slamCooldown--;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            return;
        }
        if (--rummageCooldown <= 0) {
            rummage(target);
            rummageCooldown = RUMMAGE_EVERY;
        }
        if (--throwCooldown <= 0) {
            double d = distanceTo(target);
            if (d >= THROW_MIN && d <= THROW_MAX && hasLineOfSight(target)) {
                hurl(target);
                throwCooldown = THROW_EVERY;
            } else {
                throwCooldown = 10;
            }
        }
    }

    // ------------------------------------------------------------------ the bag of tricks

    /** Fills its pack the first time (only once in its life). */
    public void stockUp() {
        if (stocked) {
            return;
        }
        stocked = true;
        for (ItemStack stack : DrifterTricks.stock(random)) {
            stow(stack);
        }
    }

    public boolean stocked() {
        return stocked;
    }

    /** Pulls something out of the pack and uses it: food first when hurt, otherwise whatever comes to hand. */
    @org.jetbrains.annotations.Nullable
    public DrifterTricks.Trick rummage(@org.jetbrains.annotations.Nullable LivingEntity target) {
        java.util.List<Integer> slots = new java.util.ArrayList<>();
        for (int i = 0; i < PACK; i++) {
            DrifterTricks.Trick trick = DrifterTricks.trickFor(pack.get(i));
            if (trick != null) {
                if (getHealth() < getMaxHealth() * 0.5F && (trick == DrifterTricks.Trick.EAT || trick == DrifterTricks.Trick.DRINK
                        || trick == DrifterTricks.Trick.MEND)) {
                    slots.clear();
                    slots.add(i);
                    break;
                }
                slots.add(i);
            }
        }
        net.minecraft.Util.shuffle(slots, random);
        for (int i : slots) {
            DrifterTricks.Trick done = DrifterTricks.perform(this, pack.get(i), target);
            if (done != null) {
                if (pack.get(i).isEmpty()) {
                    pack.set(i, ItemStack.EMPTY);
                }
                return done;
            }
        }
        return null;
    }

    /** Holds a thing up in its left hand for a moment, so one sees what it pulled out. */
    public void show(ItemStack stack) {
        setItemSlot(EquipmentSlot.OFFHAND, stack.copyWithCount(1));
        showLeft = SHOW_TICKS;
    }

    public void wieldFor(int ticks) {
        wieldLeft = ticks;
    }

    public void shieldFor(int ticks) {
        shieldLeft = ticks;
    }

    public boolean shielded() {
        return shieldLeft > 0;
    }

    /** It flew up (on a broom, in slippers): when it comes down, it slams. */
    public void slamOnLanding() {
        leaping = true;
        leftGround = false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        if (!stocked) {
            stockUp();
        }
        if (wieldLeft > 0 && --wieldLeft == 0) {
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (shieldLeft > 0) {
            shieldLeft--;
        }
        if (showLeft > 0 && --showLeft == 0) {
            setItemSlot(EquipmentSlot.OFFHAND, shieldLeft > 0 ? getItemBySlot(EquipmentSlot.OFFHAND) : ItemStack.EMPTY);
        }
        if (leaping) {
            if (!onGround()) {
                leftGround = true;
            } else if (leftGround) {
                leaping = false;
                slam();
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (shielded() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)) {
            amount *= SHIELDED;
            playSound(SoundEvents.SHIELD_BLOCK, 1.2F, 0.6F);
        }
        return super.hurt(source, amount);
    }

    boolean slamReady() {
        LivingEntity target = getTarget();
        return slamCooldown <= 0 && target != null && target.isAlive() && distanceTo(target) <= SLAM_RADIUS + 1 && onGround();
    }

    // ------------------------------------------------------------------ the boss bar

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.RAVAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, BlockState state) {
        playSound(SoundEvents.RAVAGER_STEP, 0.7F, 0.6F);
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ContainerHelper.saveAllItems(tag, pack, registryAccess());
        tag.putBoolean("Stocked", stocked);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ContainerHelper.loadAllItems(tag, pack, registryAccess());
        stocked = tag.getBoolean("Stocked");
        if (hasCustomName()) {
            bossBar.setName(getDisplayName());
        }
    }

    // ------------------------------------------------------------------ goals

    /** Stops, rears up for a second, and slams the ground. */
    static final class SlamGoal extends Goal {
        private final Drifter drifter;
        private int windup;

        SlamGoal(Drifter drifter) {
            this.drifter = drifter;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return drifter.slamReady();
        }

        @Override
        public boolean canContinueToUse() {
            return windup > 0;
        }

        @Override
        public void start() {
            windup = SLAM_WINDUP;
            drifter.slamWindup = SLAM_WINDUP;
            drifter.getNavigation().stop();
            drifter.playSound(SoundEvents.RAVAGER_ROAR, 2F, 0.5F);
        }

        @Override
        public void tick() {
            windup--;
            drifter.slamWindup = windup;
            if (drifter.level() instanceof ServerLevel server && windup % 4 == 0) {
                server.sendParticles(ParticleTypes.WHITE_ASH, drifter.getX(), drifter.getY() + 0.3, drifter.getZ(), 30, SLAM_RADIUS / 2, 0.1, SLAM_RADIUS / 2, 0);
            }
            if (windup == 0) {
                drifter.slam();
            }
        }

        @Override
        public void stop() {
            windup = 0;
            drifter.slamWindup = -1;
            drifter.slamCooldown = SLAM_EVERY;
        }
    }

    /** Wanders to the nearest thing lying about and takes it. */
    static final class GatherGoal extends Goal {
        private final Drifter drifter;
        private ItemEntity item;

        GatherGoal(Drifter drifter) {
            this.drifter = drifter;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (drifter.getTarget() != null || drifter.tickCount % 20 != 0) {
                return false;
            }
            List<ItemEntity> items = drifter.level().getEntitiesOfClass(ItemEntity.class, drifter.getBoundingBox().inflate(16), ItemEntity::isAlive);
            item = items.isEmpty() ? null : items.get(0);
            return item != null;
        }

        @Override
        public boolean canContinueToUse() {
            return item != null && item.isAlive() && drifter.getTarget() == null;
        }

        @Override
        public void start() {
            drifter.getNavigation().moveTo(item, 0.8);
        }

        @Override
        public void tick() {
            if (drifter.distanceToSqr(item) < 9) {
                drifter.gather();
            } else if (drifter.getNavigation().isDone()) {
                drifter.getNavigation().moveTo(item, 0.8);
            }
        }

        @Override
        public void stop() {
            item = null;
        }
    }
}
