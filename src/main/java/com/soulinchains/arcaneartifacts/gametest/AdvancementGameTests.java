package com.soulinchains.arcaneartifacts.gametest;

import com.mojang.authlib.GameProfile;
import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.advancement.Achievements;
import com.soulinchains.arcaneartifacts.advancement.ModTriggers;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;
import java.util.UUID;

/** The advancements (1.51): all of them load, the mod's trigger matches its conditions, counters count, an event awards. */
@GameTestHolder(ArcaneArtifacts.MODID)
@PrefixGameTestTemplate(false)
public final class AdvancementGameTests {
    private static final String ARENA = "arena";
    /** As many as tools/generate_advancements.py writes. */
    public static final int TOTAL = 104;

    private AdvancementGameTests() {
    }

    @GameTest(template = ARENA)
    public static void everyAdvancementLoads(GameTestHelper helper) {
        long ours = helper.getLevel().getServer().getAdvancements().getAllAdvancements().stream()
                .filter(a -> a.id().getNamespace().equals(ArcaneArtifacts.MODID))
                .filter(a -> a.value().display().isPresent())
                .count();
        helper.assertTrue(ours == TOTAL, "All " + TOTAL + " advancements load (a broken one is dropped by the game): " + ours);
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void eventTriggerMatchesItsConditions(GameTestHelper helper) {
        var plain = new ModTriggers.EventTrigger.Instance(Optional.empty(), "soul_caught", Optional.empty(), Optional.empty());
        var strong = new ModTriggers.EventTrigger.Instance(Optional.empty(), "soul_caught", Optional.of(3), Optional.empty());
        var rite = new ModTriggers.EventTrigger.Instance(Optional.empty(), "rite_completed", Optional.empty(), Optional.of("cleanse"));
        helper.assertTrue(plain.matches("soul_caught", 1, "LOST"), "Any soul counts for the plain criterion");
        helper.assertFalse(plain.matches("soul_stored", 1, ""), "Another event does not");
        helper.assertFalse(strong.matches("soul_caught", 2, ""), "A strength-2 soul is not a great one");
        helper.assertTrue(strong.matches("soul_caught", 3, ""), "A strength-3 soul is");
        helper.assertTrue(rite.matches("rite_completed", 4, "cleanse"), "The Cleansing counts");
        helper.assertFalse(rite.matches("rite_completed", 4, "ascend"), "Another rite does not");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void countersRememberTotalsAndSets(GameTestHelper helper) {
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "counter"));
        Achievements.count(player, "test_total", 3);
        helper.assertTrue(Achievements.count(player, "test_total", 4) == 7, "Totals add up");
        Achievements.collect(player, "test_set", "a");
        Achievements.collect(player, "test_set", "b");
        helper.assertTrue(Achievements.collect(player, "test_set", "a") == 2, "A set counts each member once");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void anEventAwardsItsAdvancement(GameTestHelper helper) {
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "chalker"));
        AdvancementHolder root = helper.getLevel().getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath(ArcaneArtifacts.MODID, "cult/root"));
        helper.assertTrue(root != null, "The Cultist's tab exists");
        helper.assertFalse(player.getAdvancements().getOrStartProgress(root).isDone(), "Not drawn yet");
        Achievements.fire(player, "rite_started");
        helper.assertFalse(player.getAdvancements().getOrStartProgress(root).isDone(), "Another event does not award it");
        Achievements.fire(player, "chalk_drawn");
        helper.assertTrue(player.getAdvancements().getOrStartProgress(root).isDone(), "The first chalk line awards the root");
        helper.succeed();
    }
}
