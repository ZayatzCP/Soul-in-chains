package com.soulinchains.arcaneartifacts.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.soulinchains.arcaneartifacts.geo.BirdWing;
import com.soulinchains.arcaneartifacts.geo.HoardVisuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Stone Wings, drawn on the wearer's back: they are part of the body, so they never lag behind it. On the ground they
 * stand upright and folded behind the shoulders; in flight they spread and beat, and since the whole body turns in a glide
 * (as with an elytra), the wings turn with it. Between the two they open and close smoothly over about half a second.
 */
public final class StoneWingsLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    /** Heard about longer ago than this (ticks), the wings are taken for folded away. */
    private static final long STALE = 60;
    /** How open the wings of each entity are now (0 upright, 1 spread), and the moment that was. */
    private static final Map<Integer, float[]> SPREAD = new ConcurrentHashMap<>();
    /** The body's right in the layer's frame (see {@link #render}): the frame is the world's for a body facing north. */
    private static final Vec3 RIGHT = new Vec3(1, 0, 0);
    /** Between the shoulder blades, from the top of the torso: a little down and just behind the back. */
    private static final Vec3 BETWEEN = new Vec3(0, -0.2, 0.2);

    private final BlockRenderDispatcher blocks;
    private static boolean told;
    private static final java.util.Set<Integer> ASKED = ConcurrentHashMap.newKeySet();

    public StoneWingsLayer(RenderLayerParent<T, M> parent) {
        super(parent);
        this.blocks = Minecraft.getInstance().getBlockRenderer();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        HoardVisuals.WingsPayload wings = HoardVisuals.CLIENT_WINGS.get(entity.getUUID());
        Long heard = HoardVisuals.CLIENT_HEARD.get(entity.getUUID());
        if (ASKED.size() < 8 && !HoardVisuals.CLIENT_WINGS.isEmpty() && ASKED.add(entity.getId())) {
            com.soulinchains.arcaneartifacts.ArcaneArtifacts.LOGGER.info("ARCANE_WINGS layer asked for {} {} at {}: known {}, heard {}, now {}, invisible {}",
                    entity.getType(), entity.getId(), entity.blockPosition(), HoardVisuals.CLIENT_WINGS.keySet(), heard, entity.level().getGameTime(), entity.isInvisible());
        }
        if (wings == null || wings.states().isEmpty() || heard == null || entity.level().getGameTime() - heard > STALE || entity.isInvisible()) {
            SPREAD.remove(entity.getId());
            return;
        }
        if (!told) {
            told = true;
            com.soulinchains.arcaneartifacts.ArcaneArtifacts.LOGGER.info("ARCANE_WINGS drawn on {}", entity.getType());
        }
        float[] eased = ease(entity.getId(), wings.flying() || entity.isFallFlying(), entity.isFallFlying(), ageInTicks);
        float spread = eased[0];
        // In a glide the body lies along the flight, so "behind" is towards the feet: the wings trail that way and lie in
        // the plane of the back, as an elytra's do.
        double bend = eased[1] * Math.PI / 2;
        Vec3 back = new Vec3(0, -Math.sin(bend), Math.cos(bend));
        BirdWing.Pose shape = BirdWing.poseAt(ageInTicks, spread);
        List<BlockState> states = wings.states();

        pose.pushPose();
        // into the torso's space (it leans when sneaking and lies flat in a glide), then flipped to y up, x to the right
        getParentModel().body.translateAndRotate(pose);
        pose.scale(-1F, -1F, 1F);
        for (int side : new int[]{1, -1}) {
            List<BirdWing.Feather> feathers = BirdWing.wing(BETWEEN, back, RIGHT, shape, side);
            for (int i = 0; i < feathers.size(); i++) {
                feather(pose, buffers, light, feathers.get(i), states.get(i % states.size()));
            }
        }
        pose.popPose();
    }

    /**
     * Eases how open the wings are (towards 1 in flight, 0 standing) and how far they trail towards the feet (1 in a glide),
     * whatever the frame rate; both over about half a second, eased in and out.
     */
    private static float[] ease(int id, boolean flying, boolean gliding, float now) {
        float[] s = SPREAD.computeIfAbsent(id, k -> new float[]{flying ? 1F : 0F, gliding ? 1F : 0F, now});
        float step = Math.max(0F, Math.min(5F, now - s[2])) / 10F;
        s[0] = toward(s[0], flying ? 1F : 0F, step);
        s[1] = toward(s[1], gliding ? 1F : 0F, step);
        s[2] = now;
        return new float[]{smooth(s[0]), smooth(s[1])};
    }

    private static float toward(float value, float target, float step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    /** One feather: a thin plate of the block, its root edge at the feather's root, its length along the feather. */
    private void feather(PoseStack pose, MultiBufferSource buffers, int light, BirdWing.Feather f, BlockState state) {
        Vector3f z = new Vector3f((float) f.dir().x, (float) f.dir().y, (float) f.dir().z);
        Vector3f y = new Vector3f((float) f.normal().x, (float) f.normal().y, (float) f.normal().z);
        Vector3f x = new Vector3f(y).cross(z).normalize();
        Quaternionf q = new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
        pose.pushPose();
        pose.translate(f.root().x, f.root().y, f.root().z);
        pose.mulPose(q);
        pose.translate(-f.width() / 2F, -f.thick() / 2F, 0F);
        pose.scale(f.width(), f.thick(), f.length());
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
