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
    public static void criteriaReadTheModTrigger(GameTestHelper helper) {
        AdvancementHolder root = helper.getLevel().getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath(ArcaneArtifacts.MODID, "cult/root"));
        helper.assertTrue(root != null, "The Cultist's tab exists");
        var criterion = root.value().criteria().get("done");
        helper.assertTrue(criterion != null && criterion.trigger() == ModTriggers.EVENT.get(), "The root listens to arcane_artifacts:event");
        var instance = (ModTriggers.EventTrigger.Instance) criterion.triggerInstance();
        helper.assertTrue(instance.matches("chalk_drawn", 0, ""), "The first chalk line is what it waits for");
        helper.assertFalse(instance.matches("rite_started", 0, ""), "Another event is not");
        helper.succeed();
    }

    /** Every criterion on the mod's trigger is met by its own event (with its own minimum and detail) and by no other. */
    @GameTest(template = ARENA)
    public static void everyEventCriterionIsReachable(GameTestHelper helper) {
        int checked = 0;
        for (AdvancementHolder holder : helper.getLevel().getServer().getAdvancements().getAllAdvancements()) {
            if (!holder.id().getNamespace().equals(ArcaneArtifacts.MODID)) {
                continue;
            }
            for (var entry : holder.value().criteria().entrySet()) {
                if (entry.getValue().trigger() != ModTriggers.EVENT.get()) {
                    continue;
                }
                var instance = (ModTriggers.EventTrigger.Instance) entry.getValue().triggerInstance();
                int value = instance.min().orElse(0);
                String detail = instance.detail().orElse("");
                String where = holder.id() + " [" + entry.getKey() + "]";
                helper.assertTrue(instance.matches(instance.event(), value, detail), where + " is met by its own event");
                helper.assertFalse(instance.matches(instance.event() + "_other", value, detail), where + " ignores other events");
                if (value > 0) {
                    helper.assertFalse(instance.matches(instance.event(), value - 1, detail), where + " needs its minimum");
                }
                checked++;
            }
        }
        helper.assertTrue(checked >= 80, "The mod's trigger drives most advancements: " + checked);
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void aTurnedSigilIsToldApart(GameTestHelper helper) {
        var rog = com.soulinchains.arcaneartifacts.rite.Sigil.ROG;
        int[][] mirrored = new int[rog.lines.length][];
        for (int i = 0; i < rog.lines.length; i++) {
            mirrored[i] = new int[]{(rog.lines[i][0] / 3) * 3 + 2 - rog.lines[i][0] % 3, (rog.lines[i][1] / 3) * 3 + 2 - rog.lines[i][1] % 3};
        }
        helper.assertTrue(com.soulinchains.arcaneartifacts.rite.Sigil.match(mirrored) == rog, "A mirrored Horn is still the Horn");
        helper.assertFalse(com.soulinchains.arcaneartifacts.rite.Sigil.sameLines(mirrored, rog.lines), "...but drawn differently from the Book");
        helper.assertTrue(com.soulinchains.arcaneartifacts.rite.Sigil.sameLines(rog.lines, rog.lines), "The Book's own drawing is not turned");
        helper.succeed();
    }
}
