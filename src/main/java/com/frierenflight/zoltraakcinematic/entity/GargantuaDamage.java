// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.entity;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Damage type lookup for Gargantua Singularity ("zoltraak_cinematic:gargantua").
 */
public final class GargantuaDamage {
    public static final ResourceKey<DamageType> GARGANTUA_KEY = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            Identifier.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "gargantua")
    );

    public static DamageSource source(Level level, Entity directEntity, Entity causingEntity) {
        var opt = level.registryAccess().lookup(Registries.DAMAGE_TYPE)
                .flatMap(r -> r.get(GARGANTUA_KEY));
        if (opt.isPresent()) {
            return new DamageSource(opt.get(), directEntity, causingEntity);
        }
        return level.damageSources().magic();
    }

    private GargantuaDamage() {}
}
