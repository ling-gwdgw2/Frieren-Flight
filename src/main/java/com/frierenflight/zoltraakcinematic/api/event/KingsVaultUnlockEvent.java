// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

/**
 * Fired on the server right before a dungeon-bound 7x9 King's Vault Door unseals.
 */
public final class KingsVaultUnlockEvent extends ZoltraakGameplayEvent.Cancellable {
    private final Object level;
    private final Object doorPos;
    private final Object pedestalPos;

    public KingsVaultUnlockEvent(Object level, Object doorPos, Object pedestalPos) {
        this.level = level;
        this.doorPos = doorPos;
        this.pedestalPos = pedestalPos;
    }

    public Object getLevel() { return this.level; }
    public Object getDoorPos() { return this.doorPos; }
    public Object getPedestalPos() { return this.pedestalPos; }
}
