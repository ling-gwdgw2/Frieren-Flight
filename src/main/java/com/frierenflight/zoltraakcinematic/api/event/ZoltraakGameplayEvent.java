// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

/**
 * Pure-Java base class for Zoltraak: Cinematic Edition public gameplay events.
 * Zero Minecraft or NeoForge runtime dependencies so event contracts are unit-tested offline.
 */
public abstract class ZoltraakGameplayEvent {

    protected ZoltraakGameplayEvent() {}

    /** Cancellable specialization of {@link ZoltraakGameplayEvent}. */
    public abstract static class Cancellable extends ZoltraakGameplayEvent {
        private boolean canceled;

        protected Cancellable() {}

        public boolean isCanceled() {
            return this.canceled;
        }

        public void setCanceled(boolean canceled) {
            this.canceled = canceled;
        }
    }
}
