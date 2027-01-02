// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

/**
 * Fired on the server before a Spiegel Mirror Pedestal initiates the awakening ritual.
 */
public final class SpiegelAwakenEvent extends ZoltraakGameplayEvent.Cancellable {
    private final Object level;
    private final Object pos;
    private final Object player;
    private Object denyMessage;

    public SpiegelAwakenEvent(Object level, Object pos, Object player) {
        this.level = level;
        this.pos = pos;
        this.player = player;
    }

    public Object getLevel() { return this.level; }
    public Object getPos() { return this.pos; }
    public Object getPlayer() { return this.player; }
    public Object getDenyMessage() { return this.denyMessage; }
    public void setDenyMessage(Object denyMessage) { this.denyMessage = denyMessage; }
}
