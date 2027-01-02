// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.data;

import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCastState;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCooldowns;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneCoreMath;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRecastTracker;
import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRelicLoadout;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Per-player (and per-spellcaster-mob) mutable Arcane state persisted via NeoForge 26.4
 * {@code AttachmentType<ArcanePlayerData>} with {@code MapCodec} and {@code copyOnDeath()}.
 * Holds mana, cooldowns, active cast state, recast tracker (e.g. 2-stage {@code mirror_clone}),
 * selected spell slot, and 4 built-in Curios-optional relic slots.
 */
public final class ArcanePlayerData {

    public static final MapCodec<ArcanePlayerData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("mana", (float) ArcaneCoreMath.DEFAULT_MAX_MANA).forGetter(ArcanePlayerData::getMana),
            Codec.INT.optionalFieldOf("selected_slot", 0).forGetter(ArcanePlayerData::getSelectedSlot),
            Codec.unboundedMap(Codec.STRING, Codec.INT)
                    .optionalFieldOf("cooldowns", Collections.emptyMap())
                    .forGetter(d -> d.getCooldowns().snapshotRemaining()),
            ItemStack.OPTIONAL_CODEC.listOf()
                    .optionalFieldOf("relics", Collections.emptyList())
                    .forGetter(ArcanePlayerData::getRelicSlotsCopy)
    ).apply(instance, ArcanePlayerData::fromSerialized));

    private float mana;
    private int selectedSlot;
    private final ArcaneCooldowns cooldowns = new ArcaneCooldowns();
    private final ArcaneCastState activeCast = new ArcaneCastState();
    private final ArcaneRecastTracker recasts = new ArcaneRecastTracker();
    private final List<ItemStack> relicSlots = new ArrayList<>(ArcaneRelicLoadout.SLOT_COUNT);
    private boolean dirty = true;

    public ArcanePlayerData() {
        this.mana = (float) ArcaneCoreMath.DEFAULT_MAX_MANA;
        this.selectedSlot = 0;
        for (int i = 0; i < ArcaneRelicLoadout.SLOT_COUNT; i++) {
            this.relicSlots.add(ItemStack.EMPTY);
        }
    }

    private static ArcanePlayerData fromSerialized(
            float mana,
            int selectedSlot,
            Map<String, Integer> savedCooldowns,
            List<ItemStack> savedRelics
    ) {
        ArcanePlayerData data = new ArcanePlayerData();
        data.mana = Float.isFinite(mana) ? Math.max(0.0f, mana) : (float) ArcaneCoreMath.DEFAULT_MAX_MANA;
        data.selectedSlot = Math.max(0, selectedSlot);
        if (savedCooldowns != null) {
            for (Map.Entry<String, Integer> entry : savedCooldowns.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0) {
                    data.cooldowns.restoreCooldown(entry.getKey(), entry.getValue(), entry.getValue());
                }
            }
        }
        if (savedRelics != null) {
            for (int i = 0; i < ArcaneRelicLoadout.SLOT_COUNT && i < savedRelics.size(); i++) {
                ItemStack stack = savedRelics.get(i);
                data.relicSlots.set(i, (stack == null || stack.isEmpty()) ? ItemStack.EMPTY : stack.copy());
            }
        }
        data.dirty = true;
        return data;
    }

    public float getMana() {
        return this.mana;
    }

    public void setMana(float mana) {
        float next = Float.isFinite(mana) ? Math.max(0.0f, mana) : 0.0f;
        if (Float.compare(next, this.mana) != 0) {
            this.mana = next;
            this.dirty = true;
        }
    }

    public void setManaClamped(float mana, float maxMana) {
        float clamped = (float) ArcaneCoreMath.sanitizeMana(mana, maxMana);
        setMana(clamped);
    }

    public void addMana(float delta, float maxMana) {
        setManaClamped(this.mana + delta, maxMana);
    }

    public boolean consumeMana(float amount) {
        if (!Float.isFinite(amount) || amount <= 0.0f) {
            return true;
        }
        if (this.mana + 1.0e-4f < amount) {
            return false;
        }
        setMana(Math.max(0.0f, this.mana - amount));
        return true;
    }

    public int getSelectedSlot() {
        return this.selectedSlot;
    }

    public void setSelectedSlot(int slot) {
        int next = Math.max(0, slot);
        if (next != this.selectedSlot) {
            this.selectedSlot = next;
            this.dirty = true;
        }
    }

    public ArcaneCooldowns getCooldowns() {
        return this.cooldowns;
    }

    public boolean isOnCooldown(@Nullable Identifier spellId) {
        return spellId != null && this.cooldowns.isOnCooldown(spellId.toString());
    }

    public int getRemainingCooldown(@Nullable Identifier spellId) {
        return spellId == null ? 0 : this.cooldowns.getRemainingTicks(spellId.toString());
    }

    public void addCooldown(@Nullable Identifier spellId, int ticks) {
        if (spellId != null && ticks > 0) {
            this.cooldowns.addCooldown(spellId.toString(), ticks);
            this.dirty = true;
        }
    }

    public boolean refundCooldown(@Nullable Identifier spellId, int refundTicks) {
        if (spellId != null && this.cooldowns.refundCooldown(spellId.toString(), refundTicks)) {
            this.dirty = true;
            return true;
        }
        return false;
    }

    public ArcaneCastState getActiveCast() {
        return this.activeCast;
    }

    public boolean isCasting() {
        return this.activeCast.isCasting();
    }

    public int getCastDuration() {
        return this.activeCast.getTotalDuration();
    }

    public int getCastDurationRemaining() {
        return this.activeCast.getRemainingTicks();
    }

    public int getCastElapsed() {
        return this.activeCast.getElapsedTicks();
    }

    public String getCastingSpellId() {
        return this.activeCast.getSpellId();
    }

    public int getCastingSpellLevel() {
        return this.activeCast.getSpellLevel();
    }

    public ArcaneRecastTracker getRecasts() {
        return this.recasts;
    }

    public boolean hasRecast(@Nullable Identifier spellId) {
        return spellId != null && this.recasts.hasRecast(spellId.toString());
    }

    public ItemStack getRelicSlot(int index) {
        if (!ArcaneRelicLoadout.isValidSlotIndex(index)) {
            return ItemStack.EMPTY;
        }
        return this.relicSlots.get(index);
    }

    public void setRelicSlot(int index, ItemStack stack) {
        if (!ArcaneRelicLoadout.isValidSlotIndex(index)) {
            return;
        }
        this.relicSlots.set(index, (stack == null || stack.isEmpty()) ? ItemStack.EMPTY : stack.copy());
        this.dirty = true;
    }

    public List<ItemStack> getRelicSlots() {
        return Collections.unmodifiableList(this.relicSlots);
    }

    public List<ItemStack> getRelicSlotsCopy() {
        List<ItemStack> copies = new ArrayList<>(ArcaneRelicLoadout.SLOT_COUNT);
        for (ItemStack stack : this.relicSlots) {
            copies.add((stack == null || stack.isEmpty()) ? ItemStack.EMPTY : stack.copy());
        }
        return copies;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public boolean isDirty() {
        return this.dirty;
    }

    public boolean consumeDirty() {
        boolean was = this.dirty;
        this.dirty = false;
        return was;
    }

    /**
     * Applies an authoritative S2C state sync snapshot on the client side without touching relic stacks.
     */
    public void applyClientSync(
            float syncedMana,
            int syncedSelectedSlot,
            String castSpellId,
            int castLevel,
            int castDuration,
            int castRemaining,
            boolean castContinuous,
            Map<String, Integer> syncedCooldowns,
            Map<String, ArcaneRecastTracker.RecastEntry> syncedRecasts
    ) {
        this.mana = Float.isFinite(syncedMana) ? Math.max(0.0f, syncedMana) : 0.0f;
        this.selectedSlot = Math.max(0, syncedSelectedSlot);

        if (castSpellId != null && !castSpellId.isEmpty() && castDuration > 0 && castRemaining > 0) {
            this.activeCast.startCast(castSpellId, Math.max(1, castLevel), castDuration, castContinuous);
            int elapsed = Math.max(0, castDuration - castRemaining);
            for (int i = 0; i < elapsed && this.activeCast.getRemainingTicks() > castRemaining; i++) {
                this.activeCast.tick();
            }
        } else {
            this.activeCast.reset();
        }

        this.cooldowns.clearAll();
        if (syncedCooldowns != null) {
            for (Map.Entry<String, Integer> entry : syncedCooldowns.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0) {
                    this.cooldowns.restoreCooldown(entry.getKey(), entry.getValue(), entry.getValue());
                }
            }
        }

        this.recasts.clear();
        if (syncedRecasts != null) {
            for (ArcaneRecastTracker.RecastEntry entry : syncedRecasts.values()) {
                this.recasts.restoreRecast(entry);
            }
        }
        this.dirty = false;
    }
}
