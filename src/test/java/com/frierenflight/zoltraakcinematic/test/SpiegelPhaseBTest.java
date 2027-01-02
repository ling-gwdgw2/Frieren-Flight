// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.test;

import com.frierenflight.zoltraakcinematic.logic.MirrorSpellMath;

import static com.frierenflight.zoltraakcinematic.test.Assertions.*;

/**
 * Pure-Java unit tests for Spiegel Phase B ({@code mirror_clone}) spell math
 * and {@code first_class_privilege} cooldown refund mechanics.
 */
public class SpiegelPhaseBTest {

    @UnitTest
    public void testCloneLifetimeShatterPowerAndCooldownRefund() {
        assertEquals(440, MirrorSpellMath.computeCloneSummonLifetimeTicks(1), "Lv.1 clone lifetime 22s");
        assertEquals(680, MirrorSpellMath.computeCloneSummonLifetimeTicks(5), "Lv.5 clone lifetime 34s");

        assertNear(17.0f, MirrorSpellMath.computeCloneShatterDamage(20.0f, 1), 1e-5f, "Lv.1 shatter damage");
        assertNear(48.0f, MirrorSpellMath.computeCloneShatterDamage(200.0f, 5), 1e-5f, "Shatter capped at 48");

        assertNear(0.45d, MirrorSpellMath.computePlayerCloneSpellPower(1.0d, 0.45d), 1e-6, "Default 45% summon power");
        assertNear(1.60d, MirrorSpellMath.computePlayerCloneSpellPower(10.0d, 1.0d), 1e-6, "Summon power capped at 1.6");

        assertEquals(70, MirrorSpellMath.computeRefundedCooldownRemaining(100, 30), "100 - 30 = 70 ticks");
        assertEquals(0, MirrorSpellMath.computeRefundedCooldownRemaining(15, 30), "Floor at 0 ticks");
    }
}
