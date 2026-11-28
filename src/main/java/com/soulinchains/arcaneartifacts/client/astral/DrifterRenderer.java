package com.soulinchains.arcaneartifacts.client.astral;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.astral.Drifter;
import com.soulinchains.arcaneartifacts.astral.DrifterChunk;
import com.soulinchains.arcaneartifacts.client.unclean.UncleanRenderers;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Drifter: a pale, eyeless, enormously fat figure (the humanoid model, very wide and deep), with a heap of what it
 * gathered strapped to its back - the only colour in the White Abyss.
 */
public class DrifterRenderer extends HumanoidMobRenderer<Drifter, UncleanRenderers.ClawModel<Drifter>> {
    private static final ResourceLocation TEXTURE = ArcaneArtifacts.id("textures/entity/drifter.png");

    public DrifterRenderer(EntityRendererProvider.Context context) {
        super(context, new UncleanRenderers.ClawModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 1.6F);
        addLayer(new UncleanRenderers.Eyes<>(this, ArcaneArtifacts.id("textures/entity/drifter_eyes.png")));
        addLayer(new Pack(this, context.getBlockRenderDispatcher()));
    }

    @Override
    public ResourceLocation getTextureLocation(Drifter mob) {
        return TEXTURE;
    }

    @Override
    protected void scale(Drifter mob, PoseStack pose, float partialTick) {
        pose.scale(3.0F, 2.05F, 3.4F);
    }

    /** The heap on its back: a few blocks picked by the creature's id, bound into a lopsided pile. */
    static final class Pack extends RenderLayer<Drifter, UncleanRenderers.ClawModel<Drifter>> {
        private static final BlockState[] HOARD = {Blocks.CHEST.defaultBlockState(), Blocks.IRON_ORE.defaultBlockState(),
                Blocks.AMETHYST_BLOCK.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState(), Blocks.LAPIS_BLOCK.defaultBlockState(),
                Blocks.BARREL.defaultBlockState(), Blocks.EMERALD_ORE.defaultBlockState(), Blocks.BOOKSHELF.defaultBlockState(),
                Blocks.REDSTONE_ORE.defaultBlockState(), Blocks.COPPER_BLOCK.defaultBlockState()};
        private static final float[][] SPOTS = {{-0.26F, 0.02F, 0.12F, 0.30F}, {0.0F, 0.0F, 0.12F, 0.28F}, {-0.2F, 0.24F, 0.13F, 0.24F},
                {0.04F, 0.26F, 0.14F, 0.22F}, {-0.1F, -0.18F, 0.16F, 0.2F}};
        private final BlockRenderDispatcher blocks;

        Pack(RenderLayerParent<Drifter, UncleanRenderers.ClawModel<Drifter>> parent, BlockRenderDispatcher blocks) {
            super(parent);
            this.blocks = blocks;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Drifter mob, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            int seed = mob.getId();
            for (int i = 0; i < SPOTS.length; i++) {
                float[] s = SPOTS[i];
                BlockState state = HOARD[Math.floorMod(seed * 31 + i * 7, HOARD.length)];
                pose.pushPose();
                pose.translate(s[0], s[1], s[2]);
                pose.mulPose(Axis.ZP.rotationDegrees((i * 37 + seed) % 24 - 12));
                pose.scale(s[3], s[3], s[3]);
                blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
            pose.popPose();
        }
    }

    /** A hurled block: the block itself, tumbling. */
    public static class ChunkRenderer extends EntityRenderer<DrifterChunk> {
        private final BlockRenderDispatcher blocks;

        public ChunkRenderer(EntityRendererProvider.Context context) {
            super(context);
            blocks = context.getBlockRenderDispatcher();
            shadowRadius = 0.4F;
        }

        @Override
        public void render(DrifterChunk chunk, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            float spin = (chunk.tickCount + partialTick) * 18F;
            pose.translate(0, 0.4, 0);
            pose.mulPose(Axis.XP.rotationDegrees(spin));
            pose.mulPose(Axis.ZP.rotationDegrees(spin * 0.6F));
            pose.scale(0.8F, 0.8F, 0.8F);
            pose.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(chunk.block(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            super.render(chunk, yaw, partialTick, pose, buffers, light);
        }

        @Override
        @SuppressWarnings("deprecation")
        public ResourceLocation getTextureLocation(DrifterChunk chunk) {
            return TextureAtlas.LOCATION_BLOCKS;
        }
    }
}
