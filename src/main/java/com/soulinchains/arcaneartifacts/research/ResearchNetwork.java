package com.soulinchains.arcaneartifacts.research;

import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.HashMap;
import java.util.Map;

/**
 * Server -> client sync of research data. The client never sends research state: every change is
 * decided on the server (experiments by server-side events, observe/formulate through the
 * Research Table menu buttons), then mirrored here.
 */
@EventBusSubscriber(modid = ArcaneArtifacts.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ResearchNetwork {
    private ResearchNetwork() {
    }

    /** All research definitions of the server (sent on login and after /reload). */
    public record DefinitionsPayload(Map<ResourceLocation, ResearchDefinition> definitions) implements CustomPacketPayload {
        public static final Type<DefinitionsPayload> TYPE = new Type<>(ArcaneArtifacts.id("research_definitions"));
        public static final StreamCodec<ByteBuf, DefinitionsPayload> STREAM_CODEC =
                ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, ResearchDefinition.STREAM_CODEC)
                        .map(DefinitionsPayload::new, p -> new HashMap<>(p.definitions()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The receiving player's own progress. */
    public record ProgressPayload(PlayerResearch progress) implements CustomPacketPayload {
        public static final Type<ProgressPayload> TYPE = new Type<>(ArcaneArtifacts.id("research_progress"));
        public static final StreamCodec<ByteBuf, ProgressPayload> STREAM_CODEC =
                PlayerResearch.STREAM_CODEC.map(ProgressPayload::new, ProgressPayload::progress);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(com.soulinchains.arcaneartifacts.rite.RiteCatalog.Payload.TYPE, com.soulinchains.arcaneartifacts.rite.RiteCatalog.Payload.STREAM_CODEC, com.soulinchains.arcaneartifacts.rite.RiteCatalog::handle);
        registrar.playToClient(com.soulinchains.arcaneartifacts.rite.RiteNetwork.RitePayload.TYPE, com.soulinchains.arcaneartifacts.rite.RiteNetwork.RitePayload.STREAM_CODEC, com.soulinchains.arcaneartifacts.rite.RiteNetwork::handle);
        registrar.playToClient(DefinitionsPayload.TYPE, DefinitionsPayload.STREAM_CODEC,
                (payload, context) -> ClientResearch.acceptDefinitions(payload.definitions()));
        registrar.playToClient(ProgressPayload.TYPE, ProgressPayload.STREAM_CODEC,
                (payload, context) -> ClientResearch.acceptProgress(payload.progress()));
        registrar.playToClient(com.soulinchains.arcaneartifacts.fx.FxNetwork.LinePayload.TYPE,
                com.soulinchains.arcaneartifacts.fx.FxNetwork.LinePayload.STREAM_CODEC,
                com.soulinchains.arcaneartifacts.fx.FxNetwork::handleLine);
        registrar.playToClient(com.soulinchains.arcaneartifacts.catto.CattoNetwork.SyncPayload.TYPE,
                com.soulinchains.arcaneartifacts.catto.CattoNetwork.SyncPayload.STREAM_CODEC,
                com.soulinchains.arcaneartifacts.catto.CattoNetwork::handle);
        registrar.playToClient(com.soulinchains.arcaneartifacts.catto.CattoDialog.DialogPayload.TYPE,
                com.soulinchains.arcaneartifacts.catto.CattoDialog.DialogPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> com.soulinchains.arcaneartifacts.client.catto.CattoDialogScreen.receive(payload)));
        registrar.playToClient(com.soulinchains.arcaneartifacts.geo.HoardVisuals.WingsPayload.TYPE,
                com.soulinchains.arcaneartifacts.geo.HoardVisuals.WingsPayload.STREAM_CODEC,
                com.soulinchains.arcaneartifacts.geo.HoardVisuals::handleWings);
        registrar.playToClient(com.soulinchains.arcaneartifacts.necro.Corruption.SyncPayload.TYPE,
                com.soulinchains.arcaneartifacts.necro.Corruption.SyncPayload.STREAM_CODEC,
                com.soulinchains.arcaneartifacts.necro.Corruption::handleSync);
        registrar.playToServer(com.soulinchains.arcaneartifacts.catto.CattoDialog.CommandPayload.TYPE,
                com.soulinchains.arcaneartifacts.catto.CattoDialog.CommandPayload.STREAM_CODEC,
                com.soulinchains.arcaneartifacts.catto.CattoDialog::handleCommand);
        registrar.playToServer(com.soulinchains.arcaneartifacts.belt.BeltRegistry.OpenBeltPayload.TYPE,
                com.soulinchains.arcaneartifacts.belt.BeltRegistry.OpenBeltPayload.STREAM_CODEC,
                (payload, context) -> com.soulinchains.arcaneartifacts.belt.BeltRegistry.handleOpen(context));
        registrar.playToServer(com.soulinchains.arcaneartifacts.belt.BeltRegistry.OpenBandolierPayload.TYPE,
                com.soulinchains.arcaneartifacts.belt.BeltRegistry.OpenBandolierPayload.STREAM_CODEC,
                (payload, context) -> com.soulinchains.arcaneartifacts.belt.BeltRegistry.handleOpenBandolier(context));
        registrar.playToServer(com.soulinchains.arcaneartifacts.druid.DruidNetwork.SwitchCirclePayload.TYPE,
                com.soulinchains.arcaneartifacts.druid.DruidNetwork.SwitchCirclePayload.STREAM_CODEC,
                (payload, context) -> com.soulinchains.arcaneartifacts.druid.DruidNetwork.handleSwitch(context));
        registrar.playToServer(com.soulinchains.arcaneartifacts.accessory.AmuletOfOppositesItem.TogglePayload.TYPE,
                com.soulinchains.arcaneartifacts.accessory.AmuletOfOppositesItem.TogglePayload.STREAM_CODEC,
                (payload, context) -> com.soulinchains.arcaneartifacts.accessory.AmuletOfOppositesItem.handleToggle(context));
    }

    public static void sendDefinitions(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new DefinitionsPayload(new HashMap<>(ResearchManager.all())));
    }

    public static void sendProgress(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new ProgressPayload(ResearchService.data(player).copy()));
    }
}
