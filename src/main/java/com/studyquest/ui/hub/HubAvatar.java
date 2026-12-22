package com.studyquest.ui.hub;

final class HubAvatar {
    static final double STEP_INTERVAL_SECONDS = 0.140;
    private static final double EPSILON = 1e-9;

    enum Facing {
        DOWN, LEFT, RIGHT, UP
    }

    enum Pose {
        IDLE, STEP_A, STEP_B
    }

    private Facing facing = Facing.DOWN;
    private Pose pose = Pose.IDLE;
    private double elapsedSeconds;

    Facing getFacing() {
        return facing;
    }

    Pose getPose() {
        return pose;
    }

    double getElapsedSeconds() {
        return elapsedSeconds;
    }

    void idle() {
        pose = Pose.IDLE;
        elapsedSeconds = 0.0;
    }

    void advance(double dx, double dy, double seconds) {
        if (dx == 0.0 && dy == 0.0) {
            idle();
            return;
        }
        Facing nextFacing;
        if (dx != 0.0) {
            nextFacing = dx > 0.0 ? Facing.RIGHT : Facing.LEFT;
        } else {
            nextFacing = dy > 0.0 ? Facing.DOWN : Facing.UP;
        }
        if (pose == Pose.IDLE || facing != nextFacing) {
            facing = nextFacing;
            pose = Pose.STEP_A;
            elapsedSeconds = 0.0;
        }
        if (seconds > 0.0) {
            elapsedSeconds += seconds;
            while (elapsedSeconds + EPSILON >= STEP_INTERVAL_SECONDS) {
                elapsedSeconds = Math.max(0.0, elapsedSeconds - STEP_INTERVAL_SECONDS);
                pose = (pose == Pose.STEP_A) ? Pose.STEP_B : Pose.STEP_A;
            }
        }
    }
}
