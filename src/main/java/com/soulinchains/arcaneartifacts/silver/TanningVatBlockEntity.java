package com.soulinchains.arcaneartifacts.silver;

import com.soulinchains.arcaneartifacts.registry.ModBlocks;
import com.soulinchains.arcaneartifacts.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the Tanning Vat holds: water, up to 8 rotten flesh, up to 4 bone meal and the cured deadskin. Every {@link #CURE}
 * ticks two flesh and one bone meal become one deadskin.
 */
public class TanningVatBlockEntity extends BlockEntity {
    public static final int CURE = 1200;
    public static final int MAX_FLESH = 8;
    public static final int MAX_MEAL = 4;
    public static final int MAX_READY = 8;
    private boolean water;
    private int flesh;
    private int meal;
    private int ready;
    private int progress;

    public TanningVatBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.TANNING_VAT_ENTITY.get(), pos, state);
    }

    public boolean water() {
        return water;
    }

    public int flesh() {
        return flesh;
    }

    public int meal() {
        return meal;
    }

    public int ready() {
        return ready;
    }

    public boolean working() {
        return water && flesh >= 2 && meal >= 1 && ready < MAX_READY;
    }

    public boolean accepts(ItemStack stack) {
        return stack.is(Items.WATER_BUCKET) && !water || water && (stack.is(Items.ROTTEN_FLESH) && flesh < MAX_FLESH || stack.is(Items.BONE_MEAL) && meal < MAX_MEAL);
    }

    /** Puts what the player holds into the vat, if it takes it. */
    public boolean put(Player player, InteractionHand hand, ItemStack stack) {
        if (!accepts(stack)) {
            return false;
        }
        if (stack.is(Items.WATER_BUCKET)) {
            water = true;
            if (!player.getAbilities().instabuild) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            }
            level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1F, 1F);
        } else if (stack.is(Items.ROTTEN_FLESH)) {
            flesh++;
            stack.consume(1, player);
            level.playSound(null, worldPosition, SoundEvents.SLIME_SQUISH, SoundSource.BLOCKS, 0.8F, 0.6F);
        } else {
            meal++;
            stack.consume(1, player);
            level.playSound(null, worldPosition, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1F, 0.8F);
        }
        changed();
        return true;
    }

    public void takeOut(Player player) {
        ItemStack out = new ItemStack(ModItems.DEADSKIN.get(), ready);
        ready = 0;
        if (!player.getInventory().add(out)) {
            player.drop(out, false);
        }
        level.playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.BLOCKS, 1F, 0.8F);
        changed();
    }

    public void tick() {
        if (!working()) {
            progress = 0;
            return;
        }
        progress++;
        if (progress % 40 == 0 && level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.BUBBLE_POP, worldPosition.getX() + 0.5, worldPosition.getY() + 0.95, worldPosition.getZ() + 0.5, 3, 0.25, 0, 0.25, 0);
        }
        if (progress >= CURE) {
            progress = 0;
            flesh -= 2;
            meal -= 1;
            ready++;
            level.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.6F, 0.6F);
            changed();
        }
    }

    /** Broken: the vat gives back what it held (the water is lost). */
    public void spill() {
        if (level == null) {
            return;
        }
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), new ItemStack(Items.ROTTEN_FLESH, flesh));
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), new ItemStack(Items.BONE_MEAL, meal));
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), new ItemStack(ModItems.DEADSKIN.get(), ready));
        flesh = meal = ready = 0;
    }

    private void changed() {
        setChanged();
        int liquid = !water ? 0 : flesh > 0 || ready > 0 ? 2 : 1;
        BlockState state = getBlockState();
        if (state.getValue(TanningVatBlock.LIQUID) != liquid) {
            level.setBlock(worldPosition, state.setValue(TanningVatBlock.LIQUID, liquid), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("water", water);
        tag.putInt("flesh", flesh);
        tag.putInt("meal", meal);
        tag.putInt("ready", ready);
        tag.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        water = tag.getBoolean("water");
        flesh = tag.getInt("flesh");
        meal = tag.getInt("meal");
        ready = tag.getInt("ready");
        progress = tag.getInt("progress");
    }
}
