// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.item;

import io.redspace.ironsspellbooks.item.curios.CurioBaseItem;
import net.minecraft.world.item.Item;

/**
 * Mod-owned thin Curios relic base class (MC 26.4 readiness — AGENTS.md §7).
 * Isolates {@code io.redspace.ironsspellbooks.item.curios.CurioBaseItem} so future relic items
 * do not scatter third-party Curios/ISS base class dependencies across the codebase.
 */
public abstract class ZoltraakCurioItem extends CurioBaseItem {

    public static final String CHARM_SLOT = "charm";
    public static final String NECKLACE_SLOT = "necklace";
    public static final String RING_SLOT = "ring";

    protected ZoltraakCurioItem(Item.Properties properties) {
        super(properties);
    }
}
