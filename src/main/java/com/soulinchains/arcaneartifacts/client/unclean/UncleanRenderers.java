package com.soulinchains.arcaneartifacts.client.unclean;

import com.mojang.blaze3d.vertex.PoseStack;
import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.unclean.Ghoul;
import com.soulinchains.arcaneartifacts.unclean.Vampire;
import com.soulinchains.arcaneartifacts.unclean.Werewolf;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/** The unclean (1.47) on the humanoid model with skins of their own, claws forward when they hunt, eyes that glow. */
public final class UncleanRenderers {
    private UncleanRenderers() {
    }

    private static ResourceLocation tex(String name) {
        return ArcaneArtifacts.id("textures/entity/" + name + ".png");
    }

    /** A humanoid whose arms reach forward when it attacks (as a zombie's do). */
    public static class ClawModel<T extends Mob> extends HumanoidModel<T> {
        public ClawModel(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            AnimationUtils.animateZombieArms(leftArm, rightArm, entity.isAggressive(), attackTime, ageInTicks);
        }
    }

    public static class Eyes<T extends Mob> extends EyesLayer<T, ClawModel<T>> {
        private final RenderType type;

        public Eyes(RenderLayerParent<T, ClawModel<T>> parent, ResourceLocation texture) {
            super(parent);
            type = RenderType.eyes(texture);
        }

        @Override
        public RenderType renderType() {
            return type;
        }
    }

    public static class VampireRenderer extends HumanoidMobRenderer<Vampire, ClawModel<Vampire>> {
        private static final ResourceLocation TEXTURE = tex("vampire");

        public VampireRenderer(EntityRendererProvider.Context context) {
            super(context, new ClawModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
            addLayer(new Eyes<>(this, tex("vampire_eyes")));
        }

        @Override
        public ResourceLocation getTextureLocation(Vampire mob) {
            return TEXTURE;
        }

        @Override
        protected void scale(Vampire mob, PoseStack pose, float partialTick) {
            pose.scale(1.05F, 1.08F, 1.05F);
        }
    }

    public static class WerewolfRenderer extends HumanoidMobRenderer<Werewolf, ClawModel<Werewolf>> {
        private static final ResourceLocation TEXTURE = tex("werewolf");

        public WerewolfRenderer(EntityRendererProvider.Context context) {
            super(context, new ClawModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.8F);
            addLayer(new Eyes<>(this, tex("werewolf_eyes")));
        }

        @Override
        public ResourceLocation getTextureLocation(Werewolf mob) {
            return TEXTURE;
        }

        @Override
        protected void scale(Werewolf mob, PoseStack pose, float partialTick) {
            pose.scale(1.4F, 1.35F, 1.4F);
        }
    }

    public static class GhoulRenderer extends HumanoidMobRenderer<Ghoul, ClawModel<Ghoul>> {
        private static final ResourceLocation TEXTURE = tex("ghoul");

        public GhoulRenderer(EntityRendererProvider.Context context) {
            super(context, new ClawModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.45F);
            addLayer(new Eyes<>(this, tex("ghoul_eyes")));
        }

        @Override
        public ResourceLocation getTextureLocation(Ghoul mob) {
            return TEXTURE;
        }

        @Override
        protected void scale(Ghoul mob, PoseStack pose, float partialTick) {
            pose.scale(0.85F, 0.9F, 0.85F);
        }
    }
}
