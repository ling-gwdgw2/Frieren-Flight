// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import com.frierenflight.zoltraakcinematic.client.cinematic.CameraObstacleSolver;
import com.frierenflight.zoltraakcinematic.client.cinematic.CameraTransform;
import com.frierenflight.zoltraakcinematic.client.cinematic.CinematicRigController;
import com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaCasterPose;
import com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaCutscenes;
import com.frierenflight.zoltraakcinematic.client.cinematic.GargantuaScreenFx;
import com.frierenflight.zoltraakcinematic.client.renderer.GargantuaShake;
import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicClientConfig;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakCinematicBeamEntity;
import com.frierenflight.zoltraakcinematic.entity.ZoltraakMode;
import com.frierenflight.zoltraakcinematic.event.ZoltraakChargeEvents;
import com.frierenflight.zoltraakcinematic.logic.Vec3d;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * MC 26.4 NeoForge client camera, hand, avatar-render-state, and entity-callback hooks.
 *
 * <ul>
 *   <li>Registers {@link AvatarRenderStateModifier} attaching immutable {@link CasterPoseSnapshot}
 *       onto {@link AvatarRenderState} via {@link #CASTER_POSE_KEY} (zero live {@code LivingEntity}
 *       refs inside {@code PlayerModelPoseMixin}).</li>
 *   <li>Applies zero-@Shadow cutscene camera takeover + native {@code Camera#setRotation(yaw, pitch, roll)}
 *       and terrain-safe {@link CameraObstacleSolver} resolution inside {@code CameraMixin}.</li>
 *   <li>Installs client-only spawn/tick callbacks onto server-safe entities ({@link GargantuaEntity},
 *       {@link ZoltraakCinematicBeamEntity}, {@link ZoltraakChargeEvents}) so common/server classes
 *       never import client packages.</li>
 * </ul>
 */
public final class NeoForgeClientRenderHooks {

    /** Immutable caster pose blend snapshot attached to {@link AvatarRenderState} during extraction. */
    public record CasterPoseSnapshot(float weight) {}

    public static final ContextKey<CasterPoseSnapshot> CASTER_POSE_KEY =
            new ContextKey<>(ZoltraakCinematicMod.id("gargantua_caster_pose"));

    private static boolean reflectionInitialized = false;
    private static boolean loggedReflectionFailure = false;
    private static Field cameraDetachedField;
    private static Method cameraSetPositionMethod;
    private static Method cameraSetRotation3Method;
    private static Method cameraSetRotation2Method;

    private static float frameBaseYaw = 0.0f;
    private static float frameBasePitch = 0.0f;
    private static float frameBaseRoll = 0.0f;
    private static float frameDeltaYaw = 0.0f;
    private static float frameDeltaPitch = 0.0f;
    private static float frameDeltaRoll = 0.0f;
    private static boolean hasDeferredCutsceneShake = false;

    private NeoForgeClientRenderHooks() {}

    /** Registers the MC 26.4 AvatarRenderStateModifier on the Mod Event Bus. */
    public static void onRegisterRenderStateModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                if (avatar == null || state == null) {
                    return;
                }
                Minecraft mc = Minecraft.getInstance();
                float partial = (mc != null && mc.level != null && !mc.isPaused())
                        ? mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)
                        : 1.0f;
                float weight = GargantuaCasterPose.getPoseWeight(avatar.getUUID(), partial);
                if (weight > 0.001f) {
                    state.setRenderData(CASTER_POSE_KEY, new CasterPoseSnapshot(weight));
                }
            }
        });
    }

    /** Registers Game Event Bus camera/hand hooks and installs client-only entity callbacks. */
    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, NeoForgeClientRenderHooks::onComputeCameraAnglesPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, NeoForgeClientRenderHooks::onComputeCameraAnglesPost);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, NeoForgeClientRenderHooks::onComputeFov);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, NeoForgeClientRenderHooks::onRenderHand);

        // Decoupled entity/event client callbacks (zero client imports in common/server classes)
        GargantuaEntity.setClientHooks(
                NeoForgeClientRenderHooks::onGargantuaClientTick,
                NeoForgeClientRenderHooks::onGargantuaClientRemove
        );
        ZoltraakCinematicBeamEntity.setClientSpawnHook(NeoForgeClientRenderHooks::onBeamClientSpawn);
        ZoltraakChargeEvents.setClientRightClickSuppressHook(NeoForgeClientRenderHooks::shouldSuppressClientRightClick);
    }

    private static void onGargantuaClientTick(GargantuaEntity gargantua) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || gargantua == null || !gargantua.isAlive()) {
            return;
        }
        int id = gargantua.getId();
        float visualAge = gargantua.getVisualAgeTicks(0.0f);
        double dist = gargantua.distanceTo(mc.player);

        // Act 1..4 Singularity cutscene for local caster on initial manifestation
        if (!gargantua.clientCutsceneTriggered && gargantua.tickCount <= 10) {
            boolean isLocalCaster = (gargantua.getOwner() == mc.player || gargantua.getCasterId() == mc.player.getId());
            if (isLocalCaster) {
                gargantua.clientCutsceneTriggered = true;
                GargantuaCutscenes.playSingularity(mc.player, gargantua);
            }
        }

        // Act 1: Brief Spacetime Rupture Glint
        if (visualAge >= 0.0f && GargantuaScreenFx.markTearObserved(id)) {
            if (visualAge <= 15.0f && dist <= 150.0d) {
                float distFactor = (float) Math.clamp(1.0d - dist / 150.0d, 0.2d, 1.0d);
                GargantuaScreenFx.triggerFlash(6, 0.25f * distFactor);
            }
        }

        // Act 4: Supernova Detonation Optical Impact Glint
        if (!gargantua.clientBlastTriggered && gargantua.isBlasting(0.0f)) {
            gargantua.clientBlastTriggered = true;
            if (GargantuaScreenFx.markBlastObserved(id)
                    && visualAge <= (float) gargantua.getBlastTick() + 15.0f
                    && dist <= 240.0d) {
                float distFactor = (float) Math.clamp(1.0d - dist / 240.0d, 0.15d, 1.0d);
                GargantuaScreenFx.triggerFlash(5, 0.16f * distFactor);
            }
        }
    }

    private static void onGargantuaClientRemove(GargantuaEntity gargantua) {
        // No retained entity references to clear; GargantuaPostProcessor consumes immutable snapshots
    }

    private static void onBeamClientSpawn(ZoltraakCinematicBeamEntity beam) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || beam == null) {
            return;
        }
        boolean isLocalCaster = (beam.getOwner() == mc.player || beam.casterId() == mc.player.getId());
        if (!isLocalCaster) {
            return;
        }
        if (beam.mode() == ZoltraakMode.LARGE) {
            GargantuaCutscenes.playGreatZoltraak(mc.player, beam);
        } else if (beam.mode() == ZoltraakMode.SINGLE
                && "OVER_SHOULDER".equals(ZoltraakCinematicClientConfig.getFirstPersonBeamStyle())
                && mc.options != null
                && mc.options.getCameraType().isFirstPerson()) {
            GargantuaCutscenes.playSingleOverShoulder(mc.player, beam);
        }
    }

    private static boolean shouldSuppressClientRightClick(Player player, ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        return mc != null
                && mc.player == player
                && ZoltraakCinematicClientEvents.findLocalActiveChargeCircle(mc) != null;
    }

    private static void onComputeCameraAnglesPre(ViewportEvent.ComputeCameraAngles event) {
        frameBaseYaw = event.getYaw();
        frameBasePitch = event.getPitch();
        frameBaseRoll = event.getRoll();
        frameDeltaYaw = 0.0f;
        frameDeltaPitch = 0.0f;
        frameDeltaRoll = 0.0f;
        hasDeferredCutsceneShake = false;
    }

    private static void onComputeCameraAnglesPost(ViewportEvent.ComputeCameraAngles event) {
        if (CinematicRigController.isPlaying()) {
            // Preserve recoil/explosion shake added by ZoltraakCinematicClientEvents & other mods,
            // then reset event angles to clean base values so Camera#alignWithEntity feeds un-shaken
            // angles into CinematicRigController.evaluateFrame (preventing double-applied shake during fades).
            frameDeltaYaw = event.getYaw() - frameBaseYaw;
            frameDeltaPitch = event.getPitch() - frameBasePitch;
            frameDeltaRoll = event.getRoll() - frameBaseRoll;
            hasDeferredCutsceneShake = true;
            event.setYaw(frameBaseYaw);
            event.setPitch(frameBasePitch);
            event.setRoll(frameBaseRoll);
            return;
        }

        // Non-cutscene path: apply combined Gargantua + Qual Unseal shake strictly once here.
        float partial = event.getPartialTick();
        float shake = Math.max(GargantuaShake.currentShake(partial), QualClientHelper.currentUnsealShake(partial));
        if (shake > 0.001f) {
            float t = (float) (System.nanoTime() % 100_000_000_000L) / 1.0E9f;
            float yaw   = (float) (Math.sin(t * 37.0d) * 0.6d + Math.sin(t * 61.0d) * 0.4d) * 2.6f * shake;
            float pitch = (float) (Math.sin(t * 43.0d + 1.3d) * 0.6d + Math.sin(t * 71.0d) * 0.4d) * 2.2f * shake;
            float roll  = (float) Math.sin(t * 29.0d + 0.7d) * 3.0f * shake;

            event.setRoll(event.getRoll() + roll);
            event.setPitch(event.getPitch() + pitch);
            event.setYaw(event.getYaw() + yaw);
        }
    }

    private static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (CinematicRigController.isPlaying()) {
            event.setFOV(CinematicRigController.blendFov(event.getFOV(), event.getPartialTick()));
        }
    }

    private static void onRenderHand(RenderHandEvent event) {
        if (CinematicRigController.isPlaying()
                && (CinematicRigController.requiresThirdPersonCamera() || CinematicRigController.isCameraDetached())) {
            event.setCanceled(true);
        }
    }

    /**
     * Applies cutscene camera takeover at the end of MC 26.4 {@code Camera#alignWithEntity(float)}
     * without declaring any {@code @Shadow} members on {@link Camera}.
     */
    public static void applyCutsceneCamera(@Nullable Camera camera, float partialTick) {
        if (camera == null || (!CinematicRigController.isPlaying() && !hasDeferredCutsceneShake)) {
            return;
        }
        float extYaw = hasDeferredCutsceneShake ? frameDeltaYaw : 0.0f;
        float extPitch = hasDeferredCutsceneShake ? frameDeltaPitch : 0.0f;
        float extRoll = hasDeferredCutsceneShake ? frameDeltaRoll : 0.0f;
        float baseRoll = hasDeferredCutsceneShake ? frameBaseRoll : 0.0f;
        hasDeferredCutsceneShake = false;
        frameDeltaYaw = 0.0f;
        frameDeltaPitch = 0.0f;
        frameDeltaRoll = 0.0f;

        Minecraft mc = Minecraft.getInstance();
        CameraObstacleSolver.WorldQuery worldQuery = createWorldQuery(mc != null ? mc.level : null);

        CameraTransform pose = CinematicRigController.isPlaying()
                ? CinematicRigController.evaluateFrame(
                        GargantuaCutscenes.toVec3d(camera.position()),
                        camera.yRot(),
                        camera.xRot(),
                        partialTick,
                        worldQuery)
                : null;

        initCameraReflection();
        try {
            if (pose != null) {
                if (cameraDetachedField != null && CinematicRigController.isCameraDetached()) {
                    cameraDetachedField.setBoolean(camera, true);
                }
                if (cameraSetPositionMethod != null) {
                    Vec3d p = pose.position();
                    cameraSetPositionMethod.invoke(camera, new Vec3(p.x(), p.y(), p.z()));
                }
            }

            float shakeYaw = 0.0f;
            float shakePitch = 0.0f;
            float shakeRoll = 0.0f;
            float shake = Math.max(GargantuaShake.currentShake(partialTick), QualClientHelper.currentUnsealShake(partialTick));
            if (shake > 0.001f) {
                float t = (float) (System.nanoTime() % 100_000_000_000L) / 1.0E9f;
                shakeYaw   = (float) (Math.sin(t * 37.0d) * 0.6d + Math.sin(t * 61.0d) * 0.4d) * 2.6f * shake;
                shakePitch = (float) (Math.sin(t * 43.0d + 1.3d) * 0.6d + Math.sin(t * 71.0d) * 0.4d) * 2.2f * shake;
                shakeRoll  = (float) Math.sin(t * 29.0d + 0.7d) * 3.0f * shake;
            }

            if (pose != null) {
                float yaw = pose.yawDeg() + extYaw + shakeYaw;
                float pitch = pose.pitchDeg() + extPitch + shakePitch;
                float roll = baseRoll + extRoll + CinematicRigController.rollDegrees() + shakeRoll;

                if (cameraSetRotation3Method != null) {
                    cameraSetRotation3Method.invoke(camera, yaw, pitch, roll);
                } else if (cameraSetRotation2Method != null) {
                    cameraSetRotation2Method.invoke(camera, yaw, pitch);
                }
            } else if (Math.abs(extYaw + shakeYaw) > 0.001f
                    || Math.abs(extPitch + shakePitch) > 0.001f
                    || Math.abs(extRoll + shakeRoll) > 0.001f) {
                float yaw = camera.yRot() + extYaw + shakeYaw;
                float pitch = camera.xRot() + extPitch + shakePitch;
                float roll = camera.getRoll() + extRoll + shakeRoll;
                if (cameraSetRotation3Method != null) {
                    cameraSetRotation3Method.invoke(camera, yaw, pitch, roll);
                } else if (cameraSetRotation2Method != null) {
                    cameraSetRotation2Method.invoke(camera, yaw, pitch);
                }
            }
        } catch (Throwable t) {
            logReflectionFailureOnce("Failed to apply cutscene camera override via reflection", t);
        }
    }

    private static CameraObstacleSolver.@Nullable WorldQuery createWorldQuery(@Nullable ClientLevel level) {
        if (level == null) {
            return null;
        }
        return new CameraObstacleSolver.WorldQuery() {
            private final BlockPos.MutableBlockPos scratchPos = new BlockPos.MutableBlockPos();

            @Override
            public int surfaceHeight(int blockX, int blockZ) {
                return level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ);
            }

            @Override
            public int minBuildHeight() {
                return level.getMinY();
            }

            @Override
            @Nullable
            public Vec3d clipSegment(Vec3d from, Vec3d to) {
                BlockHitResult hit = level.clip(new ClipContext(
                        new Vec3(from.x(), from.y(), from.z()),
                        new Vec3(to.x(), to.y(), to.z()),
                        ClipContext.Block.VISUAL,
                        ClipContext.Fluid.NONE,
                        CollisionContext.empty()
                ));
                return hit.getType() != HitResult.Type.MISS
                        ? GargantuaCutscenes.toVec3d(hit.getLocation())
                        : null;
            }

            @Override
            public boolean isOpaqueSolid(int blockX, int blockY, int blockZ) {
                scratchPos.set(blockX, blockY, blockZ);
                return level.getBlockState(scratchPos).isSolidRender();
            }
        };
    }

    private static void initCameraReflection() {
        if (reflectionInitialized) {
            return;
        }
        reflectionInitialized = true;
        cameraDetachedField = findField(Camera.class, "detached");
        cameraSetPositionMethod = findMethod(Camera.class, "setPosition", Vec3.class);
        cameraSetRotation3Method = findMethod(Camera.class, "setRotation", float.class, float.class, float.class);
        cameraSetRotation2Method = findMethod(Camera.class, "setRotation", float.class, float.class);
        if (cameraDetachedField == null
                || cameraSetPositionMethod == null
                || (cameraSetRotation3Method == null && cameraSetRotation2Method == null)) {
            logReflectionFailureOnce(
                    "Cutscene camera reflection missing handle(s): detached=" + (cameraDetachedField != null)
                            + ", setPosition=" + (cameraSetPositionMethod != null)
                            + ", setRotation3=" + (cameraSetRotation3Method != null)
                            + ", setRotation2=" + (cameraSetRotation2Method != null),
                    null
            );
        }
    }

    private static void logReflectionFailureOnce(String detail, @Nullable Throwable error) {
        if (loggedReflectionFailure) {
            return;
        }
        loggedReflectionFailure = true;
        String suffix = (error != null) ? " (" + error.getClass().getSimpleName() + ": " + error.getMessage() + ")" : "";
        System.err.println("[ZoltraakCinematic] " + detail + suffix);
    }

    @Nullable
    private static Field findField(Class<?> owner, String name) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException ignored) {
            return null;
        }
    }

    @Nullable
    private static Method findMethod(Class<?> owner, String name, Class<?>... params) {
        try {
            Method m = owner.getDeclaredMethod(name, params);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }
}
