// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.Item;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Standalone magic school definition binding identity, focus tag, styling, power/resist attributes,
 * cast sound, and default {@link DamageType} key.
 */
public final class ArcaneSchool {

    private final Identifier id;
    private final TagKey<Item> focusTag;
    private final Component displayName;
    private final int colorRgb;
    private final Supplier<Holder<Attribute>> spellPowerAttribute;
    private final Supplier<Holder<Attribute>> magicResistAttribute;
    private final Supplier<SoundEvent> castSound;
    private final ResourceKey<DamageType> defaultDamageType;

    public ArcaneSchool(
            Identifier id,
            TagKey<Item> focusTag,
            Component displayName,
            int colorRgb,
            Supplier<Holder<Attribute>> spellPowerAttribute,
            Supplier<Holder<Attribute>> magicResistAttribute,
            Supplier<SoundEvent> castSound,
            ResourceKey<DamageType> defaultDamageType
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.focusTag = Objects.requireNonNull(focusTag, "focusTag");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.colorRgb = colorRgb;
        this.spellPowerAttribute = Objects.requireNonNull(spellPowerAttribute, "spellPowerAttribute");
        this.magicResistAttribute = Objects.requireNonNull(magicResistAttribute, "magicResistAttribute");
        this.castSound = Objects.requireNonNull(castSound, "castSound");
        this.defaultDamageType = Objects.requireNonNull(defaultDamageType, "defaultDamageType");
    }

    public Identifier id() {
        return this.id;
    }

    public TagKey<Item> focusTag() {
        return this.focusTag;
    }

    public Component displayName() {
        return this.displayName;
    }

    public int colorRgb() {
        return this.colorRgb;
    }

    public Holder<Attribute> spellPowerAttribute() {
        return this.spellPowerAttribute.get();
    }

    public Holder<Attribute> magicResistAttribute() {
        return this.magicResistAttribute.get();
    }

    public SoundEvent castSound() {
        return this.castSound.get();
    }

    public ResourceKey<DamageType> defaultDamageType() {
        return this.defaultDamageType;
    }

    @Override
    public boolean equals(Object obj) {
        return (obj instanceof ArcaneSchool other) && this.id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return this.id.hashCode();
    }

    @Override
    public String toString() {
        return "ArcaneSchool[" + this.id + "]";
    }
}
