package com.soulinchains.arcaneartifacts.gametest;

import com.mojang.authlib.GameProfile;
import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.registry.ModBlocks;
import com.soulinchains.arcaneartifacts.registry.ModItems;
import com.soulinchains.arcaneartifacts.silver.Silver;
import com.soulinchains.arcaneartifacts.silver.TanningVatBlock;
import com.soulinchains.arcaneartifacts.silver.TanningVatBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Silver (1.46): Purification, silvering, Repulsion, Alchemical conductivity, silver arrows and the Tanning Vat. */
@GameTestHolder(ArcaneArtifacts.MODID)
@PrefixGameTestTemplate(false)
public final class SilverGameTests {
    private static final String ARENA = "arena";

    private SilverGameTests() {
    }

    private static FakePlayer player(GameTestHelper helper, String name) {
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        BlockPos feet = helper.absolutePos(new BlockPos(1, 2, 1));
        player.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        return player;
    }

    @GameTest(template = ARENA)
    public static void silverPurifiesTheUndeadOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer hunter = player(helper, "hunter");
        Zombie a = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        Zombie b = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 2, 5));
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(3, 2, 5));
        hunter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        a.hurt(level.damageSources().playerAttack(hunter), 4F);
        float iron = a.getMaxHealth() - a.getHealth();
        hunter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SILVER_SWORD.get()));
        b.hurt(level.damageSources().playerAttack(hunter), 4F);
        float silver = b.getMaxHealth() - b.getHealth();
        helper.assertTrue(silver > iron + 2.5F, "Silver bites the undead harder: iron " + iron + ", silver " + silver);
        helper.assertTrue(b.getPersistentData().contains(Silver.SILVER_HURT), "The wound is marked as a silver one");
        cow.hurt(level.damageSources().playerAttack(hunter), 4F);
        helper.assertTrue(Math.abs(cow.getMaxHealth() - cow.getHealth() - 4F) < 0.01F, "A cow is not unclean: " + (cow.getMaxHealth() - cow.getHealth()));
        helper.assertTrue(Silver.purified(4F) == 8F, "4 becomes 4 x 1.5 + 2");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void weaponsAreSilveredOnce(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        helper.assertTrue(Silver.silverable(sword) && Silver.silverable(new ItemStack(Items.IRON_AXE)), "Swords and axes take silver");
        helper.assertTrue(!Silver.silverable(new ItemStack(Items.IRON_PICKAXE)), "A pickaxe is no weapon");
        ItemStack done = Silver.silver(sword);
        helper.assertTrue(Silver.silverWeapon(done) && !Silver.silverWeapon(sword), "The copy is silvered, the original not");
        helper.assertTrue(!Silver.silverable(done), "Silver does not go on twice");
        helper.assertTrue(Silver.silverWeapon(new ItemStack(ModItems.SILVER_DAGGER.get())), "A silver dagger needs no silvering");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void silverArrowsCarryTheirSilver(GameTestHelper helper) {
        FakePlayer archer = player(helper, "archer");
        ItemStack ammo = new ItemStack(ModItems.SILVER_ARROW.get());
        AbstractArrow arrow = ((ArrowItem) ammo.getItem()).createArrow(helper.getLevel(), ammo, archer, new ItemStack(Items.BOW));
        helper.assertTrue(arrow.getTags().contains(Silver.ARROW_TAG), "A silver arrow in flight is silver");
        ItemStack plain = new ItemStack(Items.ARROW);
        AbstractArrow other = ((ArrowItem) plain.getItem()).createArrow(helper.getLevel(), plain, archer, new ItemStack(Items.BOW));
        helper.assertTrue(!other.getTags().contains(Silver.ARROW_TAG), "A plain one is not");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void theUncleanKeepOffSilver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
        helper.assertTrue(Silver.repeller(zombie, 4) == null, "Nothing to fear yet");
        FakePlayer priest = player(helper, "priest");
        priest.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.SILVER_INGOT.get()));
        helper.assertTrue(Silver.warding(priest), "Silver raised in the off hand wards");
        priest.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.IRON_INGOT));
        helper.assertTrue(!Silver.warding(priest), "Iron does not");
        BlockPos block = helper.absolutePos(new BlockPos(5, 2, 3));
        level.setBlockAndUpdate(block, ModBlocks.SILVER_BLOCK.get().defaultBlockState());
        helper.assertTrue(block.equals(Silver.nearestSilver(level, zombie.blockPosition(), 4)), "A block of silver is found");
        helper.assertTrue(Silver.repeller(zombie, 4) != null, "And feared");
        helper.assertTrue(zombie.getType().is(Silver.REPELLED) && zombie.getType().is(Silver.BANE), "Zombies are tagged");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void silverConductsARite(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos heart = helper.absolutePos(new BlockPos(4, 2, 4));
        helper.assertTrue(Silver.conductivity(level, heart, 2) == 0F, "No silver, no gain");
        level.setBlockAndUpdate(heart.offset(2, 0, 0), ModBlocks.SILVER_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(heart.offset(-2, 0, 0), ModBlocks.SILVER_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(heart.offset(0, 0, 3), ModBlocks.SILVER_BLOCK.get().defaultBlockState());
        helper.assertTrue(Silver.conductivity(level, heart, 2) == 6F, "Three blocks: +6%, got " + Silver.conductivity(level, heart, 2));
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void theTanningVatCuresRottenFlesh(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(pos, ModBlocks.TANNING_VAT.get().defaultBlockState());
        TanningVatBlockEntity vat = (TanningVatBlockEntity) level.getBlockEntity(pos);
        FakePlayer tanner = player(helper, "tanner");
        helper.assertTrue(!vat.accepts(new ItemStack(Items.ROTTEN_FLESH)), "No water, no flesh");
        tanner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        helper.assertTrue(vat.put(tanner, InteractionHand.MAIN_HAND, tanner.getMainHandItem()), "Water goes in");
        helper.assertTrue(tanner.getMainHandItem().is(Items.BUCKET), "The bucket comes back empty");
        helper.assertTrue(level.getBlockState(pos).getValue(TanningVatBlock.LIQUID) == 1, "Clear water");
        ItemStack flesh = new ItemStack(Items.ROTTEN_FLESH, 2);
        vat.put(tanner, InteractionHand.MAIN_HAND, flesh);
        vat.put(tanner, InteractionHand.MAIN_HAND, flesh);
        helper.assertTrue(level.getBlockState(pos).getValue(TanningVatBlock.LIQUID) == 2, "The brine turns");
        helper.assertTrue(!vat.working(), "Without bone meal it only stinks");
        vat.put(tanner, InteractionHand.MAIN_HAND, new ItemStack(Items.BONE_MEAL));
        helper.assertTrue(vat.working(), "Now it cures");
        for (int i = 0; i < TanningVatBlockEntity.CURE; i++) {
            vat.tick();
        }
        helper.assertTrue(vat.ready() == 1 && vat.flesh() == 0 && vat.meal() == 0, "Two flesh and one bone meal make one deadskin");
        vat.takeOut(tanner);
        helper.assertTrue(tanner.getInventory().countItem(ModItems.DEADSKIN.get()) == 1, "And it is taken out by hand");
        helper.succeed();
    }
}
