package com.soulinchains.arcaneartifacts.gametest;

import com.mojang.authlib.GameProfile;
import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.geo.HoardVisuals;
import com.soulinchains.arcaneartifacts.geo.StoneGlyphs;
import com.soulinchains.arcaneartifacts.geo.StoneHoard;
import com.soulinchains.arcaneartifacts.geo.StonePhenomena;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** The stone glyphs (1.43): the hoard, tearing the ground up, the cage, the lances, the volley, the wings and the meteor. */
@GameTestHolder(ArcaneArtifacts.MODID)
@PrefixGameTestTemplate(false)
public final class GeoGameTests {
    private static final String ARENA = "arena";

    private GeoGameTests() {
    }

    private static FakePlayer mage(GameTestHelper helper, String name) {
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        StoneHoard.clear(player);
        return player;
    }

    private static List<BlockState> stones(int n) {
        return new ArrayList<>(Collections.nCopies(n, Blocks.STONE.defaultBlockState()));
    }

    @GameTest(template = ARENA)
    public static void theHoardHoldsFortyEight(GameTestHelper helper) {
        FakePlayer player = mage(helper, "hoarder");
        for (int i = 0; i < 60; i++) {
            StoneHoard.add(player, Blocks.COBBLESTONE.defaultBlockState());
        }
        helper.assertTrue(StoneHoard.count(player) == StoneHoard.MAX, "No more than 48 blocks, got " + StoneHoard.count(player));
        helper.assertTrue(StoneHoard.take(player, 10).size() == 10 && StoneHoard.count(player) == 38, "Taking spends");
        StoneHoard.grantDominion(player, 100);
        helper.assertTrue(StoneHoard.take(player, 48).size() == 48 && StoneHoard.count(player) == 38, "Under Dominion nothing is spent");
        helper.assertTrue(StoneHoard.takeReal(player, 8).size() == 8 && StoneHoard.count(player) == 30, "Real blocks are spent even under Dominion");
        StoneHoard.grantDominion(player, 0);
        helper.assertTrue(!StoneHoard.dominion(player), "Dominion ends");
        StoneHoard.clear(player);
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void earthenSurgeTearsOnlyTheGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "surger");
        for (int x = 2; x <= 6; x++) {
            for (int z = 2; z <= 6; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.OAK_PLANKS);
        helper.setBlock(new BlockPos(3, 1, 4), Blocks.CHEST);
        helper.setBlock(new BlockPos(5, 1, 4), Blocks.OBSIDIAN);
        int torn = StoneGlyphs.EarthenSurge.surge(level, player, helper.absolutePos(new BlockPos(4, 1, 4)), 2, 12);
        helper.assertTrue(torn == 12 && StoneHoard.count(player) == 12, "Twelve blocks torn into the hoard, got " + torn);
        helper.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(4, 1, 4));
        helper.assertBlockPresent(Blocks.CHEST, new BlockPos(3, 1, 4));
        helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(5, 1, 4));
        helper.assertTrue(StoneHoard.of(player).stream().allMatch(s -> s.is(Blocks.STONE)), "Only stone went into the hoard");
        StoneHoard.clear(player);
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void aCageHoldsAndComesBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "jailer");
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
        StonePhenomena.Cage cage = new StonePhenomena.Cage(level, player, zombie, 10);
        int need = StonePhenomena.Cage.plan(zombie).size();
        helper.assertTrue(need == 9, "A cage for a zombie: eight posts and a roof, got " + need);
        int used = cage.raise(stones(need));
        helper.assertTrue(used == need && cage.placed().stream().allMatch(p -> level.getBlockState(p).is(Blocks.STONE)), "The cage stands, " + used);
        for (int i = 0; i < 12 && cage.tick(); i++) {
            // the cage stands its time
        }
        helper.assertTrue(cage.placed().isEmpty() && StoneHoard.count(player) == need, "The cage fell and its blocks came back, " + StoneHoard.count(player));
        StoneHoard.clear(player);
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 200)
    public static void lancesWoundAndHold(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "lancer");
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
        float before = zombie.getHealth();
        StonePhenomena.Lances lances = new StonePhenomena.Lances(level, player, zombie.position(), stones(6), 8F, 0, 40);
        for (int i = 0; i < 60 && lances.tick(); i++) {
            // rise, hold, sink
        }
        helper.assertTrue(zombie.getHealth() <= before - 6F, "The lances wounded the zombie: " + before + " -> " + zombie.getHealth());
        helper.assertTrue(zombie.hasEffect(com.soulinchains.arcaneartifacts.registry.ModEffects.SHACKLED), "And hold it");
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void theVolleyFliesBlockByBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "thrower");
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 6));
        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        zombie.setHealth(200);
        StonePhenomena.Volley volley = new StonePhenomena.Volley(level, player, stones(10), List.of(zombie), zombie.position(), 2F);
        for (int i = 0; i < 200 && volley.tick(); i++) {
            // block after block
        }
        helper.assertTrue(volley.hits == 10, "Every block struck, " + volley.hits);
        helper.assertTrue(zombie.getHealth() <= 200 - 15F, "Ten blocks, two damage each, no pause: " + zombie.getHealth());
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 300)
    public static void theMeteorFallsAndBursts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "cataclyst");
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        zombie.setHealth(100);
        StonePhenomena.Meteor meteor = new StonePhenomena.Meteor(level, player, zombie.position(), stones(24), 20F, 4);
        for (int i = 0; i < 120 && meteor.tick(); i++) {
            // it falls
        }
        helper.assertTrue(zombie.getHealth() <= 100 - 15F, "Full damage at the centre: " + zombie.getHealth());
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, 4));
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void theCraterIsScorched(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "scorcher");
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
                helper.setBlock(new BlockPos(x, 0, z), Blocks.DIRT);
                helper.setBlock(new BlockPos(x, 2, z), Blocks.AIR);
            }
        }
        helper.setBlock(new BlockPos(6, 1, 4), Blocks.OAK_PLANKS);
        Vec3 center = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 2, 4)));
        int changed = StonePhenomena.scorch(level, player, center, 3.5);
        helper.assertTrue(changed > 15, "Much of the ground is scorched, " + changed);
        helper.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(6, 1, 4));
        helper.assertTrue(!helper.getBlockState(new BlockPos(4, 1, 4)).is(Blocks.GRASS_BLOCK), "The middle is blasted");
        helper.assertTrue(!helper.getBlockState(new BlockPos(1, 1, 4)).is(Blocks.GRASS_BLOCK), "The ring is burnt");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void wingsNeedTwelveAndGiveFlight(GameTestHelper helper) {
        FakePlayer player = mage(helper, "flier");
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        helper.assertTrue(!net.minecraft.world.item.ItemStack.EMPTY.canElytraFly(player), "No glide without wings or an elytra");
        HoardVisuals.grantWings(player, 100);
        HoardVisuals.wingFlight(player);
        helper.assertTrue(!HoardVisuals.wings(player), "The wings fold at once without twelve blocks");
        for (int i = 0; i < 12; i++) {
            StoneHoard.add(player, Blocks.STONE.defaultBlockState());
        }
        HoardVisuals.grantWings(player, 100);
        HoardVisuals.wingFlight(player);
        helper.assertTrue(HoardVisuals.wings(player) && !player.getAbilities().mayfly, "Twelve blocks become wings - to glide, not to hover");
        helper.assertTrue(net.minecraft.world.item.ItemStack.EMPTY.canElytraFly(player) && net.minecraft.world.item.ItemStack.EMPTY.elytraFlightTick(player, 5),
                "With wings the bare chest glides like an elytra");
        // gliding, Shift charges the dash up to five seconds; letting go throws the glider forward
        player.startFallFlying();
        player.setShiftKeyDown(true);
        for (int i = 0; i < 130; i++) {
            HoardVisuals.wingFlight(player);
        }
        helper.assertTrue(HoardVisuals.dashCharge(player) == HoardVisuals.DASH_MAX, "The charge stops at five seconds, " + HoardVisuals.dashCharge(player));
        player.setDeltaMovement(Vec3.ZERO);
        player.setShiftKeyDown(false);
        HoardVisuals.wingFlight(player);
        helper.assertTrue(player.getDeltaMovement().length() > 3 && HoardVisuals.dashCharge(player) == 0, "A full dash: " + player.getDeltaMovement().length());
        player.setShiftKeyDown(true);
        for (int i = 0; i < 4; i++) {
            HoardVisuals.wingFlight(player);
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.setShiftKeyDown(false);
        HoardVisuals.wingFlight(player);
        helper.assertTrue(player.getDeltaMovement().length() < 1e-6, "A tap of Shift is no dash");
        List<com.soulinchains.arcaneartifacts.geo.BirdWing.Feather> right = com.soulinchains.arcaneartifacts.geo.BirdWing.wing(player, 1);
        List<com.soulinchains.arcaneartifacts.geo.BirdWing.Feather> left = com.soulinchains.arcaneartifacts.geo.BirdWing.wing(player, -1);
        helper.assertTrue(right.size() == com.soulinchains.arcaneartifacts.geo.BirdWing.COUNT && left.size() == right.size(), "Two whole wings");
        double span = right.stream().mapToDouble(f -> f.root().add(f.dir().scale(f.length())).distanceTo(player.position())).max().orElse(0);
        helper.assertTrue(span > 7, "Great wings: the primaries reach far out, " + span);
        helper.assertTrue(right.get(0).root().distanceTo(player.position().add(0, 1.4, 0)) < 1.5, "The tertials grow at the shoulder");
        for (com.soulinchains.arcaneartifacts.geo.BirdWing.Feather f : right) {
            helper.assertTrue(Math.abs(f.dir().length() - 1) < 1e-6 && Math.abs(f.normal().dot(f.dir())) < 1e-6, "Each feather has a true direction and face");
        }
        double mirror = right.get(10).root().subtract(player.position()).x + left.get(10).root().subtract(player.position()).x;
        helper.assertTrue(Math.abs(mirror) < 1e-6, "The wings mirror each other");
        StoneHoard.takeReal(player, 1);
        HoardVisuals.wingFlight(player);
        helper.assertTrue(!HoardVisuals.wings(player), "Below twelve the wings fold");
        StoneHoard.clear(player);
        HoardVisuals.clear(player.getUUID());
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void cataclysmSmashesAllButObsidian(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "smasher");
        BlockPos center = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockState[] kinds = {Blocks.STONE.defaultBlockState(), Blocks.OAK_LOG.defaultBlockState(), Blocks.IRON_ORE.defaultBlockState(),
                Blocks.STONE_BRICKS.defaultBlockState(), Blocks.CHEST.defaultBlockState(), Blocks.GLASS.defaultBlockState()};
        int k = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 1, 1))) {
            level.setBlock(pos, kinds[k++ % kinds.length], 3);
        }
        level.setBlock(center.offset(1, 0, 0), Blocks.OBSIDIAN.defaultBlockState(), 3);
        level.setBlock(center.offset(-1, 0, 0), Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);
        level.setBlock(center.offset(0, 0, 1), Blocks.BEDROCK.defaultBlockState(), 3);
        helper.assertTrue(StoneHoard.destructible(level, center, player) && StoneHoard.destructible(level, center.offset(0, 1, 0), player),
                "Ordinary blocks are fair game");
        helper.assertFalse(StoneHoard.destructible(level, center.offset(1, 0, 0), player), "Obsidian holds");
        helper.assertFalse(StoneHoard.destructible(level, center.offset(0, 0, 1), player), "Bedrock holds");
        int broken = StonePhenomena.crater(level, player, Vec3.atBottomCenterOf(center.above()), 6);
        helper.assertTrue(broken >= 10, "The crater smashes the heap: " + broken);
        helper.assertTrue(level.getBlockState(center).isAir() && level.getBlockState(center.offset(0, 1, 0)).isAir(), "Its heart is gone");
        helper.assertTrue(level.getBlockState(center.offset(1, 0, 0)).is(Blocks.OBSIDIAN)
                && level.getBlockState(center.offset(-1, 0, 0)).is(Blocks.CRYING_OBSIDIAN)
                && level.getBlockState(center.offset(0, 0, 1)).is(Blocks.BEDROCK), "Obsidian, crying obsidian and bedrock stay");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void aFullDiveStrikesLikeCataclysm(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "diver");
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        for (int i = 0; i < 12; i++) {
            StoneHoard.add(player, Blocks.STONE.defaultBlockState());
        }
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 2, 4)));
        player.moveTo(at.x, at.y + 6, at.z, 0F, 80F);
        HoardVisuals.grantWings(player, 400);
        HoardVisuals.diveStrength(player, 2, 0, false);
        // husks: a zombie in daylight would burn and spoil the count
        net.minecraft.world.entity.monster.Husk near = helper.spawn(EntityType.HUSK, new BlockPos(6, 2, 4));
        near.setNoAi(true);
        net.minecraft.world.entity.monster.Husk far = helper.spawn(EntityType.HUSK, new BlockPos(4, 2, 4));
        far.moveTo(at.x + HoardVisuals.DIVE_RADIUS + 2, at.y, at.z);
        far.setNoAi(true);
        float health = near.getHealth();
        player.startFallFlying();
        player.setShiftKeyDown(true);
        for (int i = 0; i < HoardVisuals.DASH_MAX + 5; i++) {
            HoardVisuals.wingFlight(player);
        }
        player.setShiftKeyDown(false);
        HoardVisuals.wingFlight(player);
        helper.assertTrue(HoardVisuals.diving(player), "A full dash aimed down is a dive");
        helper.runAfterDelay(3, () -> {
            player.moveTo(at.x, at.y, at.z, 0F, 80F);
            player.setOnGround(true);
            HoardVisuals.wingFlight(player);
            helper.assertFalse(HoardVisuals.diving(player), "The dive ends on the ground");
            helper.assertTrue(near.getHealth() < health - 10, "Those near are struck hard (Amplify): " + near.getHealth());
            helper.assertTrue(far.getHealth() == far.getMaxHealth(), "Those beyond the radius are not");
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "The diver is unhurt");
            StoneHoard.clear(player);
            HoardVisuals.clear(player.getUUID());
            helper.succeed();
        });
    }

    @GameTest(template = ARENA)
    public static void anAnvilTramplesTheGround(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "smith");
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, 1, -2), center.offset(2, 3, 2))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(center, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        level.setBlock(center.above(), Blocks.POPPY.defaultBlockState(), 3);
        level.setBlock(center.east(), Blocks.STONE_BRICKS.defaultBlockState(), 3);
        level.setBlock(center.west(), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        level.setBlock(center.south(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(center.north(), Blocks.OBSIDIAN.defaultBlockState(), 3);
        int changed = com.soulinchains.arcaneartifacts.phenomena.WorldScars.trample(level, player, Vec3.atBottomCenterOf(center.above()), 0);
        helper.assertTrue(changed >= 5, "The blow changed the ground: " + changed);
        for (BlockPos turf : new BlockPos[]{center, center.west()}) {
            BlockState now = level.getBlockState(turf);
            helper.assertTrue(now.is(Blocks.DIRT) || now.is(Blocks.COARSE_DIRT), "Turf is trodden to dirt: " + now);
        }
        helper.assertTrue(level.getBlockState(center.above()).isAir(), "The flower is crushed");
        helper.assertTrue(level.getBlockState(center.east()).is(Blocks.CRACKED_STONE_BRICKS), "Masonry cracks");
        helper.assertTrue(level.getBlockState(center.south()).is(Blocks.COBBLESTONE), "Stone under the blow breaks");
        helper.assertTrue(level.getBlockState(center.north()).is(Blocks.OBSIDIAN), "Obsidian holds");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void aBlackHoleEatsTheWorldButNotObsidian(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "astronomer");
        BlockPos core = helper.absolutePos(new BlockPos(4, 3, 4));
        for (BlockPos pos : BlockPos.betweenClosed(core.offset(-1, -1, -1), core.offset(1, 1, 1))) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
        }
        level.setBlock(core, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(core.south(), Blocks.OBSIDIAN.defaultBlockState(), 3);
        int eaten = 0;
        for (int i = 0; i < 80; i++) {
            eaten += com.soulinchains.arcaneartifacts.phenomena.WorldScars.devour(level, player, Vec3.atCenterOf(core), 2.0, 1.0, 2);
        }
        int left = 0;
        for (BlockPos pos : BlockPos.betweenClosed(core.offset(-1, -1, -1), core.offset(1, 1, 1))) {
            if (level.getBlockState(pos).is(Blocks.STONE)) {
                left++;
            }
        }
        helper.assertTrue(eaten >= 15 && left <= 10, "The hole ate the stone around it: " + eaten + " eaten, " + left + " left");
        helper.assertTrue(level.getBlockState(core.south()).is(Blocks.OBSIDIAN), "Obsidian holds");
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void inADiveTheWingsDrawInAndSweepBack(GameTestHelper helper) {
        Vec3 back = new Vec3(0, 0, 1);
        Vec3 right = new Vec3(1, 0, 0);
        double flySpan = 0, stoopSpan = 0, flyBack = 0, stoopBack = 0;
        for (com.soulinchains.arcaneartifacts.geo.BirdWing.Feather f : com.soulinchains.arcaneartifacts.geo.BirdWing.wing(Vec3.ZERO, back, right,
                com.soulinchains.arcaneartifacts.geo.BirdWing.pose(0, true), 1)) {
            Vec3 tip = f.root().add(f.dir().scale(f.length()));
            flySpan = Math.max(flySpan, tip.x);
            flyBack = Math.max(flyBack, tip.z);
        }
        for (com.soulinchains.arcaneartifacts.geo.BirdWing.Feather f : com.soulinchains.arcaneartifacts.geo.BirdWing.wing(Vec3.ZERO, back, right,
                com.soulinchains.arcaneartifacts.geo.BirdWing.poseAt(0, 1, 1), 1)) {
            Vec3 tip = f.root().add(f.dir().scale(f.length()));
            stoopSpan = Math.max(stoopSpan, tip.x);
            stoopBack = Math.max(stoopBack, tip.z);
        }
        helper.assertTrue(stoopSpan < flySpan * 0.8, "Drawn in for the dive: span " + stoopSpan + " against " + flySpan);
        helper.assertTrue(stoopBack > flyBack, "Swept back: " + stoopBack + " against " + flyBack);
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void theStoneShieldTakesBlowsFromItsSide(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "shieldbearer");
        for (int i = 0; i < 30; i++) {
            StoneHoard.add(player, Blocks.COBBLESTONE.defaultBlockState());
        }
        com.soulinchains.arcaneartifacts.geo.StoneShield shield = com.soulinchains.arcaneartifacts.geo.StoneShield.raise(level, player, 24, 200);
        helper.assertTrue(shield != null && shield.blocks() == 24 && StoneHoard.count(player) == 6, "The shield takes 24 blocks from the hoard");
        helper.assertTrue(shield.covers(player, player.position().add(shield.facing().scale(3))), "It covers its own side");
        helper.assertTrue(!shield.covers(player, player.position().subtract(shield.facing().scale(3))), "But not the back");
        helper.assertTrue(shield.absorb(null) && shield.blocks() == 23, "A blow costs it a block");
        helper.assertTrue(com.soulinchains.arcaneartifacts.geo.StoneShield.raise(level, player, 24, 200) == shield && shield.blocks() == 24,
                "Cast again, it tops itself up");
        shield.cancelled();
        helper.assertTrue(com.soulinchains.arcaneartifacts.geo.StoneShield.of(player) == null && StoneHoard.count(player) == 29,
                "When it falls, what is left goes back: " + StoneHoard.count(player));
        StoneHoard.clear(player);
        helper.succeed();
    }

    @GameTest(template = ARENA, timeoutTicks = 80)
    public static void theStoneShieldTurnsToTheThreatAndStopsShots(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = mage(helper, "turner");
        BlockPos at = helper.absolutePos(new BlockPos(4, 2, 4));
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        for (int i = 0; i < 30; i++) {
            StoneHoard.add(player, Blocks.COBBLESTONE.defaultBlockState());
        }
        com.soulinchains.arcaneartifacts.geo.StoneShield shield = com.soulinchains.arcaneartifacts.geo.StoneShield.raise(level, player, 24, 400);
        Zombie hunter = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 1));
        hunter.setTarget(player);
        player.setLastHurtByMob(hunter);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(shield.facing().z < -0.8, "It swings round to the one who struck: " + shield.facing()
                    + " age " + shield.age() + " up " + (com.soulinchains.arcaneartifacts.geo.StoneShield.of(player) != null)
                    + " threat " + player.getLastHurtByMob() + " me " + player.position() + " alive " + player.isAlive());
            int before = shield.blocks();
            Vec3 front = player.position().add(0, 1, 0).add(shield.facing().scale(1.8));
            var arrow = EntityType.ARROW.create(level);
            arrow.moveTo(front.x, front.y, front.z);
            arrow.setDeltaMovement(shield.facing().scale(-0.2));
            arrow.setNoGravity(true);
            level.addFreshEntity(arrow);
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(arrow.isRemoved() && shield.blocks() == before - 1, "The shot crumbles against it: " + shield.blocks());
                shield.cancelled();
                hunter.discard();
                StoneHoard.clear(player);
                helper.succeed();
            });
        });
    }

    @GameTest(template = ARENA)
    public static void theHoardHangsAsAHeapOverTheHead(GameTestHelper helper) {
        FakePlayer player = mage(helper, "heaper");
        double head = player.getY() + player.getBbHeight();
        for (int n : new int[]{1, 8, 32}) {
            double radius = Math.cbrt(n * 0.2);
            double top = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < n; i++) {
                Vec3 at = HoardVisuals.slot(player, i, n);
                helper.assertTrue(at.y > head + 0.2, "Every block hangs over the head: " + at.y + " vs " + head);
                double side = Math.hypot(at.x - player.getX(), at.z - player.getZ());
                helper.assertTrue(side <= radius + 0.1, "And stays inside the heap: " + side + " > " + radius);
                top = Math.max(top, at.y);
            }
            helper.assertTrue(top - head < 4, "A heap, not a tower: " + (top - head));
        }
        helper.succeed();
    }
}
