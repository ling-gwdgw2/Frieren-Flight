// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity;

import java.util.Locale;

/**
 * Pure-Java firing modes for Zoltraak beam spells (zero Minecraft UI dependencies).
 */
public enum ZoltraakMode {
    SINGLE(18, 9, 1.5F, 1.0F, 1),
    RAPID(10, 10, 1.0F, 0.25F, 6),
    LARGE(20, 80, 6.0F, 2.0F, 1);

    public final int charge;
    public final int pulse;
    public final int shots;
    public final float scale;
    public final float damage;

    ZoltraakMode(int charge, int pulse, float scale, float damage, int shots) {
        this.charge = charge;
        this.pulse = pulse;
        this.scale = scale;
        this.damage = damage;
        this.shots = shots;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "ui.zoltraak_cinematic.mode." + this.id();
    }

    public static ZoltraakMode from(int id) {
        return id >= 0 && id < values().length ? values()[id] : SINGLE;
    }
}
