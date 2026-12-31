// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.registry;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCinematicEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ZoltraakCinematicMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<ZoltraakCinematicBeamEntity>> ZOLTRAAK_BEAM =
            ENTITIES.register("zoltraak_beam", () -> EntityType.Builder.<ZoltraakCinematicBeamEntity>of(
                            ZoltraakCinematicBeamEntity::new, MobCategory.MISC)
                    .sized(1.2f, 1.2f)
                    .clientTrackingRange(32)
                    .updateInterval(2)
                    .fireImmune()
                    .build(ZoltraakCinematicMod.MODID + ":zoltraak_beam"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity>> ZOLTRAAK_CHARGE_CIRCLE =
            ENTITIES.register("zoltraak_charge_circle", () -> EntityType.Builder.<com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity>of(
                            com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity::new, MobCategory.MISC)
                    .sized(1.5f, 1.5f)
                    .clientTrackingRange(16)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build(ZoltraakCinematicMod.MODID + ":zoltraak_charge_circle"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity>> ZOLTRAAK_BARRAGE_PROJECTILE =
            ENTITIES.register("zoltraak_barrage_projectile", () -> EntityType.Builder.<com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity>of(
                            com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .fireImmune()
                    .build(ZoltraakCinematicMod.MODID + ":zoltraak_barrage_projectile"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity>> DEFENSE_BARRIER =
            ENTITIES.register("defense_barrier", () -> EntityType.Builder.<com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity>of(
                            com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity::new, MobCategory.MISC)
                    .sized(3.0f, 3.0f)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .fireImmune()
                    .build(ZoltraakCinematicMod.MODID + ":defense_barrier"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity>> QUAL_BOSS =
            ENTITIES.register("qual_boss", () -> EntityType.Builder.<com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity>of(
                            com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity::new, MobCategory.MONSTER)
                    .sized(1.0f, 2.8f)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .fireImmune()
                    .build(ZoltraakCinematicMod.MODID + ":qual_boss"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.frierenflight.zoltraakcinematic.entity.GargantuaEntity>> GARGANTUA =
            ENTITIES.register("gargantua", () -> EntityType.Builder.<com.frierenflight.zoltraakcinematic.entity.GargantuaEntity>of(
                            com.frierenflight.zoltraakcinematic.entity.GargantuaEntity::new, MobCategory.MISC)
                    .sized(16.0f, 16.0f)
                    .clientTrackingRange(24)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build(ZoltraakCinematicMod.MODID + ":gargantua"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity>> EXPLOSION =
            ENTITIES.register("explosion", () -> EntityType.Builder.<com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity>of(
                            com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity::new, MobCategory.MISC)
                    .sized(8.0f, 8.0f)
                    .clientTrackingRange(24)
                    .updateInterval(5)
                    .fireImmune()
                    .noSave()
                    .build(ZoltraakCinematicMod.MODID + ":explosion"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity>> SPIEGEL_CORE =
            ENTITIES.register("spiegel_core", () -> EntityType.Builder.<com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity>of(
                            com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity::new, MobCategory.MONSTER)
                    .sized(1.0f, 1.9f)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .fireImmune()
                    .build(ZoltraakCinematicMod.MODID + ":spiegel_core"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorCloneEntity>> MIRROR_CLONE =
            ENTITIES.register("mirror_clone", () -> EntityType.Builder.<com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorCloneEntity>of(
                            com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorCloneEntity::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.8f)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build(ZoltraakCinematicMod.MODID + ":mirror_clone"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.frierenflight.zoltraakcinematic.entity.spiegel.FrierenEchoEntity>> FRIEREN_ECHO =
            ENTITIES.register("frieren_echo", () -> EntityType.Builder.<com.frierenflight.zoltraakcinematic.entity.spiegel.FrierenEchoEntity>of(
                            com.frierenflight.zoltraakcinematic.entity.spiegel.FrierenEchoEntity::new, MobCategory.MONSTER)
                    .sized(0.6f, 1.8f)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .fireImmune()
                    .build(ZoltraakCinematicMod.MODID + ":frieren_echo"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity>> MIRROR_REFRACTION =
            ENTITIES.register("mirror_refraction", () -> EntityType.Builder.<com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity>of(
                            com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorRefractionEntity::new, MobCategory.MISC)
                    .sized(2.4f, 2.4f)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune()
                    .noSave()
                    .build(ZoltraakCinematicMod.MODID + ":mirror_refraction"));

    public static void register(IEventBus eventBus) {
        ENTITIES.register(eventBus);
        eventBus.addListener(ModCinematicEntities::onEntityAttributeCreation);
    }

    public static void onEntityAttributeCreation(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(QUAL_BOSS.get(), com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity.prepareAttributes().build());
        event.put(SPIEGEL_CORE.get(), com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity.prepareAttributes().build());
        event.put(MIRROR_CLONE.get(), com.frierenflight.zoltraakcinematic.entity.spiegel.MirrorCloneEntity.prepareAttributes().build());
        event.put(FRIEREN_ECHO.get(), com.frierenflight.zoltraakcinematic.entity.spiegel.FrierenEchoEntity.prepareAttributes().build());
    }
}
