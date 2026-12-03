package com.soulinchains.arcaneartifacts.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.soulinchains.arcaneartifacts.ArcaneArtifacts;
import com.soulinchains.arcaneartifacts.entity.Gribulka;
import com.soulinchains.arcaneartifacts.entity.GribulkaHive;
import com.soulinchains.arcaneartifacts.entity.Gribushka;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;

/**
 * The Mycelinoid folk and their little ones, drawn with GeckoLib from the designer's models and animations
 * ({@code geo/entity/}, {@code animations/entity/}): idle, walk, emote, dance, the guardian's attack, block and roar,
 * the hive dropping its passengers.
 */
public final class MycelinoidRenderers {
    private MycelinoidRenderers() {
    }

    private static ResourceLocation geo(String name) {
        return ArcaneArtifacts.id("geo/entity/" + name + ".geo.json");
    }

    private static ResourceLocation animations(String name) {
        return ArcaneArtifacts.id("animations/entity/" + name + ".animation.json");
    }

    private static ResourceLocation texture(String name) {
        return ArcaneArtifacts.id("textures/entity/" + name + ".png");
    }

    /** A Mycelinoid, an Amanitoid or the Elder: one model, a texture per variant. */
    public static final class FolkModel<T extends Gribushka> extends GeoModel<T> {
        private final ResourceLocation model;
        private final ResourceLocation animation;
        private final ResourceLocation[] textures;

        public FolkModel(String name, String... textures) {
            this.model = geo(name);
            this.animation = animations(name);
            this.textures = java.util.Arrays.stream(textures).map(MycelinoidRenderers::texture).toArray(ResourceLocation[]::new);
        }

        @Override
        public ResourceLocation getModelResource(T animatable) {
            return model;
        }

        @Override
        public ResourceLocation getTextureResource(T animatable) {
            return textures[Math.floorMod(animatable.getVariant(), textures.length)];
        }

        @Override
        public ResourceLocation getAnimationResource(T animatable) {
            return animation;
        }

        /** A model with a head bone (the Amanitoid) turns it towards what the creature looks at, as GeckoLib's own turning heads do. */
        @Override
        public void setCustomAnimations(T animatable, long instanceId, software.bernie.geckolib.animation.AnimationState<T> state) {
            GeoBone head = getAnimationProcessor().getBone("head");
            if (head != null) {
                software.bernie.geckolib.model.data.EntityModelData data = state.getData(software.bernie.geckolib.constant.DataTickets.ENTITY_MODEL_DATA);
                if (data != null) {
                    head.setRotX(data.headPitch() * net.minecraft.util.Mth.DEG_TO_RAD);
                    head.setRotY(data.netHeadYaw() * net.minecraft.util.Mth.DEG_TO_RAD);
                }
            }
        }
    }

    public static final class FolkRenderer<T extends Gribushka> extends GeoEntityRenderer<T> {
        /**
         * @param handDrop how far down the right arm (model pixels) a held mushroom sits; 0 draws no held item
         *                 (the Amanitoid's club and shield are part of its model)
         */
        public FolkRenderer(EntityRendererProvider.Context context, FolkModel<T> model, float shadow, float handDrop) {
            super(context, model);
            this.shadowRadius = shadow;
            if (handDrop > 0) {
                addRenderLayer(new HeldItemLayer<>(this, handDrop));
            }
        }
    }

    /** The mushroom being traded, in the right hand. */
    private static final class HeldItemLayer<T extends Gribushka> extends BlockAndItemGeoLayer<T> {
        private final float drop;

        HeldItemLayer(GeoEntityRenderer<T> renderer, float drop) {
            super(renderer);
            this.drop = drop;
        }

        @Override
        @Nullable
        protected ItemStack getStackForBone(GeoBone bone, T animatable) {
            return "right_arm".equals(bone.getName()) && !animatable.getMainHandItem().isEmpty() ? animatable.getMainHandItem() : null;
        }

        @Override
        protected ItemDisplayContext getTransformTypeForStack(GeoBone bone, ItemStack stack, T animatable) {
            return ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        }

        @Override
        protected void renderStackForBone(PoseStack pose, GeoBone bone, ItemStack stack, T animatable, MultiBufferSource buffers,
                                          float partialTick, int light, int overlay) {
            // To the hand at the end of the arm, a little in front of it, held like a vanilla mob holds an item.
            pose.translate(0, -drop / 16F, -2.5F / 16F);
            pose.mulPose(Axis.XP.rotationDegrees(-90F));
            pose.mulPose(Axis.YP.rotationDegrees(180F));
            pose.scale(1.3F, 1.3F, 1.3F);
            super.renderStackForBone(pose, bone, stack, animatable, buffers, partialTick, light, overlay);
        }
    }

    /** The Gribulka: grown ones and the little ones have models of their own. */
    public static final class GribulkaModel extends GeoModel<Gribulka> {
        @Override
        public ResourceLocation getModelResource(Gribulka animatable) {
            return geo(animatable.isJunior() ? "gribulka_jr" : "gribulka");
        }

        @Override
        public ResourceLocation getTextureResource(Gribulka animatable) {
            return texture(animatable.isJunior() ? "gribulka_jr" : "gribulka");
        }

        @Override
        public ResourceLocation getAnimationResource(Gribulka animatable) {
            return animations(animatable.isJunior() ? "gribulka_jr" : "gribulka");
        }
    }

    public static final class GribulkaRenderer extends GeoEntityRenderer<Gribulka> {
        public GribulkaRenderer(EntityRendererProvider.Context context) {
            super(context, new GribulkaModel());
            this.shadowRadius = 0.3F;
        }
    }

    /** The walking hive with three Gribulkas riding on its back. */
    public static final class HiveModel extends GeoModel<GribulkaHive> {
        @Override
        public ResourceLocation getModelResource(GribulkaHive animatable) {
            return geo("gribulka_hive");
        }

        @Override
        public ResourceLocation getTextureResource(GribulkaHive animatable) {
            return texture("gribulka_hive");
        }

        @Override
        public ResourceLocation getAnimationResource(GribulkaHive animatable) {
            return animations("gribulka_hive");
        }
    }

    public static final class HiveRenderer extends GeoEntityRenderer<GribulkaHive> {
        public HiveRenderer(EntityRendererProvider.Context context) {
            super(context, new HiveModel());
            this.shadowRadius = 0.9F;
        }

        /** The hive has a death animation of its own: it does not topple over like a vanilla mob. */
        @Override
        protected float getDeathMaxRotation(GribulkaHive animatable) {
            return 0F;
        }
    }
}
