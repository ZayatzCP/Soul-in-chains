package com.soulinchains.arcaneartifacts.geo;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The shape of a stone wing, built like a bird's. A bone of three parts - upper arm, forearm, hand - runs out from the
 * shoulder, bent forward at the elbow and back at the wrist. Feathers grow from it: short tertials at the shoulder, the
 * secondaries along the forearm pointing back, the primaries fanning out from the hand to the tip, a row of greater coverts
 * over their roots, lesser coverts along the leading edge and the little alula at the wrist. The wing beats slowly about
 * the shoulder and half folds on the upstroke, as a bird's does.
 */
public final class BirdWing {
    /** One feather: where its root is, which way it points, which way its face looks, and its size. */
    public record Feather(Vec3 root, Vec3 dir, Vec3 normal, float length, float width, float thick) {
    }

    /** Feathers per wing, in this order: tertials, secondaries, primaries, greater coverts, lesser coverts, alula. */
    public static final int TERTIALS = 3;
    public static final int SECONDARIES = 9;
    public static final int PRIMARIES = 8;
    public static final int GREATER = 9;
    public static final int LESSER = 6;
    public static final int COUNT = TERTIALS + SECONDARIES + PRIMARIES + GREATER + LESSER + 1;

    private BirdWing() {
    }

    /**
     * How the wing is held at a moment: the upper arm raised {@code lift} radians from level (pi/2 is upright), the forearm
     * bent further up by {@code elbow} at the elbow, the hand by {@code wrist} at the wrist (negative bends droop), and the
     * whole wing drawn in by {@code fold} (0 open, 1 folded).
     */
    public record Pose(double lift, double elbow, double wrist, double fold) {
        Pose mix(Pose to, double t) {
            return new Pose(lift + (to.lift - lift) * t, elbow + (to.elbow - elbow) * t, wrist + (to.wrist - wrist) * t, fold + (to.fold - fold) * t);
        }
    }

    /**
     * The beat at a moment. The wing does not swing stiffly: the forearm and the hand follow the upper arm a little late, so
     * on the downstroke the tip trails up and the wing bends, then whips down after it; on the upstroke it trails below.
     */
    public static Pose pose(double time, boolean flying) {
        double p = time * 0.16;
        double amp = flying ? 0.45 : 0.22;
        double upper = 0.15 + Math.sin(p) * amp;
        double fore = 0.15 + Math.sin(p - 0.7) * amp * 1.2;
        double hand = 0.15 + Math.sin(p - 1.4) * amp * 1.4;
        // folded most while rising, open on the downstroke
        double fold = Math.max(0, Math.cos(p)) * (flying ? 0.45 : 0.2);
        return new Pose(upper, fore - upper, hand - fore, fold);
    }

    /** Standing: raised almost upright and folded close, the forearm and hand curving in over the shoulders, breathing a little. */
    public static Pose standing(double time) {
        double breath = Math.sin(time * 0.05);
        return new Pose(1.25 + breath * 0.04, 0.22 + breath * 0.03, 0.28 + breath * 0.05, 0.95 - Math.max(0, breath) * 0.05);
    }

    /**
     * The stoop of a falcon: in a dive the wings are drawn in hard and swept back along the body, lying almost in the plane
     * of the back, the tips trembling in the rush of air.
     */
    public static Pose stoop(double time) {
        double tremble = Math.sin(time * 1.3) * 0.03;
        // folded past the standing fold (1): the hand tucked behind the forearm, the primaries pointing back
        return new Pose(0.08 + tremble, -0.12, -0.18 + tremble, 1.4);
    }

    /** Standing, flying or diving (each 0..1, the dive over the flight over standing), for the client. */
    public static Pose poseAt(double time, double spread, double dive) {
        return poseAt(time, spread).mix(stoop(time), dive);
    }

    /** Between standing (0) and flying (1), for the client, which draws the wings on the player's back (client.StoneWingsLayer). */
    public static Pose poseAt(double time, double spread) {
        return standing(time).mix(pose(time, true), spread);
    }

    /** The feathers of one wing ({@code side} +1 right, -1 left) of a player now. */
    public static List<Feather> wing(Player player, int side) {
        return wing(player.position(), player.yBodyRot, player.level().getGameTime(), player.isFallFlying() || player.getAbilities().flying, side);
    }

    public static List<Feather> wing(Vec3 at, float bodyYaw, double time, boolean flying, int side) {
        double yaw = Math.toRadians(bodyYaw);
        Vec3 back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        return wing(at.add(0, 1.45, 0).add(back.scale(0.2)), back, right, pose(time, flying), side);
    }

    /**
     * The bone of one wing: three parts, each turned about the line running straight back (so the wing bends at the elbow and
     * the wrist), with the points along the span where the parts meet.
     */
    private record Bone(Vec3 shoulder, Vec3 back, Vec3[] out, Vec3[] normal, double elbowAt, double wristAt) {
        int part(double along) {
            return along <= elbowAt ? 0 : along <= wristAt ? 1 : 2;
        }

        /** The point (along the span, behind the bone) of the wing. */
        Vec3 at(double along, double behind) {
            Vec3 p = shoulder.add(back.scale(behind));
            p = p.add(out[0].scale(Math.min(along, elbowAt)));
            if (along > elbowAt) {
                p = p.add(out[1].scale(Math.min(along, wristAt) - elbowAt));
            }
            if (along > wristAt) {
                p = p.add(out[2].scale(along - wristAt));
            }
            return p;
        }
    }

    /**
     * The feathers of one wing grown from the point between the shoulder blades, in the given axes: {@code back} straight
     * behind the body, {@code right} to its right (up is their cross).
     */
    public static List<Feather> wing(Vec3 between, Vec3 back, Vec3 right, Pose pose, int side) {
        Vec3 up = back.cross(right).normalize();
        double fold = pose.fold();
        double[] lifts = {pose.lift(), pose.lift() + pose.elbow(), pose.lift() + pose.elbow() + pose.wrist()};
        Vec3[] out = new Vec3[3];
        Vec3[] normal = new Vec3[3];
        for (int k = 0; k < 3; k++) {
            out[k] = right.scale(side * Math.cos(lifts[k])).add(up.scale(Math.sin(lifts[k])));
            normal[k] = right.scale(-side * Math.sin(lifts[k])).add(up.scale(Math.cos(lifts[k])));
        }
        // the bone, in the wing's own coordinates: (along the span, back)
        double[] elbow = {1.5, 0.3 + fold * 0.3};
        double[] wrist = {3.6 - fold * 0.9, -0.15 + fold * 0.9};
        double[] tip = {5.6 - fold * 1.8, 0.5 + fold * 2.0};
        Bone bone = new Bone(between.add(right.scale(side * 0.3)), back, out, normal, elbow[0], wrist[0]);
        List<Feather> out1 = new ArrayList<>(COUNT);
        // tertials: short, at the shoulder, straight back
        for (int i = 0; i < TERTIALS; i++) {
            double t = (i + 1.0) / (TERTIALS + 1);
            out1.add(feather(bone, lerp(new double[]{0.3, 0.1}, elbow, t), -4 + 3 * i, 1.7F + 0.2F * i, 0.6F, 0.12F, 0));
        }
        // secondaries: along the forearm, pointing back, a little outwards
        for (int i = 0; i < SECONDARIES; i++) {
            double t = i / (SECONDARIES - 1.0);
            out1.add(feather(bone, lerp(elbow, wrist, t), 4 + 16 * t, 2.5F + 0.4F * (float) t, 0.6F, 0.12F, 0));
        }
        // primaries: a fan from the hand, the outer ones pointing along the span, the longest near the tip
        for (int i = 0; i < PRIMARIES; i++) {
            double t = i / (PRIMARIES - 1.0);
            float length = (float) (3.0 + 1.6 * Math.sin(Math.PI * 0.85 * t));
            double angle = 24 + 58 * t - fold * 30 * t;
            out1.add(feather(bone, lerp(wrist, tip, t * 0.92), angle, length, 0.5F, 0.12F, 0));
        }
        // greater coverts: over the roots of the flight feathers, shorter, a little above
        for (int i = 0; i < GREATER; i++) {
            double t = i / (GREATER - 1.0);
            double[] root = t < 0.55 ? lerp(elbow, wrist, t / 0.55) : lerp(wrist, tip, (t - 0.55) / 0.45 * 0.7);
            double angle = t < 0.55 ? 8 + 14 * t / 0.55 : 30 + 40 * (t - 0.55) / 0.45;
            out1.add(feather(bone, root, angle, 1.25F, 0.7F, 0.14F, 0.13));
        }
        // lesser coverts: the leading edge, over the bone
        for (int i = 0; i < LESSER; i++) {
            double t = i / (LESSER - 1.0);
            double[] root = t < 0.5 ? lerp(new double[]{0.2, -0.15}, elbow, t / 0.5) : lerp(elbow, wrist, (t - 0.5) / 0.5);
            out1.add(feather(bone, new double[]{root[0], root[1] - 0.35}, 10, 0.9F, 0.75F, 0.16F, 0.24));
        }
        // the alula: a small feather at the wrist, pointing forward and out
        out1.add(feather(bone, wrist, 125, 0.9F, 0.35F, 0.12F, 0.2));
        return out1;
    }

    private static double[] lerp(double[] a, double[] b, double t) {
        return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
    }

    /**
     * A feather rooted at (along, back) on the wing, pointing {@code angle} degrees from straight back towards the span of
     * its part of the bone, drooping a touch, raised {@code above} off the wing (coverts lie over the flight feathers).
     */
    private static Feather feather(Bone bone, double[] at, double angle, float length, float width, float thick, double above) {
        int part = bone.part(at[0]);
        Vec3 out = bone.out()[part];
        Vec3 normal = bone.normal()[part];
        Vec3 root = bone.at(at[0], at[1]).add(normal.scale(above));
        double a = Math.toRadians(angle);
        Vec3 dir = bone.back().scale(Math.cos(a)).add(out.scale(Math.sin(a))).subtract(normal.scale(0.12)).normalize();
        Vec3 face = normal.subtract(dir.scale(normal.dot(dir))).normalize();
        return new Feather(root, dir, face, length, width, thick);
    }
}
