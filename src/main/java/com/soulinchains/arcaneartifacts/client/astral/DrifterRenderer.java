package com.soulinchains.arcaneartifacts.client.astral;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.astral.Drifter;
import com.soulinchains.arcaneartifacts.astral.DrifterChunk;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Drifter: an enormous fat wanderer ({@link DrifterModel}) with a heap of what it gathered piled on top of its huge pack -
 * the only colour in the White Abyss.
 */
public class DrifterRenderer extends MobRenderer<Drifter, DrifterModel> {
    public static final float SCALE = 2.2F;
    private static final ResourceLocation TEXTURE = ArcaneArtifacts.id("textures/entity/drifter.png");

    public DrifterRenderer(EntityRendererProvider.Context context) {
        super(context, new DrifterModel(context.bakeLayer(DrifterModel.LAYER)), 2.4F);
        addLayer(new Eyes(this));
        addLayer(new Pack(this, context.getBlockRenderDispatcher()));
        addLayer(new Held(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(Drifter mob) {
        return TEXTURE;
    }

    @Override
    protected void scale(Drifter mob, PoseStack pose, float partialTick) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    /** Two pinpricks of light in the hollow of its face. */
    static final class Eyes extends EyesLayer<Drifter, DrifterModel> {
        private static final RenderType TYPE = RenderType.eyes(ArcaneArtifacts.id("textures/entity/drifter_eyes.png"));

        Eyes(RenderLayerParent<Drifter, DrifterModel> parent) {
            super(parent);
        }

        @Override
        public RenderType renderType() {
            return TYPE;
        }
    }

    /** What it holds: a wielded weapon in the right hand, the thing it just pulled out of the pack in the left. */
    static final class Held extends RenderLayer<Drifter, DrifterModel> {
        private final net.minecraft.client.renderer.ItemInHandRenderer hands;

        Held(RenderLayerParent<Drifter, DrifterModel> parent, net.minecraft.client.renderer.ItemInHandRenderer hands) {
            super(parent);
            this.hands = hands;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Drifter mob, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            hand(pose, buffers, light, mob, mob.getMainHandItem(), getParentModel().rightArm, false);
            hand(pose, buffers, light, mob, mob.getOffhandItem(), getParentModel().leftArm, true);
        }

        private void hand(PoseStack pose, MultiBufferSource buffers, int light, Drifter mob, net.minecraft.world.item.ItemStack stack,
                          net.minecraft.client.model.geom.ModelPart arm, boolean left) {
            if (stack.isEmpty()) {
                return;
            }
            pose.pushPose();
            getParentModel().root().translateAndRotate(pose);
            arm.translateAndRotate(pose);
            pose.translate(0F, 0.8F, -0.1F);
            pose.mulPose(Axis.XP.rotationDegrees(-90F));
            pose.mulPose(Axis.YP.rotationDegrees(180F));
            pose.scale(1.4F, 1.4F, 1.4F);
            hands.renderItem(mob, stack, left ? net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                    : net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left, pose, buffers, light);
            pose.popPose();
        }
    }

    /** The heap on top of the pack: blocks picked by the creature's id, in a lopsided pile two layers high. */
    static final class Pack extends RenderLayer<Drifter, DrifterModel> {
        private static final BlockState[] HOARD = {Blocks.CHEST.defaultBlockState(), Blocks.IRON_ORE.defaultBlockState(),
                Blocks.AMETHYST_BLOCK.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState(), Blocks.LAPIS_BLOCK.defaultBlockState(),
                Blocks.BARREL.defaultBlockState(), Blocks.EMERALD_ORE.defaultBlockState(), Blocks.BOOKSHELF.defaultBlockState(),
                Blocks.REDSTONE_ORE.defaultBlockState(), Blocks.COPPER_BLOCK.defaultBlockState(), Blocks.DIAMOND_ORE.defaultBlockState(),
                Blocks.CRYING_OBSIDIAN.defaultBlockState()};
        /** x, y, z, size, tilt - in the body's own space (blocks; y grows downwards), on the flap behind the bedding. */
        private static final float[][] SPOTS = {
                {-0.72F, -2.22F, 0.98F, 0.46F, -8}, {-0.2F, -2.16F, 1.0F, 0.42F, 5}, {0.3F, -2.26F, 0.96F, 0.48F, -4},
                {-0.5F, -2.58F, 1.04F, 0.36F, 12}, {0.05F, -2.62F, 1.06F, 0.4F, -10}, {-0.22F, -2.92F, 1.08F, 0.3F, 20},
                {-1.02F, -1.2F, 0.66F, 0.3F, 15}, {0.78F, -1.15F, 0.7F, 0.28F, -18}};
        private final BlockRenderDispatcher blocks;

        Pack(RenderLayerParent<Drifter, DrifterModel> parent, BlockRenderDispatcher blocks) {
            super(parent);
            this.blocks = blocks;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Drifter mob, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            pose.pushPose();
            getParentModel().root().translateAndRotate(pose);
            getParentModel().body.translateAndRotate(pose);
            int seed = mob.getId();
            for (int i = 0; i < SPOTS.length; i++) {
                float[] s = SPOTS[i];
                BlockState state = HOARD[Math.floorMod(seed * 31 + i * 7, HOARD.length)];
                pose.pushPose();
                pose.translate(s[0], s[1], s[2]);
                pose.mulPose(Axis.YP.rotationDegrees(s[4]));
                pose.mulPose(Axis.ZP.rotationDegrees(s[4] * 0.5F));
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
