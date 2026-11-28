package com.soulinchains.arcaneartifacts.gametest;

import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.astral.Drifter;
import com.soulinchains.arcaneartifacts.astral.DrifterChunk;
import com.soulinchains.arcaneartifacts.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Drifter (1.48): it gathers, it gives everything back when it falls, it slams, it hurls, it strikes hard. */
@GameTestHolder(ArcaneArtifacts.MODID)
@PrefixGameTestTemplate(false)
public final class DrifterGameTests {
    private static final String ARENA = "arena";

    private DrifterGameTests() {
    }

    @GameTest(template = ARENA, timeoutTicks = 100)
    public static void theDrifterGathersAndGivesItBack(GameTestHelper helper) {
        Drifter drifter = helper.spawnWithNoFreeWill(ModEntities.DRIFTER.get(), new BlockPos(4, 2, 4));
        helper.assertTrue(drifter.getTarget() == null, "It starts no fight");
        ItemEntity lying = new ItemEntity(helper.getLevel(), drifter.getX() + 1, drifter.getY(), drifter.getZ(), new ItemStack(Items.DIAMOND_PICKAXE));
        lying.setNoPickUpDelay();
        helper.getLevel().addFreshEntity(lying);
        helper.assertTrue(drifter.gather() == 1 && lying.isRemoved(), "It takes what lies about");
        helper.assertTrue(drifter.pack().stream().anyMatch(s -> s.is(Items.DIAMOND_PICKAXE)), "Into its pack");
        ItemStack rest = drifter.stow(new ItemStack(Items.COBBLESTONE, 64));
        helper.assertTrue(rest.isEmpty(), "There is room in the pack");
        drifter.kill();
        helper.runAfterDelay(3, () -> {
            AABB around = drifter.getBoundingBox().inflate(6);
            boolean pick = !helper.getLevel().getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(Items.DIAMOND_PICKAXE)).isEmpty();
            helper.assertTrue(pick, "When it falls, its pack spills out");
            helper.assertTrue(drifter.pack().stream().allMatch(ItemStack::isEmpty), "And the pack is empty");
            helper.succeed();
        });
    }

    @GameTest(template = ARENA)
    public static void theDrifterSlamsAndStrikes(GameTestHelper helper) {
        Drifter drifter = helper.spawnWithNoFreeWill(ModEntities.DRIFTER.get(), new BlockPos(4, 2, 4));
        Cow near = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(6, 2, 4));
        Cow far = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 4).offset(0, 0, 0));
        far.moveTo(drifter.getX() + 12, drifter.getY(), drifter.getZ());
        helper.assertTrue(drifter.slam() >= 1, "The slam strikes what stands near");
        helper.assertTrue(near.getHealth() < near.getMaxHealth() && near.getDeltaMovement().y > 0.5, "Hurt and thrown up");
        helper.assertTrue(far.getHealth() == far.getMaxHealth(), "But not what stands far");
        Cow struck = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 2, 6));
        helper.assertTrue(drifter.doHurtTarget(struck), "Its blow lands");
        helper.assertTrue(struck.getDeltaMovement().y > 0.4, "And throws one off one's feet");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void theDrifterHurlsWhatItCarries(GameTestHelper helper) {
        Drifter drifter = helper.spawnWithNoFreeWill(ModEntities.DRIFTER.get(), new BlockPos(2, 2, 2));
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(7, 2, 7));
        drifter.stow(new ItemStack(Items.OBSIDIAN, 64));
        DrifterChunk chunk = drifter.hurl(cow);
        helper.assertTrue(chunk.isAlive() && chunk.getOwner() == drifter, "A block flies");
        helper.assertTrue(chunk.getDeltaMovement().length() > 1, "Fast");
        helper.assertTrue(chunk.block().is(Blocks.OBSIDIAN) || chunk.block().is(Blocks.SNOW_BLOCK) || chunk.block().is(Blocks.GRAY_CONCRETE),
                "Out of its pack or the Abyss's snow: " + chunk.block());
        chunk.discard();
        helper.succeed();
    }
}
