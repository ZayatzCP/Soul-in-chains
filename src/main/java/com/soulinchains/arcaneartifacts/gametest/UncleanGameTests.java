package com.soulinchains.arcaneartifacts.gametest;

import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.registry.ModEntities;
import com.soulinchains.arcaneartifacts.silver.Silver;
import com.soulinchains.arcaneartifacts.unclean.Ghoul;
import com.soulinchains.arcaneartifacts.unclean.Vampire;
import com.soulinchains.arcaneartifacts.unclean.Werewolf;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The unclean (1.47): the Vampire drinks and turns to bats, the Werewolf heals, the Ghoul feasts - and silver stops them. */
@GameTestHolder(ArcaneArtifacts.MODID)
@PrefixGameTestTemplate(false)
public final class UncleanGameTests {
    private static final String ARENA = "arena";

    private UncleanGameTests() {
    }

    @GameTest(template = ARENA)
    public static void theUncleanFearSilver(GameTestHelper helper) {
        for (EntityType<?> type : new EntityType<?>[]{ModEntities.VAMPIRE.get(), ModEntities.WEREWOLF.get(), ModEntities.GHOUL.get()}) {
            helper.assertTrue(type.is(Silver.BANE) && type.is(Silver.REPELLED), type + " is bane to silver and keeps off it");
        }
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void theVampireDrinks(GameTestHelper helper) {
        Vampire vampire = helper.spawnWithNoFreeWill(ModEntities.VAMPIRE.get(), new BlockPos(3, 2, 3));
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 3));
        vampire.setHealth(30F);
        helper.assertTrue(vampire.doHurtTarget(cow), "It bites");
        helper.assertTrue(Math.abs(vampire.getHealth() - 33F) < 0.01F, "Half the bite comes back: " + vampire.getHealth());
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void silverHoldsTheVampireInItsBody(GameTestHelper helper) {
        Vampire vampire = helper.spawnWithNoFreeWill(ModEntities.VAMPIRE.get(), new BlockPos(3, 2, 3));
        helper.assertTrue(vampire.canMist(), "Free to turn to bats");
        vampire.getPersistentData().putLong(Silver.SILVER_HURT, helper.getLevel().getGameTime());
        helper.assertTrue(!vampire.canMist(), "Not with a silver wound");
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 120)
    public static void theWerewolfHealsButNotFromSilver(GameTestHelper helper) {
        Werewolf free = helper.spawnWithNoFreeWill(ModEntities.WEREWOLF.get(), new BlockPos(2, 2, 2));
        Werewolf silvered = helper.spawnWithNoFreeWill(ModEntities.WEREWOLF.get(), new BlockPos(6, 2, 6));
        free.setHealth(30F);
        silvered.setHealth(30F);
        helper.runAfterDelay(45, () -> {
            silvered.getPersistentData().putLong(Silver.SILVER_HURT, helper.getLevel().getGameTime());
            silvered.setHealth(30F);
        });
        helper.runAfterDelay(90, () -> {
            helper.assertTrue(free.getHealth() > 31F, "Its wounds close: " + free.getHealth());
            helper.assertTrue(silvered.getHealth() <= 30F, "But not a silver wound: " + silvered.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = ARENA)
    public static void theGhoulFeastsAndPoisons(GameTestHelper helper) {
        Ghoul ghoul = helper.spawnWithNoFreeWill(ModEntities.GHOUL.get(), new BlockPos(3, 2, 3));
        ghoul.setHealth(10F);
        ItemEntity flesh = new ItemEntity(helper.getLevel(), ghoul.getX() + 1, ghoul.getY(), ghoul.getZ(), new ItemStack(Items.ROTTEN_FLESH, 2));
        helper.getLevel().addFreshEntity(flesh);
        ItemEntity smelled = ghoul.smell();
        helper.assertTrue(smelled == flesh, "It smells the carrion");
        ghoul.feast(smelled);
        helper.assertTrue(Math.abs(ghoul.getHealth() - 16F) < 0.01F && ghoul.hasEffect(MobEffects.DAMAGE_BOOST), "It eats, heals and grows strong");
        helper.assertTrue(flesh.getItem().getCount() == 1, "One piece is gone");
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 4));
        ghoul.doHurtTarget(cow);
        helper.assertTrue(cow.hasEffect(MobEffects.HUNGER), "Its bite carries the corpse poison");
        helper.succeed();
    }
}
