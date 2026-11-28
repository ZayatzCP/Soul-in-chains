package com.soulinchains.arcaneartifacts.silver;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/** Repulsion: within a few blocks of silver (a block, or silver raised in someone's off hand) an unclean creature backs off, whatever it was about. */
public class AvoidSilverGoal extends Goal {
    public static final int RADIUS = 4;
    private final PathfinderMob mob;
    @Nullable
    private Vec3 away;

    public AvoidSilverGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (mob.tickCount % 10 != 0) {
            return false;
        }
        Vec3 silver = Silver.repeller(mob, RADIUS);
        if (silver == null) {
            return false;
        }
        away = DefaultRandomPos.getPosAway(mob, 8, 4, silver);
        return away != null;
    }

    @Override
    public void start() {
        if (away != null) {
            mob.getNavigation().moveTo(away.x, away.y, away.z, 1.25);
        }
        mob.setTarget(null);
    }

    @Override
    public boolean canContinueToUse() {
        return !mob.getNavigation().isDone();
    }
}
