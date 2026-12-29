// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakPhotonBeamRenderer;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.client.renderer.QualSealingStoneRenderer;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicBlocks;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * ZoltraakCinematicClientEvents
 * Handles client-side entity renderer registration, dynamic camera kickback/shake,
 * and cinematic exposure flash overlays.
 */
public class ZoltraakCinematicClientEvents {

    private static int shakeDuration = 0;
    private static int maxShakeDuration = 0;
    private static float shakeIntensity = 0.0f;

    private static int flashDuration = 0;
    private static int maxFlashDuration = 0;
    private static float flashIntensity = 0.0f;
    private static int flashColorRgb = 0xFFFFFF;

    private static int barrageRumbleTicks = 0;
    private static int barrageImpactShakeTicks = 0;
    private static float barrageImpactShakeAmp = 0.0f;
    private static float barrageImpactShakePhase = 0.0f;
    private static int anticipationTremorTicks = 0;
    private static net.minecraft.client.CameraType originalCameraType = null;
    private static boolean forcedThirdPerson = false;
    private static int cameraRestoreDelay = 0;
    private static boolean gargantuaIncantationTriggered = false;
    private static boolean gargantuaIncantationActive = false;

    public static final net.minecraft.client.KeyMapping KEY_DEFENSE = new net.minecraft.client.KeyMapping(
            "key.zoltraak_cinematic.defense",
            com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
            com.mojang.blaze3d.platform.InputConstants.KEY_X,
            "key.categories.zoltraak_cinematic"
    );
    private static long lastDefensePressTime = 0;

    public static final net.minecraft.client.KeyMapping KEY_FLIGHT = new net.minecraft.client.KeyMapping(
            "key.zoltraak_cinematic.flight",
            com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
            com.mojang.blaze3d.platform.InputConstants.KEY_V,
            "key.categories.zoltraak_cinematic"
    );

    public static final net.minecraft.client.KeyMapping KEY_CONFIG = new net.minecraft.client.KeyMapping(
            "key.zoltraak_cinematic.config",
            com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
            // Backslash avoids colliding with Iris's default shader toggle keybind (K)
            com.mojang.blaze3d.platform.InputConstants.KEY_BACKSLASH,
            "key.categories.zoltraak_cinematic"
    );

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(ZoltraakCinematicClientEvents::onRegisterEntityRenderers);
        modEventBus.addListener(com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakCinematicShaders::onRegisterShaders);
        modEventBus.addListener(ZoltraakCinematicClientEvents::onRegisterKeyMappings);
        modEventBus.addListener(com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakScrollModelHandler::onRegisterAdditionalModels);
        modEventBus.addListener(
                net.neoforged.bus.api.EventPriority.LOW,
                com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakScrollModelHandler::onModifyBakingResult
        );

        // Register gameplay client events on the NeoForge Event Bus
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onRenderGui);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onClientTick);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onLevelUnload);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onClientLoggingIn);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onClientLoggingOut);
        NeoForge.EVENT_BUS.addListener(com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakBarrageArrayRenderer::renderArray);
        NeoForge.EVENT_BUS.addListener(com.frierenflight.zoltraakcinematic.client.renderer.ExplosionChargeRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(com.frierenflight.zoltraakcinematic.client.renderer.ExplosionMagicRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(com.frierenflight.zoltraakcinematic.client.renderer.GargantuaPreviewRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakRenderPass::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(com.frierenflight.zoltraakcinematic.client.renderer.GargantuaPostProcessor::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(com.frierenflight.zoltraakcinematic.client.renderer.ExplosionPostProcessor::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakImpactPostProcessor::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onEntityLeaveLevel);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onPlaySound);
        NeoForge.EVENT_BUS.addListener(
                net.neoforged.bus.api.EventPriority.HIGH,
                com.frierenflight.zoltraakcinematic.client.gui.ZoltraakTooltipRenderer::onRenderTooltipPre
        );
        NeoForge.EVENT_BUS.addListener(
                com.frierenflight.zoltraakcinematic.client.gui.ZoltraakHudRenderer::onRenderBossBar
        );

        // Register Single-Source-of-Truth Light Collector for external Light Bridge companion mods
        com.frierenflight.zoltraakcinematic.api.light.ZoltraakLightBridge.registerCollector(
                com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakClientLightCollector::collectForBridge
        );
        // Optional Zero-GC direct soft-depend hook into Arcane Light Bridge 1.1.0+ (ABI v2.0)
        com.frierenflight.zoltraakcinematic.client.compat.ZoltraakArcaneLightCompat.initIfPresent();
        // Track unsealing rituals every client tick regardless of camera frustum (zero-lag AFTER_SKY & off-screen pillar light)
        com.frierenflight.zoltraakcinematic.block.entity.QualSealingStoneBlockEntity.setClientUnsealTickHook(
                QualSealingStoneRenderer::trackActiveSeal
        );
    }

    public static void onPlaySound(net.neoforged.neoforge.client.event.sound.PlaySoundEvent event) {
        net.minecraft.client.resources.sounds.SoundInstance original = event.getSound();
        if (original == null) return;
        net.minecraft.resources.ResourceLocation loc = original.getLocation();
        if (loc != null && loc.getNamespace().equals(ZoltraakCinematicMod.MODID)) {
            float masterVol = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getModSoundVolume();
            if (masterVol <= 0.001f) {
                event.setSound(null);
                return;
            }
            if (Math.abs(masterVol - 1.0f) > 0.001f && !(original instanceof net.minecraft.client.resources.sounds.TickableSoundInstance)) {
                event.setSound(new net.minecraft.client.resources.sounds.SoundInstance() {
                    @Override
                    public net.minecraft.resources.ResourceLocation getLocation() {
                        return original.getLocation();
                    }

                    @Override
                    public net.minecraft.client.sounds.WeighedSoundEvents resolve(net.minecraft.client.sounds.SoundManager manager) {
                        return original.resolve(manager);
                    }

                    @Override
                    public net.minecraft.client.resources.sounds.Sound getSound() {
                        return original.getSound();
                    }

                    @Override
                    public net.minecraft.sounds.SoundSource getSource() {
                        return original.getSource();
                    }

                    @Override
                    public boolean isLooping() {
                        return original.isLooping();
                    }

                    @Override
                    public boolean isRelative() {
                        return original.isRelative();
                    }

                    @Override
                    public int getDelay() {
                        return original.getDelay();
                    }

                    @Override
                    public float getVolume() {
                        return original.getVolume() * masterVol;
                    }

                    @Override
                    public float getPitch() {
                        return original.getPitch();
                    }

                    @Override
                    public double getX() {
                        return original.getX();
                    }

                    @Override
                    public double getY() {
                        return original.getY();
                    }

                    @Override
                    public double getZ() {
                        return original.getZ();
                    }

                    @Override
                    public Attenuation getAttenuation() {
                        return original.getAttenuation();
                    }

                    @Override
                    public boolean canStartSilent() {
                        return original.canStartSilent();
                    }

                    @Override
                    public boolean canPlaySound() {
                        return original.canPlaySound();
                    }
                });
            }
        }
    }

    public static void onEntityJoinLevel(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            if (event.getEntity() instanceof com.frierenflight.zoltraakcinematic.entity.GargantuaEntity g) {
                com.frierenflight.zoltraakcinematic.client.renderer.GargantuaPostProcessor.registerClientInstance(g);
            } else if (event.getEntity() instanceof com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity exp) {
                com.frierenflight.zoltraakcinematic.client.renderer.ExplosionMagicRenderer.registerClientInstance(exp);
            }
        }
    }

    public static void onEntityLeaveLevel(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            if (event.getEntity() instanceof com.frierenflight.zoltraakcinematic.entity.GargantuaEntity g) {
                com.frierenflight.zoltraakcinematic.client.renderer.GargantuaPostProcessor.unregisterClientInstance(g);
            } else if (event.getEntity() instanceof com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity exp) {
                com.frierenflight.zoltraakcinematic.client.renderer.ExplosionMagicRenderer.unregisterClientInstance(exp);
            }
        }
    }

    public static void onRegisterKeyMappings(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event) {
        event.register(KEY_DEFENSE);
        event.register(KEY_FLIGHT);
        event.register(KEY_CONFIG);
    }

    public static void onClientLoggingIn(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) {
        if (Minecraft.getInstance().isLocalServer()) {
            com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.clearSyncedSnapshot();
        }
    }

    public static void onClientLoggingOut(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.clearSyncedSnapshot();
        com.frierenflight.zoltraakcinematic.client.gui.ZoltraakHudRenderer.resetState();
    }

    public static void onLevelUnload(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            shakeDuration = 0;
            maxShakeDuration = 0;
            shakeIntensity = 0.0f;
            flashDuration = 0;
            flashIntensity = 0.0f;
            flashColorRgb = 0xFFFFFF;
            barrageRumbleTicks = 0;
            barrageImpactShakeTicks = 0;
            barrageImpactShakeAmp = 0.0f;
            barrageImpactShakePhase = 0.0f;
            anticipationTremorTicks = 0;
            if (forcedThirdPerson && originalCameraType != null) {
                Minecraft.getInstance().options.setCameraType(originalCameraType);
                originalCameraType = null;
            }
            forcedThirdPerson = false;
            cameraRestoreDelay = 0;
            gargantuaIncantationTriggered = false;
            gargantuaIncantationActive = false;
            com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController.reset();
            com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaScreenFx.resetState();
            com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaCasterPose.resetState();
            com.frierenflight.zoltraakcinematic.client.renderer.GargantuaPostProcessor.release();
            com.frierenflight.zoltraakcinematic.client.renderer.ExplosionPostProcessor.release();
            com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakImpactPostProcessor.release();
            com.frierenflight.zoltraakcinematic.client.renderer.GargantuaPreviewRenderer.resetState();
            com.frierenflight.zoltraakcinematic.client.renderer.ExplosionChargeRenderer.resetState();
            com.frierenflight.zoltraakcinematic.client.renderer.ExplosionMagicRenderer.resetState();
            com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakBarrageArrayRenderer.resetState();
            com.frierenflight.zoltraakcinematic.client.renderer.QualSealingStoneRenderer.resetState();
            com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakRenderPass.begin();
            com.frierenflight.zoltraakcinematic.client.gui.ZoltraakHudRenderer.resetState();
        }
    }

    @SubscribeEvent
    public static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModCinematicEntities.ZOLTRAAK_BEAM.get(), ZoltraakPhotonBeamRenderer::new);
        event.registerEntityRenderer(ModCinematicEntities.ZOLTRAAK_BARRAGE_PROJECTILE.get(), com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakBarrageProjectileRenderer::new);
        event.registerEntityRenderer(ModCinematicEntities.DEFENSE_BARRIER.get(), com.frierenflight.zoltraakcinematic.client.renderer.DefenseBarrierRenderer::new);
        event.registerEntityRenderer(ModCinematicEntities.QUAL_BOSS.get(), com.frierenflight.zoltraakcinematic.client.renderer.QualBossRenderer::new);
        event.registerEntityRenderer(ModCinematicEntities.GARGANTUA.get(), com.frierenflight.zoltraakcinematic.client.renderer.GargantuaRenderer::new);
        event.registerEntityRenderer(ModCinematicEntities.EXPLOSION.get(), com.frierenflight.zoltraakcinematic.client.renderer.ExplosionMagicRenderer::new);
        event.registerEntityRenderer(ModCinematicEntities.SPIEGEL_CORE.get(), com.frierenflight.zoltraakcinematic.client.renderer.SpiegelCoreRenderer::new);
        event.registerEntityRenderer(ModCinematicEntities.MIRROR_CLONE.get(), com.frierenflight.zoltraakcinematic.client.renderer.MirrorHumanoidRenderer::new);
        event.registerEntityRenderer(ModCinematicEntities.FRIEREN_ECHO.get(), com.frierenflight.zoltraakcinematic.client.renderer.MirrorHumanoidRenderer::new);
        event.registerEntityRenderer(ModCinematicEntities.MIRROR_REFRACTION.get(), com.frierenflight.zoltraakcinematic.client.renderer.MirrorRefractionRenderer::new);
        event.registerBlockEntityRenderer(ModCinematicBlocks.QUAL_SEALING_STONE_BE.get(), QualSealingStoneRenderer::new);
    }

    /**
     * Triggers cinematic screen kickback and flash when Zoltraak discharges (Tick 8).
     */
    public static void triggerFireShock(Entity beam, Vec3 beamPos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        double dist = mc.player.position().distanceTo(beamPos);
        boolean isCaster = (beam instanceof ZoltraakCinematicBeamEntity b)
                && (b.getOwner() == mc.player || b.casterId() == mc.player.getId());

        boolean shakeEnabled = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isCameraShakeEnabled();
        float shakeMult = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getShakeStrength();

        if (isCaster) {
            triggerCameraShake(6, 1.0f * shakeMult);
            boolean firstPersonHud = mc.options.getCameraType().isFirstPerson()
                    && !com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController.isPlaying();
            boolean didImpact = (beam instanceof ZoltraakCinematicBeamEntity zBeam) && zBeam.impact();
            if (firstPersonHud && !didImpact) {
                // Crisp subtle muzzle pulse for mid-air shots; omit on direct hits so the 2-frame B&W Sakuga Impact Frame stays razor-sharp
                triggerFlash(2, 0.28f);
            }
        } else if (dist < 32.0) {
            float factor = (float) (1.0 - dist / 32.0);
            triggerCameraShake((int) (4 * factor), 0.65f * factor * shakeMult);
        }
    }

    /**
     * Triggers concussive camera thump and 2-frame B&W Sakuga Impact Frame when a Zoltraak beam detonates on impact.
     */
    public static void triggerImpactShock(ZoltraakCinematicBeamEntity beam, Vec3 impactPos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        boolean isCaster = (beam.getOwner() == mc.player || beam.casterId() == mc.player.getId());
        com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakImpactPostProcessor.trigger(
                impactPos, beam.black(), beam.scale(), isCaster
        );

        if (!com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isCameraShakeEnabled()) return;

        boolean isLarge = beam.mode() == com.frierenflight.zoltraakcinematic.entity.ZoltraakMode.LARGE;
        double playerDist = mc.player.position().distanceTo(impactPos);
        double camDist = (mc.gameRenderer != null && mc.gameRenderer.getMainCamera() != null)
                ? mc.gameRenderer.getMainCamera().getPosition().distanceTo(impactPos)
                : playerDist;
        double dist = Math.min(playerDist, camDist);
        double maxDist = 48.0 * beam.scale();
        if (dist < maxDist || (isCaster && isLarge)) {
            float shakeMult = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getShakeStrength();
            float factor = dist < maxDist ? (float) Math.pow(1.0 - dist / maxDist, 1.35) : 0.0f;
            if (isCaster && isLarge) {
                factor = Math.max(0.55F, factor);
            }
            int shakeTicks = isLarge ? Math.max(6, (int) (14 * factor)) : Math.max(3, (int) (7 * factor));
            float shakeAmp = (isLarge ? 1.38F : 0.92F) * factor * shakeMult;
            triggerCameraShake(shakeTicks, shakeAmp);
        }
    }

    public static void triggerCameraShake(int duration, float intensity) {
        if (!com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isCameraShakeEnabled()) return;
        int d = Math.max(1, duration);
        if (shakeDuration <= 0 || d >= shakeDuration) {
            shakeDuration = d;
            maxShakeDuration = d;
        }
        shakeIntensity = Math.max(shakeIntensity, intensity);
    }

    /**
     * Triggers continuous subtle firing micro-rumble during rapid barrage fire.
     */
    public static void triggerBarrageMicroRumble() {
        if (!com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isCameraShakeEnabled()) return;
        barrageRumbleTicks = Math.max(barrageRumbleTicks, 3);
    }

    /**
     * Triggers a sharp 2-tick high-frequency (55-85 Hz) staccato micro camera shake each time a
     * rapid barrage bolt strikes a target, conveying relentless anime impact pressure.
     */
    public static void triggerBarrageImpactMicroShake(Vec3 hitPos, boolean isCaster) {
        if (!com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isCameraShakeEnabled()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || hitPos == null) return;
        double playerDist = mc.player.position().distanceTo(hitPos);
        double camDist = (mc.gameRenderer != null && mc.gameRenderer.getMainCamera() != null)
                ? mc.gameRenderer.getMainCamera().getPosition().distanceTo(hitPos)
                : playerDist;
        double dist = Math.min(playerDist, camDist);
        if (dist >= 36.0 && !isCaster) return;
        float distFactor = dist < 36.0 ? (float) Math.pow(1.0 - dist / 36.0, 1.15) : 0.0f;
        if (isCaster) {
            distFactor = Math.max(0.38f, distFactor);
        }
        barrageImpactShakeTicks = 2;
        barrageImpactShakeAmp = Math.min(0.42f, Math.max(barrageImpactShakeAmp * 0.65f, 0.30f * distFactor));
        barrageImpactShakePhase = (barrageImpactShakePhase + 1.91f) % 62.83185f;
    }

    /**
     * Triggers subtle 2-3 px breath-holding mana compression tremor during Zoltraak Phase 2 Anticipation.
     */
    public static void triggerAnticipationMicroShake() {
        if (!com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isCameraShakeEnabled()) return;
        anticipationTremorTicks = Math.max(anticipationTremorTicks, 2);
    }

    /**
     * Applies high-speed camera kickback & harmonic screen vibration during spell release,
     * and subtle aerodynamic banking roll during flight.
     */
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        boolean shakeEnabled = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isCameraShakeEnabled();
        float shakeMult = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getShakeStrength();

        if (shakeEnabled && shakeDuration > 0 && maxShakeDuration > 0) {
            float partial = (float) event.getPartialTick();
            float t = Math.max(0.0f, (maxShakeDuration - shakeDuration) + partial);
            float progress = net.minecraft.util.Mth.clamp((shakeDuration - partial) / (float) maxShakeDuration, 0.0f, 1.0f) * shakeIntensity;

            // Sharp upward kick from immense spell recoil, decaying cleanly
            float pitchKick = -2.8f * (float) Math.exp(-t * 0.65) * shakeIntensity;

            // Multi-frequency harmonic jitter for cinematic impact feel
            float pitchJitter = (float) Math.sin(t * 26.0) * 0.95f * progress;
            float yawJitter   = (float) Math.cos(t * 21.0) * 0.75f * progress;
            float rollJitter  = (float) Math.sin(t * 16.0) * 1.35f * progress;

            event.setPitch(event.getPitch() + pitchKick + pitchJitter);
            event.setYaw(event.getYaw() + yawJitter);
            event.setRoll(event.getRoll() + rollJitter);
        }

        if (shakeEnabled && barrageRumbleTicks > 0) {
            float rumbleTime = (float) event.getPartialTick() + (3 - barrageRumbleTicks);
            float rumblePitch = (float) Math.sin(rumbleTime * 34.0) * 0.09f * shakeMult;
            float rumbleYaw   = (float) Math.cos(rumbleTime * 28.0) * 0.07f * shakeMult;
            float rumbleRoll  = (float) Math.sin(rumbleTime * 22.0) * 0.05f * shakeMult;

            event.setPitch(event.getPitch() + rumblePitch);
            event.setYaw(event.getYaw() + rumbleYaw);
            event.setRoll(event.getRoll() + rumbleRoll);
        }

        if (shakeEnabled && barrageImpactShakeTicks > 0 && barrageImpactShakeAmp > 0.002f) {
            float partial = (float) event.getPartialTick();
            float env = net.minecraft.util.Mth.clamp((barrageImpactShakeTicks - partial) / 2.0f, 0.0f, 1.0f);
            float amp = barrageImpactShakeAmp * env * env * shakeMult;
            float tSec = (float) (System.nanoTime() % 100000000000L) / 1.0E9f;
            float ph = barrageImpactShakePhase;
            float staccatoPitch = (float) Math.sin(tSec * 390.0 + ph) * 1.05f * amp;
            float staccatoYaw   = (float) Math.cos(tSec * 465.0 + ph * 1.3) * 0.85f * amp;
            float staccatoRoll  = (float) Math.sin(tSec * 345.0 - ph * 0.7) * 0.72f * amp;

            event.setPitch(event.getPitch() + staccatoPitch);
            event.setYaw(event.getYaw() + staccatoYaw);
            event.setRoll(event.getRoll() + staccatoRoll);
        }

        if (shakeEnabled && anticipationTremorTicks > 0) {
            float tSec = (float) (System.nanoTime() % 100000000000L) / 1.0E9f;
            float microPitch = (float) Math.sin(tSec * 72.0) * 0.14f * shakeMult;
            float microYaw   = (float) Math.cos(tSec * 64.0) * 0.12f * shakeMult;
            event.setPitch(event.getPitch() + microPitch);
            event.setYaw(event.getYaw() + microYaw);
        }

        // Flight camera tilt (skip during detached cutscene takeover so player yaw doesn't skew cutscene roll)
        if (!com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController.isPlaying()
                && com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isFlightTiltEnabled()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.hasEffect(com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects.FLIGHT) && mc.player.getAbilities().flying) {
                float yRotDelta = mc.player.getYRot() - mc.player.yRotO;
                while (yRotDelta < -180.0f) yRotDelta += 360.0f;
                while (yRotDelta >= 180.0f) yRotDelta -= 360.0f;
                float targetRoll = net.minecraft.util.Mth.clamp(-yRotDelta * 0.45f, -6.5f, 6.5f);
                event.setRoll(event.getRoll() + targetRoll);
            }
        }
    }

    public static void triggerFlash(int duration, float intensity) {
        triggerFlash(duration, intensity, 0xFFFFFF);
    }

    public static void triggerFlash(int duration, float intensity, int rgb) {
        if (!com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isScreenFlashEnabled()) return;
        flashDuration = duration;
        maxFlashDuration = duration;
        flashIntensity = intensity * com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getFlashStrength();
        flashColorRgb = rgb & 0xFFFFFF;
    }

    public static void triggerExplosionDetonation(com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity exp) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        Vec3 targetPos = exp.getTargetPos();
        double dist = mc.player.position().distanceTo(targetPos);
        double maxDist = Math.max(72.0, exp.getRadius() * 4.0);
        if (dist >= maxDist) return;

        float factor = (float) Math.pow(1.0 - dist / maxDist, 1.2);
        if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isCameraShakeEnabled()) {
            float shakeMult = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.getShakeStrength();
            triggerCameraShake(Math.max(12, (int) (32 * factor)), 2.65F * factor * shakeMult);
        }

        // Subtle golden HUD flash accent; primary Nakamura impact frames & god rays render in ExplosionPostProcessor
        float flashScale = mc.options.getCameraType().isFirstPerson() ? 0.34F : 0.22F;
        triggerFlash(6, flashScale * factor, 0xFFE8A0);
    }

    /**
     * Renders a brief high-exposure blinding flash and chromatic edge fringe in First-Person.
     */
    public static void onRenderGui(RenderGuiEvent.Post event) {
        // 16-bit Pixel-Art Flight Magic Status Bar HUD (renders below blinding spell flashes)
        com.frierenflight.zoltraakcinematic.client.gui.ZoltraakHudRenderer.onRenderFlightHud(event);

        if (flashDuration > 0 && maxFlashDuration > 0) {
            float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            float progress = Math.max(0.0f, (float) flashDuration - partial) / (float) maxFlashDuration * flashIntensity;
            int alpha = (int) (net.minecraft.util.Mth.clamp(progress, 0.0f, 1.0f) * 230.0f);
            if (alpha > 0) {
                int w = event.getGuiGraphics().guiWidth();
                int h = event.getGuiGraphics().guiHeight();

                // High-exposure blinding flash overlay (supports warm gold for Explosion or pure white)
                int flashColor = (alpha << 24) | (flashColorRgb & 0xFFFFFF);
                event.getGuiGraphics().fill(0, 0, w, h, flashColor);

                // Screen edge color fringe (cyan left, violet right)
                if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig.isColorFringeEnabled()) {
                    int borderAlpha = (int) (progress * 90.0f);
                    if (borderAlpha > 0) {
                        int cyanEdge = (borderAlpha << 24) | 0x00E5FF;
                        int violetEdge = (borderAlpha << 24) | 0xC040FF;
                        event.getGuiGraphics().fill(0, 0, 8, h, cyanEdge);
                        event.getGuiGraphics().fill(w - 8, 0, w, h, violetEdge);
                    }
                }
            }
        }

        // Gargantua cinematic screen effects (Supernova flash & Act 3 Implosion darkness)
        com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaScreenFx.renderGui(event);
    }

    /**
     * Decays active camera shake and flash timers every client tick and observes entities for discharge VFX.
     */
    public static void onClientTick(ClientTickEvent.Post event) {
        if (shakeDuration > 0) {
            shakeDuration--;
            if (shakeDuration == 0) {
                shakeIntensity = 0.0f;
                maxShakeDuration = 0;
            }
        }
        if (flashDuration > 0) {
            flashDuration--;
            if (flashDuration == 0) {
                flashIntensity = 0.0f;
                maxFlashDuration = 0;
            }
        }
        if (barrageRumbleTicks > 0) {
            barrageRumbleTicks--;
        }
        if (barrageImpactShakeTicks > 0) {
            barrageImpactShakeTicks--;
            if (barrageImpactShakeTicks == 0) {
                barrageImpactShakeAmp = 0.0f;
            }
        }
        if (anticipationTremorTicks > 0) {
            anticipationTremorTicks--;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && !mc.isPaused()) {
            // Tick Gargantua cinematic screen overlays & acoustic events
            com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaScreenFx.clientTick(mc);
            com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaCasterPose.clientTick(mc);
            com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController.tick();

            // Gargantua Incantation Cutscene (Act 0: Close-up & Dutch tilt) & Explosion Peak Micro-Tremor
            boolean castingGargantuaNow = false;
            if (mc.player != null && io.redspace.ironsspellbooks.player.ClientMagicData.isCasting()) {
                String spellId = io.redspace.ironsspellbooks.player.ClientMagicData.getCastingSpellId();
                if (spellId != null && spellId.contains("gargantua")) {
                    castingGargantuaNow = true;
                    if (!gargantuaIncantationTriggered
                            && !com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController.isPlaying()) {
                        com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaCutscenes.playIncantation(mc.player, 80);
                        gargantuaIncantationTriggered = true;
                        gargantuaIncantationActive = true;
                    }
                } else if (spellId != null && (spellId.equals("zoltraak_cinematic:explosion") || spellId.endsWith(":explosion"))) {
                    if (io.redspace.ironsspellbooks.player.ClientMagicData.getCastCompletionPercent() > 0.78F) {
                        triggerBarrageMicroRumble();
                    }
                }
            }
            if (!castingGargantuaNow) {
                if (gargantuaIncantationActive
                        && com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController.activePriority() == 10) {
                    com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController.cancelActive();
                    cameraRestoreDelay = 0;
                }
                gargantuaIncantationTriggered = false;
                gargantuaIncantationActive = false;
            }

            // Allow skipping full third-person cinematic cutscenes by pressing Jump (Spacebar),
            // while never swallowing Spacebar jumps/flight during gameplay OVER_SHOULDER framing (Single/Barrage).
            if (com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController.requiresThirdPersonCamera() && mc.options.keyJump.consumeClick()) {
                com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController.cancelActive();
                gargantuaIncantationActive = false;
                cameraRestoreDelay = 0;
            }

            if (mc.screen == null && mc.player != null) {
                while (KEY_CONFIG.consumeClick()) {
                    mc.setScreen(new com.frierenflight.zoltraakcinematic.client.gui.ZoltraakConfigScreen(null));
                }

                while (KEY_DEFENSE.consumeClick()) {
                    long now = System.currentTimeMillis();
                    long elapsed = now - lastDefensePressTime;

                    int mode;
                    if (mc.player.isCrouching()) {
                        // Sneak + X -> Instant 360-degree Dome shortcut!
                        mode = com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity.MODE_DOME;
                        lastDefensePressTime = 0;
                    } else if (elapsed <= 350) {
                        // Double tap X -> 360-degree Geodesic Honeycomb Dome!
                        mode = com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity.MODE_DOME;
                        lastDefensePressTime = 0;
                    } else {
                        // Single tap X -> Flat 19-cell Honeycomb Shield in front!
                        mode = com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity.MODE_DIRECTIONAL;
                        lastDefensePressTime = now;
                    }

                    com.frierenflight.zoltraakcinematic.platform.Services.PLATFORM.sendDefenseCastToServer(mode);
                }

                while (KEY_FLIGHT.consumeClick()) {
                    com.frierenflight.zoltraakcinematic.platform.Services.PLATFORM.sendFlightToggleToServer();
                }

                // Seamless zero-latency client flight re-engagement when airborne (respects autoFlyInAir & mounts/elytra/ladders)
                if (com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.isAutoFlyInAir()
                        && mc.player.hasEffect(com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects.FLIGHT)) {
                    if (!mc.player.onGround()
                            && !mc.player.isInWater()
                            && !mc.player.isInLava()
                            && !mc.player.isPassenger()
                            && !mc.player.isFallFlying()
                            && !mc.player.onClimbable()
                            && !mc.player.getAbilities().flying) {
                        mc.player.getAbilities().flying = true;
                    }
                }
            }

            // Continuous Smooth OVER_SHOULDER Camera Glide for Barrage Casting (via Camera.detached, zero F5 snap!)
            boolean isBarrageCasting = false;
            if (mc.player != null && io.redspace.ironsspellbooks.player.ClientMagicData.isCasting()) {
                String spellId = io.redspace.ironsspellbooks.player.ClientMagicData.getCastingSpellId();
                if (spellId != null && (spellId.endsWith("zoltraak_barrage") || spellId.endsWith("corrupted_barrage"))) {
                    isBarrageCasting = true;
                }
            }
            com.frierenflight.zoltraakcinematic.client.cinematic.ZoltraakCutscenes.updateBarrageOverShoulder(mc.player, isBarrageCasting);

            boolean isThirdPersonCutscene = com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController.requiresThirdPersonCamera();
            if (isThirdPersonCutscene) {
                if (!forcedThirdPerson) {
                    originalCameraType = mc.options.getCameraType();
                    // Force cinematic third-person back view ONLY for full-takeover orbit cutscenes
                    // (Single & Barrage OVER_SHOULDER glide directly from 1st-person eye via Camera.detached without a 4m jump)
                    if (originalCameraType.isFirstPerson()) {
                        mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                    }
                    forcedThirdPerson = true;
                }
                cameraRestoreDelay = 0;
            } else {
                if (forcedThirdPerson) {
                    if (cameraRestoreDelay > 0) {
                        cameraRestoreDelay--;
                    } else {
                        if (originalCameraType != null) {
                            mc.options.setCameraType(originalCameraType);
                            originalCameraType = null;
                        }
                        forcedThirdPerson = false;
                    }
                }
            }

            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof ZoltraakCinematicBeamEntity beam && !beam.isRemoved()) {
                    // Phase 2 Anticipation camera micro-tremor for local caster across the final 0.35s before snap
                    int fireTick = beam.chargeTicks();
                    if (!beam.fired()
                            && mc.player != null
                            && beam.casterId() == mc.player.getId()
                            && (beam.mode() == com.frierenflight.zoltraakcinematic.entity.ZoltraakMode.SINGLE
                                || beam.mode() == com.frierenflight.zoltraakcinematic.entity.ZoltraakMode.LARGE)
                            && com.frierenflight.zoltraakcinematic.logic.SpellMath.animeAnticipationTremor(beam.rawAge(0.0f), (float) fireTick) > 0.05F) {
                        triggerAnticipationMicroShake();
                    }
                    int fireWindowEnd = fireTick + Math.min(8, Math.max(2, beam.mode().pulse));
                    if (beam.fired()
                            && beam.tickCount <= fireWindowEnd
                            && beam.markClientFireShockTriggered()) {
                        triggerFireShock(beam, beam.visualOrigin(1.0f));
                    }
                    boolean impactReached = beam.mode() == com.frierenflight.zoltraakcinematic.entity.ZoltraakMode.LARGE
                            ? beam.rawAge(1.0f) >= beam.largeImpactTime()
                            : beam.age(1.0f) >= beam.impactAge();
                    if (beam.fired()
                            && beam.impact()
                            && impactReached
                            && beam.markClientImpactShockTriggered()) {
                        triggerImpactShock(beam, beam.end());
                    }
                } else if (entity instanceof com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity proj && !proj.isRemoved()) {
                    if (proj.markClientEffectsTriggered()) {
                        Entity shooter = proj.getOwner();
                        if (shooter instanceof net.minecraft.world.entity.LivingEntity living) {
                            com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakBarrageArrayRenderer.onCircleFired(living, proj.getCircleIndex());
                        }
                        if (shooter == mc.player) {
                            triggerBarrageMicroRumble();
                        }
                    }
                    if (proj.impact() && proj.markClientImpactShakeTriggered()) {
                        boolean isCaster = mc.player != null && (proj.getOwner() == mc.player || proj.casterId() == mc.player.getId());
                        triggerBarrageImpactMicroShake(proj.end(), isCaster);
                    }
                } else if (entity instanceof com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity exp && !exp.isRemoved()) {
                    float scale = exp.getTimeScale();
                    int detonateTick = exp.getDetonateTick();
                    if (!exp.clientDetonated && exp.tickCount >= Math.round(18.0F * scale) && exp.tickCount < detonateTick) {
                        if (mc.player.position().distanceToSqr(exp.getTargetPos()) < 96.0 * 96.0) {
                            triggerBarrageMicroRumble();
                        }
                    }
                    if (!exp.clientDetonated && exp.tickCount >= detonateTick) {
                        exp.clientDetonated = true;
                        triggerExplosionDetonation(exp);
                    }
                }
            }
            com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakBarrageArrayRenderer.clientTick();
            com.frierenflight.zoltraakcinematic.client.renderer.GargantuaPreviewRenderer.clientTick();
            com.frierenflight.zoltraakcinematic.client.renderer.ExplosionChargeRenderer.clientTick();
        } else if (mc.level == null) {
            com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakBarrageArrayRenderer.resetState();
            com.frierenflight.zoltraakcinematic.client.renderer.GargantuaPreviewRenderer.resetState();
            com.frierenflight.zoltraakcinematic.client.renderer.ExplosionChargeRenderer.resetState();
        }
    }
}
