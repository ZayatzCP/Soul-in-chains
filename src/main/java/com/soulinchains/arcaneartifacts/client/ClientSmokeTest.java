package com.soulinchains.arcaneartifacts.client;

import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.necro.Servant;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import top.theillusivec4.curios.api.CuriosApi;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Client smoke test, only with {@code -Darcane_artifacts.smoke=true} (CI runs it under a virtual display):
 * <ol>
 *     <li>at the first screen: every item of the mod has a baked model, every block state has one, every entity type a
 *     renderer;</li>
 *     <li>creates a creative world, spawns every entity of the mod around the player, puts every item into the hotbar and
 *     through the hand, equips every accessory and looks at it all in first and third person;</li>
 *     <li>logs {@code ARCANE_SMOKE_OK} (or {@code ARCANE_SMOKE_FAIL} with the problems) and quits.</li>
 * </ol>
 * Any crash in a renderer, model or screen kills the client before the OK line, which fails the CI step.
 */
@EventBusSubscriber(modid = ArcaneArtifacts.MODID, value = Dist.CLIENT)
public final class ClientSmokeTest {
    private static final boolean ENABLED = Boolean.getBoolean("arcane_artifacts.smoke");
    private static final String[] CURIO_SLOTS = {"head", "necklace", "back", "body", "belt", "hands", "ring", "feet", "charm", "relic"};
    private static final List<String> problems = new ArrayList<>();
    private static int stage;
    private static int ticks;
    private static List<Item> items = List.of();
    private static final List<Item> curiosLeft = new ArrayList<>();

    private ClientSmokeTest() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        try {
            tick(mc);
        } catch (Throwable t) {
            ArcaneArtifacts.LOGGER.error("ARCANE_SMOKE_FAIL: exception", t);
            problems.add("exception " + t);
            finish(mc);
        }
    }

    private static void tick(Minecraft mc) {
        ticks++;
        switch (stage) {
            case 0 -> {
                if (mc.getOverlay() != null || mc.screen == null || ticks < 40) {
                    return;
                }
                checkModelsAndRenderers(mc);
                LevelSettings settings = new LevelSettings("arcane_smoke", GameType.CREATIVE, false, Difficulty.NORMAL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("arcane_smoke", settings, new WorldOptions(20251120L, false, false),
                        registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                                .getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(), mc.screen);
                stage = 1;
                ticks = 0;
                ArcaneArtifacts.LOGGER.info("ARCANE_SMOKE: models checked, creating world");
            }
            case 1 -> {
                if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
                    if (ticks > 20 * 300) {
                        problems.add("world did not open in 5 minutes");
                        finish(mc);
                    }
                    return;
                }
                if (ticks < 100) {
                    return;
                }
                MinecraftServer server = mc.getSingleplayerServer();
                server.execute(() -> {
                    checkAdvancement(server);
                    spawnEverything(server);
                });
                stage = 2;
                ticks = 0;
                ArcaneArtifacts.LOGGER.info("ARCANE_SMOKE: in world, spawning {} entity types", entityTypes().size());
            }
            case 2 -> {
                // Hotbar: nine items at a time, each one in the hand for a moment; second pass in third person.
                int pass = items.size() / 9 + 1;
                int step = ticks / 9;
                if (step == pass) {
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                }
                if (ticks % 9 == 0) {
                    int group = step % pass;
                    MinecraftServer server = mc.getSingleplayerServer();
                    if (server != null) {
                        server.execute(() -> fillHotbar(server, group));
                    }
                }
                if (mc.player != null) {
                    mc.player.getInventory().selected = ticks % 9;
                }
                if (step >= pass * 2) {
                    stage = 3;
                    ticks = 0;
                    ArcaneArtifacts.LOGGER.info("ARCANE_SMOKE: items shown, equipping accessories");
                }
            }
            case 3 -> {
                if (ticks % 20 == 1) {
                    MinecraftServer server = mc.getSingleplayerServer();
                    if (server != null) {
                        server.execute(() -> equipNext(server));
                    }
                }
                if (ticks > 20 * 20 || curiosLeft.isEmpty() && ticks > 60) {
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                    stage = 4;
                    ticks = 0;
                    MinecraftServer server = mc.getSingleplayerServer();
                    if (server != null) {
                        server.execute(() -> ascend(server));
                    }
                    ArcaneArtifacts.LOGGER.info("ARCANE_SMOKE: accessories worn, ascending into the Astral");
                }
            }
            case 4 -> {
                // the Astral: a few seconds there (sky, fog, monoliths drawn), then home through the gate
                if (ticks == 160) {
                    if (mc.level == null || !com.soulinchains.arcaneartifacts.astral.Astral.isAstral(mc.level)) {
                        problems.add("the Ascension did not bring the player into the Astral");
                    }
                    MinecraftServer server = mc.getSingleplayerServer();
                    if (server != null) {
                        server.execute(() -> {
                            ServerPlayer player = player(server);
                            if (player != null) {
                                com.soulinchains.arcaneartifacts.astral.Astral.leave(player);
                            }
                        });
                    }
                }
                if (ticks == 260) {
                    if (mc.level == null || com.soulinchains.arcaneartifacts.astral.Astral.isAstral(mc.level)) {
                        problems.add("the Astral Gate did not bring the player home");
                    }
                    stage = 5;
                    ticks = 0;
                    portrait = 0;
                    mc.options.hideGui = true;
                    mc.options.fov().set(40);
                    MinecraftServer server = mc.getSingleplayerServer();
                    if (server != null) {
                        server.execute(() -> buildStudio(server));
                    }
                    ArcaneArtifacts.LOGGER.info("ARCANE_SMOKE: portraits of {} creatures", entityTypes().size());
                }
            }
            case 5 -> {
                // one portrait every PORTRAIT ticks (the first waits for the studio's chunks)
                List<EntityType<?>> types = entityTypes();
                int first = 100;
                if (ticks < first) {
                    return;
                }
                int t = (ticks - first) % PORTRAIT;
                if (portrait >= types.size()) {
                    mc.options.fov().set(70);
                    stage = 6;
                    ticks = 0;
                    scene = 0;
                    sceneTicks = 0;
                    MinecraftServer server = mc.getSingleplayerServer();
                    if (server != null) {
                        server.execute(() -> spellStudio(server));
                    }
                    return;
                }
                MinecraftServer server = mc.getSingleplayerServer();
                if (t == 0 && server != null) {
                    EntityType<?> type = types.get(portrait);
                    server.execute(() -> pose(server, type));
                } else if (t == PORTRAIT - 1) {
                    if (posed) {
                        shoot(mc, BuiltInRegistries.ENTITY_TYPE.getKey(types.get(portrait)).getPath(), false);
                    }
                    portrait++;
                }
            }
            case 6 -> {
                // the stone spells, scene by scene: set up, keep the caster's visuals going, then shoot
                MinecraftServer server = mc.getSingleplayerServer();
                if (server == null || ticks < 100) {
                    return;
                }
                if (scene >= SCENES.size()) {
                    server.execute(() -> com.soulinchains.arcaneartifacts.geo.HoardVisuals.clear(caster == null ? java.util.UUID.randomUUID() : caster.getUUID()));
                    mc.options.hideGui = false;
                    mc.options.fov().set(70);
                    finish(mc);
                    return;
                }
                Scene current = SCENES.get(scene);
                if (sceneTicks == 0) {
                    server.execute(() -> {
                        ServerLevel level = server.overworld();
                        if (current.setup() != null) {
                            current.setup().accept(level);
                        }
                        ServerPlayer player = player(server);
                        if (player != null) {
                            Vec3 cam = SPELLS.add(current.cam());
                            Vec3 look = SPELLS.add(current.look()).subtract(cam);
                            float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
                            float pitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)));
                            player.teleportTo(level, cam.x, cam.y - 1.62, cam.z, yaw, pitch);
                        }
                    });
                }
                server.execute(() -> {
                    if (caster != null) {
                        com.soulinchains.arcaneartifacts.geo.HoardVisuals.update(server.overworld(), caster);
                        com.soulinchains.arcaneartifacts.geo.HoardVisuals.updateWings(server.overworld(), caster);
                        if (body != null) {
                            // the caster is a fake player nobody sees: its wings are shown on the armour stand
                            List<BlockState> hoard = com.soulinchains.arcaneartifacts.geo.StoneHoard.of(caster);
                            boolean open = com.soulinchains.arcaneartifacts.geo.HoardVisuals.wings(caster) && hoard.size() >= com.soulinchains.arcaneartifacts.geo.HoardVisuals.WING_BLOCKS;
                            List<BlockState> worn = open ? List.copyOf(hoard.subList(0, Math.min(16, hoard.size()))) : List.<BlockState>of();
                            com.soulinchains.arcaneartifacts.geo.HoardVisuals.sendWings(body, worn, caster.getAbilities().flying, server.overworld().getGameTime());
                            if (current.name().startsWith("wings") && !wingsLogged) {
                                wingsLogged = true;
                                ArcaneArtifacts.LOGGER.info("ARCANE_WINGS server side: caster wings {}, hoard {}, stand {} at {}", com.soulinchains.arcaneartifacts.geo.HoardVisuals.wings(caster), hoard.size(), body.getId(), body.blockPosition());
                            }
                        }
                    }
                });
                sceneTicks++;
                if (sceneTicks >= current.hold()) {
                    if (current.name().startsWith("wings") && body != null) {
                        ArcaneArtifacts.LOGGER.info("ARCANE_WINGS scene {}: stand {} known to the client: {}", current.name(), body.getId(),
                                com.soulinchains.arcaneartifacts.geo.HoardVisuals.CLIENT_WINGS.containsKey(body.getUUID()));
                        if (current.name().equals("wings_open_front") && mc.level != null && mc.getSingleplayerServer() != null) {
                            net.minecraft.world.phys.AABB near = new net.minecraft.world.phys.AABB(BlockPos.containing(SPELLS)).inflate(8);
                            ArcaneArtifacts.LOGGER.info("ARCANE_WINGS stands on the server: {} (body {} removed {} uuid {})",
                                    mc.getSingleplayerServer().overworld().getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, near).stream()
                                            .map(e -> e.getId() + "/" + e.getUUID()).toList(), body.getId(), body.isRemoved(), body.getUUID());
                            ArcaneArtifacts.LOGGER.info("ARCANE_WINGS stands on the client: {}",
                                    mc.level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, near).stream()
                                            .map(e -> e.getId() + "/" + e.getUUID()).toList());
                        }
                    }
                    shoot(mc, "spell_" + current.name(), true);
                    scene++;
                    sceneTicks = 0;
                }
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ the stone spells, photographed

    /** An open sky over a wide grass field, far from the creature studio. */
    private static final Vec3 SPELLS = new Vec3(300.5, 201, 0.5);
    private static int scene;
    private static int sceneTicks;
    private static boolean wingsLogged;
    private static net.neoforged.neoforge.common.util.FakePlayer caster;
    private static net.minecraft.world.entity.decoration.ArmorStand body;
    private static net.minecraft.world.entity.monster.Husk victim;
    private static com.soulinchains.arcaneartifacts.geo.StonePhenomena.Cage cage;

    record Scene(String name, int hold, @org.jetbrains.annotations.Nullable java.util.function.Consumer<ServerLevel> setup, Vec3 cam, Vec3 look) {
    }

    private static final List<BlockState> MIX = List.of(net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(),
            net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(),
            net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(),
            net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(),
            net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState());

    private static List<BlockState> mix(int n) {
        List<BlockState> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            out.add(MIX.get(i % MIX.size()));
        }
        return out;
    }

    private static void fill(int n) {
        com.soulinchains.arcaneartifacts.geo.StoneHoard.clear(caster);
        for (BlockState state : mix(n)) {
            com.soulinchains.arcaneartifacts.geo.StoneHoard.add(caster, state);
        }
    }

    private static void wings(boolean open, boolean flying) {
        com.soulinchains.arcaneartifacts.geo.HoardVisuals.grantWings(caster, open ? 20 * 60 : 0);
        caster.getAbilities().flying = flying;
    }

    private static net.minecraft.world.entity.monster.Husk victim(ServerLevel level, Vec3 at) {
        if (victim != null) {
            victim.discard();
        }
        victim = EntityType.HUSK.create(level);
        victim.moveTo(at.x, at.y, at.z, 180F, 0F);
        victim.setYHeadRot(180F);
        victim.yBodyRot = 180F;
        victim.setNoAi(true);
        victim.setInvulnerable(true);
        level.addFreshEntity(victim);
        return victim;
    }

    private static final Vec3 C = Vec3.ZERO;
    private static final Vec3 BODY = new Vec3(0, 1.4, 0);
    private static final Vec3 T = new Vec3(0, 0, 7);
    private static final Vec3 M = new Vec3(0, 0, 12);
    /** Where the lineup stands: a snowfield away from the craters. */
    private static final Vec3 U = new Vec3(80, 0, 0);
    /** Where the mage stands with the Stone Shield. */
    private static final Vec3 SH = U.add(-3, 0, 7);
    /** Where the Cultist's site lies: the Heart of the circle. */
    private static final Vec3 CU = new Vec3(150, 0, 0);
    /** Where the Mycelinoid folk stand for their portrait (GeckoLib models, 1.51.1). */
    private static final Vec3 MY = new Vec3(220, 0, 0);

    private static final List<Scene> SCENES = List.of(
            new Scene("hoard_rings", 12, l -> { fill(32); wings(false, false); }, new Vec3(4.5, 3.4, 7.5), new Vec3(0, 2.6, 0)),
            new Scene("hoard_rings_close", 8, null, new Vec3(2.4, 2.4, 4.2), new Vec3(0, 2.8, 0)),
            new Scene("wings_open_front", 16, l -> wings(true, false), new Vec3(0, 5, 17), new Vec3(0, 2.2, 0)),
            new Scene("wings_flying_back_1", 12, l -> wings(true, true), new Vec3(0, 9, -17), new Vec3(0, 1.8, 0)),
            new Scene("wings_flying_back_2", 10, null, new Vec3(0, 9, -17), new Vec3(0, 1.8, 0)),
            new Scene("wings_flying_back_3", 10, null, new Vec3(0, 9, -17), new Vec3(0, 1.8, 0)),
            new Scene("wings_flying_back_4", 10, null, new Vec3(0, 9, -17), new Vec3(0, 1.8, 0)),
            new Scene("wings_above_up", 10, null, new Vec3(0.2, 14, -7), new Vec3(0, 1.5, 1)),
            new Scene("wings_above_down", 20, null, new Vec3(0.2, 14, -7), new Vec3(0, 1.5, 1)),
            new Scene("wings_side", 6, null, new Vec3(18, 6, -3), new Vec3(0, 2, 0)),
            new Scene("wings_three_quarter", 6, null, new Vec3(-12, 8, -13), new Vec3(0, 2, 0)),
            new Scene("wings_top", 6, null, new Vec3(0.2, 24, -5), new Vec3(0, 1, 0)),
            new Scene("wings_close_back", 6, null, new Vec3(2, 3.2, -6), new Vec3(0, 2.2, 0)),
            new Scene("earthen_surge", 7, l -> {
                wings(false, false);
                com.soulinchains.arcaneartifacts.geo.StoneHoard.clear(caster);
                List<BlockPos> where = new ArrayList<>();
                List<BlockState> what = new ArrayList<>();
                com.soulinchains.arcaneartifacts.geo.StoneGlyphs.EarthenSurge.surge(l, caster, BlockPos.containing(SPELLS.add(4, -1, 3)), 3, 16, where, what);
                com.soulinchains.arcaneartifacts.phenomena.Phenomena.add(new com.soulinchains.arcaneartifacts.geo.StonePhenomena.Uplift(l, caster, where, what));
            }, new Vec3(9, 3.5, 8), new Vec3(2, 1, 2)),
            new Scene("stone_cage", 6, l -> {
                fill(32);
                net.minecraft.world.entity.monster.Husk husk = victim(l, SPELLS.add(T));
                cage = new com.soulinchains.arcaneartifacts.geo.StonePhenomena.Cage(l, caster, husk, 20 * 30);
                cage.raise(mix(12));
            }, new Vec3(3.5, 3.2, 12.5), T.add(0, 1, 0)),
            new Scene("stone_lances", 8, l -> {
                if (cage != null) {
                    cage.placed().forEach(p -> l.removeBlock(p, false));
                    cage.placed().clear();
                }
                victim(l, SPELLS.add(T));
                com.soulinchains.arcaneartifacts.phenomena.Phenomena.add(new com.soulinchains.arcaneartifacts.geo.StonePhenomena.Lances(l, caster,
                        SPELLS.add(T), mix(10), 0F, 1.5, 0));
            }, new Vec3(4.5, 3, 13.5), T.add(0, 1.2, 0)),
            new Scene("myriad_volley", 14, l -> {
                fill(32);
                net.minecraft.world.entity.monster.Husk husk = victim(l, SPELLS.add(0, 0, 16));
                com.soulinchains.arcaneartifacts.phenomena.Phenomena.add(new com.soulinchains.arcaneartifacts.geo.StonePhenomena.Volley(l, caster,
                        com.soulinchains.arcaneartifacts.geo.StoneHoard.take(caster, 32), List.of(husk), husk.position(), 0F));
            }, new Vec3(11, 4, 7), new Vec3(0, 1.5, 7)),
            new Scene("cataclysm_falling", 12, l -> {
                if (victim != null) {
                    victim.discard();
                    victim = null;
                }
                com.soulinchains.arcaneartifacts.phenomena.Phenomena.add(new com.soulinchains.arcaneartifacts.geo.StonePhenomena.Meteor(l, caster,
                        SPELLS.add(M), mix(24), 0F, 6, true));
            }, new Vec3(32, 14, -14), M.add(0, 26, 0)),
            new Scene("cataclysm_low", 14, null, new Vec3(30, 10, -12), M.add(0, 10, 0)),
            new Scene("cataclysm_impact", 9, null, new Vec3(22, 9, -8), M.add(0, 2, 0)),
            new Scene("cataclysm_shockwave", 5, null, new Vec3(22, 12, -10), M.add(0, 1, 0)),
            new Scene("cataclysm_crater", 40, null, new Vec3(10, 12, 1), M),
            // the latest creatures (1.47-1.49), together, on a snowfield at night lit by hidden lights
            new Scene("unclean_lineup", 40, ClientSmokeTest::lineup, U.add(-0.5, 3.2, 10.5), U.add(-0.5, 2.2, 0)),
            new Scene("unclean_close", 10, null, U.add(-4.8, 1.9, 4.2), U.add(-4.8, 1.3, 0)),
            new Scene("drifter_front", 10, null, U.add(5.5, 3.4, 6.5), U.add(5, 2.5, -1)),
            new Scene("drifter_back", 10, null, U.add(9, 5, -6.5), U.add(5, 2.6, -1)),
            new Scene("unclean_low", 10, null, U.add(0.5, 0.5, 8), U.add(0, 2.6, 0)),
            // the Stone Shield, on the clean snowfield: the mage stands in front of the lineup, facing away from it
            new Scene("stone_shield", 24, ClientSmokeTest::shieldUp, SH.add(1.4, 2.0, 5.6), SH.add(0, 1.6, 1.6)),
            new Scene("stone_shield_side", 12, null, SH.add(4.5, 1.9, 2.4), SH.add(0, 1.5, 1.2)),
            new Scene("stone_shield_back", 12, null, SH.add(-1.8, 2.6, -3.6), SH.add(0, 1.5, 1.6)),
            // the Cultist: a whole chalk site at night, its sigils, the Heart, the Echoes at the boundary, and the class's things
            new Scene("cult_site", 40, ClientSmokeTest::cultSite, CU.add(13, 14, 15), CU.add(0, 0, 0)),
            new Scene("cult_top", 12, null, CU.add(0.2, 26, 3), CU.add(0, 0, 0)),
            new Scene("cult_altar", 12, null, CU.add(3.5, 3.2, 4.5), CU.add(0, 1.6, 0)),
            new Scene("cult_echoes", 12, null, CU.add(-3, 2.6, -4), CU.add(-3, 1.2, -11)),
            new Scene("cult_items", 12, null, CU.add(14, 2.2, 8.5), CU.add(14, 1.9, 13)),
            // the Mycelinoid folk on the designer's GeckoLib models, mid-animation
            new Scene("mycelinoids", 40, ClientSmokeTest::mycelinoids, MY.add(0, 2.6, 8.5), MY.add(0, 1.3, 0)),
            new Scene("mycelinoids_close", 16, null, MY.add(-2.5, 1.6, 4), MY.add(-2.5, 1.0, 0)),
            new Scene("mycelinoids_side", 16, null, MY.add(7, 2.4, 3), MY.add(0, 1.2, 0)),
            new Scene("mycelinoid_hand", 8, null, MY.add(-4.6, 1.3, 1.9), MY.add(-4.0, 0.9, 0)),
            new Scene("mycelinoid_hand_side", 8, null, MY.add(-6.2, 1.2, 0.6), MY.add(-3.8, 0.9, 0.2)),
            new Scene("elder_hand", 8, null, MY.add(2.6, 1.5, 2.2), MY.add(3.6, 1.0, -0.5)));

    private static void shieldUp(ServerLevel level) {
        wings(false, false);
        fill(32);
        Vec3 at = SPELLS.add(SH);
        caster.moveTo(at.x, at.y, at.z, 0F, 0F);
        caster.setYHeadRot(0F);
        if (body != null) {
            body.moveTo(at.x, at.y, at.z, 0F, 0F);
            body.setYHeadRot(0F);
            body.yBodyRot = 0F;
        }
        com.soulinchains.arcaneartifacts.geo.StoneShield.raise(level, caster, 24, 600);
    }

    private static void cultSite(ServerLevel level) {
        level.setDayTime(18000);
        BlockPos heart = BlockPos.containing(SPELLS.add(CU)).below();
        net.minecraft.world.level.block.state.BlockState air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int dx = -20; dx <= 22; dx++) {
            for (int dz = -20; dz <= 20; dz++) {
                boolean field = Math.abs(dx) <= 8 && Math.abs(dz) <= 8;
                level.setBlock(heart.offset(dx, 0, dz), field ? ((dx + dz) % 2 == 0 ? net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES
                        : net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE).defaultBlockState()
                        : net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int dy = 1; dy < 10; dy++) {
                    level.setBlock(heart.offset(dx, dy, dz), air, 2);
                }
            }
        }
        // the amethyst boundary of a 15x15 field (three participants)
        for (int i = -8; i <= 8; i++) {
            chalk(level, heart.offset(i, 1, -8), com.soulinchains.arcaneartifacts.rite.ChalkColor.AMETHYST);
            chalk(level, heart.offset(i, 1, 8), com.soulinchains.arcaneartifacts.rite.ChalkColor.AMETHYST);
            chalk(level, heart.offset(-8, 1, i), com.soulinchains.arcaneartifacts.rite.ChalkColor.AMETHYST);
            chalk(level, heart.offset(8, 1, i), com.soulinchains.arcaneartifacts.rite.ChalkColor.AMETHYST);
        }
        for (int i = -8; i < 8; i++) {
            com.soulinchains.arcaneartifacts.rite.ChalkMarkBlock.join(level, heart.offset(i, 1, -8), heart.offset(i + 1, 1, -8));
            com.soulinchains.arcaneartifacts.rite.ChalkMarkBlock.join(level, heart.offset(i, 1, 8), heart.offset(i + 1, 1, 8));
            com.soulinchains.arcaneartifacts.rite.ChalkMarkBlock.join(level, heart.offset(-8, 1, i), heart.offset(-8, 1, i + 1));
            com.soulinchains.arcaneartifacts.rite.ChalkMarkBlock.join(level, heart.offset(8, 1, i), heart.offset(8, 1, i + 1));
        }
        // the rite (the Summoning of the Pack) and a modifier in every other place
        sigil(level, heart.offset(-1, 1, -4), com.soulinchains.arcaneartifacts.rite.Sigil.VRATA);
        sigil(level, heart.offset(-1, 1, 2), com.soulinchains.arcaneartifacts.rite.Sigil.OGRADA);
        sigil(level, heart.offset(-4, 1, -1), com.soulinchains.arcaneartifacts.rite.Sigil.UZY);
        sigil(level, heart.offset(2, 1, -1), com.soulinchains.arcaneartifacts.rite.Sigil.UZY);
        sigil(level, heart.offset(-4, 1, -4), com.soulinchains.arcaneartifacts.rite.Sigil.SONM);
        sigil(level, heart.offset(2, 1, -4), com.soulinchains.arcaneartifacts.rite.Sigil.VENEC);
        sigil(level, heart.offset(-4, 1, 2), com.soulinchains.arcaneartifacts.rite.Sigil.TISH);
        sigil(level, heart.offset(2, 1, 2), com.soulinchains.arcaneartifacts.rite.Sigil.KROV);
        sigil(level, heart.offset(-7, 1, -1), com.soulinchains.arcaneartifacts.rite.Sigil.ROG);
        sigil(level, heart.offset(5, 1, -1), com.soulinchains.arcaneartifacts.rite.Sigil.ZHILA);
        sigil(level, heart.offset(-1, 1, -7), com.soulinchains.arcaneartifacts.rite.Sigil.VITOK);
        sigil(level, heart.offset(-1, 1, 5), com.soulinchains.arcaneartifacts.rite.Sigil.KLYATVA);
        // the altar: the Heart, the pedestal with an offering, the censer hanging over it
        level.setBlock(heart, com.soulinchains.arcaneartifacts.registry.ModBlocks.RITE_HEART.get().defaultBlockState(), 3);
        level.setBlock(heart.above(), com.soulinchains.arcaneartifacts.registry.ModBlocks.OFFERING_PEDESTAL.get().defaultBlockState(), 3);
        level.setBlock(heart.above(5), net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 2);
        level.setBlock(heart.above(4), net.minecraft.world.level.block.Blocks.CHAIN.defaultBlockState(), 2);
        net.minecraft.world.level.block.state.BlockState censer = com.soulinchains.arcaneartifacts.registry.ModBlocks.RITUAL_CENSER.get().defaultBlockState();
        if (censer.hasProperty(net.minecraft.world.level.block.LanternBlock.HANGING)) {
            censer = censer.setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);
        }
        level.setBlock(heart.above(3), censer, 3);
        // candles inside the boundary, soul lanterns in the corners
        for (int i = -6; i <= 6; i += 3) {
            for (BlockPos c : new BlockPos[]{heart.offset(i, 1, -7), heart.offset(i, 1, 7), heart.offset(-7, 1, i), heart.offset(7, 1, i)}) {
                if (level.getBlockState(c).isAir()) {
                    level.setBlock(c, net.minecraft.world.level.block.Blocks.CANDLE.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 1 + Math.floorMod(c.getX() + c.getZ(), 4))
                            .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true), 3);
                }
            }
        }
        for (BlockPos c : new BlockPos[]{heart.offset(-7, 1, -7), heart.offset(7, 1, -7), heart.offset(-7, 1, 7), heart.offset(7, 1, 7)}) {
            level.setBlock(c, net.minecraft.world.level.block.Blocks.SOUL_LANTERN.defaultBlockState(), 3);
        }
        // the Rite Cage, two blocks high, by the east side
        net.minecraft.world.level.block.state.BlockState cage = com.soulinchains.arcaneartifacts.registry.ModBlocks.RITE_CAGE.get().defaultBlockState();
        level.setBlock(heart.offset(6, 1, 5), cage.setValue(com.soulinchains.arcaneartifacts.rite.RiteCageBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 3);
        level.setBlock(heart.offset(6, 2, 5), cage.setValue(com.soulinchains.arcaneartifacts.rite.RiteCageBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 3);
        // corrupted soil spreading beyond the north boundary
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -16; dz <= -9; dz++) {
                if (dx * dx + (dz + 12) * (dz + 12) * 2 < 30 + Math.floorMod(dx * 7 + dz * 3, 9)) {
                    level.setBlock(heart.offset(dx, 0, dz), com.soulinchains.arcaneartifacts.registry.ModBlocks.CORRUPTED_SOIL.get().defaultBlockState(), 2);
                }
            }
        }
        // light, out of sight
        for (int dx = -12; dx <= 20; dx += 4) {
            for (int dz = -16; dz <= 16; dz += 4) {
                level.setBlock(heart.offset(dx, 7, dz), net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 13), 2);
            }
        }
        // the Echoes crawling over the north boundary
        stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.ECHO.get(), CU.add(-4, 0, -11), 10F, true);
        stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.ECHO.get(), CU.add(-1.5, 0, -12.5), -5F, true);
        stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.ECHO.get(), CU.add(1.5, 0, -10), -20F, true);
        // the class's things, laid out to the east
        net.minecraft.world.item.Item[] things = {com.soulinchains.arcaneartifacts.registry.ModItems.WHITE_CHALK.get(),
                com.soulinchains.arcaneartifacts.registry.ModItems.CINNABAR_CHALK.get(), com.soulinchains.arcaneartifacts.registry.ModItems.COAL_CHALK.get(),
                com.soulinchains.arcaneartifacts.registry.ModItems.AMETHYST_CHALK.get(), com.soulinchains.arcaneartifacts.registry.ModItems.BONE_CHALK.get(),
                com.soulinchains.arcaneartifacts.registry.ModItems.SIGIL_BOOK.get(), com.soulinchains.arcaneartifacts.registry.ModItems.SIGIL_CODEX.get(),
                com.soulinchains.arcaneartifacts.registry.ModItems.RITE_CAGE.get(), com.soulinchains.arcaneartifacts.registry.ModItems.CULT_MASK.get(),
                com.soulinchains.arcaneartifacts.registry.ModItems.CULT_ROBE.get(), com.soulinchains.arcaneartifacts.registry.ModItems.OFFERING_BELT.get(),
                com.soulinchains.arcaneartifacts.registry.ModItems.INSCRIBER_GLOVES.get(), com.soulinchains.arcaneartifacts.registry.ModItems.SILENT_SANDALS.get(),
                com.soulinchains.arcaneartifacts.registry.ModItems.AMETHYST_DUST.get()};
        for (int i = 0; i < things.length; i++) {
            int row = i / 7;
            int col = i % 7;
            Vec3 at = SPELLS.add(CU).add(11 + col, 1.4 + (1 - row) * 1.1, 13);
            level.setBlock(BlockPos.containing(at.x, heart.getY() + 1, at.z), row == 0 ? net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState()
                    : air, 2);
            showItem(level, new ItemStack(things[i]), at);
        }
    }

    private static void chalk(ServerLevel level, BlockPos at, com.soulinchains.arcaneartifacts.rite.ChalkColor color) {
        level.setBlock(at, com.soulinchains.arcaneartifacts.registry.ModBlocks.CHALK_MARK.get().defaultBlockState()
                .setValue(com.soulinchains.arcaneartifacts.rite.ChalkMarkBlock.COLOR, color), 3);
    }

    /** Draws a sigil in its own colour with its north-west cell at {@code corner}. */
    private static void sigil(ServerLevel level, BlockPos corner, com.soulinchains.arcaneartifacts.rite.Sigil sigil) {
        for (int[] line : sigil.lines) {
            for (int cell : line) {
                BlockPos p = corner.offset(cell % 3, 0, cell / 3);
                if (!(level.getBlockState(p).getBlock() instanceof com.soulinchains.arcaneartifacts.rite.ChalkMarkBlock)) {
                    chalk(level, p, sigil.color);
                }
            }
        }
        for (int[] line : sigil.lines) {
            com.soulinchains.arcaneartifacts.rite.ChalkMarkBlock.join(level, corner.offset(line[0] % 3, 0, line[0] / 3), corner.offset(line[1] % 3, 0, line[1] / 3));
        }
    }

    /** A floating item turned to the camera. */
    private static void showItem(ServerLevel level, ItemStack stack, Vec3 at) {
        net.minecraft.world.entity.Display.ItemDisplay d = EntityType.ITEM_DISPLAY.create(level);
        if (d == null) {
            return;
        }
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.put("item", stack.save(level.registryAccess()));
        tag.putString("billboard", "vertical");
        tag.putString("item_display", "gui");
        tag.put("transformation", com.mojang.math.Transformation.EXTENDED_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,
                new com.mojang.math.Transformation(null, null, new org.joml.Vector3f(0.8F, 0.8F, 0.8F), null)).getOrThrow());
        d.load(tag);
        d.setPos(at.x, at.y, at.z);
        level.addFreshEntity(d);
    }

    private static void lineup(ServerLevel level) {
        level.setDayTime(18000);
        BlockPos base = BlockPos.containing(SPELLS.add(U));
        for (int dx = -18; dx <= 18; dx++) {
            for (int dz = -18; dz <= 18; dz++) {
                level.setBlock(base.offset(dx, -1, dz), (dx * 7 + dz * 3) % 11 == 0 ? net.minecraft.world.level.block.Blocks.WHITE_WOOL.defaultBlockState()
                        : net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState(), 2);
                for (int dy = 0; dy < 14; dy++) {
                    level.setBlock(base.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        for (int dx = -12; dx <= 12; dx += 4) {
            for (int dz = -8; dz <= 12; dz += 4) {
                for (int dy : new int[]{1, 7}) {
                    level.setBlock(base.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15), 2);
                }
            }
        }
        stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.GHOUL.get(), U.add(-8, 0, 1), -10F, true);
        stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.VAMPIRE.get(), U.add(-5, 0, 0), 5F, false);
        stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.WEREWOLF.get(), U.add(-1.5, 0, 0.5), -5F, true);
        net.minecraft.world.entity.LivingEntity drifter = stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.DRIFTER.get(),
                U.add(5, 0, -1), -15F, false);
        if (drifter != null) {
            drifter.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                    new ItemStack(com.soulinchains.arcaneartifacts.registry.ModItems.SILVER_SWORD.get()));
            drifter.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,
                    new ItemStack(com.soulinchains.arcaneartifacts.registry.ModItems.CRYSTAL_BALL.get()));
        }
    }

    /** A daylit clearing of moss with the whole mushroom folk: the two Mycelinoids, the guardian, the Elder, Gribulkas and the hive. */
    private static void mycelinoids(ServerLevel level) {
        level.setDayTime(6000);
        BlockPos base = BlockPos.containing(SPELLS.add(MY));
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                level.setBlock(base.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.MOSS_BLOCK.defaultBlockState(), 2);
                for (int dy = 0; dy < 10; dy++) {
                    level.setBlock(base.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        Mob a = (Mob) stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.GRIBUSHKA.get(), MY.add(-3.5, 0, 0), 15F, false);
        Mob b = (Mob) stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.GRIBUSHKA.get(), MY.add(-1.5, 0, 0.5), -10F, false);
        if (a instanceof com.soulinchains.arcaneartifacts.entity.Gribushka g) {
            g.setVariant(0);
            g.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.RED_MUSHROOM));
        }
        if (b instanceof com.soulinchains.arcaneartifacts.entity.Gribushka g) {
            g.setVariant(1);
            g.setMood(com.soulinchains.arcaneartifacts.entity.Gribushka.Mood.DANCE, 100000);
        }
        Mob guard = (Mob) stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.AMANITOID.get(), MY.add(1.5, 0, 0), -15F, true);
        if (guard instanceof com.soulinchains.arcaneartifacts.entity.Amanitoid amanitoid) {
            amanitoid.equip();
        }
        Mob elder = (Mob) stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.ELDER_MYCELINOID.get(), MY.add(4, 0, -0.5), -25F, false);
        if (elder != null) {
            elder.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.BROWN_MUSHROOM));
        }
        stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.GRIBULKA.get(), MY.add(-3, 0, 2.5), 20F, false);
        Mob small = (Mob) stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.GRIBULKA.get(), MY.add(-2, 0, 3), -20F, false);
        if (small instanceof com.soulinchains.arcaneartifacts.entity.Gribulka little) {
            little.setJunior(true);
        }
        stand(level, com.soulinchains.arcaneartifacts.registry.ModEntities.GRIBULKA_HIVE.get(), MY.add(0.5, 0, -4.5), 10F, false);
    }

    @org.jetbrains.annotations.Nullable
    private static net.minecraft.world.entity.LivingEntity stand(ServerLevel level, EntityType<? extends Mob> type, Vec3 at, float yaw, boolean aggressive) {
        Mob mob = type.create(level);
        if (mob == null) {
            return null;
        }
        Vec3 p = SPELLS.add(at);
        mob.moveTo(p.x, p.y, p.z, yaw, 0F);
        mob.setYHeadRot(yaw);
        mob.yBodyRot = yaw;
        mob.yBodyRotO = yaw;
        mob.yHeadRotO = yaw;
        mob.setNoAi(true);
        mob.setInvulnerable(true);
        mob.setPersistenceRequired();
        mob.setAggressive(aggressive);
        level.addFreshEntity(mob);
        return mob;
    }

    /** The open field, the caster (a stand-in player who holds the hoard) and a body for the eye (an armour stand). */
    private static void spellStudio(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.setDayTime(6000);
        BlockPos base = BlockPos.containing(SPELLS);
        for (int dx = -30; dx <= 30; dx++) {
            for (int dz = -24; dz <= 36; dz++) {
                level.setBlock(base.offset(dx, -2, dz), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(base.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
        caster = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "stone_mage"));
        caster.setGameMode(GameType.SURVIVAL);
        caster.moveTo(SPELLS.x, SPELLS.y, SPELLS.z, 0F, 0F);
        caster.setYRot(0F);
        caster.yBodyRot = 0F;
        caster.setYHeadRot(0F);
        body = EntityType.ARMOR_STAND.create(level);
        body.moveTo(SPELLS.x, SPELLS.y, SPELLS.z, 0F, 0F);
        body.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
        body.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.LEATHER_CHESTPLATE));
        body.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(net.minecraft.world.item.Items.LEATHER_LEGGINGS));
        body.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(net.minecraft.world.item.Items.LEATHER_BOOTS));
        level.addFreshEntity(body);
        ServerPlayer player = player(server);
        if (player != null) {
            player.teleportTo(level, SPELLS.x, SPELLS.y + 3, SPELLS.z - 10, 0F, 10F);
        }
    }

    // ------------------------------------------------------------------ portraits

    static final int PORTRAIT = 24;
    private static int portrait;
    private static volatile boolean posed;
    private static Entity sitter;
    private static final BlockPos STUDIO = new BlockPos(0, 230, 0);

    /** A grass floor high in the sky under a wide black roof (no sun on the undead), lit all round by invisible lights. */
    private static void buildStudio(MinecraftServer server) {
        ServerLevel level = server.overworld();
        level.setDayTime(6000);
        level.setWeatherParameters(6000, 0, false, false);
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                level.setBlock(STUDIO.offset(dx, -1, dz), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
        }
        for (int dx = -22; dx <= 22; dx++) {
            for (int dz = -22; dz <= 22; dz++) {
                level.setBlock(STUDIO.offset(dx, 16, dz), net.minecraft.world.level.block.Blocks.BLACK_CONCRETE.defaultBlockState(), 2);
            }
        }
        for (int dx = -6; dx <= 6; dx += 3) {
            for (int dz = -6; dz <= 6; dz += 3) {
                for (int dy : new int[]{1, 6}) {
                    level.setBlock(STUDIO.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15), 2);
                }
            }
        }
        ServerPlayer player = player(server);
        if (player != null) {
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(level, STUDIO.getX() + 0.5, STUDIO.getY(), STUDIO.getZ() - 6.5, 0F, 10F);
        }
    }

    /** Stands one creature in the studio facing the camera, and puts the camera in front of it. */
    private static void pose(MinecraftServer server, EntityType<?> type) {
        posed = false;
        ServerLevel level = server.overworld();
        if (sitter != null) {
            sitter.discard();
            sitter = null;
        }
        ServerPlayer player = player(server);
        Entity entity;
        try {
            entity = type.create(level);
        } catch (Throwable t) {
            return;
        }
        if (!(entity instanceof net.minecraft.world.entity.LivingEntity living) || player == null) {
            if (entity != null) {
                entity.discard();
            }
            return;
        }
        // the Drifter turns three-quarters away, so its pack shows
        float facing = living instanceof com.soulinchains.arcaneartifacts.astral.Drifter ? 35F : 180F;
        living.moveTo(STUDIO.getX() + 0.5, STUDIO.getY(), STUDIO.getZ() + 0.5, facing, 0F);
        living.setYHeadRot(facing);
        living.yBodyRot = facing;
        living.yBodyRotO = facing;
        living.yHeadRotO = facing;
        living.setInvulnerable(true);
        if (living instanceof Mob mob) {
            mob.setNoAi(true);
            mob.setPersistenceRequired();
        }
        if (living instanceof Servant servant) {
            // bound to a stand-in, so no chain runs from it to the camera
            servant.bind(net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "portrait_master")));
        }
        if (living instanceof com.soulinchains.arcaneartifacts.astral.Watcher watcher) {
            watcher.posed = true;
        }
        level.addFreshEntity(living);
        sitter = living;
        double h = living.getBbHeight();
        double w = living.getBbWidth();
        // a 40-degree view shows about 0.73 of the distance from top to bottom: the creature fills two thirds of it
        double distance = Math.max(1.8, 2.05 * Math.max(h, w * 1.1)) + w / 2;
        double eye = STUDIO.getY() + h * 0.5 + distance * 0.12;
        float pitch = (float) Math.toDegrees(Math.atan2(eye - (STUDIO.getY() + h * 0.5), distance));
        player.teleportTo(level, STUDIO.getX() + 0.5, eye - 1.62, STUDIO.getZ() + 0.5 - distance, 0F, pitch);
        posed = true;
    }

    /** The last frame, squared and shrunk to 320x320, written into the log as JPEG in Base64 (to be put together outside). */
    private static void shoot(Minecraft mc, String name, boolean wide) {
        try (com.mojang.blaze3d.platform.NativeImage frame = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            int w = frame.getWidth();
            int h = frame.getHeight();
            int sw = wide ? w : Math.min(w, h);
            int sh = wide ? h : Math.min(w, h);
            int x0 = (w - sw) / 2;
            int y0 = (h - sh) / 2;
            int ow = wide ? 640 : 320;
            int oh = wide ? ow * sh / sw : 320;
            java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(ow, oh, java.awt.image.BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < oh; y++) {
                for (int x = 0; x < ow; x++) {
                    int c = frame.getPixelRGBA(x0 + x * sw / ow, y0 + y * sh / oh);
                    out.setRGB(x, y, (c & 255) << 16 | (c >> 8 & 255) << 8 | (c >> 16 & 255));
                }
            }
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            javax.imageio.ImageIO.write(out, "jpg", bytes);
            String data = java.util.Base64.getEncoder().encodeToString(bytes.toByteArray());
            int parts = (data.length() + 3999) / 4000;
            for (int i = 0; i < parts; i++) {
                ArcaneArtifacts.LOGGER.info("ARCANE_SHOT|{}|{}/{}|{}", name, i + 1, parts, data.substring(i * 4000, Math.min(data.length(), (i + 1) * 4000)));
            }
        } catch (Throwable t) {
            ArcaneArtifacts.LOGGER.warn("ARCANE_SMOKE: no portrait of {}", name, t);
        }
    }

    private static List<EntityType<?>> entityTypes() {
        return BuiltInRegistries.ENTITY_TYPE.stream()
                .filter(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).getNamespace().equals(ArcaneArtifacts.MODID)).toList();
    }

    @SuppressWarnings("unchecked")
    private static void checkModelsAndRenderers(Minecraft mc) {
        BakedModel missing = mc.getModelManager().getMissingModel();
        items = BuiltInRegistries.ITEM.stream().filter(i -> BuiltInRegistries.ITEM.getKey(i).getNamespace().equals(ArcaneArtifacts.MODID)).toList();
        for (Item item : items) {
            if (mc.getItemRenderer().getItemModelShaper().getItemModel(new ItemStack(item)) == missing) {
                problems.add("item model missing: " + BuiltInRegistries.ITEM.getKey(item));
            }
        }
        for (Block block : BuiltInRegistries.BLOCK) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(ArcaneArtifacts.MODID)) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (mc.getBlockRenderer().getBlockModel(state) == missing) {
                    problems.add("block model missing: " + state);
                    break;
                }
            }
        }
        try {
            Field field = EntityRenderDispatcher.class.getDeclaredField("renderers");
            field.setAccessible(true);
            Map<EntityType<?>, ?> renderers = (Map<EntityType<?>, ?>) field.get(mc.getEntityRenderDispatcher());
            for (EntityType<?> type : entityTypes()) {
                if (!renderers.containsKey(type)) {
                    problems.add("entity renderer missing: " + BuiltInRegistries.ENTITY_TYPE.getKey(type));
                }
            }
        } catch (ReflectiveOperationException e) {
            ArcaneArtifacts.LOGGER.warn("ARCANE_SMOKE: could not read the renderer map", e);
        }
        ArcaneArtifacts.LOGGER.info("ARCANE_SMOKE: {} items checked, {} problems so far", items.size(), problems.size());
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().get(0);
    }

    /** The real player gets an advancement from the mod's own trigger (the game tests' fake player cannot). */
    private static void checkAdvancement(MinecraftServer server) {
        net.minecraft.server.level.ServerPlayer player = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().get(0);
        var root = server.getAdvancements().get(ArcaneArtifacts.id("cult/root"));
        if (player == null || root == null) {
            problems.add("advancement check: no player or no cult/root");
            return;
        }
        com.soulinchains.arcaneartifacts.advancement.Achievements.fire(player, "chalk_drawn");
        if (player.getAdvancements().getOrStartProgress(root).isDone()) {
            ArcaneArtifacts.LOGGER.info("ARCANE_ADV_OK: the first chalk line awarded cult/root");
        } else {
            problems.add("the chalk_drawn event did not award cult/root to the real player");
        }
    }

    private static void spawnEverything(MinecraftServer server) {
        ServerPlayer player = player(server);
        if (player == null) {
            problems.add("no player on the integrated server");
            return;
        }
        ServerLevel level = player.serverLevel();
        level.setDayTime(18000);
        List<EntityType<?>> types = entityTypes();
        for (int i = 0; i < types.size(); i++) {
            EntityType<?> type = types.get(i);
            try {
                Entity entity = type.create(level);
                if (entity == null) {
                    continue;
                }
                double angle = Math.PI * 2 * i / types.size();
                double radius = 5 + (i % 3) * 2;
                double x = player.getX() + Math.cos(angle) * radius;
                double z = player.getZ() + Math.sin(angle) * radius;
                entity.moveTo(x, player.getY() + 0.5, z, 0, 0);
                if (entity instanceof Mob mob) {
                    mob.setNoAi(true);
                    mob.setPersistenceRequired();
                }
                if (entity instanceof Servant servant) {
                    servant.bind(player);
                }
                level.addFreshEntity(entity);
            } catch (Throwable t) {
                problems.add("spawning " + BuiltInRegistries.ENTITY_TYPE.getKey(type) + ": " + t);
                ArcaneArtifacts.LOGGER.error("ARCANE_SMOKE: spawning {}", type, t);
            }
        }
        player.setYRot(0);
        for (Item item : items) {
            for (String slot : CURIO_SLOTS) {
                if (new ItemStack(item).is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("curios", slot)))) {
                    curiosLeft.add(item);
                    break;
                }
            }
        }
    }

    private static void fillHotbar(MinecraftServer server, int group) {
        ServerPlayer player = player(server);
        if (player == null) {
            return;
        }
        for (int slot = 0; slot < 9; slot++) {
            int index = group * 9 + slot;
            player.getInventory().setItem(slot, index < items.size() ? new ItemStack(items.get(index)) : ItemStack.EMPTY);
        }
    }

    /** Puts on as many not yet worn accessories as there are free slots (one per slot kind). */
    private static void equipNext(MinecraftServer server) {
        ServerPlayer player = player(server);
        if (player == null || curiosLeft.isEmpty()) {
            return;
        }
        CuriosApi.getCuriosInventory(player).ifPresent(inv -> {
            List<String> used = new ArrayList<>();
            var it = curiosLeft.iterator();
            while (it.hasNext()) {
                ItemStack stack = new ItemStack(it.next());
                for (String slot : CURIO_SLOTS) {
                    if (!used.contains(slot) && stack.is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("curios", slot)))) {
                        inv.setEquippedCurio(slot, 0, stack);
                        used.add(slot);
                        it.remove();
                        break;
                    }
                }
            }
        });
    }

    private static void ascend(MinecraftServer server) {
        ServerPlayer player = player(server);
        if (player == null) {
            return;
        }
        if (com.soulinchains.arcaneartifacts.astral.Astral.level(server) == null) {
            problems.add("the Astral dimension is not loaded");
            return;
        }
        BlockPos gate = com.soulinchains.arcaneartifacts.astral.Astral.ascend(player.serverLevel(), player.blockPosition(), List.of(player));
        ArcaneArtifacts.LOGGER.info("ARCANE_SMOKE: Astral gate at {}", gate);
    }

    private static void finish(Minecraft mc) {
        stage = 99;
        if (problems.isEmpty()) {
            ArcaneArtifacts.LOGGER.info("ARCANE_SMOKE_OK");
        } else {
            for (String problem : problems) {
                ArcaneArtifacts.LOGGER.error("ARCANE_SMOKE_FAIL: {}", problem);
            }
        }
        mc.stop();
    }
}
