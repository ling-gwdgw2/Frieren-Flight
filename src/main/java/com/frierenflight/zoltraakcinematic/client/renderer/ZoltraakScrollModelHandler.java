// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.client.renderer;

import com.frierenflight.zoltraakcinematic.ZoltraakCinematicMod;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;

import org.jetbrains.annotations.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registers and resolves bespoke 32x32 16-bit animated scroll models for every
 * Zoltraak: Cinematic Edition spell on {@code irons_spellbooks:scroll} without mixins.
 *
 * <p>Wraps Iron's Spells 'n Spellbooks' baked scroll model at LOW priority so all 8
 * Zoltraak spells display distinct, instantly recognizable animated spell scrolls across
 * inventories, chests, hands, Scroll Forges, and JEI, while non-Zoltraak scrolls delegate
 * untouched to Iron's Spells 'n Spellbooks' default school-based {@code ScrollModel}.</p>
 */
public final class ZoltraakScrollModelHandler {

    private static final String[] SPELL_PATHS = {
            "zoltraak",
            "convergent_zoltraak",
            "zoltraak_barrage",
            "corrupted_zoltraak",
            "corrupted_convergent_zoltraak",
            "corrupted_barrage",
            "defense",
            "flight",
            "gargantua",
            "explosion",
            "mirror_refraction",
            "mirror_clone"
    };

    private static final Map<String, String> SPELL_ID_TO_MODEL_PATH = buildSpellIdToModelPathMap();

    private ZoltraakScrollModelHandler() {}

    private static Map<String, String> buildSpellIdToModelPathMap() {
        Map<String, String> map = new LinkedHashMap<>();
        for (String spellPath : SPELL_PATHS) {
            map.put(ZoltraakCinematicMod.MODID + ":" + spellPath, "scroll_" + spellPath);
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * Pure helper mapping a spell resource ID (e.g. {@code "zoltraak_cinematic:defense"})
     * to its dedicated item model path (e.g. {@code "scroll_defense"}), or {@code null}
     * if the spell is not owned by this mod.
     */
    @Nullable
    public static String resolveModelPathForSpellId(@Nullable String spellId) {
        if (spellId == null || spellId.isEmpty()) {
            return null;
        }
        return SPELL_ID_TO_MODEL_PATH.get(spellId);
    }

    /**
     * Returns an unmodifiable view of all spell IDs mapped to per-spell animated scroll models.
     */
    public static Map<String, String> getSpellModelMapping() {
        return SPELL_ID_TO_MODEL_PATH;
    }

    private static ModelResourceLocation scrollItemKey() {
        return new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "scroll"), "inventory");
    }

    private static ModelResourceLocation standaloneModelLocation(String itemPath) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ZoltraakCinematicMod.MODID, "item/" + itemPath));
    }

    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (String modelPath : SPELL_ID_TO_MODEL_PATH.values()) {
            event.register(standaloneModelLocation(modelPath));
        }
    }

    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        var models = event.getModels();
        ModelResourceLocation scrollKey = scrollItemKey();
        BakedModel originalScrollModel = models.get(scrollKey);
        if (originalScrollModel == null) {
            return;
        }

        Map<String, BakedModel> spellModels = new HashMap<>();
        for (Map.Entry<String, String> entry : SPELL_ID_TO_MODEL_PATH.entrySet()) {
            var loc = standaloneModelLocation(entry.getValue());
            BakedModel baked = models.get(loc);
            if (baked != null) {
                spellModels.put(entry.getKey(), baked);
            }
        }

        if (!spellModels.isEmpty()) {
            models.put(scrollKey, new PerSpellScrollBakedModel(originalScrollModel, Collections.unmodifiableMap(spellModels)));
        }
    }

    private static final class PerSpellScrollBakedModel extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides;

        private PerSpellScrollBakedModel(BakedModel originalModel, Map<String, BakedModel> spellModels) {
            super(originalModel);
            this.overrides = new PerSpellScrollOverrides(originalModel, spellModels);
        }

        @Override
        public ItemOverrides getOverrides() {
            return this.overrides;
        }
    }

    private static final class PerSpellScrollOverrides extends ItemOverrides {
        private final BakedModel delegateModel;
        private final Map<String, BakedModel> spellModels;

        private PerSpellScrollOverrides(BakedModel delegateModel, Map<String, BakedModel> spellModels) {
            super();
            this.delegateModel = delegateModel;
            this.spellModels = spellModels;
        }

        @Override
        @Nullable
        public BakedModel resolve(
                BakedModel model,
                ItemStack stack,
                @Nullable ClientLevel level,
                @Nullable LivingEntity entity,
                int seed
        ) {
            try {
                if (stack != null && !stack.isEmpty() && ISpellContainer.isSpellContainer(stack)) {
                    ISpellContainer container = ISpellContainer.get(stack);
                    if (container != null && !container.isEmpty()) {
                        SpellData spellData = container.getSpellAtIndex(0);
                        if (spellData != null && spellData != SpellData.EMPTY) {
                            AbstractSpell spell = spellData.getSpell();
                            if (spell != null && spell != SpellRegistry.none()) {
                                String spellId = spell.getSpellId();
                                BakedModel custom = this.spellModels.get(spellId);
                                if (custom != null) {
                                    return custom;
                                }
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Fall back seamlessly to Iron's Spells 'n Spellbooks default scroll rendering on malformed stacks.
            }
            try {
                ItemOverrides delegateOverrides = this.delegateModel.getOverrides();
                if (delegateOverrides != null) {
                    return delegateOverrides.resolve(this.delegateModel, stack, level, entity, seed);
                }
            } catch (Throwable ignored) {
                // Fall back to the wrapped base model if a third-party delegate wrapper misbehaves.
            }
            return this.delegateModel;
        }
    }
}
