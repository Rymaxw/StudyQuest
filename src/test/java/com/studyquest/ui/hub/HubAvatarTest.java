package com.studyquest.ui.hub;

import static org.junit.jupiter.api.Assertions.*;

import com.studyquest.ui.hub.HubAvatar.Facing;
import com.studyquest.ui.hub.HubAvatar.Pose;
import org.junit.jupiter.api.Test;

class HubAvatarTest {
    @Test
    void initialStateIsDownIdleAndFacingFollowsDeltaSignsWithHorizontalPriority() {
        HubAvatar avatar = new HubAvatar();
        assertEquals(Facing.DOWN, avatar.getFacing());
        assertEquals(Pose.IDLE, avatar.getPose());
        assertEquals(0.0, avatar.getElapsedSeconds(), 1e-9);

        avatar.advance(9.5, 0.0, 0.05);
        assertEquals(Facing.RIGHT, avatar.getFacing());
        assertEquals(Pose.STEP_A, avatar.getPose());

        avatar.advance(-9.5, 0.0, 0.05);
        assertEquals(Facing.LEFT, avatar.getFacing());
        assertEquals(Pose.STEP_A, avatar.getPose());

        avatar.advance(0.0, 9.5, 0.05);
        assertEquals(Facing.DOWN, avatar.getFacing());
        assertEquals(Pose.STEP_A, avatar.getPose());

        avatar.advance(0.0, -9.5, 0.05);
        assertEquals(Facing.UP, avatar.getFacing());
        assertEquals(Pose.STEP_A, avatar.getPose());

        avatar.advance(2.0, -5.0, 0.05);
        assertEquals(Facing.RIGHT, avatar.getFacing());
        assertEquals(Pose.STEP_A, avatar.getPose());

        avatar.advance(0.0, 0.0, 0.05);
        assertEquals(Facing.RIGHT, avatar.getFacing());
        assertEquals(Pose.IDLE, avatar.getPose());
        assertEquals(0.0, avatar.getElapsedSeconds(), 1e-9);
    }

    @Test
    void stepToggleThresholdMatches140msAcrossExactAndSmallTicks() {
        HubAvatar exact = new HubAvatar();
        exact.advance(9.5, 0.0, 0.050);
        assertEquals(Pose.STEP_A, exact.getPose());
        exact.advance(9.5, 0.0, 0.050);
        assertEquals(Pose.STEP_A, exact.getPose());
        exact.advance(7.41, 0.0, 0.039);
        assertEquals(Pose.STEP_A, exact.getPose(), "139 ms harus masih STEP_A");

        exact.advance(0.19, 0.0, 0.001);
        assertEquals(Pose.STEP_B, exact.getPose(), "140 ms tepat harus berganti ke STEP_B");

        exact.advance(9.5, 0.0, 0.050);
        exact.advance(9.5, 0.0, 0.050);
        exact.advance(7.6, 0.0, 0.040);
        assertEquals(Pose.STEP_A, exact.getPose(), "280 ms tepat harus kembali ke STEP_A");

        HubAvatar fine = new HubAvatar();
        for (int i = 0; i < 13; i++) {
            fine.advance(1.9, 0.0, 0.010);
            assertEquals(Pose.STEP_A, fine.getPose());
        }
        fine.advance(1.9, 0.0, 0.010);
        assertEquals(Pose.STEP_B, fine.getPose());

        HubAvatar coarse = new HubAvatar();
        coarse.advance(9.5, 0.0, 0.050);
        coarse.advance(9.5, 0.0, 0.050);
        coarse.advance(7.6, 0.0, 0.040);
        assertEquals(fine.getPose(), coarse.getPose());
    }

    @Test
    void remainderCarriesAcrossTicksAndZeroDisplacementResetsImmediately() {
        HubAvatar avatar = new HubAvatar();
        avatar.advance(0.0, 9.5, 0.050);
        avatar.advance(0.0, 9.5, 0.050);
        avatar.advance(0.0, 9.5, 0.050);
        assertEquals(Pose.STEP_B, avatar.getPose());
        assertEquals(0.010, avatar.getElapsedSeconds(), 1e-6);

        avatar.advance(0.0, 9.5, 0.050);
        avatar.advance(0.0, 9.5, 0.050);
        assertEquals(Pose.STEP_B, avatar.getPose());
        avatar.advance(0.0, 5.7, 0.030);
        assertEquals(Pose.STEP_A, avatar.getPose());

        avatar.advance(0.0, 9.5, 0.050);
        avatar.advance(0.0, 9.5, 0.050);
        assertEquals(Pose.STEP_A, avatar.getPose());
        avatar.advance(0.0, 0.0, 0.050);
        assertEquals(Pose.IDLE, avatar.getPose());
        assertEquals(Facing.DOWN, avatar.getFacing());
        assertEquals(0.0, avatar.getElapsedSeconds(), 1e-9);

        avatar.advance(0.0, 9.5, 0.050);
        assertEquals(Pose.STEP_A, avatar.getPose());
        assertEquals(0.050, avatar.getElapsedSeconds(), 1e-6);
    }

    @Test
    void turningMidStrideRestartsAtStepAAndPartialEdgeTickStillMovesThenNextZeroIdles() {
        HubAvatar avatar = new HubAvatar();
        avatar.advance(9.5, 0.0, 0.050);
        avatar.advance(9.5, 0.0, 0.050);
        avatar.advance(9.5, 0.0, 0.050);
        assertEquals(Facing.RIGHT, avatar.getFacing());
        assertEquals(Pose.STEP_B, avatar.getPose());

        avatar.advance(0.0, -9.5, 0.050);
        assertEquals(Facing.UP, avatar.getFacing());
        assertEquals(Pose.STEP_A, avatar.getPose());
        assertEquals(0.050, avatar.getElapsedSeconds(), 1e-6);

        avatar.advance(0.0, -2.0, 0.050);
        assertEquals(Pose.STEP_A, avatar.getPose());
        avatar.advance(0.0, 0.0, 0.050);
        assertEquals(Pose.IDLE, avatar.getPose());
        assertEquals(Facing.UP, avatar.getFacing());
    }
}
