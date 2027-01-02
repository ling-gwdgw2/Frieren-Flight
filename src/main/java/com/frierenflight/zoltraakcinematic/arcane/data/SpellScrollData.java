// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * DataComponent payload for {@code zoltraak_cinematic:spell_scroll} items.
 * Exact JSON fields: {@code "spell_id"} ({@link Identifier}), {@code "level"} (int, default 1),
 * {@code "locked"} (boolean, default false).
 */
public record SpellScrollData(Identifier spellId, int level, boolean locked) {

    public static final Codec<SpellScrollData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("spell_id").forGetter(SpellScrollData::spellId),
            Codec.INT.optionalFieldOf("level", 1).forGetter(SpellScrollData::level),
            Codec.BOOL.optionalFieldOf("locked", false).forGetter(SpellScrollData::locked)
    ).apply(instance, SpellScrollData::new));

    public static final StreamCodec<ByteBuf, SpellScrollData> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, SpellScrollData::spellId,
            ByteBufCodecs.VAR_INT, SpellScrollData::level,
            ByteBufCodecs.BOOL, SpellScrollData::locked,
            SpellScrollData::new
    );

    public SpellScrollData {
        level = Math.max(1, level);
    }

    public SpellScrollData(Identifier spellId, int level) {
        this(spellId, level, true);
    }

    /**
     * Converts this scroll into an unlocked {@link SpellSlotEntry} so spells inscribed from
     * crafted/looted scrolls can later be extracted or moved between Grimoires.
     */
    public SpellSlotEntry toSlotEntry() {
        return new SpellSlotEntry(this.spellId, this.level, false);
    }
}
