package com.soulinchains.arcaneartifacts;

import com.soulinchains.arcaneartifacts.glyph.ArcaneGlyphs;
import com.soulinchains.arcaneartifacts.registry.ModAttachments;
import com.soulinchains.arcaneartifacts.registry.ModBlocks;
import com.soulinchains.arcaneartifacts.registry.ModComponents;
import com.soulinchains.arcaneartifacts.registry.ModCreativeTab;
import com.soulinchains.arcaneartifacts.registry.ModEffects;
import com.soulinchains.arcaneartifacts.registry.ModEntities;
import com.soulinchains.arcaneartifacts.registry.ModItems;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point of "Ars Nouveau: Arcane Artifacts".
 * <p>
 * Glyphs are registered into Ars Nouveau's {@code GlyphRegistry} from the constructor: Ars registers
 * the glyph items for every registered spell part during its own item {@code RegisterEvent}, which
 * fires after all mod constructors have run.
 */
@Mod(ArcaneArtifacts.MODID)
public final class ArcaneArtifacts {
    public static final String MODID = "arcane_artifacts";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public ArcaneArtifacts(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);

        ModComponents.REGISTER.register(modBus);
        com.soulinchains.arcaneartifacts.advancement.ModTriggers.REGISTER.register(modBus);
        ModAttachments.REGISTER.register(modBus);
        ModEffects.REGISTER.register(modBus);
        com.soulinchains.arcaneartifacts.fx.ModTimelines.REGISTER.register(modBus);
        ModEntities.REGISTER.register(modBus);
        com.soulinchains.arcaneartifacts.astral.AstralSounds.REGISTER.register(modBus);
        com.soulinchains.arcaneartifacts.world.ModFeatures.REGISTER.register(modBus);
        com.soulinchains.arcaneartifacts.world.village.ModStructures.TYPES.register(modBus);
        com.soulinchains.arcaneartifacts.world.village.ModStructures.PIECES.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.BLOCK_ENTITIES.register(modBus);
        com.soulinchains.arcaneartifacts.registry.MushroomWood.init();
        com.soulinchains.arcaneartifacts.belt.BeltRegistry.init();
        com.soulinchains.arcaneartifacts.pseudo.PseudomageRegistry.init();
        com.soulinchains.arcaneartifacts.catto.CattoContent.init();
        ModBlocks.MENUS.register(modBus);
        com.soulinchains.arcaneartifacts.catto.CattoVillage.POI.register(modBus);
        ModItems.REGISTER.register(modBus);
        ModCreativeTab.REGISTER.register(modBus);

        ArcaneGlyphs.registerGlyphs();

        modBus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ArcaneGlyphs::postInit);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
