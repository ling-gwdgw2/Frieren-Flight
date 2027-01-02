// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.FrierenEchoEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorCloneEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers all 11 Zoltraak: Cinematic Edition entities and living-entity attribute tables on NeoForge 26.4.
 */
public final class ModCinematicEntities {
    public static final DeferredRegister.Entities ENTITIES =
            DeferredRegister.createEntities(ZoltraakCinematicMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<ZoltraakCinematicBeamEntity>> ZOLTRAAK_BEAM =
            ENTITIES.registerEntityType("zoltraak_beam",
                    ZoltraakCinematicBeamEntity::new, MobCategory.MISC,
                    builder -> builder
                            .sized(1.2f, 1.2f)
                            .clientTrackingRange(32)
                            .updateInterval(2)
                            .fireImmune());

    public static final DeferredHolder<EntityType<?>, EntityType<ZoltraakChargeCircleEntity>> ZOLTRAAK_CHARGE_CIRCLE =
            ENTITIES.registerEntityType("zoltraak_charge_circle",
                    ZoltraakChargeCircleEntity::new, MobCategory.MISC,
                    builder -> builder
                            .sized(1.5f, 1.5f)
                            .clientTrackingRange(16)
                            .updateInterval(1)
                            .fireImmune()
                            .noSave());

    public static final DeferredHolder<EntityType<?>, EntityType<ZoltraakBarrageProjectileEntity>> ZOLTRAAK_BARRAGE_PROJECTILE =
            ENTITIES.registerEntityType("zoltraak_barrage_projectile",
                    ZoltraakBarrageProjectileEntity::new, MobCategory.MISC,
                    builder -> builder
                            .sized(0.5f, 0.5f)
                            .clientTrackingRange(8)
                            .updateInterval(1)
                            .fireImmune());

    public static final DeferredHolder<EntityType<?>, EntityType<DefenseBarrierEntity>> DEFENSE_BARRIER =
            ENTITIES.registerEntityType("defense_barrier",
                    DefenseBarrierEntity::new, MobCategory.MISC,
                    builder -> builder
                            .sized(3.0f, 3.0f)
                            .clientTrackingRange(8)
                            .updateInterval(2)
                            .fireImmune());

    public static final DeferredHolder<EntityType<?>, EntityType<QualBossEntity>> QUAL_BOSS =
            ENTITIES.registerEntityType("qual_boss",
                    QualBossEntity::new, MobCategory.MONSTER,
                    builder -> builder
                            .sized(1.0f, 2.8f)
                            .clientTrackingRange(12)
                            .updateInterval(2)
                            .fireImmune());

    public static final DeferredHolder<EntityType<?>, EntityType<GargantuaEntity>> GARGANTUA =
            ENTITIES.registerEntityType("gargantua",
                    GargantuaEntity::new, MobCategory.MISC,
                    builder -> builder
                            .sized(16.0f, 16.0f)
                            .clientTrackingRange(24)
                            .updateInterval(1)
                            .fireImmune()
                            .noSave());

    public static final DeferredHolder<EntityType<?>, EntityType<ExplosionMagicEntity>> EXPLOSION =
            ENTITIES.registerEntityType("explosion",
                    ExplosionMagicEntity::new, MobCategory.MISC,
                    builder -> builder
                            .sized(8.0f, 8.0f)
                            .clientTrackingRange(24)
                            .updateInterval(5)
                            .fireImmune()
                            .noSave());

    public static final DeferredHolder<EntityType<?>, EntityType<SpiegelCoreEntity>> SPIEGEL_CORE =
            ENTITIES.registerEntityType("spiegel_core",
                    SpiegelCoreEntity::new, MobCategory.MONSTER,
                    builder -> builder
                            .sized(1.0f, 1.9f)
                            .clientTrackingRange(12)
                            .updateInterval(2)
                            .fireImmune());

    public static final DeferredHolder<EntityType<?>, EntityType<MirrorCloneEntity>> MIRROR_CLONE =
            ENTITIES.registerEntityType("mirror_clone",
                    MirrorCloneEntity::new, MobCategory.MONSTER,
                    builder -> builder
                            .sized(0.6f, 1.8f)
                            .clientTrackingRange(10)
                            .updateInterval(2));

    public static final DeferredHolder<EntityType<?>, EntityType<FrierenEchoEntity>> FRIEREN_ECHO =
            ENTITIES.registerEntityType("frieren_echo",
                    FrierenEchoEntity::new, MobCategory.MONSTER,
                    builder -> builder
                            .sized(0.6f, 1.8f)
                            .clientTrackingRange(12)
                            .updateInterval(2)
                            .fireImmune());

    public static final DeferredHolder<EntityType<?>, EntityType<MirrorRefractionEntity>> MIRROR_REFRACTION =
            ENTITIES.registerEntityType("mirror_refraction",
                    MirrorRefractionEntity::new, MobCategory.MISC,
                    builder -> builder
                            .sized(2.4f, 2.4f)
                            .clientTrackingRange(10)
                            .updateInterval(1)
                            .fireImmune()
                            .noSave());

    private ModCinematicEntities() {}

    public static void register(IEventBus eventBus) {
        ENTITIES.register(eventBus);
        eventBus.addListener(ModCinematicEntities::onEntityAttributeCreation);
    }

    public static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(QUAL_BOSS.get(), QualBossEntity.prepareAttributes().build());
        event.put(SPIEGEL_CORE.get(), SpiegelCoreEntity.prepareAttributes().build());
        event.put(MIRROR_CLONE.get(), MirrorCloneEntity.prepareAttributes().build());
        event.put(FRIEREN_ECHO.get(), FrierenEchoEntity.prepareAttributes().build());
    }
}
