package com.soulinchains.arcaneartifacts.silver;

import com.soulinchains.arcaneartifacts.registry.ModItems;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/** Silver as a blade: softer than iron (fewer uses), keener than gold, and loved by enchantments. */
public final class SilverTier implements Tier {
    public static final SilverTier INSTANCE = new SilverTier();

    private SilverTier() {
    }

    @Override
    public int getUses() {
        return 190;
    }

    @Override
    public float getSpeed() {
        return 7F;
    }

    @Override
    public float getAttackDamageBonus() {
        return 1.5F;
    }

    @Override
    public TagKey<Block> getIncorrectBlocksForDrops() {
        return BlockTags.INCORRECT_FOR_IRON_TOOL;
    }

    @Override
    public int getEnchantmentValue() {
        return 20;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(ModItems.SILVER_INGOT.get());
    }
}
