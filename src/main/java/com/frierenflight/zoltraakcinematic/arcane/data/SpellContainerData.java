// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.data;

import com.frierenflight.zoltraakcinematic.arcane.logic.ArcaneRelicLoadout;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Immutable DataComponent payload storing inscribed spells inside Grimoires and Staves.
 */
public record SpellContainerData(int maxSlots, int selectedIndex, List<SpellSlotEntry> spells) {

    public static final SpellContainerData EMPTY = new SpellContainerData(0, 0, Collections.emptyList());

    public static final Codec<SpellContainerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("max_slots", 8).forGetter(SpellContainerData::maxSlots),
            Codec.INT.optionalFieldOf("selected_index", 0).forGetter(SpellContainerData::selectedIndex),
            SpellSlotEntry.CODEC.listOf().optionalFieldOf("spells", Collections.emptyList()).forGetter(SpellContainerData::spells)
    ).apply(instance, SpellContainerData::new));

    public static final StreamCodec<ByteBuf, SpellContainerData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SpellContainerData::maxSlots,
            ByteBufCodecs.VAR_INT, SpellContainerData::selectedIndex,
            SpellSlotEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), SpellContainerData::spells,
            SpellContainerData::new
    );

    public SpellContainerData {
        maxSlots = Math.max(0, Math.min(32, maxSlots));
        List<SpellSlotEntry> safeList = (spells == null) ? Collections.emptyList() : List.copyOf(spells);
        if (maxSlots > 0 && safeList.size() > maxSlots) {
            safeList = List.copyOf(safeList.subList(0, maxSlots));
        }
        spells = safeList;
        selectedIndex = spells.isEmpty() ? 0 : ArcaneRelicLoadout.normalizeSelectedSlot(selectedIndex, spells.size());
    }

    public static SpellContainerData create(int maxSlots) {
        return new SpellContainerData(maxSlots, 0, Collections.emptyList());
    }

    public boolean isEmpty() {
        return this.spells.isEmpty();
    }

    public int count() {
        return this.spells.size();
    }

    public boolean canAddSpell() {
        return this.maxSlots > 0 && this.spells.size() < this.maxSlots;
    }

    public Optional<SpellSlotEntry> getSelectedSpell() {
        if (this.spells.isEmpty()) {
            return Optional.empty();
        }
        int idx = ArcaneRelicLoadout.normalizeSelectedSlot(this.selectedIndex, this.spells.size());
        return Optional.of(this.spells.get(idx));
    }

    public int getSpellLevel(Identifier spellId) {
        if (spellId == null) {
            return 0;
        }
        int best = 0;
        for (SpellSlotEntry entry : this.spells) {
            if (spellId.equals(entry.spellId())) {
                best = Math.max(best, entry.level());
            }
        }
        return best;
    }

    public boolean hasSpell(Identifier spellId) {
        return getSpellLevel(spellId) > 0;
    }

    public SpellContainerData withSpellAdded(SpellSlotEntry entry) {
        if (entry == null || entry.spellId() == null) {
            return this;
        }
        List<SpellSlotEntry> updated = new ArrayList<>(this.spells);
        // Replace existing entry for the same spell if higher or equal level, else append if space permits
        for (int i = 0; i < updated.size(); i++) {
            SpellSlotEntry existing = updated.get(i);
            if (existing.spellId().equals(entry.spellId())) {
                if (entry.level() > existing.level()) {
                    updated.set(i, new SpellSlotEntry(entry.spellId(), entry.level(), existing.locked() || entry.locked()));
                    return new SpellContainerData(this.maxSlots, i, updated);
                }
                return this;
            }
        }
        if (this.maxSlots <= 0 || updated.size() >= this.maxSlots) {
            return this;
        }
        updated.add(entry);
        return new SpellContainerData(this.maxSlots, updated.size() - 1, updated);
    }

    public SpellContainerData withSpellRemoved(int index) {
        if (index < 0 || index >= this.spells.size()) {
            return this;
        }
        if (this.spells.get(index).locked()) {
            return this;
        }
        List<SpellSlotEntry> updated = new ArrayList<>(this.spells);
        updated.remove(index);
        int nextSelected = updated.isEmpty() ? 0 : Math.min(this.selectedIndex, updated.size() - 1);
        return new SpellContainerData(this.maxSlots, nextSelected, updated);
    }

    public SpellContainerData withSelectedIndex(int index) {
        if (this.spells.isEmpty()) {
            return this;
        }
        int next = ArcaneRelicLoadout.normalizeSelectedSlot(index, this.spells.size());
        return new SpellContainerData(this.maxSlots, next, this.spells);
    }

    public SpellContainerData cycleSelected(int delta) {
        if (this.spells.isEmpty()) {
            return this;
        }
        return withSelectedIndex(this.selectedIndex + delta);
    }
}
