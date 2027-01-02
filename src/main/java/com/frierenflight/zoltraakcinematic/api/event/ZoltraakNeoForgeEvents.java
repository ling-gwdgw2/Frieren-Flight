// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.api.event;

import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * NeoForge 26.4 {@link Event} / {@link ICancellableEvent} wrappers around the 13 pure-Java
 * {@code api/event/*} domain events. Keeps the 13 pure-Java event classes 100% MC/NeoForge-free
 * for Gate 6a unit tests while exposing first-class NeoForge bus hooks for third-party mods and KubeJS.
 */
public final class ZoltraakNeoForgeEvents {

    private ZoltraakNeoForgeEvents() {}

    /**
     * Posts the appropriate NeoForge wrapper for {@code pureEvent} onto {@link NeoForge#EVENT_BUS},
     * synchronizing cancellation back onto {@code pureEvent} before returning it.
     */
    public static <E extends ZoltraakGameplayEvent> E post(E pureEvent) {
        if (pureEvent == null) {
            return null;
        }
        Event wrapper = wrap(pureEvent);
        if (wrapper != null) {
            NeoForge.EVENT_BUS.post(wrapper);
            if (wrapper instanceof ICancellableEvent cancellable
                    && pureEvent instanceof ZoltraakGameplayEvent.Cancellable pureCancellable) {
                pureCancellable.setCanceled(cancellable.isCanceled());
            }
        }
        return pureEvent;
    }

    private static Event wrap(ZoltraakGameplayEvent pureEvent) {
        if (pureEvent instanceof ZoltraakBeamImpactEvent e) return new BeamImpact(e);
        if (pureEvent instanceof DefenseBarrierAbsorbEvent e) return new BarrierAbsorb(e);
        if (pureEvent instanceof DefenseBarrierBreakEvent e) return new BarrierBreak(e);
        if (pureEvent instanceof ExplosionDetonateEvent e) return new ExplosionDetonate(e);
        if (pureEvent instanceof FlightManaDrainEvent e) return new FlightManaDrain(e);
        if (pureEvent instanceof GargantuaDetonateEvent e) return new GargantuaDetonate(e);
        if (pureEvent instanceof KingsVaultUnlockEvent e) return new KingsVaultUnlock(e);
        if (pureEvent instanceof MirrorRefractionReflectEvent e) return new MirrorRefractionReflect(e);
        if (pureEvent instanceof QualPhaseChangeEvent e) return new QualPhaseChange(e);
        if (pureEvent instanceof QualUnsealEvent e) return new QualUnseal(e);
        if (pureEvent instanceof SpiegelAwakenEvent e) return new SpiegelAwaken(e);
        if (pureEvent instanceof SpiegelCloneSpawnEvent e) return new SpiegelCloneSpawn(e);
        if (pureEvent instanceof SpiegelCoreShatterEvent e) return new SpiegelCoreShatter(e);
        return null;
    }

    public abstract static class Wrapper<E extends ZoltraakGameplayEvent> extends Event {
        private final E payload;

        protected Wrapper(E payload) {
            this.payload = payload;
        }

        public E getPayload() {
            return this.payload;
        }
    }

    public abstract static class CancellableWrapper<E extends ZoltraakGameplayEvent.Cancellable>
            extends Wrapper<E> implements ICancellableEvent {
        protected CancellableWrapper(E payload) {
            super(payload);
            if (payload.isCanceled()) {
                this.setCanceled(true);
            }
        }
    }

    public static final class BeamImpact extends CancellableWrapper<ZoltraakBeamImpactEvent> {
        public BeamImpact(ZoltraakBeamImpactEvent payload) { super(payload); }
    }

    public static final class BarrierAbsorb extends CancellableWrapper<DefenseBarrierAbsorbEvent> {
        public BarrierAbsorb(DefenseBarrierAbsorbEvent payload) { super(payload); }
    }

    public static final class BarrierBreak extends Wrapper<DefenseBarrierBreakEvent> {
        public BarrierBreak(DefenseBarrierBreakEvent payload) { super(payload); }
    }

    public static final class ExplosionDetonate extends CancellableWrapper<ExplosionDetonateEvent> {
        public ExplosionDetonate(ExplosionDetonateEvent payload) { super(payload); }
    }

    public static final class FlightManaDrain extends CancellableWrapper<FlightManaDrainEvent> {
        public FlightManaDrain(FlightManaDrainEvent payload) { super(payload); }
    }

    public static final class GargantuaDetonate extends CancellableWrapper<GargantuaDetonateEvent> {
        public GargantuaDetonate(GargantuaDetonateEvent payload) { super(payload); }
    }

    public static final class KingsVaultUnlock extends CancellableWrapper<KingsVaultUnlockEvent> {
        public KingsVaultUnlock(KingsVaultUnlockEvent payload) { super(payload); }
    }

    public static final class MirrorRefractionReflect extends CancellableWrapper<MirrorRefractionReflectEvent> {
        public MirrorRefractionReflect(MirrorRefractionReflectEvent payload) { super(payload); }
    }

    public static final class QualPhaseChange extends Wrapper<QualPhaseChangeEvent> {
        public QualPhaseChange(QualPhaseChangeEvent payload) { super(payload); }
    }

    public static final class QualUnseal extends CancellableWrapper<QualUnsealEvent> {
        public QualUnseal(QualUnsealEvent payload) { super(payload); }
    }

    public static final class SpiegelAwaken extends CancellableWrapper<SpiegelAwakenEvent> {
        public SpiegelAwaken(SpiegelAwakenEvent payload) { super(payload); }
    }

    public static final class SpiegelCloneSpawn extends CancellableWrapper<SpiegelCloneSpawnEvent> {
        public SpiegelCloneSpawn(SpiegelCloneSpawnEvent payload) { super(payload); }
    }

    public static final class SpiegelCoreShatter extends Wrapper<SpiegelCoreShatterEvent> {
        public SpiegelCoreShatter(SpiegelCoreShatterEvent payload) { super(payload); }
    }
}
