// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.arcane;

import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Runtime registry & lookup hub for Standalone Arcane Core {@link ArcaneSchool}s and {@link ArcaneSpell}s.
 */
public final class ArcaneRegistries {

    private static final Map<Identifier, ArcaneSchool> SCHOOLS = new LinkedHashMap<>();
    private static final Map<Identifier, ArcaneSpell> SPELLS = new LinkedHashMap<>();

    private ArcaneRegistries() {}

    public static synchronized ArcaneSchool registerSchool(ArcaneSchool school) {
        if (school == null) {
            throw new IllegalArgumentException("Cannot register null ArcaneSchool");
        }
        SCHOOLS.put(school.id(), school);
        return school;
    }

    @Nullable
    public static synchronized ArcaneSchool getSchool(@Nullable Identifier id) {
        return id == null ? null : SCHOOLS.get(id);
    }

    public static synchronized Collection<ArcaneSchool> getAllSchools() {
        return Collections.unmodifiableCollection(SCHOOLS.values().stream().toList());
    }

    public static synchronized <T extends ArcaneSpell> T registerSpell(T spell) {
        if (spell == null || spell.getSpellId() == null) {
            throw new IllegalArgumentException("Cannot register null ArcaneSpell or spell with null id");
        }
        SPELLS.put(spell.getSpellId(), spell);
        return spell;
    }

    @Nullable
    public static synchronized ArcaneSpell getSpell(@Nullable Identifier id) {
        return id == null ? null : SPELLS.get(id);
    }

    @Nullable
    public static synchronized ArcaneSpell getSpell(@Nullable String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return null;
        }
        Identifier parsed = Identifier.tryParse(rawId.trim());
        return parsed == null ? null : SPELLS.get(parsed);
    }

    public static synchronized boolean hasSpell(@Nullable Identifier id) {
        return id != null && SPELLS.containsKey(id);
    }

    public static synchronized Collection<ArcaneSpell> getAllSpells() {
        return Collections.unmodifiableCollection(SPELLS.values().stream().toList());
    }
}
