// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.arcane.data.ArcanePlayerData;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaCasterPose;
import com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaCutscenes;
import com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaScreenFx;
import com.frierenflight.zoltraakcinematic.client.gui.ZoltraakConfigScreen;
import com.frierenflight.zoltraakcinematic.client.gui.ZoltraakHudRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ExplosionChargeRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ExplosionMagicRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.GargantuaPreviewRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.MirrorCloneSkinResolver;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakBarrageArrayRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakChargeCircleRenderer;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakImpactFx;
import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakImpactPostProcessor;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.DefenseBarrierEntity;
import com.frierenflight.zoltraakcinematic.entity.ExplosionMagicEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakBarrageProjectileEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakChargeCircleEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.entity.boss.QualBossEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.FrierenEchoEntity;
import com.frierenflight.zoltraakcinematic.entity.spiegel.SpiegelCoreEntity;
import com.frierenflight.zoltraakcinematic.logic.SpellMath;
import com.frierenflight.zoltraakcinematic.network.ArcaneCastActionPayload;
import com.frierenflight.zoltraakcinematic.network.ZoltraakChargeActionPayload;
import com.frierenflight.zoltraakcinematic.platform.Services;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicAttachments;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicDataComponents;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicMobEffects;
import com.frierenflight.zoltraakcinematic.spell.GargantuaSpell;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.Nullable;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * MC 26.4 SDL Input, Keybinds ({@link KeyMapping.Category}), Sound Volume Scaling,
 * Camera Recoil / Flight Banking, Entity Tracking, and Client Tick Lifecycle Controller.
 *
 * <p>Uses strictly Mojang SDL {@link InputConstants} (zero legacy native keycode imports) and Standalone
 * {@link ArcanePlayerData} (zero Iron's Spells imports).</p>
 */
public final class ZoltraakCinematicClientEvents {

    public static final KeyMapping.Category KEY_CATEGORY =
            new KeyMapping.Category(ZoltraakCinematicMod.id("keybinds"));

    public static final KeyMapping KEY_DEFENSE = new KeyMapping(
            "key.zoltraak_cinematic.defense",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_X,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_FLIGHT = new KeyMapping(
            "key.zoltraak_cinematic.flight",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_V,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_CONFIG = new KeyMapping(
            "key.zoltraak_cinematic.config",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_BACKSLASH,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_CAST_SPELL = new KeyMapping(
            "key.zoltraak_cinematic.cast_spell",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_R,
            KEY_CATEGORY
    );

    public static final KeyMapping KEY_CYCLE_SPELL = new KeyMapping(
            "key.zoltraak_cinematic.cycle_spell",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_C,
            KEY_CATEGORY
    );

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

    @Nullable
    private static CameraType originalCameraType = null;
    private static boolean forcedThirdPerson = false;
    private static int cameraRestoreDelay = 0;

    private static boolean gargantuaIncantationTriggered = false;
    private static boolean gargantuaIncantationActive = false;
    private static int chargeHeartbeatCounter = 0;
    private static int chargeReleaseSentEntityId = -1;
    private static long lastDefensePressTime = 0L;
    private static boolean cycleWheelUsedWhileHeld = false;

    private static final Map<Integer, ZoltraakChargeCircleEntity> ACTIVE_CHARGE_CIRCLES = new LinkedHashMap<>();
    private static final Map<Integer, QualBossEntity> ACTIVE_QUAL_BOSSES = new LinkedHashMap<>();
    private static final Map<Integer, FrierenEchoEntity> ACTIVE_FRIEREN_ECHOES = new LinkedHashMap<>();
    private static final Map<Integer, SpiegelCoreEntity> ACTIVE_SPIEGEL_CORES = new LinkedHashMap<>();

    private ZoltraakCinematicClientEvents() {}

    /** Registers all SDL KeyMappings and custom KeyMapping.Category on the Mod Event Bus. */
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(KEY_CATEGORY);
        event.register(KEY_DEFENSE);
        event.register(KEY_FLIGHT);
        event.register(KEY_CONFIG);
        event.register(KEY_CAST_SPELL);
        event.register(KEY_CYCLE_SPELL);
    }

    /** Registers gameplay client event handlers on the NeoForge Game Event Bus. */
    public static void registerGameBusListeners() {
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onClientTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ZoltraakCinematicClientEvents::onInteractionKeyMapping);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ZoltraakCinematicClientEvents::onMouseScrolling);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onEntityLeaveLevel);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onPlaySound);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onClientLoggingIn);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onClientLoggingOut);
        NeoForge.EVENT_BUS.addListener(ZoltraakCinematicClientEvents::onLevelUnload);
    }

    // -------------------------------------------------------------------------
    // Screen Flash & Camera Shake Triggers (consumed by ZoltraakHudRenderer / ViewportEvent)
    // -------------------------------------------------------------------------

    public static float computeScreenFlashProgress(float partialTick) {
        if (flashDuration <= 0 || maxFlashDuration <= 0) {
            return 0.0f;
        }
        float remaining = Math.max(0.0f, (float) flashDuration - Math.clamp(partialTick, 0.0f, 1.0f));
        return Math.clamp((remaining / (float) maxFlashDuration) * flashIntensity, 0.0f, 1.0f);
    }

    public static int getScreenFlashColorRgb() {
        return flashColorRgb;
    }

    public static void triggerFlash(int duration, float intensity) {
        triggerFlash(duration, intensity, 0xFFFFFF);
    }

    public static void triggerFlash(int duration, float intensity, int rgb) {
        if (!ZoltraakCinematicClientConfig.isScreenFlashEnabled()) {
            return;
        }
        flashDuration = Math.max(1, duration);
        maxFlashDuration = flashDuration;
        flashIntensity = intensity * ZoltraakCinematicClientConfig.getFlashStrength();
        flashColorRgb = rgb & 0xFFFFFF;
    }

    public static void triggerCameraShake(int duration, float intensity) {
        if (!ZoltraakCinematicClientConfig.isCameraShakeEnabled()) {
            return;
        }
        int d = Math.max(1, duration);
        if (shakeDuration <= 0 || d >= shakeDuration) {
            shakeDuration = d;
            maxShakeDuration = d;
        }
        shakeIntensity = Math.max(shakeIntensity, intensity);
    }

    public static void triggerBarrageMicroRumble() {
        if (!ZoltraakCinematicClientConfig.isCameraShakeEnabled()) {
            return;
        }
        barrageRumbleTicks = Math.max(barrageRumbleTicks, 3);
    }

    public static void triggerAnticipationMicroShake() {
        if (!ZoltraakCinematicClientConfig.isCameraShakeEnabled()) {
            return;
        }
        anticipationTremorTicks = Math.max(anticipationTremorTicks, 2);
    }

    public static void triggerBarrageImpactMicroShake(@Nullable Vec3 hitPos, boolean isCaster) {
        if (!ZoltraakCinematicClientConfig.isCameraShakeEnabled()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || hitPos == null) {
            return;
        }
        double playerDist = mc.player.position().distanceTo(hitPos);
        double camDist = (mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null)
                ? mc.gameRenderer.mainCamera().position().distanceTo(hitPos)
                : playerDist;
        double dist = Math.min(playerDist, camDist);
        if (dist >= 36.0d && !isCaster) {
            return;
        }
        float distFactor = dist < 36.0d ? (float) Math.pow(1.0d - dist / 36.0d, 1.15d) : 0.0f;
        if (isCaster) {
            distFactor = Math.max(0.38f, distFactor);
        }
        barrageImpactShakeTicks = 2;
        barrageImpactShakeAmp = Math.min(0.42f, Math.max(barrageImpactShakeAmp * 0.65f, 0.30f * distFactor));
        barrageImpactShakePhase = (barrageImpactShakePhase + 1.91f) % 62.83185f;
    }

    public static void triggerFireShock(Entity beam, Vec3 beamPos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return;
        }
        double dist = mc.player.position().distanceTo(beamPos);
        boolean isCaster = (beam instanceof ZoltraakCinematicBeamEntity b)
                && (b.getOwner() == mc.player || b.casterId() == mc.player.getId());

        float shakeMult = ZoltraakCinematicClientConfig.getShakeStrength();
        float chargedScale = (beam instanceof ZoltraakCinematicBeamEntity cb && cb.isChargedShot())
                ? (0.55f + 0.90f * cb.chargeRatio())
                : 1.0f;

        if (isCaster) {
            triggerCameraShake(Math.max(4, Math.round(6.0f * chargedScale)), 1.0f * chargedScale * shakeMult);
            boolean firstPersonHud = mc.options.getCameraType().isFirstPerson()
                    && !CinematicRigController.isPlaying();
            boolean didImpact = (beam instanceof ZoltraakCinematicBeamEntity zBeam) && zBeam.impact();
            if (firstPersonHud && !didImpact) {
                triggerFlash(2, Math.min(0.45f, 0.28f * chargedScale));
            }
        } else if (dist < 32.0d * Math.max(1.0f, chargedScale)) {
            float factor = (float) (1.0d - dist / (32.0d * Math.max(1.0f, chargedScale)));
            triggerCameraShake(Math.max(2, (int) (4 * factor * chargedScale)), 0.65f * factor * chargedScale * shakeMult);
        }
    }

    public static void triggerImpactShock(ZoltraakCinematicBeamEntity beam, Vec3 impactPos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return;
        }
        boolean isCaster = (beam.getOwner() == mc.player || beam.casterId() == mc.player.getId());
        ZoltraakImpactPostProcessor.trigger(impactPos, beam.black(), beam.impactScale(), isCaster);

        if (!ZoltraakCinematicClientConfig.isCameraShakeEnabled()) {
            return;
        }
        boolean isLarge = beam.mode() == ZoltraakMode.LARGE;
        float chargedBoost = beam.isChargedShot() ? (0.65f + 0.90f * beam.chargeRatio()) : 1.0f;
        double playerDist = mc.player.position().distanceTo(impactPos);
        double camDist = (mc.gameRenderer != null && mc.gameRenderer.mainCamera() != null)
                ? mc.gameRenderer.mainCamera().position().distanceTo(impactPos)
                : playerDist;
        double dist = Math.min(playerDist, camDist);
        double maxDist = 48.0d * beam.impactScale();
        if (dist < maxDist || (isCaster && (isLarge || (beam.isChargedShot() && beam.chargeRatio() >= 0.70f)))) {
            float shakeMult = ZoltraakCinematicClientConfig.getShakeStrength();
            float factor = dist < maxDist ? (float) Math.pow(1.0d - dist / maxDist, 1.35d) : 0.0f;
            if (isCaster && (isLarge || (beam.isChargedShot() && beam.chargeRatio() >= 0.70f))) {
                factor = Math.max(isLarge ? 0.55f : 0.42f, factor);
            }
            int shakeTicks = isLarge
                    ? Math.max(6, (int) (14 * factor))
                    : Math.max(3, (int) (7 * factor * chargedBoost));
            float shakeAmp = (isLarge ? 1.38f : (0.92f * chargedBoost)) * factor * shakeMult;
            triggerCameraShake(shakeTicks, shakeAmp);
        }
    }

    public static void triggerExplosionDetonation(ExplosionMagicEntity exp) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return;
        }
        Vec3 targetPos = exp.getTargetPos();
        double dist = mc.player.position().distanceTo(targetPos);
        double maxDist = Math.max(72.0d, exp.getRadius() * 4.0d);
        if (dist >= maxDist) {
            return;
        }
        float factor = (float) Math.pow(1.0d - dist / maxDist, 1.2d);
        if (ZoltraakCinematicClientConfig.isCameraShakeEnabled()) {
            float shakeMult = ZoltraakCinematicClientConfig.getShakeStrength();
            triggerCameraShake(Math.max(12, (int) (32 * factor)), 2.65f * factor * shakeMult);
        }
        float flashScale = mc.options.getCameraType().isFirstPerson() ? 0.34f : 0.22f;
        triggerFlash(6, flashScale * factor, 0xFFE8A0);
    }

    // -------------------------------------------------------------------------
    // Sound Scaling (MC 26.4 SoundInstance#getIdentifier / resolveAndSelectSound)
    // -------------------------------------------------------------------------

    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance original = event.getSound();
        if (original == null) {
            return;
        }
        Identifier id = original.getIdentifier();
        if (id != null && ZoltraakCinematicMod.MODID.equals(id.getNamespace())) {
            float masterVol = ZoltraakCinematicClientConfig.getModSoundVolume();
            if (masterVol <= 0.001f) {
                event.setSound(null);
                return;
            }
            if (Math.abs(masterVol - 1.0f) > 0.001f && !(original instanceof TickableSoundInstance)) {
                event.setSound(new ScaledVolumeSoundInstance(original, masterVol));
            }
        }
    }

    private static final class ScaledVolumeSoundInstance implements SoundInstance {
        private final SoundInstance delegate;
        private final float volumeScale;

        private ScaledVolumeSoundInstance(SoundInstance delegate, float volumeScale) {
            this.delegate = delegate;
            this.volumeScale = volumeScale;
        }

        @Override public Identifier getIdentifier() { return delegate.getIdentifier(); }
        @Override public boolean resolveAndSelectSound(SoundManager manager) { return delegate.resolveAndSelectSound(manager); }
        @Override public Sound getSound() { return delegate.getSound(); }
        @Override public WeighedSoundEvents getSoundEvent() { return delegate.getSoundEvent(); }
        @Override public SoundSource getSource() { return delegate.getSource(); }
        @Override public boolean isLooping() { return delegate.isLooping(); }
        @Override public boolean isRelative() { return delegate.isRelative(); }
        @Override public int getDelay() { return delegate.getDelay(); }
        @Override public float getVolume() { return delegate.getVolume() * volumeScale; }
        @Override public float getPitch() { return delegate.getPitch(); }
        @Override public double getX() { return delegate.getX(); }
        @Override public double getY() { return delegate.getY(); }
        @Override public double getZ() { return delegate.getZ(); }
        @Override public Attenuation getAttenuation() { return delegate.getAttenuation(); }
        @Override public boolean canStartSilent() { return delegate.canStartSilent(); }
        @Override public boolean canPlaySound() { return delegate.canPlaySound(); }
    }

    // -------------------------------------------------------------------------
    // Client Entity Tracking (O(1) Charge Circle & Boss Bar Lookup)
    // -------------------------------------------------------------------------

    public static void registerClientChargeCircle(@Nullable ZoltraakChargeCircleEntity circle) {
        if (circle != null && !circle.isRemoved()) {
            ACTIVE_CHARGE_CIRCLES.put(circle.getId(), circle);
        }
    }

    public static void unregisterClientChargeCircle(@Nullable ZoltraakChargeCircleEntity circle) {
        if (circle != null) {
            ACTIVE_CHARGE_CIRCLES.remove(circle.getId());
        }
    }

    @Nullable
    public static ZoltraakChargeCircleEntity findClientChargeCircleForOwner(int ownerId, boolean allowDispersing) {
        if (ownerId < 0 || ACTIVE_CHARGE_CIRCLES.isEmpty()) {
            return null;
        }
        ZoltraakChargeCircleEntity fallbackDispersing = null;
        Iterator<ZoltraakChargeCircleEntity> it = ACTIVE_CHARGE_CIRCLES.values().iterator();
        while (it.hasNext()) {
            ZoltraakChargeCircleEntity circle = it.next();
            if (circle == null || circle.isRemoved()) {
                it.remove();
                continue;
            }
            if (circle.getOwnerId() == ownerId) {
                if (circle.isCharging()) {
                    return circle;
                }
                if (allowDispersing) {
                    fallbackDispersing = circle;
                }
            }
        }
        return fallbackDispersing;
    }

    @Nullable
    public static ZoltraakChargeCircleEntity findLocalActiveChargeCircle(@Nullable Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null) {
            return null;
        }
        return findClientChargeCircleForOwner(mc.player.getId(), false);
    }

    @Nullable
    public static QualBossEntity findTrackedQualBoss(Minecraft mc, @Nullable Component barName, boolean keyMatches) {
        if (mc.level == null || mc.player == null) {
            return null;
        }
        if (ACTIVE_QUAL_BOSSES.isEmpty()) {
            if (!keyMatches) {
                return null;
            }
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof QualBossEntity qual && !qual.isRemoved()) {
                    ACTIVE_QUAL_BOSSES.put(qual.getId(), qual);
                }
            }
            if (ACTIVE_QUAL_BOSSES.isEmpty()) {
                return null;
            }
        }
        String targetName = (barName != null) ? barName.getString() : "";
        QualBossEntity best = null;
        double bestDistSq = Double.MAX_VALUE;
        Iterator<QualBossEntity> it = ACTIVE_QUAL_BOSSES.values().iterator();
        while (it.hasNext()) {
            QualBossEntity qual = it.next();
            if (qual == null || qual.isRemoved() || qual.level() != mc.level) {
                it.remove();
                continue;
            }
            boolean nameMatch = !targetName.isEmpty() && targetName.equals(qual.getDisplayName().getString());
            if (!keyMatches && !nameMatch) {
                continue;
            }
            double distSq = qual.distanceToSqr(mc.player);
            if (nameMatch) {
                distSq *= 0.25d;
            }
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = qual;
            }
        }
        return best;
    }

    @Nullable
    public static FrierenEchoEntity findTrackedFrierenEcho(Minecraft mc, @Nullable Component barName, boolean keyMatches) {
        if (mc.level == null || mc.player == null) {
            return null;
        }
        if (ACTIVE_FRIEREN_ECHOES.isEmpty()) {
            if (!keyMatches) {
                return null;
            }
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof FrierenEchoEntity echo && !echo.isRemoved()) {
                    ACTIVE_FRIEREN_ECHOES.put(echo.getId(), echo);
                }
            }
            if (ACTIVE_FRIEREN_ECHOES.isEmpty()) {
                return null;
            }
        }
        String targetName = (barName != null) ? barName.getString() : "";
        FrierenEchoEntity best = null;
        double bestDistSq = Double.MAX_VALUE;
        Iterator<FrierenEchoEntity> it = ACTIVE_FRIEREN_ECHOES.values().iterator();
        while (it.hasNext()) {
            FrierenEchoEntity echo = it.next();
            if (echo == null || echo.isRemoved() || echo.level() != mc.level) {
                it.remove();
                continue;
            }
            boolean nameMatch = !targetName.isEmpty() && targetName.equals(echo.getDisplayName().getString());
            if (!keyMatches && !nameMatch) {
                continue;
            }
            double distSq = echo.distanceToSqr(mc.player);
            if (nameMatch) {
                distSq *= 0.25d;
            }
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = echo;
            }
        }
        return best;
    }

    @Nullable
    public static SpiegelCoreEntity findTrackedSpiegelCore(Minecraft mc, @Nullable Component barName, boolean keyMatches) {
        if (mc.level == null || mc.player == null) {
            return null;
        }
        if (ACTIVE_SPIEGEL_CORES.isEmpty()) {
            if (!keyMatches) {
                return null;
            }
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof SpiegelCoreEntity core && !core.isRemoved()) {
                    ACTIVE_SPIEGEL_CORES.put(core.getId(), core);
                }
            }
            if (ACTIVE_SPIEGEL_CORES.isEmpty()) {
                return null;
            }
        }
        String targetName = (barName != null) ? barName.getString() : "";
        SpiegelCoreEntity best = null;
        double bestDistSq = Double.MAX_VALUE;
        Iterator<SpiegelCoreEntity> it = ACTIVE_SPIEGEL_CORES.values().iterator();
        while (it.hasNext()) {
            SpiegelCoreEntity core = it.next();
            if (core == null || core.isRemoved() || core.level() != mc.level) {
                it.remove();
                continue;
            }
            boolean nameMatch = !targetName.isEmpty() && targetName.equals(core.getDisplayName().getString());
            if (!keyMatches && !nameMatch) {
                continue;
            }
            double distSq = core.distanceToSqr(mc.player);
            if (nameMatch) {
                distSq *= 0.25d;
            }
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = core;
            }
        }
        return best;
    }

    @Nullable
    public static FrierenEchoEntity findNearbyTrackedFrierenEcho(
            Minecraft mc, @Nullable Entity reference, double maxDistSq
    ) {
        if (mc.level == null || mc.player == null || ACTIVE_FRIEREN_ECHOES.isEmpty()) {
            return null;
        }
        Entity origin = (reference != null) ? reference : mc.player;
        FrierenEchoEntity best = null;
        double bestDistSq = maxDistSq;
        Iterator<FrierenEchoEntity> it = ACTIVE_FRIEREN_ECHOES.values().iterator();
        while (it.hasNext()) {
            FrierenEchoEntity echo = it.next();
            if (echo == null || echo.isRemoved() || echo.level() != mc.level) {
                it.remove();
                continue;
            }
            if (!echo.isAlive()) {
                continue;
            }
            double distSq = echo.distanceToSqr(origin);
            if (distSq <= bestDistSq) {
                bestDistSq = distSq;
                best = echo;
            }
        }
        return best;
    }

    @Nullable
    public static SpiegelCoreEntity findNearbyTrackedSpiegelCore(
            Minecraft mc, @Nullable Entity reference, double maxDistSq
    ) {
        if (mc.level == null || mc.player == null || ACTIVE_SPIEGEL_CORES.isEmpty()) {
            return null;
        }
        Entity origin = (reference != null) ? reference : mc.player;
        SpiegelCoreEntity best = null;
        double bestDistSq = maxDistSq;
        Iterator<SpiegelCoreEntity> it = ACTIVE_SPIEGEL_CORES.values().iterator();
        while (it.hasNext()) {
            SpiegelCoreEntity core = it.next();
            if (core == null || core.isRemoved() || core.level() != mc.level) {
                it.remove();
                continue;
            }
            if (!core.isAlive()) {
                continue;
            }
            double distSq = core.distanceToSqr(origin);
            if (distSq <= bestDistSq) {
                bestDistSq = distSq;
                best = core;
            }
        }
        return best;
    }

    // -------------------------------------------------------------------------
    // Input Interception (Convergent Hold-RMB/Click-LMB + Spell Wheel Cycling)
    // -------------------------------------------------------------------------

    public static void onInteractionKeyMapping(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null || mc.gui.screen() != null) {
            return;
        }
        ZoltraakChargeCircleEntity circle = findLocalActiveChargeCircle(mc);
        if (circle == null || chargeReleaseSentEntityId == circle.getId()) {
            return;
        }
        if (event.isAttack()) {
            event.setSwingHand(false);
            event.setCanceled(true);
            Services.PLATFORM.sendZoltraakChargeAction(ZoltraakChargeActionPayload.ACTION_FIRE);
        } else if (event.isUseItem()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    public static void onMouseScrolling(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null || mc.gui.screen() != null) {
            return;
        }
        if (!KEY_CYCLE_SPELL.isDown()) {
            return;
        }
        double deltaY = event.getScrollDeltaY();
        if (Math.abs(deltaY) < 0.01d) {
            return;
        }
        boolean hasContainer = mc.player.getMainHandItem().has(ModCinematicDataComponents.SPELL_CONTAINER.get())
                || mc.player.getOffhandItem().has(ModCinematicDataComponents.SPELL_CONTAINER.get());
        if (!hasContainer) {
            return;
        }
        int step = (deltaY > 0.0d) ? -1 : 1;
        Services.PLATFORM.sendArcaneCastAction(
                ArcaneCastActionPayload.ACTION_CYCLE_SLOT,
                ArcaneCastActionPayload.EMPTY_ID,
                step
        );
        cycleWheelUsedWhileHeld = true;
        event.setCanceled(true);
    }

    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof ZoltraakChargeCircleEntity circle) {
            registerClientChargeCircle(circle);
        } else if (entity instanceof QualBossEntity qual) {
            ACTIVE_QUAL_BOSSES.put(qual.getId(), qual);
        } else if (entity instanceof FrierenEchoEntity echo) {
            ACTIVE_FRIEREN_ECHOES.put(echo.getId(), echo);
        } else if (entity instanceof SpiegelCoreEntity core) {
            ACTIVE_SPIEGEL_CORES.put(core.getId(), core);
        }
    }

    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }
        Entity entity = event.getEntity();
        if (entity instanceof ZoltraakChargeCircleEntity circle) {
            unregisterClientChargeCircle(circle);
        } else if (entity instanceof QualBossEntity qual) {
            ACTIVE_QUAL_BOSSES.remove(qual.getId());
        } else if (entity instanceof FrierenEchoEntity echo) {
            ACTIVE_FRIEREN_ECHOES.remove(echo.getId());
        } else if (entity instanceof SpiegelCoreEntity core) {
            ACTIVE_SPIEGEL_CORES.remove(core.getId());
        }
    }

    // -------------------------------------------------------------------------
    // Camera Angles (Spell Recoil, Barrage Staccato, Anticipation & Flight Tilt)
    // -------------------------------------------------------------------------

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        boolean shakeEnabled = ZoltraakCinematicClientConfig.isCameraShakeEnabled();
        float shakeMult = ZoltraakCinematicClientConfig.getShakeStrength();

        if (shakeEnabled && shakeDuration > 0 && maxShakeDuration > 0) {
            float partial = event.getPartialTick();
            float t = Math.max(0.0f, (maxShakeDuration - shakeDuration) + partial);
            float progress = Math.clamp((shakeDuration - partial) / (float) maxShakeDuration, 0.0f, 1.0f) * shakeIntensity;

            float pitchKick = -2.8f * (float) Math.exp(-t * 0.65d) * shakeIntensity;
            float pitchJitter = (float) Math.sin(t * 26.0d) * 0.95f * progress;
            float yawJitter   = (float) Math.cos(t * 21.0d) * 0.75f * progress;
            float rollJitter  = (float) Math.sin(t * 16.0d) * 1.35f * progress;

            event.setPitch(event.getPitch() + pitchKick + pitchJitter);
            event.setYaw(event.getYaw() + yawJitter);
            event.setRoll(event.getRoll() + rollJitter);
        }

        if (shakeEnabled && barrageRumbleTicks > 0) {
            float rumbleTime = event.getPartialTick() + (3 - barrageRumbleTicks);
            event.setPitch(event.getPitch() + (float) Math.sin(rumbleTime * 34.0d) * 0.09f * shakeMult);
            event.setYaw(event.getYaw() + (float) Math.cos(rumbleTime * 28.0d) * 0.07f * shakeMult);
            event.setRoll(event.getRoll() + (float) Math.sin(rumbleTime * 22.0d) * 0.05f * shakeMult);
        }

        if (shakeEnabled && barrageImpactShakeTicks > 0 && barrageImpactShakeAmp > 0.002f) {
            float partial = event.getPartialTick();
            float env = Math.clamp((barrageImpactShakeTicks - partial) / 2.0f, 0.0f, 1.0f);
            float amp = barrageImpactShakeAmp * env * env * shakeMult;
            float tSec = (float) (System.nanoTime() % 100_000_000_000L) / 1.0E9f;
            float ph = barrageImpactShakePhase;
            event.setPitch(event.getPitch() + (float) Math.sin(tSec * 390.0d + ph) * 1.05f * amp);
            event.setYaw(event.getYaw() + (float) Math.cos(tSec * 465.0d + ph * 1.3d) * 0.85f * amp);
            event.setRoll(event.getRoll() + (float) Math.sin(tSec * 345.0d - ph * 0.7d) * 0.72f * amp);
        }

        if (shakeEnabled && anticipationTremorTicks > 0) {
            float tSec = (float) (System.nanoTime() % 100_000_000_000L) / 1.0E9f;
            event.setPitch(event.getPitch() + (float) Math.sin(tSec * 72.0d) * 0.14f * shakeMult);
            event.setYaw(event.getYaw() + (float) Math.cos(tSec * 64.0d) * 0.12f * shakeMult);
        }

        if (!CinematicRigController.isPlaying() && ZoltraakCinematicClientConfig.isFlightTiltEnabled()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.player != null
                    && mc.player.hasEffect(ModCinematicMobEffects.FLIGHT)
                    && mc.player.getAbilities().flying) {
                float yRotDelta = mc.player.getYRot() - mc.player.yRotO;
                while (yRotDelta < -180.0f) yRotDelta += 360.0f;
                while (yRotDelta >= 180.0f) yRotDelta -= 360.0f;
                float targetRoll = Math.clamp(-yRotDelta * 0.45f, -6.5f, 6.5f);
                event.setRoll(event.getRoll() + targetRoll);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Client Tick Lifecycle
    // -------------------------------------------------------------------------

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
        if (!KEY_CYCLE_SPELL.isDown()) {
            cycleWheelUsedWhileHeld = false;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }
        if (mc.level != null && !mc.isPaused()) {
            GargantuaScreenFx.tickFlash();
            CinematicRigController.advanceTrackState();

            // Update Gargantua celestial caster pose weights for all visible players via ArcanePlayerData
            String gargantuaSpellId = GargantuaSpell.ID.toString();
            for (Player pl : mc.level.players()) {
                ArcanePlayerData pData = pl.getData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get());
                boolean castingGarg = pData != null && pData.isCasting()
                        && gargantuaSpellId.equals(pData.getCastingSpellId());
                GargantuaCasterPose.updatePlayerWeight(pl.getUUID(), castingGarg);
            }

            // Local player cast-driven cutscenes & tremor
            boolean castingGargantuaNow = false;
            boolean isBarrageCasting = false;
            if (mc.player != null) {
                ArcanePlayerData localData = mc.player.getData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get());
                if (localData != null && localData.isCasting()) {
                    String spellId = localData.getCastingSpellId();
                    if (spellId != null) {
                        if (spellId.contains("gargantua")) {
                            castingGargantuaNow = true;
                            if (!gargantuaIncantationTriggered && !CinematicRigController.isPlaying()) {
                                int castDur = Math.max(40, localData.getCastDuration());
                                GargantuaCutscenes.playIncantation(mc.player, castDur);
                                gargantuaIncantationTriggered = true;
                                gargantuaIncantationActive = true;
                            }
                        } else if (spellId.equals("zoltraak_cinematic:explosion") || spellId.endsWith(":explosion")) {
                            int dur = Math.max(1, localData.getCastDuration());
                            float pct = (float) localData.getCastElapsed() / (float) dur;
                            if (pct > 0.78f) {
                                triggerBarrageMicroRumble();
                            }
                        } else if (spellId.endsWith("zoltraak_barrage") || spellId.endsWith("corrupted_barrage")) {
                            isBarrageCasting = true;
                        }
                    }
                }
            }
            if (!castingGargantuaNow) {
                if (gargantuaIncantationActive && CinematicRigController.activePriority() == 10) {
                    CinematicRigController.cancelActive();
                    cameraRestoreDelay = 0;
                }
                gargantuaIncantationTriggered = false;
                gargantuaIncantationActive = false;
            }

            // Spacebar skips full third-person cinematic cutscenes without consuming flight/jump during over-shoulder framing
            if (CinematicRigController.requiresThirdPersonCamera() && mc.options.keyJump.consumeClick()) {
                CinematicRigController.cancelActive();
                gargantuaIncantationActive = false;
                cameraRestoreDelay = 0;
            }

            // SDL Keybinds (when no Screen is open)
            if (mc.gui.screen() == null && mc.player != null) {
                while (KEY_CONFIG.consumeClick()) {
                    mc.gui.setScreen(new ZoltraakConfigScreen(null));
                }

                while (KEY_DEFENSE.consumeClick()) {
                    long now = System.currentTimeMillis();
                    long elapsed = now - lastDefensePressTime;
                    int mode;
                    if (mc.player.isCrouching() || elapsed <= 350L) {
                        mode = DefenseBarrierEntity.MODE_DOME;
                        lastDefensePressTime = 0L;
                    } else {
                        mode = DefenseBarrierEntity.MODE_DIRECTIONAL;
                        lastDefensePressTime = now;
                    }
                    Services.PLATFORM.sendDefenseCastToServer(mode);
                }

                while (KEY_FLIGHT.consumeClick()) {
                    Services.PLATFORM.sendFlightToggleToServer();
                }

                while (KEY_CAST_SPELL.consumeClick()) {
                    ArcanePlayerData localData = mc.player.getData(ModCinematicAttachments.ARCANE_PLAYER_DATA.get());
                    if (localData != null && localData.isCasting()) {
                        Services.PLATFORM.sendArcaneCastAction(
                                ArcaneCastActionPayload.ACTION_CANCEL_CAST,
                                ArcaneCastActionPayload.EMPTY_ID,
                                0
                        );
                    } else {
                        Services.PLATFORM.sendArcaneCastAction(
                                ArcaneCastActionPayload.ACTION_CAST_SELECTED,
                                ArcaneCastActionPayload.EMPTY_ID,
                                0
                        );
                    }
                }

                while (KEY_CYCLE_SPELL.consumeClick()) {
                    if (!cycleWheelUsedWhileHeld) {
                        int delta = mc.player.isShiftKeyDown() ? -1 : 1;
                        Services.PLATFORM.sendArcaneCastAction(
                                ArcaneCastActionPayload.ACTION_CYCLE_SLOT,
                                ArcaneCastActionPayload.EMPTY_ID,
                                delta
                        );
                    }
                }

                // Seamless zero-latency client flight re-engagement when airborne
                if (ZoltraakCinematicConfig.isAutoFlyInAir()
                        && mc.player.hasEffect(ModCinematicMobEffects.FLIGHT)) {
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

            // Over-shoulder glides for Barrage & Convergent Zoltraak
            GargantuaCutscenes.updateBarrageOverShoulder(mc.player, isBarrageCasting);

            ZoltraakChargeCircleEntity localCircle = findLocalActiveChargeCircle(mc);
            if (localCircle != null && mc.player != null) {
                boolean rmbStillHeld = mc.options.keyUse.isDown()
                        && mc.gui.screen() == null
                        && mc.player.isAlive()
                        && !mc.player.isSpectator();
                if (!rmbStillHeld) {
                    if (chargeReleaseSentEntityId != localCircle.getId()) {
                        chargeReleaseSentEntityId = localCircle.getId();
                        Services.PLATFORM.sendZoltraakChargeAction(ZoltraakChargeActionPayload.ACTION_RELEASE);
                    }
                    GargantuaCutscenes.updateConvergentOverShoulder(mc.player, false, 0.0f);
                } else {
                    if (chargeReleaseSentEntityId == localCircle.getId()) {
                        chargeReleaseSentEntityId = -1;
                    }
                    chargeHeartbeatCounter++;
                    if (chargeHeartbeatCounter >= 20) {
                        chargeHeartbeatCounter = 0;
                        Services.PLATFORM.sendZoltraakChargeAction(ZoltraakChargeActionPayload.ACTION_HEARTBEAT);
                    }
                    float camRatio = 0.45f + 0.55f * localCircle.getVisualChargeRatio(1.0f);
                    GargantuaCutscenes.updateConvergentOverShoulder(mc.player, true, camRatio);
                }
            } else {
                chargeHeartbeatCounter = 0;
                chargeReleaseSentEntityId = -1;
                GargantuaCutscenes.updateConvergentOverShoulder(mc.player, false, 0.0f);
            }

            // Automatic third-person switch during full cinematic cutscenes
            boolean isThirdPersonCutscene = CinematicRigController.requiresThirdPersonCamera();
            if (isThirdPersonCutscene) {
                if (!forcedThirdPerson) {
                    originalCameraType = mc.options.getCameraType();
                    if (originalCameraType.isFirstPerson()) {
                        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    }
                    forcedThirdPerson = true;
                }
                cameraRestoreDelay = 0;
            } else if (forcedThirdPerson) {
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

            // Observe beams, barrage projectiles, and explosions for impact shocks & muzzle flashes
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof ZoltraakCinematicBeamEntity beam && !beam.isRemoved()) {
                    int fireTick = beam.chargeTicks();
                    if (!beam.fired()
                            && mc.player != null
                            && beam.casterId() == mc.player.getId()
                            && (beam.mode() == ZoltraakMode.SINGLE || beam.mode() == ZoltraakMode.LARGE)
                            && SpellMath.animeAnticipationTremor(beam.rawAge(0.0f), (float) fireTick) > 0.05f) {
                        triggerAnticipationMicroShake();
                    }
                    int fireWindowEnd = fireTick + Math.min(8, Math.max(2, beam.mode().pulse));
                    if (beam.fired() && beam.tickCount <= fireWindowEnd && beam.markClientFireShockTriggered()) {
                        triggerFireShock(beam, beam.visualOrigin(1.0f));
                    }
                    boolean impactReached = beam.mode() == ZoltraakMode.LARGE
                            ? beam.rawAge(1.0f) >= beam.largeImpactTime()
                            : beam.age(1.0f) >= beam.impactAge();
                    if (beam.fired() && beam.impact() && impactReached && beam.markClientImpactShockTriggered()) {
                        triggerImpactShock(beam, beam.end());
                    }
                } else if (entity instanceof ZoltraakBarrageProjectileEntity proj && !proj.isRemoved()) {
                    if (proj.markClientEffectsTriggered()) {
                        Entity shooter = proj.getOwner();
                        if (shooter instanceof LivingEntity living) {
                            ZoltraakBarrageArrayRenderer.onCircleFired(living, proj.getCircleIndex());
                        }
                        if (shooter == mc.player) {
                            triggerBarrageMicroRumble();
                        }
                    }
                    if (proj.impact() && proj.markClientImpactShakeTriggered()) {
                        boolean isCaster = mc.player != null
                                && (proj.getOwner() == mc.player || proj.casterId() == mc.player.getId());
                        triggerBarrageImpactMicroShake(proj.end(), isCaster);
                    }
                } else if (entity instanceof ExplosionMagicEntity exp && !exp.isRemoved()) {
                    float scale = exp.getTimeScale();
                    int detonateTick = exp.getDetonateTick();
                    if (!exp.clientDetonated
                            && exp.tickCount >= Math.round(18.0f * scale)
                            && exp.tickCount < detonateTick
                            && mc.player != null
                            && mc.player.position().distanceToSqr(exp.getTargetPos()) < 96.0d * 96.0d) {
                        triggerBarrageMicroRumble();
                    }
                    if (!exp.clientDetonated && exp.tickCount >= detonateTick) {
                        exp.clientDetonated = true;
                        triggerExplosionDetonation(exp);
                    }
                }
            }

            // World-stage renderer client ticks
            ZoltraakBarrageArrayRenderer.clientTick();
            ExplosionChargeRenderer.clientTick();
            GargantuaPreviewRenderer.clientTick();
        } else if (mc.level == null) {
            ZoltraakBarrageArrayRenderer.resetState();
            ExplosionChargeRenderer.resetState();
            GargantuaPreviewRenderer.resetState();
        }
    }

    // -------------------------------------------------------------------------
    // World Unload & Network Session Lifecycle Cleanup
    // -------------------------------------------------------------------------

    public static void onClientLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.isLocalServer()) {
            ZoltraakCinematicConfig.clearSyncedSnapshot();
        }
    }

    public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        resetClientWorldState();
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() != null && event.getLevel().isClientSide()) {
            resetClientWorldState();
        }
    }

    public static void resetClientWorldState() {
        shakeDuration = 0;
        maxShakeDuration = 0;
        shakeIntensity = 0.0f;
        flashDuration = 0;
        maxFlashDuration = 0;
        flashIntensity = 0.0f;
        flashColorRgb = 0xFFFFFF;
        barrageRumbleTicks = 0;
        barrageImpactShakeTicks = 0;
        barrageImpactShakeAmp = 0.0f;
        barrageImpactShakePhase = 0.0f;
        anticipationTremorTicks = 0;

        Minecraft mc = Minecraft.getInstance();
        if (forcedThirdPerson && originalCameraType != null && mc != null && mc.options != null) {
            mc.options.setCameraType(originalCameraType);
            originalCameraType = null;
        }
        forcedThirdPerson = false;
        cameraRestoreDelay = 0;
        gargantuaIncantationTriggered = false;
        gargantuaIncantationActive = false;
        chargeHeartbeatCounter = 0;
        chargeReleaseSentEntityId = -1;
        cycleWheelUsedWhileHeld = false;

        ACTIVE_CHARGE_CIRCLES.clear();
        ACTIVE_QUAL_BOSSES.clear();
        ACTIVE_FRIEREN_ECHOES.clear();
        ACTIVE_SPIEGEL_CORES.clear();

        CinematicRigController.reset();
        GargantuaScreenFx.resetState();
        GargantuaCasterPose.resetState();
        ZoltraakHudRenderer.resetState();

        // Phase 4 spell, boss, and block renderer state resets
        ZoltraakBarrageArrayRenderer.resetState();
        ExplosionChargeRenderer.resetState();
        GargantuaPreviewRenderer.resetState();
        ZoltraakChargeCircleRenderer.resetState();
        ExplosionMagicRenderer.resetState();
        ZoltraakImpactFx.resetFrameBudget();
        QualClientHelper.resetState();
        MirrorCloneSkinResolver.clearCache();
    }
}
