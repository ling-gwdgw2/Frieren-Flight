// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * Immutable entry describing one spell inscribed into a {@link SpellContainerData} slot.
 * JSON codec fields: {@code spell_id}, {@code level}, {@code locked}.
 */
public record SpellSlotEntry(Identifier spellId, int level, boolean locked) {

    public static final Codec<SpellSlotEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("spell_id").forGetter(SpellSlotEntry::spellId),
            Codec.INT.optionalFieldOf("level", 1).forGetter(SpellSlotEntry::level),
            Codec.BOOL.optionalFieldOf("locked", false).forGetter(SpellSlotEntry::locked)
    ).apply(instance, SpellSlotEntry::new));

    public static final StreamCodec<ByteBuf, SpellSlotEntry> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, SpellSlotEntry::spellId,
            ByteBufCodecs.VAR_INT, SpellSlotEntry::level,
            ByteBufCodecs.BOOL, SpellSlotEntry::locked,
            SpellSlotEntry::new
    );

    public SpellSlotEntry {
        level = Math.max(1, level);
    }

    public SpellSlotEntry(Identifier spellId, int level) {
        this(spellId, level, false);
    }
}
