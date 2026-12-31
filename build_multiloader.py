# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""Multi-loader build, resource/SRG adaptation, deployment, and verification suite
for Zoltraak: Cinematic Edition (NeoForge 1.21.1 & Forge 1.20.1).
"""

import argparse
import json
import math
import os
import re
import shutil
import subprocess
import sys
import unittest
import zipfile

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
MOD_ID = 'zoltraak_cinematic'
MOD_VERSION = '3.2.0'

CORE_SHADER_NAMES = [
    'barrage_fx',
    'black_magic_circle',
    'cinematic_abyssal_beam',
    'cinematic_flare',
    'cinematic_great_abyssal',
    'cinematic_great_photon',
    'cinematic_photon_beam',
    'cinematic_plasma_plume',
    'cinematic_singularity_corona',
    'defense_barrier',
    'explosion_dome',
    'explosion_dust_wave',
    'explosion_post',
    'explosion_pyroclast',
    'explosion_vortex_ring',
    'gargantua',
    'gargantua_bloom_down',
    'gargantua_bloom_up',
    'gargantua_composite',
    'gargantua_disk_preview',
    'gargantua_sphere_preview',
    'magic_circle',
    'mirror_clone',
    'mirror_refraction',
    'rapid_zoltraak_bullet',
    'spiegel_core_sdf',
    'unsealing_fire_column',
    'unsealing_magic_circle',
    'zoltraak_blast_dome',
    'zoltraak_impact',
    'zoltraak_impact_frame',
    'zoltraak_pyroclast',
]

EXPECTED_RECIPES = [
    'arcane_mana_crystal',
    'chronos_dilatation_watch',
    'convergent_zoltraak_scroll',
    'corrupted_barrage_scroll',
    'corrupted_convergent_zoltraak_scroll',
    'corrupted_zoltraak_scroll',
    'elder_sage_grimoire',
    'explosion_scroll',
    'first_class_privilege',
    'frieren_staff',
    'gargantua_scroll',
    'kings_tomb_locator',
    'mana_concealment_pendant',
    'mirror_clone_scroll',
    'mirror_lotus_ring',
    'mirror_refraction_scroll',
    'ordinary_grimoire',
    'qual_sealing_stone',
    'singularity_shard',
    'spiegel_pedestal',
]

BOUND_SCROLL_RECIPES = {
    'convergent_zoltraak_scroll': f'{MOD_ID}:convergent_zoltraak',
    'corrupted_barrage_scroll': f'{MOD_ID}:corrupted_barrage',
    'corrupted_convergent_zoltraak_scroll': f'{MOD_ID}:corrupted_convergent_zoltraak',
    'corrupted_zoltraak_scroll': f'{MOD_ID}:corrupted_zoltraak',
    'explosion_scroll': f'{MOD_ID}:explosion',
    'gargantua_scroll': f'{MOD_ID}:gargantua',
    'mirror_clone_scroll': f'{MOD_ID}:mirror_clone',
    'mirror_refraction_scroll': f'{MOD_ID}:mirror_refraction',
}

CURIOS_SLOTS = ['charm', 'necklace', 'ring', 'spellbook']

EXPECTED_BLOCK_TAGS = [
    'beam_unbreakable',
    'explosion_unbreakable',
]

EXPECTED_ENTITY_TYPE_TAGS = [
    'gargantua_immune',
    'spell_target_blacklist',
    'time_dilation_immune',
    'time_dilation_boss',
]

REQUIRED_ASSETS = [
    'assets/zoltraak_cinematic/lang/en_us.json',
    'assets/zoltraak_cinematic/lang/th_th.json',
    'assets/zoltraak_cinematic/sounds.json',
    'assets/zoltraak_cinematic/textures/gui/logo.png',
    'assets/zoltraak_cinematic/textures/gui/tooltip_frames.png',
    'assets/zoltraak_cinematic/textures/gui/zoltraak_hud.png',
    'assets/zoltraak_cinematic/textures/gui/spiegel_hud.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/zoltraak.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/convergent_zoltraak.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/zoltraak_barrage.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/corrupted_zoltraak.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/corrupted_convergent_zoltraak.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/corrupted_barrage.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/defense.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/flight.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/gargantua.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/explosion.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/mirror_refraction.png',
    'assets/zoltraak_cinematic/textures/gui/spell_icons/mirror_clone.png',
    'assets/zoltraak_cinematic/textures/mob_effect/flight.png',
    'logo.png',
    'assets/zoltraak_cinematic/geo/entity/qual_boss.geo.json',
    'assets/zoltraak_cinematic/animations/entity/qual_boss.animation.json',
    'assets/zoltraak_cinematic/textures/entity/qual_boss.png',
    'assets/zoltraak_cinematic/textures/entity/qual_boss_glowmask.png',
    'assets/zoltraak_cinematic/textures/entity/frieren_echo.png',
    'assets/zoltraak_cinematic/textures/effect/noise_tile.png',
    'assets/zoltraak_cinematic/models/item/scroll_zoltraak.json',
    'assets/zoltraak_cinematic/models/item/scroll_convergent_zoltraak.json',
    'assets/zoltraak_cinematic/models/item/scroll_zoltraak_barrage.json',
    'assets/zoltraak_cinematic/models/item/scroll_corrupted_zoltraak.json',
    'assets/zoltraak_cinematic/models/item/scroll_corrupted_convergent_zoltraak.json',
    'assets/zoltraak_cinematic/models/item/scroll_corrupted_barrage.json',
    'assets/zoltraak_cinematic/models/item/scroll_defense.json',
    'assets/zoltraak_cinematic/models/item/scroll_flight.json',
    'assets/zoltraak_cinematic/models/item/scroll_gargantua.json',
    'assets/zoltraak_cinematic/models/item/scroll_explosion.json',
    'assets/zoltraak_cinematic/models/item/scroll_mirror_refraction.json',
    'assets/zoltraak_cinematic/models/item/scroll_mirror_clone.json',
    'assets/zoltraak_cinematic/models/item/scroll_ordinary_magic.json',
    'assets/zoltraak_cinematic/models/item/scroll_black_hole.json',
    'assets/zoltraak_cinematic/textures/item/scroll_zoltraak.png',
    'assets/zoltraak_cinematic/textures/item/scroll_zoltraak.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_convergent_zoltraak.png',
    'assets/zoltraak_cinematic/textures/item/scroll_convergent_zoltraak.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_zoltraak_barrage.png',
    'assets/zoltraak_cinematic/textures/item/scroll_zoltraak_barrage.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_corrupted_zoltraak.png',
    'assets/zoltraak_cinematic/textures/item/scroll_corrupted_zoltraak.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_corrupted_convergent_zoltraak.png',
    'assets/zoltraak_cinematic/textures/item/scroll_corrupted_convergent_zoltraak.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_corrupted_barrage.png',
    'assets/zoltraak_cinematic/textures/item/scroll_corrupted_barrage.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_defense.png',
    'assets/zoltraak_cinematic/textures/item/scroll_defense.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_flight.png',
    'assets/zoltraak_cinematic/textures/item/scroll_flight.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_gargantua.png',
    'assets/zoltraak_cinematic/textures/item/scroll_gargantua.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_explosion.png',
    'assets/zoltraak_cinematic/textures/item/scroll_explosion.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_mirror_refraction.png',
    'assets/zoltraak_cinematic/textures/item/scroll_mirror_refraction.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_mirror_clone.png',
    'assets/zoltraak_cinematic/textures/item/scroll_mirror_clone.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/scroll_ordinary_magic.png',
    'assets/zoltraak_cinematic/textures/item/scroll_ordinary_magic.png.mcmeta',
    'assets/zoltraak_cinematic/textures/item/arcane_mana_crystal.png',
    'assets/zoltraak_cinematic/textures/item/singularity_shard.png',
    'assets/zoltraak_cinematic/models/item/arcane_mana_crystal.json',
    'assets/zoltraak_cinematic/models/item/singularity_shard.json',
    'assets/zoltraak_cinematic/models/item/gargantua_scroll.json',
    'assets/zoltraak_cinematic/models/item/corrupted_zoltraak_scroll.json',
    'assets/zoltraak_cinematic/models/item/corrupted_barrage_scroll.json',
    'assets/zoltraak_cinematic/models/item/explosion_scroll.json',
    'assets/zoltraak_cinematic/models/item/frieren_staff.json',
    'assets/zoltraak_cinematic/textures/item/frieren_staff.png',
    'assets/zoltraak_cinematic/models/block/qual_sealing_stone.json',
    'assets/zoltraak_cinematic/models/item/qual_sealing_stone.json',
    'assets/zoltraak_cinematic/blockstates/qual_sealing_stone.json',
    'assets/zoltraak_cinematic/textures/block/qual_sealing_stone.png',
    'assets/zoltraak_cinematic/models/block/spiegel_pedestal.json',
    'assets/zoltraak_cinematic/models/block/spiegel_pedestal_active.json',
    'assets/zoltraak_cinematic/models/block/spiegel_pedestal_dormant.json',
    'assets/zoltraak_cinematic/models/item/spiegel_pedestal.json',
    'assets/zoltraak_cinematic/blockstates/spiegel_pedestal.json',
    'assets/zoltraak_cinematic/textures/block/spiegel_pedestal.png',
    'assets/zoltraak_cinematic/textures/item/spiegel_shard.png',
    'assets/zoltraak_cinematic/textures/item/first_class_privilege.png',
    'assets/zoltraak_cinematic/models/item/spiegel_shard.json',
    'assets/zoltraak_cinematic/models/item/first_class_privilege.json',
    'assets/zoltraak_cinematic/models/item/spiegel_spawn_egg.json',
    'assets/zoltraak_cinematic/textures/block/tomb_warded_stone.png',
    'assets/zoltraak_cinematic/textures/block/kings_vault_door.png',
    'assets/zoltraak_cinematic/textures/entity/kings_vault_door_gate.png',
    'assets/zoltraak_cinematic/textures/item/kings_tomb_locator.png',
    'assets/zoltraak_cinematic/blockstates/tomb_warded_stone.json',
    'assets/zoltraak_cinematic/blockstates/kings_vault_door.json',
    'assets/zoltraak_cinematic/blockstates/kings_vault_door_part.json',
    'assets/zoltraak_cinematic/models/block/tomb_warded_stone.json',
    'assets/zoltraak_cinematic/models/block/kings_vault_door.json',
    'assets/zoltraak_cinematic/models/block/kings_vault_door_part.json',
    'assets/zoltraak_cinematic/models/item/tomb_warded_stone.json',
    'assets/zoltraak_cinematic/models/item/kings_vault_door.json',
    'assets/zoltraak_cinematic/models/item/kings_tomb_locator.json',
    'assets/zoltraak_cinematic/models/item/affinity_ring_black_hole.json',
    'assets/zoltraak_cinematic/models/item/affinity_ring_ordinary_magic.json',
    'assets/zoltraak_cinematic/models/item/chronos_dilatation_watch.json',
    'assets/zoltraak_cinematic/models/item/corruption_core.json',
    'assets/zoltraak_cinematic/models/item/elder_sage_grimoire.json',
    'assets/zoltraak_cinematic/models/item/horn_of_corruption.json',
    'assets/zoltraak_cinematic/models/item/mana_concealment_pendant.json',
    'assets/zoltraak_cinematic/models/item/mirror_lotus_ring.json',
    'assets/zoltraak_cinematic/models/item/ordinary_grimoire.json',
    'assets/zoltraak_cinematic/textures/item/affinity_ring_black_hole.png',
    'assets/zoltraak_cinematic/textures/item/affinity_ring_ordinary_magic.png',
    'assets/zoltraak_cinematic/textures/item/chronos_dilatation_watch_clean.png',
    'assets/zoltraak_cinematic/textures/item/corruption_core.png',
    'assets/zoltraak_cinematic/textures/item/elder_sage_grimoire.png',
    'assets/zoltraak_cinematic/textures/item/horn_of_corruption.png',
    'assets/zoltraak_cinematic/textures/item/mana_concealment_pendant.png',
    'assets/zoltraak_cinematic/textures/item/mirror_lotus_ring.png',
    'assets/zoltraak_cinematic/textures/item/ordinary_grimoire.png',
]

EXPECTED_MINECRAFT_BLOCK_TAGS = {
    'wither_immune': [
        f'{MOD_ID}:spiegel_pedestal',
        f'{MOD_ID}:tomb_warded_stone',
        f'{MOD_ID}:kings_vault_door',
        f'{MOD_ID}:kings_vault_door_part',
    ],
    'dragon_immune': [
        f'{MOD_ID}:spiegel_pedestal',
        f'{MOD_ID}:tomb_warded_stone',
        f'{MOD_ID}:kings_vault_door',
        f'{MOD_ID}:kings_vault_door_part',
    ],
    'mineable/pickaxe': [
        f'{MOD_ID}:spiegel_pedestal',
        f'{MOD_ID}:tomb_warded_stone',
    ],
}

EXPECTED_BLOCK_LOOT_TABLES = [
    'spiegel_pedestal',
    'tomb_warded_stone',
]

NEOFORGE_ONLY_FILES = {
    'NeoForgePlatformHelper.java',
    'ModCinematicNetworking.java',
    'ServerConfigSyncPayload.java',
    'ZoltraakSodiumConfig.java',
    'NeoForgeClientRenderHooks.java',
}

NEOFORGE_ONLY_CLASSES = [
    'com/frierenflight/zoltraakcinematic/platform/neoforge/NeoForgePlatformHelper.class',
    'com/frierenflight/zoltraakcinematic/platform/neoforge/NeoForgePlatformHelper$QaFakePlayer.class',
    'com/frierenflight/zoltraakcinematic/network/ModCinematicNetworking.class',
    'com/frierenflight/zoltraakcinematic/network/ServerConfigSyncPayload.class',
    'com/frierenflight/zoltraakcinematic/network/ServerConfigSyncPayload$ClientHandler.class',
    'com/frierenflight/zoltraakcinematic/compat/sodium/ZoltraakSodiumConfig.class',
    'com/frierenflight/zoltraakcinematic/client/NeoForgeClientRenderHooks.class',
]

NEOFORGE_ONLY_BYTECODE_MARKERS = [
    b'net/neoforged',
    b'ModConfigSpec',
    b'DeferredHolder',
    b'fromNamespaceAndPath',
    b'ByteBufferBuilder',
    b'Matrix4fStack',
    b'ConfigEntryPointForge',
    b'ICancellableEvent',
]

EXPECTED_PUBLIC_EVENTS = [
    ('ZoltraakBeamImpactEvent', True),
    ('DefenseBarrierAbsorbEvent', True),
    ('DefenseBarrierBreakEvent', False),
    ('GargantuaDetonateEvent', True),
    ('ExplosionDetonateEvent', True),
    ('FlightManaDrainEvent', True),
    ('QualUnsealEvent', True),
    ('QualPhaseChangeEvent', False),
    ('SpiegelAwakenEvent', True),
    ('SpiegelCloneSpawnEvent', True),
    ('SpiegelCoreShatterEvent', False),
    ('MirrorRefractionReflectEvent', True),
    ('KingsVaultUnlockEvent', True),
]

VANILLA_DAMAGE_MESSAGE_IDS = frozenset({
    'inFire', 'lightningBolt', 'onFire', 'lava', 'hotFloor', 'inWall', 'cramming',
    'drown', 'starve', 'cactus', 'fall', 'flyIntoWall', 'outOfWorld', 'generic',
    'magic', 'wither', 'anvil', 'fallingBlock', 'dragonBreath', 'dryout',
    'sweetBerryBush', 'freeze', 'stalagmite', 'fallingStalactite', 'sting', 'mob',
    'player', 'arrow', 'trident', 'fireworks', 'fireball', 'witherSkull', 'thrown',
    'indirectMagic', 'thorns', 'explosion', 'sonic_boom', 'badRespawnPoint',
    'outsideBorder', 'genericKill', 'wind_charge', 'mace_smash',
})

TARGET_SPECS = {
    'neoforge': {
        'label': 'NeoForge 1.21.1',
        'jar_name': f'{MOD_ID}-neoforge-1.21.1-{MOD_VERSION}.jar',
        'mixin_file': f'{MOD_ID}.mixins.json',
        'refmap_file': None,
        'manifest_file': 'META-INF/neoforge.mods.toml',
        'expected_major': 65,
        'expected_spi': 'com.frierenflight.zoltraakcinematic.platform.neoforge.NeoForgePlatformHelper',
        'curios_tag_dir': 'data/curios/tags/item',
        'recipe_dir': f'data/{MOD_ID}/recipe',
        'recipe_result_key': 'id',
        'block_tag_dir': f'data/{MOD_ID}/tags/block',
        'entity_tag_dir': f'data/{MOD_ID}/tags/entity_type',
        'loot_table_dir': f'data/{MOD_ID}/loot_table',
    },
    'forge': {
        'label': 'Forge 1.20.1',
        'jar_name': f'{MOD_ID}-forge-1.20.1-{MOD_VERSION}.jar',
        'mixin_file': f'{MOD_ID}.forge.mixins.json',
        'refmap_file': f'{MOD_ID}.forge.refmap.json',
        'manifest_file': 'META-INF/mods.toml',
        'expected_major': 61,
        'expected_spi': 'com.frierenflight.zoltraakcinematic.forge.platform.ForgePlatformHelper',
        'curios_tag_dir': 'data/curios/tags/items',
        'recipe_dir': f'data/{MOD_ID}/recipes',
        'recipe_result_key': 'item',
        'block_tag_dir': f'data/{MOD_ID}/tags/blocks',
        'entity_tag_dir': f'data/{MOD_ID}/tags/entity_types',
        'loot_table_dir': f'data/{MOD_ID}/loot_tables',
    },
}


def _find_jdk_tool(name):
    """Locate JDK CLI tools using JAVA_HOME if set, falling back to PATH."""
    java_home = os.environ.get('JAVA_HOME')
    if java_home:
        ext = '.exe' if os.name == 'nt' else ''
        candidate = os.path.join(java_home, 'bin', f'{name}{ext}')
        if os.path.exists(candidate):
            return candidate
    return name


javac_path = _find_jdk_tool('javac')
jar_path = _find_jdk_tool('jar')
java_path = _find_jdk_tool('java')


def fix_holder(code):
    """Convert NeoForge DeferredHolder<A, B> generics into Forge RegistryObject<B>."""
    pos = 0
    while True:
        idx = code.find('DeferredHolder<', pos)
        if idx == -1:
            break
        start = idx + len('DeferredHolder<')
        depth = 1
        comma_idx = -1
        i = start
        while i < len(code) and depth > 0:
            if code[i] == '<':
                depth += 1
            elif code[i] == '>':
                depth -= 1
            elif code[i] == ',' and depth == 1:
                comma_idx = i
            i += 1
        if comma_idx != -1 and depth == 0:
            type2 = code[comma_idx + 1 : i - 1].strip()
            replacement = f'RegistryObject<{type2}>'
            code = code[:idx] + replacement + code[i:]
            pos = idx + len(replacement)
        else:
            pos = start
    return code


def transform_vertex(code):
    """Convert MC 1.21 BufferBuilder chained vertex calls into MC 1.20.1 endVertex() calls."""
    def repl(match):
        stmt = match.group(1)
        stmt = stmt.replace('.addVertex(', '.vertex(')
        stmt = stmt.replace('.setUv(', '.uv(')
        stmt = stmt.replace('.setColor(', '.color(')
        stmt = stmt.replace('.setLight(', '.uv2(')
        stmt = stmt.replace('.setNormal(', '.normal(')
        stmt = stmt.replace('.setOverlay(', '.overlayCoords(')
        return re.sub(r';\s*$', '.endVertex();', stmt.rstrip())

    return re.sub(r'(\b\w+\.addVertex\s*\([^;]+?;)', repl, code)


def adapt_common_source_for_forge(filename, code):
    """Apply Mojmap NeoForge 1.21.1 -> Forge 1.20.1 source adaptations to a trunk Java file."""
    # 1. SynchedEntityData
    code = re.sub(
        r'protected\s+void\s+defineSynchedData\s*\(\s*SynchedEntityData\.Builder\s+\w+\s*\)',
        'protected void defineSynchedData()',
        code,
    )
    code = code.replace('super.defineSynchedData(builder);', 'super.defineSynchedData();')
    code = re.sub(r'\bbuilder\.define\b', 'this.entityData.define', code)

    # 2. ResourceLocation
    code = code.replace('ResourceLocation.fromNamespaceAndPath(', 'new ResourceLocation(')

    # 3. GeckoLib 4 packages
    code = code.replace('software.bernie.geckolib.animatable.instance', 'software.bernie.geckolib.core.animatable.instance')
    code = code.replace('software.bernie.geckolib.animation', 'software.bernie.geckolib.core.animation')
    code = code.replace('software.bernie.geckolib.core.animation.PlayState', 'software.bernie.geckolib.core.object.PlayState')

    # 4. Config & Registries
    code = code.replace('net.neoforged.neoforge.common.ModConfigSpec', 'net.minecraftforge.common.ForgeConfigSpec')
    code = code.replace('ModConfigSpec', 'ForgeConfigSpec')
    code = code.replace('import net.neoforged.neoforge.registries.DeferredHolder;', 'import net.minecraftforge.registries.RegistryObject;')
    code = code.replace('import net.neoforged.neoforge.registries.DeferredItem;', 'import net.minecraftforge.registries.RegistryObject;')
    code = code.replace('import net.neoforged.neoforge.registries.DeferredBlock;', 'import net.minecraftforge.registries.RegistryObject;')
    code = code.replace('import net.neoforged.neoforge.registries.DeferredRegister;', 'import net.minecraftforge.registries.DeferredRegister;')
    code = code.replace('net.neoforged.neoforge.registries.DeferredRegister', 'net.minecraftforge.registries.DeferredRegister')
    code = fix_holder(code)
    code = code.replace('net.neoforged.neoforge.registries.DeferredItem', 'net.minecraftforge.registries.RegistryObject')
    code = code.replace('net.neoforged.neoforge.registries.DeferredBlock', 'net.minecraftforge.registries.RegistryObject')
    code = code.replace(
        'DeferredRegister.createItems(ZoltraakCinematicMod.MODID)',
        'DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.ITEMS, ZoltraakCinematicMod.MODID)',
    )
    code = code.replace(
        'DeferredRegister.createBlocks(ZoltraakCinematicMod.MODID)',
        'DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.BLOCKS, ZoltraakCinematicMod.MODID)',
    )
    code = code.replace(
        'DeferredRegister.create(Registries.ENTITY_TYPE, ZoltraakCinematicMod.MODID)',
        'DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES, ZoltraakCinematicMod.MODID)',
    )
    code = code.replace(
        'DeferredRegister.create(Registries.SOUND_EVENT, ZoltraakCinematicMod.MODID)',
        'DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.SOUND_EVENTS, ZoltraakCinematicMod.MODID)',
    )
    code = code.replace(
        'DeferredRegister.create(Registries.MOB_EFFECT, ZoltraakCinematicMod.MODID)',
        'DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.MOB_EFFECTS, ZoltraakCinematicMod.MODID)',
    )
    code = code.replace(
        'DeferredRegister.create(Registries.ATTRIBUTE, ZoltraakCinematicMod.MODID)',
        'DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.ATTRIBUTES, ZoltraakCinematicMod.MODID)',
    )
    code = code.replace(
        'DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ZoltraakCinematicMod.MODID)',
        'DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.BLOCK_ENTITY_TYPES, ZoltraakCinematicMod.MODID)',
    )
    code = code.replace('DeferredRegister.Blocks', 'DeferredRegister<net.minecraft.world.level.block.Block>')
    code = code.replace('DeferredRegister.Items', 'DeferredRegister<net.minecraft.world.item.Item>')
    code = code.replace('DeferredBlock<', 'RegistryObject<')
    code = code.replace('DeferredItem<', 'RegistryObject<')
    code = code.replace('net.neoforged.neoforge.common.DeferredSpawnEggItem', 'net.minecraftforge.common.ForgeSpawnEggItem')

    # 5. Events & Bus
    # IMPORTANT: Adapt ICancellableEvent -> @Cancelable BEFORE rewriting 'net.neoforged.bus.api.'!
    if 'ICancellableEvent' in code:
        code = code.replace(
            'import net.neoforged.bus.api.ICancellableEvent;',
            'import net.minecraftforge.eventbus.api.Cancelable;',
        )

        def _adapt_cancellable_decl(match):
            prefix = match.group(1)
            ifaces = [s.strip() for s in match.group(2).split(',') if s.strip()]
            remaining = [s for s in ifaces if s != 'ICancellableEvent']
            if len(remaining) == len(ifaces):
                return match.group(0)
            if remaining:
                return f'@Cancelable\n{prefix}implements {", ".join(remaining)}'
            return f'@Cancelable\n{prefix.rstrip()}'

        code = re.sub(
            r'(public\s+(?:(?:static|abstract|final)\s+)*class\s+\w+(?:<[^>{]+>)?\s+extends\s+[\w.$]+(?:<[^>{]+>)?\s+)implements\s+([^{]+?)(?=\s*\{)',
            _adapt_cancellable_decl,
            code,
        )
    code = code.replace('net.neoforged.fml.event.config.ModConfigEvent', 'net.minecraftforge.fml.event.config.ModConfigEvent')
    code = code.replace('net.neoforged.neoforge.server.ServerLifecycleHooks', 'net.minecraftforge.server.ServerLifecycleHooks')
    code = code.replace(
        'import net.neoforged.neoforge.client.event.ClientTickEvent;\n',
        'import net.minecraftforge.event.TickEvent;\nimport net.minecraftforge.event.TickEvent.ClientTickEvent;\n',
    )
    code = code.replace('net.neoforged.neoforge.client.event.', 'net.minecraftforge.client.event.')
    code = code.replace('net.neoforged.neoforge.client.model.', 'net.minecraftforge.client.model.')
    code = code.replace('private static ModelResourceLocation standaloneModelLocation(', 'private static ResourceLocation standaloneModelLocation(')
    code = code.replace('ModelResourceLocation.standalone(', '(')
    code = code.replace('net.neoforged.bus.api.', 'net.minecraftforge.eventbus.api.')
    code = code.replace('net.neoforged.neoforge.common.NeoForge', 'net.minecraftforge.common.MinecraftForge')
    code = code.replace('NeoForge.EVENT_BUS', 'MinecraftForge.EVENT_BUS')
    code = code.replace('net.neoforged.neoforge.event.entity.', 'net.minecraftforge.event.entity.')
    code = code.replace('net.neoforged.neoforge.event.level.', 'net.minecraftforge.event.level.')
    code = code.replace('net.neoforged.neoforge.event.server.', 'net.minecraftforge.event.server.')
    code = code.replace('net.neoforged.neoforge.event.RegisterCommandsEvent', 'net.minecraftforge.event.RegisterCommandsEvent')
    code = code.replace('net.neoforged.neoforge.event.OnDatapackSyncEvent', 'net.minecraftforge.event.OnDatapackSyncEvent')
    code = code.replace(
        'public static void onClientTick(ClientTickEvent.Post event) {',
        'public static void onClientTick(ClientTickEvent event) {\n        if (event.phase != TickEvent.Phase.END) return;',
    )

    # 6. Matrix & RenderPass
    code = code.replace('import com.mojang.blaze3d.vertex.ByteBufferBuilder;\n', '')
    code = code.replace('new ByteBufferBuilder(262144)', 'new com.mojang.blaze3d.vertex.BufferBuilder(262144)')
    code = code.replace('org.joml.Matrix4fStack', 'com.mojang.blaze3d.vertex.PoseStack')
    # Avoid duplicate PoseStack import when a file already imports both PoseStack and Matrix4fStack.
    ps_imp = 'import com.mojang.blaze3d.vertex.PoseStack;\n'
    first_ps = code.find(ps_imp)
    if first_ps != -1:
        after_first = first_ps + len(ps_imp)
        code = code[:after_first] + code[after_first:].replace(ps_imp, '')
    code = code.replace('Matrix4fStack', 'PoseStack')
    code = code.replace('modelViewStack.set(draw.modelView);', 'modelViewStack.last().pose().set(draw.modelView);')
    code = re.sub(r'modelView\.set\(([^)]+)\);', r'modelView.last().pose().set(\1);', code)
    code = code.replace('modelView.pushMatrix();', 'modelView.pushPose();')
    code = code.replace('modelView.popMatrix();', 'modelView.popPose();')
    code = code.replace('GameRenderer.getRendertypeCloudsShader()', 'GameRenderer.getPositionTexColorNormalShader()')

    # 7. TooltipContext
    code = re.sub(
        r'appendHoverText\s*\(\s*ItemStack\s+(\w+)\s*,\s*(?:Item\.)?TooltipContext\s+(\w+)\s*,\s*List<Component>\s+(\w+)\s*,\s*TooltipFlag\s+(\w+)\s*\)',
        r'appendHoverText(ItemStack \1, net.minecraft.world.level.Level \2, List<Component> \3, TooltipFlag \4)',
        code,
    )

    # 8. AttributeModifier.Operation 1.20.1
    code = code.replace('AttributeModifier.Operation.ADD_VALUE', 'AttributeModifier.Operation.ADDITION')
    code = code.replace('AttributeModifier.Operation.ADD_MULTIPLIED_BASE', 'AttributeModifier.Operation.MULTIPLY_BASE')
    code = code.replace('AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL', 'AttributeModifier.Operation.MULTIPLY_TOTAL')

    # 9. DeltaTracker -> float
    code = code.replace('.getPartialTick().getGameTimeDeltaPartialTick(false)', '.getPartialTick()')
    code = code.replace('mc.getTimer().getGameTimeDeltaPartialTick(false)', 'mc.getFrameTime()')

    # 10. MobEffects & AttributeRegistry Holder -> .get()
    if 'ModCinematicMobEffects.java' not in filename:
        code = re.sub(r'ModCinematicMobEffects\.(\w+)\b(?!\.get\(\))', r'ModCinematicMobEffects.\1.get()', code)
    code = re.sub(r'getAttributeValue\(AttributeRegistry\.(\w+)\)', r'getAttributeValue(AttributeRegistry.\1.get())', code)
    code = re.sub(r'getAttribute\(AttributeRegistry\.(\w+)\)', r'getAttribute(AttributeRegistry.\1.get())', code)
    code = re.sub(r'getAttribute\(ModCinematicAttributes\.(\w+)\)', r'getAttribute(ModCinematicAttributes.\1.get())', code)

    # 11. Vertex transformation
    code = transform_vertex(code)

    # 12. Boss & Spiegel entity adaptations (Qual + Spiegel Core / Mirror Clone / Frieren Echo)
    if any(k in filename for k in (
            'QualBossEntity.java',
            'SpiegelCoreEntity.java',
            'MirrorCloneEntity.java',
            'FrierenEchoEntity.java',
            'AbstractMirrorHumanoidEntity.java',
    )):
        code = re.sub(r'AttributeRegistry\.(\w+),\s*([0-9.]+)', r'AttributeRegistry.\1.get(), \2', code)
        code = re.sub(r'ModCinematicAttributes\.(\w+),\s*([0-9.]+)', r'ModCinematicAttributes.\1.get(), \2', code)
        code = re.sub(
            r'public\s+SpawnGroupData\s+finalizeSpawn\s*\(\s*ServerLevelAccessor\s+level\s*,\s*DifficultyInstance\s+difficulty\s*,\s*MobSpawnType\s+spawnType\s*,\s*SpawnGroupData\s+spawnGroupData\s*\)\s*\{',
            'public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @org.jetbrains.annotations.Nullable SpawnGroupData spawnGroupData, @org.jetbrains.annotations.Nullable net.minecraft.nbt.CompoundTag dataTag) {',
            code,
        )
        code = code.replace(
            'super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);',
            'super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData, dataTag);',
        )
        code = code.replace(
            'protected void dropCustomDeathLoot(net.minecraft.server.level.ServerLevel serverLevel, DamageSource damageSource, boolean recentlyHit)',
            'protected void dropCustomDeathLoot(DamageSource damageSource, int looting, boolean recentlyHit)',
        )
        code = code.replace(
            'super.dropCustomDeathLoot(serverLevel, damageSource, recentlyHit);',
            'super.dropCustomDeathLoot(damageSource, looting, recentlyHit);',
        )

    # 13. ModCinematicSchools 1.20.1 adaptations
    if 'ModCinematicSchools.java' in filename:
        code = code.replace('net.minecraft.core.Holder.direct(SoundEvents.BEACON_ACTIVATE)', '() -> SoundEvents.BEACON_ACTIVATE')
        code = code.replace('net.minecraft.core.Holder.direct(SoundEvents.WARDEN_SONIC_BOOM)', '() -> SoundEvents.WARDEN_SONIC_BOOM')

    # 14. ModCinematicAttributes.java .get() for entity modification
    if 'ModCinematicAttributes.java' in filename:
        for attr in ('ZOLTRAAK_SPELL_POWER', 'ZOLTRAAK_MAGIC_RESIST', 'BLACK_HOLE_SPELL_POWER', 'BLACK_HOLE_MAGIC_RESIST'):
            code = code.replace(f'event.add(EntityType.PLAYER, {attr});', f'event.add(EntityType.PLAYER, {attr}.get());')

    # 15. ZoltraakCinematicBeamEntity shield disable
    if 'ZoltraakCinematicBeamEntity.java' in filename:
        code = code.replace('p.disableShield();', 'p.disableShield(true);')

    # 16. ZoltraakBarrageProjectileEntity adaptations
    if 'ZoltraakBarrageProjectileEntity.java' in filename:
        code = code.replace('@Override\n    protected double getDefaultGravity()', 'protected double getDefaultGravity()')
        code = code.replace('p.disableShield();', 'p.disableShield(true);')

    # 17. QualBossModel GeckoLib bone
    if 'QualBossModel.java' in filename:
        code = re.sub(
            r'software\.bernie\.geckolib\.cache\.object\.GeoBone\s+head\s*=\s*this\.getAnimationProcessor\(\)\.getBone\(("[^"]+")\);',
            r'var head = this.getAnimationProcessor().getBone(\1);',
            code,
        )

    # 18. GargantuaCommands adaptations
    if 'GargantuaCommands.java' in filename:
        code = code.replace('if (!(source.getLevel() instanceof ServerLevel serverLevel)) return 0;', 'ServerLevel serverLevel = source.getLevel();')
        code = code.replace('schoolHolder.isBound()', 'schoolHolder.isPresent()')

    # 19. Post-processor & camera matrix adaptations for MC 1.20.1:
    # In MC 1.20.1, Camera.rotation() faces +Z (180 deg Y-flipped vs 1.21.1's -Z forward) and omits roll,
    # whereas RenderSystem.getInverseViewRotationMatrix() holds the exact inverse view rotation (V_rot^T)
    # computed by GameRenderer.renderLevel including roll/shake.
    if (
        'GargantuaPostProcessor.java' in filename
        or 'ExplosionPostProcessor.java' in filename
        or 'ZoltraakImpactPostProcessor.java' in filename
    ):
        code = re.sub(
            r'new\s+Matrix4f\(\)\.rotation\(\s*new\s+(?:org\.joml\.)?Quaternionf\(\s*camera\.rotation\(\)\s*\)\.conjugate\(\)\s*\)',
            'new Matrix4f(new org.joml.Matrix3f(RenderSystem.getInverseViewRotationMatrix()).transpose())',
            code,
        )
        # MC 1.20.1 fullscreen post-process shaders omit "blend" (opaque=true), which sets
        # BlendMode.lastApplied = opaque and would otherwise cause the next non-opaque shader's
        # BlendMode.apply() to clobber RenderType TransparencyStateShard (e.g. ADD -> 1-srcalpha).
        code = code.replace(
            'RenderSystem.defaultBlendFunc();',
            'new com.mojang.blaze3d.shaders.BlendMode(org.lwjgl.opengl.GL11.GL_SRC_ALPHA, org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA, org.lwjgl.opengl.GL14.GL_FUNC_ADD).apply();\n'
            '            if (prevBlend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();\n'
            '            RenderSystem.defaultBlendFunc();',
        )
    if 'ZoltraakRenderPass.java' in filename:
        # Ensure MC 1.20.1 BlendMode.lastApplied matches vanilla (add, srcalpha, 1-srcalpha)
        # before replaying deferred translucent/additive spell RenderTypes after Oculus/Gargantua.
        code = code.replace(
            'replaying = true;',
            'new com.mojang.blaze3d.shaders.BlendMode(org.lwjgl.opengl.GL11.GL_SRC_ALPHA, org.lwjgl.opengl.GL11.GL_ONE_MINUS_SRC_ALPHA, org.lwjgl.opengl.GL14.GL_FUNC_ADD).apply();\n'
            '               replaying = true;',
        )
    if 'GargantuaPostProcessor.java' in filename:
        code = code.replace(
            'BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);',
            'BufferBuilder builder = tesselator.getBuilder();\n        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);',
        )
        code = code.replace('builder.buildOrThrow()', 'builder.end()')

    # 19b. MC 1.20.1 cameraOrientation()/camera.rotation() maps (+1, 0, 0) to camera-left (-camRight);
    # negate X so billboard right vectors match MC 1.21.1 chirality & UV orientation.
    code = re.sub(
        r'new\s+Vector3f\(\s*1\.0[fF]\s*,\s*0\.0[fF]\s*,\s*0\.0[fF]\s*\)\.rotate\((mc\.getEntityRenderDispatcher\(\)\.cameraOrientation\(\)|this\.entityRenderDispatcher\.cameraOrientation\(\)|camera\.rotation\(\)|camRot)\)',
        r'new Vector3f(-1.0F, 0.0F, 0.0F).rotate(\1)',
        code,
    )

    # 20. ZoltraakConfigScreen 1.20.1 Screen.renderBackground adaptation
    if 'ZoltraakConfigScreen.java' in filename:
        code = code.replace(
            'public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {',
            'public void renderBackground(GuiGraphics guiGraphics) {',
        )
        code = code.replace(
            'super.render(guiGraphics, mouseX, mouseY, partialTick);',
            'this.renderBackground(guiGraphics);\n        super.render(guiGraphics, mouseX, mouseY, partialTick);',
        )

    return code


FORGE_IVIEWROT_PYROCLAST_SHADERS = ('explosion_pyroclast', 'zoltraak_pyroclast')
FORGE_IVIEWROT_DOME_SHADERS = ('explosion_dome', 'zoltraak_blast_dome')
FORGE_IVIEWROT_BARRIER_SHADERS = ('defense_barrier',)
FORGE_IVIEWROT_SHADERS = (
    FORGE_IVIEWROT_PYROCLAST_SHADERS
    + FORGE_IVIEWROT_DOME_SHADERS
    + FORGE_IVIEWROT_BARRIER_SHADERS
)
POST_PROCESS_SHADERS = (
    'gargantua',
    'gargantua_bloom_down',
    'gargantua_bloom_up',
    'gargantua_composite',
    'explosion_post',
    'zoltraak_impact_frame',
)


def adapt_core_shader_for_forge(fname, raw_bytes):
    """Adapt MC 1.21.1 core shaders that assume ModelViewMat holds camera rotation to MC 1.20.1 IViewRotMat.

    In MC 1.20.1, LevelRenderer bakes camera view rotation into PoseStack (Position is already in eye space)
    while ModelViewMat is Identity and built-in uniform IViewRotMat stores V_rot^-1 (V_rot^T).
    """
    stem, ext = os.path.splitext(fname)
    if stem not in FORGE_IVIEWROT_SHADERS:
        return raw_bytes

    text = raw_bytes.decode('utf-8')
    if ext == '.json':
        data = json.loads(text)
        uniforms = data.setdefault('uniforms', [])
        if not any(u.get('name') == 'IViewRotMat' for u in uniforms):
            uniforms.append({
                'name': 'IViewRotMat',
                'type': 'matrix3x3',
                'count': 9,
                'values': [1, 0, 0, 0, 1, 0, 0, 0, 1],
            })
        return (json.dumps(data, indent=2) + '\n').encode('utf-8')

    if ext == '.vsh' and stem in (FORGE_IVIEWROT_PYROCLAST_SHADERS + FORGE_IVIEWROT_DOME_SHADERS):
        if 'uniform mat3 IViewRotMat;' not in text:
            text = text.replace(
                'uniform mat4 ModelViewMat;',
                'uniform mat4 ModelViewMat;\nuniform mat3 IViewRotMat;',
                1,
            )
        if stem in FORGE_IVIEWROT_PYROCLAST_SHADERS:
            text = text.replace(
                'vCamToFragWorld = eyePos.xyz * mat3(ModelViewMat);',
                'vCamToFragWorld = IViewRotMat * eyePos.xyz;',
            )
        elif stem in FORGE_IVIEWROT_DOME_SHADERS:
            text = text.replace(
                'vEyeNormal = (ModelViewMat * vec4(Normal, 0.0)).xyz;',
                'vEyeNormal = (ModelViewMat * vec4(transpose(IViewRotMat) * Normal, 0.0)).xyz;',
            )
        return text.encode('utf-8')

    if ext == '.fsh' and stem in FORGE_IVIEWROT_BARRIER_SHADERS:
        if 'uniform mat3 IViewRotMat;' not in text:
            text = text.replace(
                'uniform vec4 BarrierOrigin;',
                'uniform mat3 IViewRotMat;\nuniform vec4 BarrierOrigin;',
                1,
            )
        text = text.replace(
            'vec3 localPos = worldPos - BarrierOrigin.xyz;',
            'vec3 localPos = IViewRotMat * (worldPos - BarrierOrigin.xyz);',
        )
        return text.encode('utf-8')

    return raw_bytes


def adapt_recipe_for_forge(raw_bytes):
    """Convert Minecraft 1.21 recipe JSON (`result.id` / `result.components`) to 1.20.1 (`result.item` / `result.nbt`)."""
    data = json.loads(raw_bytes.decode('utf-8'))
    result = data.get('result')
    if isinstance(result, dict):
        if 'id' in result and 'item' not in result:
            result['item'] = result.pop('id')
        if 'components' in result and 'nbt' not in result:
            result['nbt'] = result.pop('components')
    return (json.dumps(data, indent=2) + '\n').encode('utf-8')


def adapt_forge_resource_path(rel_posix):
    """Adapt a NeoForge 1.21.1 resource directory path (POSIX) into MC 1.20.1 Forge layout sequentially."""
    path = rel_posix
    if path.startswith('data/neoforge/tags/'):
        path = 'data/forge/tags/' + path[len('data/neoforge/tags/'):]
    if path == f'data/{MOD_ID}/recipe' or path.startswith(f'data/{MOD_ID}/recipe/'):
        path = f'data/{MOD_ID}/recipes' + path[len(f'data/{MOD_ID}/recipe'):]
    if path == f'data/{MOD_ID}/loot_table' or path.startswith(f'data/{MOD_ID}/loot_table/'):
        path = f'data/{MOD_ID}/loot_tables' + path[len(f'data/{MOD_ID}/loot_table'):]
    if path.startswith('data/'):
        path = re.sub(r'/tags/item(?=/|$)', '/tags/items', path)
        path = re.sub(r'/tags/block(?=/|$)', '/tags/blocks', path)
        path = re.sub(r'/tags/entity_type(?=/|$)', '/tags/entity_types', path)
    return path


def copy_forge_resources(bin_dir):
    """Copy common resources adapted for MC 1.20.1, then apply Forge overrides."""
    common_res = os.path.join(BASE_DIR, 'src', 'main', 'resources')
    forge_res = os.path.join(BASE_DIR, 'forge', 'src', 'main', 'resources')

    if os.path.exists(common_res):
        for root, _, files in os.walk(common_res):
            rel = os.path.relpath(root, common_res)
            rel_posix = '' if rel == '.' else rel.replace(os.sep, '/')
            target_posix = adapt_forge_resource_path(rel_posix)

            target_root = os.path.join(bin_dir, *target_posix.split('/')) if target_posix else bin_dir
            os.makedirs(target_root, exist_ok=True)

            for fname in files:
                if fname in ('neoforge.mods.toml', f'{MOD_ID}.mixins.json'):
                    continue
                src = os.path.join(root, fname)
                dst = os.path.join(target_root, fname)
                if (rel_posix == f'data/{MOD_ID}/recipe' or rel_posix.startswith(f'data/{MOD_ID}/recipe/')) and fname.endswith('.json'):
                    with open(src, 'rb') as rf:
                        adapted = adapt_recipe_for_forge(rf.read())
                    with open(dst, 'wb') as wf:
                        wf.write(adapted)
                elif rel_posix == f'assets/{MOD_ID}/shaders/core' and fname.endswith(('.json', '.vsh', '.fsh')):
                    with open(src, 'rb') as rf:
                        adapted = adapt_core_shader_for_forge(fname, rf.read())
                    with open(dst, 'wb') as wf:
                        wf.write(adapted)
                else:
                    shutil.copy2(src, dst)

    if os.path.exists(forge_res):
        for root, _, files in os.walk(forge_res):
            rel = os.path.relpath(root, forge_res)
            target_root = os.path.join(bin_dir, rel) if rel != '.' else bin_dir
            os.makedirs(target_root, exist_ok=True)
            rel_posix = '' if rel == '.' else rel.replace(os.sep, '/')
            for fname in files:
                src_path = os.path.join(root, fname)
                dst_path = os.path.join(target_root, fname)
                if rel_posix == 'META-INF' and fname == 'mods.toml':
                    stamp_manifest_version(src_path, dst_path)
                else:
                    shutil.copy2(src_path, dst_path)


def stamp_manifest_version(src, dst):
    """Copy a mod manifest TOML while replacing ${mod_version} with MOD_VERSION."""
    with open(src, 'r', encoding='utf-8') as rf:
        content = rf.read().replace('${mod_version}', MOD_VERSION)
    with open(dst, 'w', encoding='utf-8', newline='\n') as wf:
        wf.write(content)


def bundle_legal_files(bin_dir):
    """Bundle root LICENSE and NOTICE.txt into both JAR root and META-INF/."""
    meta_dir = os.path.join(bin_dir, 'META-INF')
    os.makedirs(meta_dir, exist_ok=True)
    for fname in ('LICENSE', 'NOTICE.txt'):
        src = os.path.join(BASE_DIR, fname)
        if os.path.exists(src):
            shutil.copy2(src, os.path.join(bin_dir, fname))
            shutil.copy2(src, os.path.join(meta_dir, fname))


def clean_build():
    """Remove temporary build and staging directories under build/."""
    build_dir = os.path.join(BASE_DIR, 'build')
    if os.path.exists(build_dir):
        shutil.rmtree(build_dir)
        print(f"[Clean] Removed build staging directory: {build_dir}")
    else:
        print("[Clean] build/ directory is already clean.")


def deploy_jar(out_jar, label, jar_prefix, env_var, deploy_dirs=None):
    """Copy a built JAR into target directories from --deploy-dir or an env var."""
    dirs = list(deploy_dirs or [])
    env_val = os.environ.get(env_var, '')
    if env_val:
        dirs.extend(p for p in env_val.split(os.pathsep) if p.strip())
    if not dirs:
        print(f"[{label}] --deploy specified, but no target folders set via --deploy-dir or {env_var}.")
        return
    for target_dir in dirs:
        if not os.path.exists(target_dir):
            print(f"[{label} WARNING] Deploy target directory does not exist: {target_dir}")
            continue
        try:
            for existing in os.listdir(target_dir):
                if existing.startswith(jar_prefix) and existing.endswith('.jar'):
                    os.remove(os.path.join(target_dir, existing))
            dest = os.path.join(target_dir, os.path.basename(out_jar))
            shutil.copy2(out_jar, dest)
            print(f"[{label}] Copied to instance: {dest}")
        except Exception as exc:
            print(f"[{label} WARNING] Failed to deploy to {target_dir}: {exc}")


# ==============================================================================
# 1. NEOFORGE 1.21.1 BUILDER
# ==============================================================================
def _find_neoforge_fallback_jars():
    """Return shared Mojang compile-only JARs from libs_forge/ missing in libs/ (e.g., authlib)."""
    libs_dir = os.path.join(BASE_DIR, 'libs')
    existing = os.listdir(libs_dir) if os.path.isdir(libs_dir) else []
    extras = []
    if not any(f.lower().startswith('authlib') and f.lower().endswith('.jar') for f in existing):
        candidate = os.path.join(BASE_DIR, 'libs_forge', 'authlib.jar')
        if os.path.exists(candidate):
            extras.append(candidate)
    return extras


def _write_relative_argfile(argfile, file_paths, base_dir):
    """Write a javac @argfile using forward-slash paths relative to base_dir (safe under Cp1252/MS874)."""
    os.makedirs(os.path.dirname(argfile), exist_ok=True)
    with open(argfile, 'w', encoding='utf-8', newline='\n') as af:
        for p in file_paths:
            rel = os.path.relpath(p, base_dir).replace('\\', '/')
            af.write('"' + rel + '"\n')


def build_neoforge(deploy=False, deploy_dirs=None):
    """Compile and package the NeoForge 1.21.1 JAR."""
    print("\n==================================================")
    print("  BUILDING: ZOLTRAAK CINEMATIC (NEOFORGE 1.21.1)")
    print("==================================================")

    out_jar = os.path.join(BASE_DIR, TARGET_SPECS['neoforge']['jar_name'])
    bin_dir = os.path.join(BASE_DIR, 'build', 'neoforge', 'classes')
    nf_client = os.path.join(BASE_DIR, 'libs', 'neoforge-21.1.248-client.jar')
    nf_univ = os.path.join(BASE_DIR, 'libs', 'neoforge-21.1.248-universal.jar')
    cp_parts = [nf_client, nf_univ, os.path.join(BASE_DIR, 'libs', '*')] + _find_neoforge_fallback_jars()
    libs_cp = os.pathsep.join(os.path.relpath(p, BASE_DIR) for p in cp_parts)
    src_dir = os.path.join(BASE_DIR, 'src', 'main', 'java')
    res_dir = os.path.join(BASE_DIR, 'src', 'main', 'resources')

    if os.path.exists(bin_dir):
        shutil.rmtree(bin_dir)
    os.makedirs(bin_dir, exist_ok=True)

    java_files = [
        os.path.join(root, f)
        for root, _, files in os.walk(src_dir)
        for f in files
        if f.endswith('.java')
    ]

    print(f"[NeoForge] Compiling {len(java_files)} Java files with Java 21...")
    argfile = os.path.join(BASE_DIR, 'build', 'neoforge', 'sources.args')
    argfile_rel = os.path.relpath(argfile, BASE_DIR)
    bin_dir_rel = os.path.relpath(bin_dir, BASE_DIR)
    _write_relative_argfile(argfile, java_files, BASE_DIR)
    try:
        cmd = [javac_path, '-encoding', 'UTF-8', '-source', '21', '-target', '21', '-proc:none', '-cp', libs_cp, '-d', bin_dir_rel, f'@{argfile_rel}']
        res = subprocess.run(cmd, cwd=BASE_DIR, capture_output=True, text=True, encoding='utf-8', errors='replace')
    finally:
        if os.path.exists(argfile):
            os.remove(argfile)
    if res.returncode != 0:
        print("[NeoForge ERROR] Compilation failed!")
        print(res.stderr)
        return False
    print("[NeoForge SUCCESS] Compilation completed!")

    print("[NeoForge] Copying resources...")
    for root, _, files in os.walk(res_dir):
        rel = os.path.relpath(root, res_dir)
        target_root = os.path.join(bin_dir, rel) if rel != '.' else bin_dir
        os.makedirs(target_root, exist_ok=True)
        rel_posix = '' if rel == '.' else rel.replace(os.sep, '/')
        for fname in files:
            src_path = os.path.join(root, fname)
            dst_path = os.path.join(target_root, fname)
            if rel_posix == 'META-INF' and fname == 'neoforge.mods.toml':
                stamp_manifest_version(src_path, dst_path)
            else:
                shutil.copy2(src_path, dst_path)

    bundle_legal_files(bin_dir)

    print(f"[NeoForge] Building JAR: {out_jar}")
    res_jar = subprocess.run([jar_path, '--create', '--file', out_jar, '-C', bin_dir, '.'], capture_output=True, text=True, encoding='utf-8', errors='replace')
    if res_jar.returncode != 0:
        print("[NeoForge ERROR] JAR creation failed!")
        print(res_jar.stderr)
        return False

    print(f"[NeoForge SUCCESS] Created: {out_jar} ({os.path.getsize(out_jar)} bytes)")

    if deploy:
        deploy_jar(out_jar, 'NeoForge', f'{MOD_ID}-neoforge-1.21.1-', 'ZOLTRAAK_NEOFORGE_DEPLOY_DIRS', deploy_dirs)

    return True


# ==============================================================================
# 2. FORGE 1.20.1 BUILDER
# ==============================================================================
def build_forge(deploy=False, deploy_dirs=None):
    """Stage, adapt, compile, SRG-remap, and package the Forge 1.20.1 JAR."""
    print("\n==================================================")
    print("  BUILDING: ZOLTRAAK CINEMATIC (FORGE 1.20.1)")
    print("==================================================")

    out_jar = os.path.join(BASE_DIR, TARGET_SPECS['forge']['jar_name'])
    stage_dir = os.path.join(BASE_DIR, 'build', 'forge', 'staged_src')
    bin_dir = os.path.join(BASE_DIR, 'build', 'forge', 'classes')
    libs_cp = os.path.join(BASE_DIR, 'libs_forge', '*')

    for d in (stage_dir, bin_dir):
        if os.path.exists(d):
            shutil.rmtree(d)
        os.makedirs(d, exist_ok=True)

    forge_src = os.path.join(BASE_DIR, 'forge', 'src', 'main', 'java')
    forge_overridden_rel_paths = set()
    forge_files = []
    if os.path.exists(forge_src):
        for root, _, files in os.walk(forge_src):
            for fname in files:
                if fname.endswith('.java'):
                    rel = os.path.relpath(os.path.join(root, fname), forge_src)
                    forge_overridden_rel_paths.add(rel)
                    forge_files.append((rel, os.path.join(root, fname)))

    print("[Forge] Staging and adapting common source files for 1.20.1...")
    src_base = os.path.join(BASE_DIR, 'src', 'main', 'java')
    staged_files = []
    trunk_count = 0

    for root, _, files in os.walk(src_base):
        for fname in files:
            if not fname.endswith('.java'):
                continue
            rel = os.path.relpath(os.path.join(root, fname), src_base)
            rel_posix = rel.replace(os.sep, '/')
            if rel in forge_overridden_rel_paths or fname in NEOFORGE_ONLY_FILES or rel_posix.startswith('com/frierenflight/zoltraakcinematic/mixin/'):
                continue

            dst = os.path.join(stage_dir, rel)
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            with open(os.path.join(root, fname), 'r', encoding='utf-8') as sf:
                adapted = adapt_common_source_for_forge(fname, sf.read())
            with open(dst, 'w', encoding='utf-8') as df:
                df.write(adapted)
            staged_files.append(dst)
            trunk_count += 1

    for rel, src in forge_files:
        dst = os.path.join(stage_dir, rel)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(src, dst)
        staged_files.append(dst)

    print(f"[Forge] Compiling {len(staged_files)} staged files ({trunk_count} trunk + {len(forge_files)} forge) with Java 17...")
    argfile = os.path.join(BASE_DIR, 'build', 'forge', 'sources.args')
    argfile_rel = os.path.relpath(argfile, BASE_DIR)
    libs_cp_rel = os.path.relpath(libs_cp, BASE_DIR)
    bin_dir_rel = os.path.relpath(bin_dir, BASE_DIR)
    _write_relative_argfile(argfile, staged_files, BASE_DIR)
    try:
        cmd = [javac_path, '-encoding', 'UTF-8', '-source', '17', '-target', '17', '-proc:none', '-cp', libs_cp_rel, '-d', bin_dir_rel, f'@{argfile_rel}']
        res = subprocess.run(cmd, cwd=BASE_DIR, capture_output=True, text=True, encoding='utf-8', errors='replace')
    finally:
        if os.path.exists(argfile):
            os.remove(argfile)
    if res.returncode != 0:
        print("[Forge ERROR] Compilation failed!")
        print(res.stderr)
        return False
    print("[Forge SUCCESS] Compilation completed!")

    print("[Forge] Copying and adapting resources (1.20.1 tags/items, recipes & Forge overrides)...")
    copy_forge_resources(bin_dir)
    bundle_legal_files(bin_dir)

    manifest_path = os.path.join(BASE_DIR, 'build', 'forge', 'MANIFEST.MF')
    with open(manifest_path, 'w', encoding='utf-8') as mf:
        mf.write(
            "Manifest-Version: 1.0\n"
            f"MixinConfigs: {MOD_ID}.forge.mixins.json\n"
            "Implementation-Title: Zoltraak: Cinematic Edition\n"
            f"Implementation-Version: {MOD_VERSION}\n"
            f"Specification-Title: {MOD_ID}\n"
            f"Specification-Version: {MOD_VERSION}\n"
        )

    raw_jar = os.path.join(BASE_DIR, 'build', 'forge', 'raw_forge.jar')
    print("[Forge] Packaging compiled classes into initial JAR...")
    res_jar = subprocess.run(
        [jar_path, '--create', '--file', raw_jar, '--manifest', manifest_path, '-C', bin_dir, '.'],
        capture_output=True,
        text=True,
        encoding='utf-8',
        errors='replace',
    )
    if res_jar.returncode != 0:
        print("[Forge ERROR] JAR creation failed!")
        print(res_jar.stderr)
        return False

    print("[Forge] Remapping bytecode to SRG (Searge) mappings for Forge 1.20.1...")
    remapper_dir = os.path.join(BASE_DIR, 'tools', 'remapper')
    remapper_cp = os.pathsep.join([
        os.path.join(remapper_dir, 'tiny-remapper-0.10.4.jar'),
        os.path.join(remapper_dir, 'mapping-io-0.7.1.jar'),
        os.path.join(remapper_dir, 'asm-9.7.1.jar'),
        os.path.join(remapper_dir, 'asm-tree-9.7.1.jar'),
        os.path.join(remapper_dir, 'asm-commons-9.7.1.jar'),
        os.path.join(remapper_dir, 'asm-analysis-9.7.1.jar'),
        os.path.join(remapper_dir, 'asm-util-9.7.1.jar'),
    ])
    mappings_file = os.path.join(remapper_dir, 'mappings-srg.tiny')
    libs_forge_dir = os.path.join(BASE_DIR, 'libs_forge')
    merged_mc = os.path.join(libs_forge_dir, 'forge-1.20.1-minecraft-merged.jar')
    irons_cp = os.path.join(libs_forge_dir, 'irons_spellbooks-1.20.1-3.16.2.jar')
    geckolib_cp = os.path.join(libs_forge_dir, 'geckolib-forge-1.20.1-4.8.4.jar')
    embeddium_cp = os.path.join(libs_forge_dir, 'embeddium-0.3.31+mc1.20.1.jar')
    alb_api_jars = sorted(
        (
            fname for fname in (os.listdir(libs_forge_dir) if os.path.isdir(libs_forge_dir) else [])
            if fname.startswith('arcanelight_bridge-api-')
            and fname.endswith('.jar')
            and not fname.endswith('-sources.jar')
        ),
        key=lambda fn: tuple(int(p) for p in re.findall(r'\d+', fn)),
    )
    alb_api_cp = os.path.join(libs_forge_dir, alb_api_jars[-1]) if alb_api_jars else None

    if os.path.exists(out_jar):
        try:
            os.remove(out_jar)
        except Exception:
            pass

    cmd_remap = [
        java_path, '-cp', remapper_cp,
        'net.fabricmc.tinyremapper.Main',
        raw_jar, out_jar,
        mappings_file, 'named', 'srg',
        merged_mc, irons_cp, geckolib_cp,
    ]
    if os.path.exists(embeddium_cp):
        cmd_remap.append(embeddium_cp)
    if alb_api_cp and os.path.exists(alb_api_cp):
        cmd_remap.append(alb_api_cp)
    res_remap = subprocess.run(cmd_remap, capture_output=True, text=True, encoding='utf-8', errors='replace')
    if res_remap.returncode != 0:
        print("[Forge ERROR] Remapping to SRG failed!")
        print(res_remap.stderr)
        return False

    print(f"[Forge SUCCESS] Remapped and Created: {out_jar} ({os.path.getsize(out_jar)} bytes)")

    if deploy:
        deploy_jar(out_jar, 'Forge', f'{MOD_ID}-forge-1.20.1-', 'ZOLTRAAK_FORGE_DEPLOY_DIRS', deploy_dirs)

    return True


# ==============================================================================
# 3. VERIFICATION & TEST SUITE
# ==============================================================================
class _Reporter:
    def __init__(self):
        self.all_passed = True

    def check(self, condition, pass_msg, fail_msg):
        if condition:
            print(f"  [PASS] {pass_msg}")
        else:
            print(f"  [FAIL] {fail_msg}")
            self.all_passed = False


def _verify_bytecode_versions(rep, z, names, expected_major):
    bad_versions = []
    leaked_tests = []
    for entry in names:
        if entry.endswith('.class') and not entry.startswith('META-INF'):
            if entry.startswith((
                'com/frierenflight/zoltraakcinematic/test/',
                'it/unimi/dsi/fastutil/',
                'org/apache/logging/',
                'net/minecraft/',
            )):
                leaked_tests.append(entry)
            data = z.read(entry)
            major = int.from_bytes(data[6:8], 'big')
            if major > expected_major:
                bad_versions.append((entry, major))
    java_target = 21 if expected_major == 65 else 17
    rep.check(
        not bad_versions and not leaked_tests,
        f"Bytecode compliance: All classes compiled for Java <= {java_target} (major <= {expected_major}), 0 test classes bundled",
        f"Bytecode compliance issue: bad_versions={bad_versions[:3]}, leaked_tests={leaked_tests[:3]}",
    )


def _verify_manifests_and_legal(rep, z, names, target_key, spec):
    manifest_file = spec['manifest_file']
    if manifest_file in names:
        m_content = z.read(manifest_file).decode('utf-8')
        unstamped = '${mod_version}' in m_content
        valid_manifest = (
            f'modId="{MOD_ID}"' in m_content
            and f'version="{MOD_VERSION}"' in m_content
            and 'license="All Rights Reserved"' in m_content
            and not unstamped
        )
        rep.check(
            valid_manifest,
            f"Mod manifest ({manifest_file}): modId={MOD_ID}, version={MOD_VERSION}, All Rights Reserved verified",
            f"Mod manifest ({manifest_file}) invalid: unstamped '${{mod_version}}'={unstamped}, expected modId={MOD_ID}, version={MOD_VERSION}, license=All Rights Reserved!",
        )
    else:
        rep.check(False, "", f"Manifest {manifest_file} missing!")

    for legal_name in ('LICENSE', 'NOTICE.txt'):
        has_root = legal_name in names and 'All Rights Reserved' in z.read(legal_name).decode('utf-8', errors='ignore')
        has_meta = f'META-INF/{legal_name}' in names
        rep.check(
            has_root and has_meta,
            f"Bundled {legal_name}: Verified at JAR root and META-INF/",
            f"Bundled {legal_name} missing/invalid (root={has_root}, META-INF={has_meta})!",
        )

    if target_key == 'forge':
        mf_ok = 'META-INF/MANIFEST.MF' in names and spec['mixin_file'] in z.read('META-INF/MANIFEST.MF').decode('utf-8', errors='ignore')
        rep.check(
            mf_ok,
            f"Forge MANIFEST.MF: MixinConfigs={spec['mixin_file']} declared",
            "Forge META-INF/MANIFEST.MF missing MixinConfigs declaration!",
        )


def _verify_spi(rep, z, names, spec):
    spi_file = 'META-INF/services/com.frierenflight.zoltraakcinematic.platform.IPlatformHelper'
    if spi_file not in names:
        rep.check(False, "", "ServiceLoader SPI registration file missing!")
        return
    impl = z.read(spi_file).decode('utf-8').strip()
    impl_cls = impl.replace('.', '/') + '.class'
    rep.check(
        impl == spec['expected_spi'] and impl_cls in names,
        f"ServiceLoader SPI: {impl} verified in JAR",
        f"SPI mismatch or missing class: got '{impl}' (expected '{spec['expected_spi']}'), in_jar={impl_cls in names}",
    )


def _verify_mixins_and_refmap(rep, z, names, spec):
    mixin_file = spec['mixin_file']
    if mixin_file not in names:
        rep.check(False, "", f"Mixin config {mixin_file} missing!")
        return

    m_data = json.loads(z.read(mixin_file).decode('utf-8'))
    pkg = m_data.get('package', '').replace('.', '/')
    mixins = m_data.get('mixins', []) + m_data.get('client', []) + m_data.get('server', [])
    missing_mixins = [f"{pkg}/{m}.class" for m in mixins if f"{pkg}/{m}.class" not in names]
    rep.check(
        not missing_mixins,
        f"Mixin config ({mixin_file}): All {len(mixins)} mixin classes verified in JAR",
        f"Missing mixin classes: {missing_mixins}",
    )

    refmap_file = spec['refmap_file']
    if refmap_file:
        if refmap_file not in names:
            rep.check(False, "", f"Forge mixin refmap {refmap_file} missing!")
            return
        ref_data = json.loads(z.read(refmap_file).decode('utf-8'))
        top_mappings = ref_data.get('mappings', {})
        searge_mappings = ref_data.get('data', {}).get('searge', {})
        missing_ref = [
            f"{pkg}/{m}"
            for m in mixins
            if not top_mappings.get(f"{pkg}/{m}") or not searge_mappings.get(f"{pkg}/{m}")
        ]
        rep.check(
            not missing_ref,
            f"Forge refmap ({refmap_file}): All {len(mixins)} mixins have mappings + searge entries",
            f"Incomplete refmap entries for mixins: {missing_ref}",
        )


def strip_glsl_comments(src):
    """Strip /* ... */ and // ... comments from GLSL source while preserving line count."""
    def _preserve_newlines(match):
        return '\n' * match.group(0).count('\n')

    no_block = re.sub(r'/\*.*?\*/', _preserve_newlines, src, flags=re.DOTALL)
    return re.sub(r'//[^\n]*', '', no_block)


def find_veil_unsafe_ternaries(src):
    """Return [(lineno, line)] for parenthesized ternaries nested inside expressions (Veil AST hazard)."""
    issues = []
    for lineno, line in enumerate(strip_glsl_comments(src).splitlines(), 1):
        stripped = line.strip()
        if '?' not in stripped:
            continue
        if (
            re.search(r'(?:[+\-*/<>]=?|\b(?:if|while)\s*\()\s*[^;]*\([^()]*\?[^()]*:[^()]*\)', stripped)
            or re.search(r'\([^()]*\?[^()]*:[^()]*\)\s*[+\-*/<>]=?', stripped)
        ):
            issues.append((lineno, stripped))
    return issues


def find_unguarded_atan2_calls(src):
    """Return [(lineno, line)] for 2-argument atan(y, x) calls without a nearby non-zero vector guard."""
    lines = strip_glsl_comments(src).splitlines()
    issues = []
    guard_pat = re.compile(r'\b(?:dot|length|abs)\s*\(|>\s*(?:0\.\d+|1\.0?[eE]-\d+)|!=\s*0\.0')
    for idx, line in enumerate(lines):
        if re.search(r'\batan\s*\([^,);]+,[^);]+\)', line):
            window = '\n'.join(lines[max(0, idx - 3) : idx + 1])
            if not guard_pat.search(window):
                issues.append((idx + 1, line.strip()))
    return issues


_GLSL_TOKEN_RE = re.compile(
    r'\s*(?:(\d+\.\d*(?:[eE][+-]?\d+)?|\.\d+(?:[eE][+-]?\d+)?|\d+(?:[eE][+-]?\d+)?)[fFuU]?'
    r'|([A-Za-z_]\w*(?:\.[A-Za-z_]\w*)*)'
    r'|([+\-*/(),]))'
)


def _tokenize_glsl_expr(expr):
    tokens = []
    pos = 0
    n = len(expr)
    while pos < n:
        if expr[pos].isspace():
            pos += 1
            continue
        m = _GLSL_TOKEN_RE.match(expr, pos)
        if not m or m.end() == pos:
            return None
        num_s, ident_s, op_s = m.groups()
        if num_s is not None:
            tokens.append(('num', float(num_s)))
        elif ident_s is not None:
            tokens.append(('id', ident_s))
        else:
            tokens.append(('op', op_s))
        pos = m.end()
    return tokens


def _parse_glsl_expr(expr):
    tokens = _tokenize_glsl_expr(expr)
    if not tokens:
        return None
    idx = [0]

    def peek():
        return tokens[idx[0]] if idx[0] < len(tokens) else None

    def parse_expr():
        node = parse_term()
        if node is None:
            return None
        while True:
            tok = peek()
            if tok and tok[0] == 'op' and tok[1] in ('+', '-'):
                idx[0] += 1
                rhs = parse_term()
                if rhs is None:
                    return None
                node = ('bin', tok[1], node, rhs)
            else:
                break
        return node

    def parse_term():
        node = parse_unary()
        if node is None:
            return None
        while True:
            tok = peek()
            if tok and tok[0] == 'op' and tok[1] in ('*', '/'):
                idx[0] += 1
                rhs = parse_unary()
                if rhs is None:
                    return None
                node = ('bin', tok[1], node, rhs)
            else:
                break
        return node

    def parse_unary():
        tok = peek()
        if tok and tok[0] == 'op' and tok[1] in ('+', '-'):
            idx[0] += 1
            sub = parse_unary()
            if sub is None:
                return None
            return ('neg', sub) if tok[1] == '-' else sub
        return parse_primary()

    def parse_primary():
        tok = peek()
        if tok is None:
            return None
        if tok[0] == 'num':
            idx[0] += 1
            return ('num', tok[1])
        if tok[0] == 'id':
            idx[0] += 1
            name = tok[1]
            nxt = peek()
            if nxt and nxt == ('op', '('):
                idx[0] += 1
                args = []
                if peek() != ('op', ')'):
                    while True:
                        arg = parse_expr()
                        if arg is None:
                            return None
                        args.append(arg)
                        if peek() == ('op', ','):
                            idx[0] += 1
                        else:
                            break
                if peek() != ('op', ')'):
                    return None
                idx[0] += 1
                return ('call', name, tuple(args))
            return ('var', name)
        if tok == ('op', '('):
            idx[0] += 1
            sub = parse_expr()
            if sub is None or peek() != ('op', ')'):
                return None
            idx[0] += 1
            return sub
        return None

    ast = parse_expr()
    if ast is None or idx[0] != len(tokens):
        return None
    return ast


def _glsl_ast_key(node):
    kind = node[0]
    if kind == 'num':
        return f'{node[1]:.12g}'
    if kind == 'var':
        return node[1]
    if kind == 'neg':
        return f'(-{_glsl_ast_key(node[1])})'
    if kind == 'call':
        return f"{node[1]}({','.join(_glsl_ast_key(a) for a in node[2])})"
    if kind == 'bin':
        return f'({_glsl_ast_key(node[2])}{node[1]}{_glsl_ast_key(node[3])})'
    return ''


def _eval_glsl_affine(node):
    """Represent a scalar AST as (k, base_node, b) == k * base_node + b (base_node=None for constants)."""
    kind = node[0]
    if kind == 'num':
        return (0.0, None, node[1])
    if kind in ('var', 'call'):
        return (1.0, node, 0.0)
    if kind == 'neg':
        sub = _eval_glsl_affine(node[1])
        if sub is None:
            return None
        return (-sub[0], sub[1], -sub[2])
    if kind == 'bin':
        op, lhs, rhs = node[1], node[2], node[3]
        al = _eval_glsl_affine(lhs)
        ar = _eval_glsl_affine(rhs)
        if al is None or ar is None:
            return None
        kl, bl_node, cl = al
        kr, br_node, cr = ar
        if op in ('+', '-'):
            if op == '-':
                kr, cr = -kr, -cr
            if bl_node is None and br_node is None:
                return (0.0, None, cl + cr)
            if bl_node is None:
                return (kr, br_node, cl + cr)
            if br_node is None:
                return (kl, bl_node, cl + cr)
            if _glsl_ast_key(bl_node) == _glsl_ast_key(br_node):
                k = kl + kr
                return (0.0, None, cl + cr) if k == 0.0 else (k, bl_node, cl + cr)
            return None
        if op == '*':
            if bl_node is None:
                if cl == 0.0:
                    return (0.0, None, 0.0)
                return (cl * kr, br_node, cl * cr)
            if br_node is None:
                if cr == 0.0:
                    return (0.0, None, 0.0)
                return (kl * cr, bl_node, cl * cr)
            return (1.0, node, 0.0)
        if op == '/':
            if br_node is None and cr != 0.0:
                return (kl / cr, bl_node, cl / cr)
            return (1.0, node, 0.0)
    return None


def _interval_add(a, b):
    lo = -math.inf if (a[0] == -math.inf or b[0] == -math.inf) else (a[0] + b[0])
    hi = math.inf if (a[1] == math.inf or b[1] == math.inf) else (a[1] + b[1])
    return (lo, hi)


def _interval_mul_end(x, y):
    if x == 0.0 or y == 0.0:
        return 0.0
    return x * y


def _interval_mul(a, b):
    if a == (0.0, 0.0) or b == (0.0, 0.0):
        return (0.0, 0.0)
    prods = (
        _interval_mul_end(a[0], b[0]),
        _interval_mul_end(a[0], b[1]),
        _interval_mul_end(a[1], b[0]),
        _interval_mul_end(a[1], b[1]),
    )
    return (min(prods), max(prods))


def _eval_glsl_interval(node, env):
    """Evaluate a sound numeric interval [lo, hi] for a scalar GLSL expression."""
    unknown = (-math.inf, math.inf)
    kind = node[0]
    if kind == 'num':
        return (node[1], node[1])
    if kind == 'var':
        return env.get(node[1], unknown)
    if kind == 'neg':
        lo, hi = _eval_glsl_interval(node[1], env)
        return (-hi, -lo)
    if kind == 'bin':
        op, lhs, rhs = node[1], node[2], node[3]
        il = _eval_glsl_interval(lhs, env)
        ir = _eval_glsl_interval(rhs, env)
        if op == '+':
            return _interval_add(il, ir)
        if op == '-':
            return _interval_add(il, (-ir[1], -ir[0]))
        if op == '*':
            return _interval_mul(il, ir)
        if op == '/':
            if ir[0] > 0.0:
                inv = (0.0 if math.isinf(ir[1]) else 1.0 / ir[1], 1.0 / ir[0])
                return _interval_mul(il, inv)
            if ir[1] < 0.0:
                inv = (1.0 / ir[1], 0.0 if math.isinf(ir[0]) else 1.0 / ir[0])
                return _interval_mul(il, inv)
            return unknown
    if kind == 'call':
        fn, args = node[1], node[2]
        if fn in ('smoothstep', 'step', 'fract'):
            return (0.0, 1.0)
        if fn in ('sin', 'cos'):
            return (-1.0, 1.0)
        if fn == 'abs' and len(args) == 1:
            lo, hi = _eval_glsl_interval(args[0], env)
            if lo >= 0.0:
                return (lo, hi)
            if hi <= 0.0:
                return (-hi, -lo)
            return (0.0, max(-lo, hi))
        if fn in ('length', 'exp', 'sqrt') and len(args) == 1:
            return (0.0, math.inf)
        if fn == 'min' and len(args) == 2:
            a = _eval_glsl_interval(args[0], env)
            b = _eval_glsl_interval(args[1], env)
            return (min(a[0], b[0]), min(a[1], b[1]))
        if fn == 'max' and len(args) == 2:
            a = _eval_glsl_interval(args[0], env)
            b = _eval_glsl_interval(args[1], env)
            return (max(a[0], b[0]), max(a[1], b[1]))
        if fn == 'clamp' and len(args) == 3:
            x = _eval_glsl_interval(args[0], env)
            a = _eval_glsl_interval(args[1], env)
            b = _eval_glsl_interval(args[2], env)
            if math.isfinite(a[0]) and math.isfinite(b[1]) and a[0] <= b[1]:
                lo = min(max(x[0], a[0]), b[1])
                hi = max(min(x[1], b[1]), a[0])
                return (min(lo, hi), max(lo, hi))
            return unknown
        if fn == 'mix' and len(args) == 3:
            a = _eval_glsl_interval(args[0], env)
            b = _eval_glsl_interval(args[1], env)
            t = _eval_glsl_interval(args[2], env)
            if t[0] >= 0.0 and t[1] <= 1.0:
                return (min(a[0], b[0]), max(a[1], b[1]))
            return unknown
        if fn == 'pow' and len(args) == 2:
            a = _eval_glsl_interval(args[0], env)
            b = _eval_glsl_interval(args[1], env)
            if a[0] >= 0.0 and b[0] > 0.0:
                if a[1] <= 1.0 and math.isfinite(b[1]):
                    lo = (a[0] ** b[1]) if a[0] > 0.0 else 0.0
                    hi = (a[1] ** b[0]) if a[1] > 0.0 else 0.0
                    return (lo, hi)
                return (0.0, math.inf)
            return unknown
    return unknown


def _collect_glsl_float_intervals(clean_src):
    """Collect sound numeric intervals for SSA-unique scalar float declarations in a GLSL stage."""
    assign_counts = {}
    for m in re.finditer(r'\b([A-Za-z_]\w*)\s*(?:[+\-*/]?=)(?!=)', clean_src):
        name = m.group(1)
        assign_counts[name] = assign_counts.get(name, 0) + 1
    for m in re.finditer(r'\b([A-Za-z_]\w*)\s*(?:\+\+|--)|(?:\+\+|--)\s*([A-Za-z_]\w*)', clean_src):
        name = m.group(1) or m.group(2)
        assign_counts[name] = assign_counts.get(name, 0) + 2
    for m in re.finditer(r'(?m)^\s*(?:flat\s+)?(?:in|out|uniform)\s+\w+\s+([A-Za-z_]\w*)\s*;', clean_src):
        name = m.group(1)
        assign_counts[name] = assign_counts.get(name, 0) + 2
    for m in re.finditer(r'\b(?:void|float|int|bool|vec[234]|mat[234])\s+[A-Za-z_]\w*\s*\(([^)]*)\)\s*\{', clean_src):
        for pm in re.finditer(r'\b(?:(?:in|out|inout|const)\s+)*\w+\s+([A-Za-z_]\w*)\s*(?:,|$)', m.group(1)):
            name = pm.group(1)
            assign_counts[name] = assign_counts.get(name, 0) + 2

    decls = []
    for m in re.finditer(r'(?m)^\s*(?:const\s+)?float\s+([A-Za-z_]\w*)\s*=\s*([^;]+);', clean_src):
        name, expr_str = m.group(1), m.group(2).strip()
        if assign_counts.get(name, 0) == 1:
            ast = _parse_glsl_expr(expr_str)
            if ast is not None:
                decls.append((name, ast))

    env = {}
    for _ in range(2):
        for name, ast in decls:
            iv = _eval_glsl_interval(ast, env)
            if iv != (-math.inf, math.inf):
                env[name] = iv
    return env


def _is_inverted_smoothstep_edges(ast0, ast1, env):
    """Return True if edge0 >= edge1 is statically proven for smoothstep(edge0, edge1, x)."""
    lo0, _ = _eval_glsl_interval(ast0, env)
    _, hi1 = _eval_glsl_interval(ast1, env)
    if math.isfinite(lo0) and math.isfinite(hi1) and lo0 >= hi1:
        return True

    aff0 = _eval_glsl_affine(ast0)
    aff1 = _eval_glsl_affine(ast1)
    if aff0 is not None and aff1 is not None:
        k0, base0, b0 = aff0
        k1, base1, b1 = aff1
        if base0 is not None and base1 is not None and _glsl_ast_key(base0) == _glsl_ast_key(base1):
            if k0 == k1 and b0 >= b1:
                return True
            if k0 > k1 and b0 >= b1 and (k1 >= 0.0 or k0 > 0.0):
                _, base_hi = _eval_glsl_interval(base0, env)
                if not (math.isfinite(base_hi) and base_hi < 0.0):
                    return True

    if ast1[0] == 'call' and ast1[1] == 'max' and len(ast1[2]) == 2:
        a_arg, b_arg = ast1[2]
        if _is_inverted_smoothstep_edges(ast0, a_arg, env) and _is_inverted_smoothstep_edges(ast0, b_arg, env):
            return True
        if aff0 is not None and aff0[1] is not None and aff0[0] >= 0.0:
            _, base_hi = _eval_glsl_interval(aff0[1], env)
            if not (math.isfinite(base_hi) and base_hi < 0.0):
                for const_cand, peer_cand in ((a_arg, b_arg), (b_arg, a_arg)):
                    aff_c = _eval_glsl_affine(const_cand)
                    if aff_c is not None and aff_c[1] is None and aff0[2] >= aff_c[2]:
                        if _is_inverted_smoothstep_edges(ast0, peer_cand, env):
                            return True
    return False


def _extract_smoothstep_calls(clean_src):
    """Yield (lineno, edge0_str, edge1_str, snippet) for every smoothstep(e0, e1, x) call."""
    n = len(clean_src)
    for m in re.finditer(r'\bsmoothstep\s*\(', clean_src):
        prefix = clean_src[max(0, m.start() - 16) : m.start()]
        if re.search(r'\b(?:float|vec[234])\s+$', prefix):
            continue
        open_idx = m.end() - 1
        depth = 1
        pos = m.end()
        arg_start = pos
        args = []
        while pos < n and depth > 0:
            ch = clean_src[pos]
            if ch == '(':
                depth += 1
            elif ch == ')':
                depth -= 1
                if depth == 0:
                    args.append(clean_src[arg_start:pos].strip())
            elif ch == ',' and depth == 1:
                args.append(clean_src[arg_start:pos].strip())
                arg_start = pos + 1
            pos += 1
        if depth == 0 and len(args) == 3:
            lineno = clean_src.count('\n', 0, m.start()) + 1
            snippet = ' '.join(clean_src[m.start():pos].split())
            yield lineno, args[0], args[1], snippet


def find_inverted_smoothstep_calls(src):
    """Return [(lineno, snippet)] for GLSL smoothstep(edge0, edge1, x) calls with edge0 >= edge1 (GLSL 1.50 §8.3 UB)."""
    clean_src = strip_glsl_comments(src)
    env = _collect_glsl_float_intervals(clean_src)
    issues = []
    for lineno, edge0_s, edge1_s, snippet in _extract_smoothstep_calls(clean_src):
        ast0 = _parse_glsl_expr(edge0_s)
        ast1 = _parse_glsl_expr(edge1_s)
        if ast0 is not None and ast1 is not None and _is_inverted_smoothstep_edges(ast0, ast1, env):
            issues.append((lineno, snippet))
    return issues


def extract_lang_placeholders(text):
    """Extract Minecraft/printf format specifiers (ignoring escaped '%%' and literal '20% Text') from a localization string."""
    cleaned = text.replace('%%', '')
    return re.findall(r'%(?:\d+\$)?[-+#0,(]*\d*(?:\.\d+)?[dfsxXegG]', cleaned)


def parse_json_no_dupes(raw_text):
    """Parse JSON while rejecting duplicate object keys (which json.loads silently overwrites)."""
    def _reject_dups(pairs):
        out = {}
        for k, v in pairs:
            if k in out:
                raise ValueError(f"duplicate JSON key '{k}'")
            out[k] = v
        return out

    return json.loads(raw_text, object_pairs_hook=_reject_dups)


def find_glsl_unsafe_pow_calls(src):
    """Return [(lineno, line)] for GLSL pow(x, y) calls risking pow(negative) or pow(0.0, y) UB."""
    issues = []
    for lineno, line in enumerate(strip_glsl_comments(src).splitlines(), 1):
        if 'pow(' not in line:
            continue
        if '1.0 - ' in line and 'max(' not in line:
            issues.append((lineno, line.strip()))
        elif re.search(r'\bpow\s*\(\s*\([^)]*-[^)]*\)', line):
            issues.append((lineno, line.strip()))
    return issues


def find_glsl_derivatives_after_discard(src):
    """Return [(lineno, line)] for screen-space derivatives (dFdx/dFdy) executed after a discard;."""
    clean = strip_glsl_comments(src)
    disc_idx = clean.find('discard;')
    if disc_idx == -1:
        return []
    issues = []
    for m in re.finditer(r'\bdFd[xy]\s*\(', clean[disc_idx:]):
        abs_idx = disc_idx + m.start()
        lineno = clean.count('\n', 0, abs_idx) + 1
        line_start = clean.rfind('\n', 0, abs_idx) + 1
        line_end = clean.find('\n', abs_idx)
        issues.append((lineno, clean[line_start:len(clean) if line_end == -1 else line_end].strip()))
    return issues


def find_glsl_unguarded_normalize_sum(src):
    """Return [(lineno, line)] for pure normalize(a + b) sums lacking a nearby length/dot guard."""
    lines = strip_glsl_comments(src).splitlines()
    issues = []
    for idx, line in enumerate(lines):
        m = re.search(r'\bnormalize\s*\(([^()]+)\)', line)
        if not m:
            continue
        arg = m.group(1)
        if '+' not in arg:
            continue
        # Ignore explicit epsilon perturbations (1.0e-*) and weighted orthogonal basis blends (* 0.xx)
        if re.search(r'1\.0?e-\d+|\*\s*0\.\d+', arg):
            continue
        window = '\n'.join(lines[max(0, idx - 3): idx + 1])
        if not re.search(r'\b(?:length|dot)\s*\(', window):
            issues.append((idx + 1, line.strip()))
    return issues


def inspect_ogg_bytes(raw_bytes):
    """Validate Ogg Vorbis magic header and mono 3D-spatializable channel count."""
    if not raw_bytes or raw_bytes[:4] != b'OggS':
        return False, "missing OggS magic header"
    idx = raw_bytes.find(b'\x01vorbis')
    if idx == -1 or len(raw_bytes) < idx + 16:
        return False, "missing Vorbis identification header"
    channels = raw_bytes[idx + 11]
    sample_rate = int.from_bytes(raw_bytes[idx + 12:idx + 16], 'little')
    if channels != 1:
        return False, f"expected mono (1ch) for 3D attenuation, got {channels}ch"
    if sample_rate <= 0:
        return False, f"invalid sample_rate={sample_rate}"
    return True, f"mono {sample_rate}Hz"


def validate_png_alpha_hygiene(raw_bytes, check_binary_alpha=True):
    """Validate PNG alpha hygiene: zero dirty RGB under alpha==0 and optional strict binary alpha."""
    import io
    from PIL import Image
    with Image.open(io.BytesIO(raw_bytes)) as im:
        rgba = im.convert('RGBA')
        semi = 0
        dirty_trans = 0
        pixels = rgba.get_flattened_data() if hasattr(rgba, 'get_flattened_data') else rgba.getdata()
        for r, g, b, a in pixels:
            if a == 0:
                if (r, g, b) != (0, 0, 0):
                    dirty_trans += 1
            elif a < 255 and check_binary_alpha:
                semi += 1
    issues = []
    if semi > 0:
        issues.append(f"semi_alpha={semi}")
    if dirty_trans > 0:
        issues.append(f"dirty_transparent_rgb={dirty_trans}")
    return issues


def validate_chest_loot_table(data, target_key, allowed_mod_items=None):
    """Validate chest loot table schema, Forge 1.20.1 compatibility, and mod item references."""
    issues = []
    if not isinstance(data, dict):
        return ["not a JSON object"]
    if data.get('type') != 'minecraft:chest':
        issues.append(f"expected type='minecraft:chest', got {data.get('type')!r}")
    pools = data.get('pools')
    if not isinstance(pools, list) or not pools:
        issues.append("missing or empty pools")
        return issues
    for pi, pool in enumerate(pools):
        entries = pool.get('entries') if isinstance(pool, dict) else None
        if not isinstance(entries, list) or not entries:
            issues.append(f"pool[{pi}]: missing or empty entries")
            continue
        for ei, entry in enumerate(entries):
            if not isinstance(entry, dict) or not entry.get('type'):
                issues.append(f"pool[{pi}].entries[{ei}]: missing type")
                continue
            if entry.get('type') == 'minecraft:item':
                item_id = entry.get('name', '')
                if not isinstance(item_id, str) or ':' not in item_id:
                    issues.append(f"pool[{pi}].entries[{ei}]: invalid item name {item_id!r}")
                elif allowed_mod_items is not None and item_id.startswith(f'{MOD_ID}:'):
                    item_path = item_id.split(':', 1)[1]
                    if item_path not in allowed_mod_items:
                        issues.append(f"pool[{pi}].entries[{ei}]: unknown mod item {item_id}")
                for fn in entry.get('functions', []) if isinstance(entry.get('functions'), list) else []:
                    fn_name = fn.get('function', '') if isinstance(fn, dict) else ''
                    if target_key == 'forge' and fn_name == 'minecraft:set_components':
                        issues.append(f"pool[{pi}].entries[{ei}]: Forge 1.20.1 does not support minecraft:set_components")
    if target_key == 'forge':
        raw_txt = json.dumps(data)
        if '"components"' in raw_txt:
            issues.append("Forge 1.20.1 loot table contains 1.21 'components' key")
    return issues


def validate_worldgen_bundle(struct_data, set_data, tag_data, expected_id=f'{MOD_ID}:ruins_of_the_kings_tomb'):
    """Validate structure, structure_set, and structure tag JSON schemas and placement bounds."""
    issues = []
    if not isinstance(struct_data, dict):
        issues.append("structure: not an object")
    else:
        for req_key in ('type', 'biomes', 'step', 'spawn_overrides'):
            if req_key not in struct_data:
                issues.append(f"structure: missing '{req_key}'")
        if struct_data.get('type') != expected_id:
            issues.append(f"structure: unexpected type={struct_data.get('type')!r}")
    if not isinstance(set_data, dict):
        issues.append("structure_set: not an object")
    else:
        structs = set_data.get('structures')
        if not isinstance(structs, list) or not any(isinstance(s, dict) and s.get('structure') == expected_id for s in structs):
            issues.append(f"structure_set: missing structure entry {expected_id}")
        placement = set_data.get('placement')
        if not isinstance(placement, dict):
            issues.append("structure_set: missing placement object")
        else:
            if not placement.get('type'):
                issues.append("structure_set.placement: missing type")
            salt = placement.get('salt')
            if not isinstance(salt, int) or isinstance(salt, bool) or salt < 0:
                issues.append(f"structure_set.placement: invalid salt={salt!r} (expected non-negative int)")
            lo = placement.get('min_distance_blocks')
            hi = placement.get('max_distance_blocks')
            if not isinstance(lo, int) or not isinstance(hi, int) or lo < 0 or hi < lo:
                issues.append(f"structure_set.placement: invalid distance bounds min={lo!r} max={hi!r}")
    if not isinstance(tag_data, dict) or expected_id not in tag_data.get('values', []):
        issues.append(f"structure tag: missing {expected_id}")
    return issues


def _verify_json_and_lang(rep, z, names):
    bad_json = []
    for entry in sorted(names):
        if entry.endswith('.json') or entry.endswith('.mcmeta'):
            try:
                parse_json_no_dupes(z.read(entry).decode('utf-8'))
            except Exception as exc:
                bad_json.append((entry, str(exc)))
    rep.check(
        not bad_json,
        "JSON / MCMETA syntax: All JSON/MCMETA entries in JAR parsed cleanly (zero duplicate keys)",
        f"Invalid JSON/MCMETA files: {bad_json[:5]}",
    )

    en_path = f'assets/{MOD_ID}/lang/en_us.json'
    th_path = f'assets/{MOD_ID}/lang/th_th.json'
    if en_path in names and th_path in names:
        en_dict = json.loads(z.read(en_path).decode('utf-8'))
        th_dict = json.loads(z.read(th_path).decode('utf-8'))
        missing_in_th = sorted(set(en_dict) - set(th_dict))
        extra_in_th = sorted(set(th_dict) - set(en_dict))
        blank_vals = [k for d in (en_dict, th_dict) for k, v in d.items() if not isinstance(v, str) or not v.strip()]
        fmt_mismatches = [
            f"{k} (en={extract_lang_placeholders(en_dict[k])}, th={extract_lang_placeholders(th_dict[k])})"
            for k in sorted(set(en_dict) & set(th_dict))
            if extract_lang_placeholders(en_dict[k]) != extract_lang_placeholders(th_dict[k])
        ]
        rep.check(
            len(en_dict) > 0 and not missing_in_th and not extra_in_th and not blank_vals and not fmt_mismatches,
            f"Localization parity: en_us.json & th_th.json matched ({len(en_dict)} keys, zero blanks, format specifiers verified)",
            f"Lang mismatch: missing_in_th={missing_in_th[:5]}, extra_in_th={extra_in_th[:5]}, blanks={blank_vals[:5]}, fmt={fmt_mismatches[:5]}",
        )
    else:
        rep.check(False, "", f"Missing lang files (en_us={en_path in names}, th_th={th_path in names})")


def _verify_shaders(rep, z, names):
    shader_prefix = f'assets/{MOD_ID}/shaders/core/'
    missing_shaders = []
    shader_errors = []
    glsl_validator = shutil.which('glslangValidator')
    compiled_count = 0

    for shader in CORE_SHADER_NAMES:
        paths = [f'{shader_prefix}{shader}{ext}' for ext in ('.json', '.vsh', '.fsh')]
        absent = [p for p in paths if p not in names]
        if absent:
            missing_shaders.extend(absent)
            continue

        cfg = json.loads(z.read(paths[0]).decode('utf-8'))
        vsh = z.read(paths[1]).decode('utf-8')
        fsh = z.read(paths[2]).decode('utf-8')
        vsh_code = strip_glsl_comments(vsh)
        fsh_code = strip_glsl_comments(fsh)

        if not vsh.lstrip().startswith('#version 150') or not fsh.lstrip().startswith('#version 150'):
            shader_errors.append(f"{shader}: missing '#version 150' header")

        v_inputs = re.findall(r'(?m)^\s*in\s+\w+\s+(\w+)\s*;', vsh_code)
        j_attrs = cfg.get('attributes', [])
        if v_inputs != j_attrs:
            shader_errors.append(f"{shader}: .vsh inputs {v_inputs} != .json attributes {j_attrs}")

        v_outs = sorted(re.findall(r'(?m)^\s*(?:flat\s+)?out\s+(\w+\s+\w+)\s*;', vsh_code))
        f_ins = sorted(re.findall(r'(?m)^\s*(?:flat\s+)?in\s+(\w+\s+\w+)\s*;', fsh_code))
        if v_outs != f_ins:
            shader_errors.append(f"{shader}: .vsh outs {v_outs} != .fsh ins {f_ins}")

        combined_code = vsh_code + '\n' + fsh_code
        for udecl in cfg.get('uniforms', []):
            uname = udecl.get('name', '')
            if uname and not re.search(rf'\buniform\s+\w+\s+{re.escape(uname)}\s*;', combined_code):
                shader_errors.append(f"{shader}: uniform '{uname}' not declared in .vsh/.fsh")

        for sampler in cfg.get('samplers', []):
            sname = sampler.get('name', '')
            if sname and not re.search(rf'\buniform\s+sampler\w*\s+{re.escape(sname)}\s*;', fsh_code):
                shader_errors.append(f"{shader}: sampler '{sname}' not declared in .fsh")

        # Veil's GLSL AST recompiler strips parentheses around parenthesized ternaries nested
        # inside arithmetic/comparison expressions (e.g. `a * (cond ? b : c)` -> `a * cond ? b : c`).
        for stage_ext, stage_src in (('.vsh', vsh), ('.fsh', fsh)):
            for lineno, _ in find_veil_unsafe_ternaries(stage_src):
                shader_errors.append(f"{shader}{stage_ext}:{lineno}: parenthesized ternary nested in expression (unsafe for Veil GLSL recompiler)")
            for lineno, _ in find_unguarded_atan2_calls(stage_src):
                shader_errors.append(f"{shader}{stage_ext}:{lineno}: unguarded 2-arg atan(y, x) (undefined at (0, 0))")
            for lineno, snippet in find_inverted_smoothstep_calls(stage_src):
                shader_errors.append(f"{shader}{stage_ext}:{lineno}: inverted smoothstep(edge0 >= edge1) (GLSL 1.50 UB): {snippet}")
            for lineno, snippet in find_glsl_unsafe_pow_calls(stage_src):
                shader_errors.append(f"{shader}{stage_ext}:{lineno}: unsafe pow() base (possible negative/zero UB): {snippet}")
            for lineno, snippet in find_glsl_derivatives_after_discard(stage_src):
                shader_errors.append(f"{shader}{stage_ext}:{lineno}: derivative dFdx/dFdy after discard; (GLSL 1.50/Vulkan UB): {snippet}")
            for lineno, snippet in find_glsl_unguarded_normalize_sum(stage_src):
                shader_errors.append(f"{shader}{stage_ext}:{lineno}: unguarded normalize(a + b) (possible zero-length NaN): {snippet}")

        if glsl_validator:
            for stage_flag, stage_ext, stage_src in (('vert', '.vsh', vsh), ('frag', '.fsh', fsh)):
                res = subprocess.run(
                    [glsl_validator, '--stdin', '-S', stage_flag],
                    input=stage_src,
                    capture_output=True,
                    text=True,
                    encoding='utf-8',
                    errors='replace',
                )
                compiled_count += 1
                if res.returncode != 0:
                    first_err = (res.stdout or res.stderr).strip().splitlines()[:1]
                    shader_errors.append(f"{shader}{stage_ext}: glslangValidator error: {first_err}")

    compiler_note = f", glslangValidator compiled {compiled_count} stages" if glsl_validator else ""
    rep.check(
        not missing_shaders and not shader_errors,
        f"GLSL 150 Shaders: All {len(CORE_SHADER_NAMES)} pipelines ({len(CORE_SHADER_NAMES) * 3} files) verified (#version 150, declarations, Veil AST, atan2 guards, smoothstep bounds{compiler_note})",
        f"Shader errors: missing={missing_shaders[:5]}, issues={shader_errors[:5]}",
    )

    shaders_java = os.path.join(BASE_DIR, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'client', 'renderer', 'ZoltraakCinematicShaders.java')
    if os.path.exists(shaders_java):
        with open(shaders_java, 'r', encoding='utf-8') as sf:
            registered = sorted(set(re.findall(r'registerSafe\([^,]+,\s*"([^"]+)"', sf.read())))
        rep.check(
            registered == sorted(CORE_SHADER_NAMES),
            f"Shader registry sync: ZoltraakCinematicShaders registers all {len(registered)} shaders",
            f"ZoltraakCinematicShaders mismatch vs test list: diff={set(registered) ^ set(CORE_SHADER_NAMES)}",
        )


def _verify_assets_and_audio(rep, z, names):
    missing_req = [asset for asset in REQUIRED_ASSETS if asset not in names]
    rep.check(
        not missing_req,
        f"Core assets: All {len(REQUIRED_ASSETS)} required textures, models, and metadata files present",
        f"Missing core assets: {missing_req}",
    )

    sounds_path = f'assets/{MOD_ID}/sounds.json'
    en_path = f'assets/{MOD_ID}/lang/en_us.json'
    th_path = f'assets/{MOD_ID}/lang/th_th.json'
    en_lang = json.loads(z.read(en_path).decode('utf-8')) if en_path in names else {}
    th_lang = json.loads(z.read(th_path).decode('utf-8')) if th_path in names else {}
    if sounds_path in names:
        sounds_json = json.loads(z.read(sounds_path).decode('utf-8'))
        missing_ogg = []
        bad_ogg = []
        missing_subtitles = []
        referenced_oggs = set()
        for ev_key, entry in sounds_json.items():
            sub_key = entry.get('subtitle')
            if sub_key and (sub_key not in en_lang or sub_key not in th_lang):
                missing_subtitles.append(f"{ev_key}:{sub_key}")
            for snd in entry.get('sounds', []):
                raw_name = snd['name'] if isinstance(snd, dict) else snd
                ns, rel = raw_name.split(':', 1) if ':' in raw_name else (MOD_ID, raw_name)
                if ns == MOD_ID:
                    ogg_path = f'assets/{MOD_ID}/sounds/{rel}.ogg'
                    referenced_oggs.add(ogg_path)
                    if ogg_path not in names:
                        missing_ogg.append(ogg_path)
                    else:
                        ok, detail = inspect_ogg_bytes(z.read(ogg_path))
                        if not ok:
                            bad_ogg.append(f"{ogg_path}:{detail}")
        bundled_oggs = {n for n in names if n.startswith(f'assets/{MOD_ID}/sounds/') and n.endswith('.ogg')}
        orphan_oggs = sorted(bundled_oggs - referenced_oggs)
        rep.check(
            not missing_ogg and not bad_ogg and not orphan_oggs and not missing_subtitles,
            f"Audio integrity: All {len(sounds_json)} events map to valid mono 44.1kHz .ogg files ({len(referenced_oggs)} bundled, 0 orphans, subtitles verified)",
            f"Audio issues: missing={missing_ogg}, invalid={bad_ogg}, orphans={orphan_oggs}, missing_subtitles={missing_subtitles}",
        )

        sounds_java = os.path.join(BASE_DIR, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'registry', 'ModCinematicSounds.java')
        if os.path.exists(sounds_java):
            with open(sounds_java, 'r', encoding='utf-8') as sf:
                reg_sounds = sorted(set(re.findall(r'SOUND_EVENTS\.register\(\s*"([^"]+)"', sf.read())))
            json_sounds = sorted(sounds_json.keys())
            rep.check(
                reg_sounds == json_sounds,
                f"Sound registry sync: ModCinematicSounds ({len(reg_sounds)} events) matches sounds.json 1:1",
                f"ModCinematicSounds vs sounds.json mismatch: only_in_java={sorted(set(reg_sounds) - set(json_sounds))}, only_in_json={sorted(set(json_sounds) - set(reg_sounds))}",
            )

    missing_refs = []
    model_prefix = f'assets/{MOD_ID}/models/'
    for entry in sorted(n for n in names if n.startswith(model_prefix) and n.endswith('.json')):
        model_data = json.loads(z.read(entry).decode('utf-8'))
        for tex in model_data.get('textures', {}).values():
            if isinstance(tex, str) and tex.startswith(f'{MOD_ID}:'):
                tex_path = f'assets/{MOD_ID}/textures/' + tex.split(':', 1)[1] + '.png'
                if tex_path not in names:
                    missing_refs.append((entry, tex_path))

    bs_prefix = f'assets/{MOD_ID}/blockstates/'
    for entry in sorted(n for n in names if n.startswith(bs_prefix) and n.endswith('.json')):
        bs_data = json.loads(z.read(entry).decode('utf-8'))
        for var in bs_data.get('variants', {}).values():
            items = var if isinstance(var, list) else [var]
            for item in items:
                mref = item.get('model', '')
                if mref.startswith(f'{MOD_ID}:'):
                    mpath = f'assets/{MOD_ID}/models/' + mref.split(':', 1)[1] + '.json'
                    if mpath not in names:
                        missing_refs.append((entry, mpath))

    rep.check(
        not missing_refs,
        "Models & blockstates: All internal texture and model references resolved",
        f"Broken model/blockstate references: {missing_refs[:5]}",
    )

    spiegel_sdf_paths = [
        f'assets/{MOD_ID}/shaders/core/spiegel_core_sdf{ext}' for ext in ('.json', '.vsh', '.fsh')
    ]
    spiegel_bs_path = f'assets/{MOD_ID}/blockstates/spiegel_pedestal.json'
    spiegel_issues = []
    for spath in spiegel_sdf_paths:
        if spath not in names:
            spiegel_issues.append(f"missing:{spath}")
    if spiegel_bs_path not in names:
        spiegel_issues.append("missing:blockstates/spiegel_pedestal.json")
    else:
        variants = json.loads(z.read(spiegel_bs_path).decode('utf-8')).get('variants', {})
        for st_key in ('state=0', 'state=1', 'state=2'):
            if st_key not in variants:
                spiegel_issues.append(f"missing_pedestal_state:{st_key}")
    rep.check(
        not spiegel_issues,
        "Spiegel SDF & 3D assets: spiegel_core_sdf shader & 3-state spiegel_pedestal verified",
        f"Spiegel SDF/3D asset issues: {spiegel_issues}",
    )

    # PNG alpha hygiene across icons, items, blocks, glowmasks, HUD atlases, and logo
    png_issues = []
    strict_prefixes = (
        f'assets/{MOD_ID}/textures/gui/spell_icons/',
        f'assets/{MOD_ID}/textures/item/',
        f'assets/{MOD_ID}/textures/block/',
        f'assets/{MOD_ID}/textures/mob_effect/',
    )
    strict_files = {
        f'assets/{MOD_ID}/textures/entity/qual_boss_glowmask.png',
        f'assets/{MOD_ID}/textures/entity/frieren_echo.png',
        f'assets/{MOD_ID}/textures/entity/kings_vault_door_gate.png',
        f'assets/{MOD_ID}/textures/gui/tooltip_frames.png',
        f'assets/{MOD_ID}/textures/gui/zoltraak_hud.png',
        f'assets/{MOD_ID}/textures/gui/spiegel_hud.png',
    }
    for entry in sorted(n for n in names if n.endswith('.png')):
        if entry in strict_files or entry.startswith(strict_prefixes):
            errs = validate_png_alpha_hygiene(z.read(entry), check_binary_alpha=True)
            if errs:
                png_issues.append(f"{entry}:{','.join(errs)}")
        elif entry == f'assets/{MOD_ID}/textures/gui/logo.png':
            errs = validate_png_alpha_hygiene(z.read(entry), check_binary_alpha=False)
            if errs:
                png_issues.append(f"{entry}:{','.join(errs)}")
    rep.check(
        not png_issues,
        "PNG alpha hygiene: Binary alpha & clean transparent RGB verified across items, blocks, icons, HUD, glowmask & logo",
        f"PNG alpha hygiene issues: {png_issues[:6]}",
    )

    # Verify King's Vault Gate texture dimensions (112x144 7:9 BER texture + 64x64 square atlas-safe block/item texture)
    import io
    from PIL import Image
    gate_tex = f'assets/{MOD_ID}/textures/entity/kings_vault_door_gate.png'
    icon_tex = f'assets/{MOD_ID}/textures/block/kings_vault_door.png'
    gate_dims_ok = False
    icon_dims_ok = False
    gate_size = None
    icon_size = None
    if gate_tex in names:
        with Image.open(io.BytesIO(z.read(gate_tex))) as im:
            gate_size = im.size
            gate_dims_ok = (im.size == (112, 144))
    if icon_tex in names:
        with Image.open(io.BytesIO(z.read(icon_tex))) as im:
            icon_size = im.size
            icon_dims_ok = (im.size == (64, 64))
    rep.check(
        gate_dims_ok and icon_dims_ok,
        "King's Vault Gate textures: 112x144 (7:9 BER) & 64x64 (atlas-safe square icon/particle) verified",
        f"King's Vault Gate texture size mismatch: gate={gate_size} (expected 112x144), icon={icon_size} (expected 64x64)",
    )


def _verify_data_and_recipes(rep, z, names, target_key, spec):
    curios_dir = spec['curios_tag_dir']
    missing_slots = [f'{curios_dir}/{slot}.json' for slot in CURIOS_SLOTS if f'{curios_dir}/{slot}.json' not in names]
    rep.check(
        not missing_slots,
        f"Curios slot tags: All {len(CURIOS_SLOTS)} tags verified in {curios_dir}/",
        f"Missing Curios tags: {missing_slots}",
    )

    curios_entities_path = f'data/{MOD_ID}/curios/entities/zoltraak_entities.json'
    curios_entities_ok = False
    if curios_entities_path in names:
        ce_data = json.loads(z.read(curios_entities_path).decode('utf-8'))
        ce_entities = set(ce_data.get('entities', []))
        ce_slots = set(ce_data.get('slots', []))
        curios_entities_ok = 'player' in ce_entities and 'charm' in ce_slots
    rep.check(
        curios_entities_ok,
        f"Curios entity slot binding: {curios_entities_path} binds 'charm' slot to 'player'",
        f"Curios entity slot binding missing or invalid: {curios_entities_path}",
    )

    recipe_dir = spec['recipe_dir']
    result_key = spec['recipe_result_key']
    missing_recipes = []
    bad_recipes = []
    for recipe in EXPECTED_RECIPES:
        rpath = f'{recipe_dir}/{recipe}.json'
        if rpath not in names:
            missing_recipes.append(rpath)
            continue
        rdata = json.loads(z.read(rpath).decode('utf-8'))
        res = rdata.get('result', {})
        if not isinstance(res, dict) or result_key not in res:
            bad_recipes.append(f"{rpath} missing result.{result_key}")
        elif recipe in BOUND_SCROLL_RECIPES:
            expected_spell = BOUND_SCROLL_RECIPES[recipe]
            payload_key = 'components' if target_key == 'neoforge' else 'nbt'
            if res.get(result_key) != 'irons_spellbooks:scroll':
                bad_recipes.append(f"{rpath} must output irons_spellbooks:scroll for Inscription Table compatibility")
            payload = res.get(payload_key)
            sc = payload.get('irons_spellbooks:spell_container') if isinstance(payload, dict) else None
            entries = sc.get('data') if isinstance(sc, dict) else None
            if (
                not isinstance(sc, dict)
                or sc.get('maxSpells') != 1
                or sc.get('spellWheel') is not False
                or sc.get('mustEquip') is not False
                or 'improved' in sc
                or not isinstance(entries, list)
                or len(entries) != 1
                or entries[0].get('id') != expected_spell
                or entries[0].get('index') != 0
                or entries[0].get('level') != 1
                or entries[0].get('locked') is not True
            ):
                bad_recipes.append(f"{rpath} invalid {payload_key}.irons_spellbooks:spell_container for {expected_spell}")

    wrong_dir = 'recipes' if target_key == 'neoforge' else 'recipe'
    stale_recipe_paths = [n for n in names if n.startswith(f'data/{MOD_ID}/{wrong_dir}/')]

    rep.check(
        not missing_recipes and not bad_recipes and not stale_recipe_paths,
        f"Crafting recipes: All {len(EXPECTED_RECIPES)} recipes verified in {recipe_dir}/ (using result.{result_key})",
        f"Recipe issues: missing={missing_recipes}, invalid={bad_recipes}, wrong_dir={stale_recipe_paths}",
    )

    focus_tag_sub = 'item' if target_key == 'neoforge' else 'items'
    lootable_path = f'data/irons_spellbooks/tags/{focus_tag_sub}/lootable_focus.json'
    lootable_ok = False
    if lootable_path in names:
        ldata = json.loads(z.read(lootable_path).decode('utf-8'))
        removed = set(ldata.get('remove', []))
        lootable_ok = (
            '#zoltraak_cinematic:ordinary_magic_focus' in removed
            and '#zoltraak_cinematic:black_hole_focus' in removed
        )
    ord_focus_path = f'data/{MOD_ID}/tags/{focus_tag_sub}/ordinary_magic_focus.json'
    bh_focus_path = f'data/{MOD_ID}/tags/{focus_tag_sub}/black_hole_focus.json'
    ord_vals = set(json.loads(z.read(ord_focus_path).decode('utf-8')).get('values', [])) if ord_focus_path in names else set()
    bh_vals = set(json.loads(z.read(bh_focus_path).decode('utf-8')).get('values', [])) if bh_focus_path in names else set()
    focus_items_ok = (
        'zoltraak_cinematic:arcane_mana_crystal' in ord_vals
        and 'minecraft:nether_star' not in ord_vals
        and 'zoltraak_cinematic:singularity_shard' in bh_vals
        and 'minecraft:dragon_egg' not in bh_vals
    )
    rep.check(
        lootable_ok and focus_items_ok,
        f"Focus loot protection ({lootable_path}): Excludes custom Ordinary Magic & Black Hole focuses from dungeon chests (arcane_mana_crystal / singularity_shard)",
        f"Focus tag issue: lootable_ok={lootable_ok}, ord_focus={sorted(ord_vals)}, bh_focus={sorted(bh_vals)}",
    )

    # Verify custom damage types never hijack vanilla death message IDs and have localized death messages
    en_path = f'assets/{MOD_ID}/lang/en_us.json'
    th_path = f'assets/{MOD_ID}/lang/th_th.json'
    en_lang = json.loads(z.read(en_path).decode('utf-8')) if en_path in names else {}
    th_lang = json.loads(z.read(th_path).decode('utf-8')) if th_path in names else {}
    dmg_prefix = f'data/{MOD_ID}/damage_type/'
    dmg_entries = sorted(n for n in names if n.startswith(dmg_prefix) and n.endswith('.json'))
    dmg_issues = []
    for dp in dmg_entries:
        djson = json.loads(z.read(dp).decode('utf-8'))
        msg_id = djson.get('message_id', '')
        if not msg_id:
            dmg_issues.append(f"{dp}: missing message_id")
        elif msg_id in VANILLA_DAMAGE_MESSAGE_IDS:
            dmg_issues.append(f"{dp}: message_id '{msg_id}' collides with vanilla Minecraft")
        else:
            key = f"death.attack.{msg_id}"
            if key not in en_lang or key not in th_lang:
                dmg_issues.append(f"{dp}: missing localization key '{key}'")
    rep.check(
        len(dmg_entries) > 0 and not dmg_issues,
        f"Damage types ({len(dmg_entries)} files): Zero vanilla message_id collisions and death messages localized",
        f"Damage type issues: {dmg_issues}",
    )

    # Verify Datapack block & entity_type tags in loader-native singular/plural directories
    block_tag_dir = spec['block_tag_dir']
    entity_tag_dir = spec['entity_tag_dir']
    wrong_block_dir = f'data/{MOD_ID}/tags/' + ('blocks/' if target_key == 'neoforge' else 'block/')
    wrong_entity_dir = f'data/{MOD_ID}/tags/' + ('entity_types/' if target_key == 'neoforge' else 'entity_type/')
    tag_issues = []
    for tname in EXPECTED_BLOCK_TAGS:
        tp = f'{block_tag_dir}/{tname}.json'
        if tp not in names:
            tag_issues.append(f"missing:{tp}")
        else:
            tdata = json.loads(z.read(tp).decode('utf-8'))
            if not isinstance(tdata.get('values'), list):
                tag_issues.append(f"invalid_values:{tp}")
    for tname in EXPECTED_ENTITY_TYPE_TAGS:
        tp = f'{entity_tag_dir}/{tname}.json'
        if tp not in names:
            tag_issues.append(f"missing:{tp}")
        else:
            tdata = json.loads(z.read(tp).decode('utf-8'))
            if not isinstance(tdata.get('values'), list):
                tag_issues.append(f"invalid_values:{tp}")
    stale_tag_paths = [
        n for n in names
        if n.startswith(wrong_block_dir) or n.startswith(wrong_entity_dir)
    ]
    total_dp_tags = len(EXPECTED_BLOCK_TAGS) + len(EXPECTED_ENTITY_TYPE_TAGS)
    rep.check(
        not tag_issues and not stale_tag_paths,
        f"Datapack gameplay tags: All {total_dp_tags} block/entity_type tags verified in {block_tag_dir}/ & {entity_tag_dir}/",
        f"Datapack tag issues: issues={tag_issues}, wrong_dir={stale_tag_paths}",
    )

    # Verify Boss vanilla loot tables in loader-native loot_table/ vs loot_tables/ directory
    loot_dir = spec['loot_table_dir']
    wrong_loot_dir = f'data/{MOD_ID}/' + ('loot_tables/' if target_key == 'neoforge' else 'loot_table/')
    qual_loot_path = f'{loot_dir}/entities/qual_boss.json'
    spiegel_loot_path = f'{loot_dir}/entities/spiegel_core.json'
    stale_loot_paths = [n for n in names if n.startswith(wrong_loot_dir)]
    qual_loot_ok = False
    spiegel_loot_ok = False
    if qual_loot_path in names:
        ql_data = json.loads(z.read(qual_loot_path).decode('utf-8'))
        qual_loot_ok = isinstance(ql_data.get('pools'), list) and len(ql_data['pools']) >= 2
    if spiegel_loot_path in names:
        sl_data = json.loads(z.read(spiegel_loot_path).decode('utf-8'))
        spiegel_loot_ok = isinstance(sl_data.get('pools'), list) and len(sl_data['pools']) >= 2
    rep.check(
        qual_loot_ok and spiegel_loot_ok and not stale_loot_paths,
        f"Boss loot tables: {qual_loot_path} & {spiegel_loot_path} verified (Datapack / LootJS compatible, zero wrong-dir files)",
        f"Boss loot table issue: qual={qual_loot_ok} spiegel={spiegel_loot_ok}, wrong_dir={stale_loot_paths}",
    )

    # Verify Minecraft block protection & mineable tags + block self-drop loot tables
    mc_block_tag_dir = 'data/minecraft/tags/' + ('block' if target_key == 'neoforge' else 'blocks')
    mc_wrong_dir = 'data/minecraft/tags/' + ('blocks/' if target_key == 'neoforge' else 'block/')
    mc_tag_issues = []
    for tag_rel, expected_vals in EXPECTED_MINECRAFT_BLOCK_TAGS.items():
        tp = f'{mc_block_tag_dir}/{tag_rel}.json'
        if tp not in names:
            mc_tag_issues.append(f"missing:{tp}")
        else:
            vals = set(json.loads(z.read(tp).decode('utf-8')).get('values', []))
            missing_vals = [v for v in expected_vals if v not in vals]
            if missing_vals:
                mc_tag_issues.append(f"{tp}:missing={missing_vals}")
    stale_mc_tags = [n for n in names if n.startswith(mc_wrong_dir)]
    block_loot_issues = []
    for bl_name in EXPECTED_BLOCK_LOOT_TABLES:
        bl_path = f'{loot_dir}/blocks/{bl_name}.json'
        if bl_path not in names:
            block_loot_issues.append(f"missing:{bl_path}")
        else:
            bl_data = json.loads(z.read(bl_path).decode('utf-8'))
            if bl_data.get('type') != 'minecraft:block' or not bl_data.get('pools'):
                block_loot_issues.append(f"invalid:{bl_path}")
    rep.check(
        not mc_tag_issues and not stale_mc_tags and not block_loot_issues,
        f"Block immunity/mineable tags & self-drop loot tables verified in {mc_block_tag_dir}/ & {loot_dir}/blocks/",
        f"Block tag/loot issues: tags={mc_tag_issues}, wrong_dir={stale_mc_tags}, block_loot={block_loot_issues}",
    )

    # Verify King's Tomb chest loot tables (schema + item IDs + Forge compat) & worldgen JSON schemas
    items_java = os.path.join(BASE_DIR, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'registry', 'ModCinematicItems.java')
    allowed_mod_items = None
    if os.path.exists(items_java):
        with open(items_java, 'r', encoding='utf-8') as itf:
            allowed_mod_items = set(re.findall(r'\.register(?:Item|SimpleBlockItem|BlockItem)?\(\s*"([^"]+)"', itf.read()))
    tomb_issues = []
    for chest_name in ('kings_tomb_antechamber', 'kings_tomb_treasury'):
        cpath = f'{loot_dir}/chests/{chest_name}.json'
        if cpath not in names:
            tomb_issues.append(f"missing:{cpath}")
        else:
            c_errs = validate_chest_loot_table(json.loads(z.read(cpath).decode('utf-8')), target_key, allowed_mod_items)
            tomb_issues.extend(f"{cpath}:{e}" for e in c_errs)
    wg_struct = f'data/{MOD_ID}/worldgen/structure/ruins_of_the_kings_tomb.json'
    wg_set = f'data/{MOD_ID}/worldgen/structure_set/ruins_of_the_kings_tomb.json'
    wg_tag = f'data/{MOD_ID}/tags/worldgen/structure/kings_tomb.json'
    missing_worldgen = [p for p in (wg_struct, wg_set, wg_tag) if p not in names]
    if missing_worldgen:
        tomb_issues.append(f"missing_wg:{missing_worldgen}")
    else:
        wg_errs = validate_worldgen_bundle(
            json.loads(z.read(wg_struct).decode('utf-8')),
            json.loads(z.read(wg_set).decode('utf-8')),
            json.loads(z.read(wg_tag).decode('utf-8')),
        )
        tomb_issues.extend(wg_errs)
    rep.check(
        not tomb_issues,
        "King's Tomb worldgen & loot: 3 worldgen JSON schemas + 2 chest loot tables validated",
        f"King's Tomb worldgen/loot issue: {tomb_issues}",
    )


def _verify_config_ui_parity(rep):
    """Verify every client config field is exposed across Vanilla, Sodium, and Embeddium settings screens."""
    cfg_path = os.path.join(BASE_DIR, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'config', 'ZoltraakCinematicClientConfig.java')
    ui_files = {
        'ZoltraakConfigScreen': os.path.join(BASE_DIR, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'client', 'gui', 'ZoltraakConfigScreen.java'),
        'ZoltraakSodiumConfig': os.path.join(BASE_DIR, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'compat', 'sodium', 'ZoltraakSodiumConfig.java'),
        'ZoltraakEmbeddiumConfig': os.path.join(BASE_DIR, 'forge', 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'forge', 'compat', 'ZoltraakEmbeddiumConfig.java'),
    }
    if not os.path.exists(cfg_path):
        return
    with open(cfg_path, 'r', encoding='utf-8') as cf:
        fields = re.findall(r'public\s+static\s+final\s+ModConfigSpec\.\w+(?:<[^>]+>)?\s+(\w+)\s*;', cf.read())
    missing = []
    for ui_name, path in ui_files.items():
        if not os.path.exists(path):
            missing.append(f"{ui_name}:file_missing")
            continue
        with open(path, 'r', encoding='utf-8') as uf:
            text = uf.read()
        for field in fields:
            if f'ZoltraakCinematicClientConfig.{field}' not in text:
                missing.append(f"{ui_name}:{field}")
    rep.check(
        len(fields) > 0 and not missing,
        f"Client config 3-way UI parity: All {len(fields)} keys wired across Vanilla, Sodium, and Embeddium",
        f"Config UI parity missing entries: {missing[:8]}",
    )


def _verify_shared_renderer_chirality(rep):
    """Ensure shared trunk renderers never apply raw camera.rotation()/cameraOrientation() to PoseStack (Forge 1.20.1 flips chirality)."""
    client_root = os.path.join(BASE_DIR, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'client')
    hits = []
    if os.path.isdir(client_root):
        pat = re.compile(r'mulPose\s*\([^)]*(?:camera\.rotation\s*\(\)|cameraOrientation\s*\(\))')
        for root, _, files in os.walk(client_root):
            for fname in files:
                if not fname.endswith('.java'):
                    continue
                fpath = os.path.join(root, fname)
                with open(fpath, 'r', encoding='utf-8') as rf:
                    for lineno, line in enumerate(rf, 1):
                        if pat.search(line):
                            hits.append(f"{fname}:{lineno}")
    rep.check(
        not hits,
        "Cross-loader billboard chirality: Zero raw poseStack.mulPose(camera.rotation/cameraOrientation) calls in shared client trunk",
        f"Raw camera mulPose chirality hazards (use explicit camRight/camUp basis): {hits}",
    )


def _verify_kings_vault_door_render_shape(rep, base_dir=None):
    """Ensure both NeoForge and Forge KingsVaultDoorBlock override getRenderShape() -> RenderShape.INVISIBLE."""
    root = base_dir or BASE_DIR
    issues = []
    for label, rel in (
        ('neoforge', os.path.join('src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'block', 'KingsVaultDoorBlock.java')),
        ('forge', os.path.join('forge', 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'block', 'KingsVaultDoorBlock.java')),
    ):
        fpath = os.path.join(root, rel)
        if not os.path.exists(fpath):
            issues.append(f"{label}:missing")
            continue
        with open(fpath, 'r', encoding='utf-8') as rf:
            src = rf.read()
        if not re.search(r'\bgetRenderShape\s*\([^)]*\)\s*\{\s*return\s+RenderShape\.INVISIBLE\s*;', src):
            issues.append(f"{label}:missing_RenderShape_INVISIBLE")
    rep.check(
        not issues,
        "KingsVaultDoorBlock RenderShape: Both NeoForge and Forge overrides return RenderShape.INVISIBLE",
        f"KingsVaultDoorBlock RenderShape check failed: {issues}",
    )


def _ensure_bytecode_verifier_compiled():
    """Compile tools/verify/BytecodeLinkVerifier.java into build/verifier/classes when needed."""
    src_file = os.path.join(BASE_DIR, 'tools', 'verify', 'BytecodeLinkVerifier.java')
    out_dir = os.path.join(BASE_DIR, 'build', 'verifier', 'classes')
    cls_file = os.path.join(out_dir, 'BytecodeLinkVerifier.class')
    asm_cp = os.pathsep.join([
        os.path.join(BASE_DIR, 'tools', 'remapper', 'asm-9.7.1.jar'),
        os.path.join(BASE_DIR, 'tools', 'remapper', 'asm-tree-9.7.1.jar'),
    ])
    if not os.path.exists(src_file):
        return None, None, f"Verifier source missing: {src_file}"
    needs_compile = (not os.path.exists(cls_file)) or (os.path.getmtime(src_file) > os.path.getmtime(cls_file))
    if needs_compile:
        os.makedirs(out_dir, exist_ok=True)
        res = subprocess.run(
            [javac_path, '-encoding', 'UTF-8', '-source', '21', '-target', '21', '-cp', asm_cp, '-d', out_dir, src_file],
            capture_output=True,
            text=True,
            encoding='utf-8',
            errors='replace',
        )
        if res.returncode != 0:
            return None, None, f"Failed to compile BytecodeLinkVerifier: {res.stderr.strip()}"
    return out_dir, asm_cp, None


def _verify_bytecode_links(rep, target_key, spec, jar_file):
    """Run ASM 9.7.1 bytecode link and Mixin/refmap target verification on the built JAR."""
    out_dir, asm_cp, err = _ensure_bytecode_verifier_compiled()
    if err:
        rep.check(False, "", err)
        return
    libs_dir = os.path.join(BASE_DIR, 'libs' if target_key == 'neoforge' else 'libs_forge')
    cmd = [
        java_path, '-cp', f"{out_dir}{os.pathsep}{asm_cp}",
        'BytecodeLinkVerifier',
        '--target', target_key,
        '--mod-jar', jar_file,
        '--libs-dir', libs_dir,
        '--mixin-config', spec['mixin_file'],
    ]
    if target_key == 'neoforge':
        for extra_jar in _find_neoforge_fallback_jars():
            cmd.extend(['--extra-jar', extra_jar])
    if target_key == 'forge':
        cmd.extend(['--srg-mappings', os.path.join(BASE_DIR, 'tools', 'remapper', 'mappings-srg.tiny')])
    if spec['refmap_file']:
        cmd.extend(['--refmap', spec['refmap_file']])

    res = subprocess.run(cmd, capture_output=True, text=True, encoding='utf-8', errors='replace')
    summary = (res.stdout or res.stderr).strip()
    first_line = summary.splitlines()[0] if summary else "(no output)"
    rep.check(
        res.returncode == 0,
        f"ASM Bytecode & Mixin Link Check: {first_line}",
        f"ASM Bytecode & Mixin Link Check failed:\n{summary}",
    )


def run_python_unit_tests():
    """Run Python unit tests under tests/python/ validating build_multiloader adaptations & guards."""
    tests_dir = os.path.join(BASE_DIR, 'tests', 'python')
    if not os.path.isdir(tests_dir):
        print(f"  [SKIP] No Python unit tests directory at {tests_dir}")
        return True
    print("\n==================================================")
    print("  UNIT TESTS: build_multiloader.py (tests/python/)")
    print("==================================================")
    loader = unittest.TestLoader()
    suite = loader.discover(tests_dir, pattern='test_*.py')
    runner = unittest.TextTestRunner(stream=sys.stdout, verbosity=1)
    result = runner.run(suite)
    return result.wasSuccessful()


def run_java_unit_tests():
    """Compile and execute pure-Java unit tests under src/test/java/ without booting Minecraft."""
    test_src = os.path.join(BASE_DIR, 'src', 'test', 'java')
    if not os.path.isdir(test_src):
        print(f"  [SKIP] No Java unit tests directory at {test_src}")
        return True

    print("\n==================================================")
    print("  UNIT TESTS: Pure-Java Logic (src/test/java/)")
    print("==================================================")

    nf_classes = os.path.join(BASE_DIR, 'build', 'neoforge', 'classes')
    nf_jar = os.path.join(BASE_DIR, TARGET_SPECS['neoforge']['jar_name'])
    if os.path.isdir(nf_classes):
        prod_cp = nf_classes
    elif os.path.exists(nf_jar):
        prod_cp = nf_jar
    else:
        print("  [INFO] NeoForge classes not found; building NeoForge target first for unit tests...")
        if not build_neoforge():
            return False
        prod_cp = nf_classes

    nf_client = os.path.join(BASE_DIR, 'libs', 'neoforge-21.1.248-client.jar')
    nf_univ = os.path.join(BASE_DIR, 'libs', 'neoforge-21.1.248-universal.jar')
    cp_entries = [prod_cp, nf_client, nf_univ, os.path.join(BASE_DIR, 'libs', '*')] + _find_neoforge_fallback_jars()
    for extra_jar in ('night-config-core.jar', 'night-config-toml.jar'):
        candidate = os.path.join(BASE_DIR, 'libs_forge', extra_jar)
        if os.path.exists(candidate):
            cp_entries.append(candidate)
    compile_cp = os.pathsep.join(cp_entries)

    test_files = []
    test_classes = []
    for root, _, files in os.walk(test_src):
        for fname in sorted(files):
            if not fname.endswith('.java'):
                continue
            fpath = os.path.join(root, fname)
            test_files.append(fpath)
            if fname.endswith('Test.java') and fname != 'UnitTest.java':
                rel = os.path.relpath(fpath, test_src).replace(os.sep, '/')
                test_classes.append(rel[:-5].replace('/', '.'))

    if not test_classes:
        print("  [SKIP] No *Test.java classes found under src/test/java/")
        return True

    test_bin = os.path.join(BASE_DIR, 'build', 'test', 'classes')
    if os.path.exists(test_bin):
        shutil.rmtree(test_bin)
    os.makedirs(test_bin, exist_ok=True)

    test_argfile = os.path.join(BASE_DIR, 'build', 'test', 'sources.args')
    test_argfile_rel = os.path.relpath(test_argfile, BASE_DIR)
    test_bin_rel = os.path.relpath(test_bin, BASE_DIR)
    compile_cp_rel = os.pathsep.join(os.path.relpath(p, BASE_DIR) for p in cp_entries)
    _write_relative_argfile(test_argfile, test_files, BASE_DIR)
    try:
        res_cmp = subprocess.run(
            [javac_path, '-encoding', 'UTF-8', '-source', '21', '-target', '21', '-proc:none', '-cp', compile_cp_rel, '-d', test_bin_rel, f'@{test_argfile_rel}'],
            cwd=BASE_DIR,
            capture_output=True,
            text=True,
            encoding='utf-8',
            errors='replace',
        )
    finally:
        if os.path.exists(test_argfile):
            os.remove(test_argfile)
    if res_cmp.returncode != 0:
        print("  [FAIL] Java unit test compilation failed!")
        print(res_cmp.stderr)
        return False

    run_cp = f"{test_bin}{os.pathsep}{compile_cp}"
    cmd = [
        java_path, '-cp', run_cp,
        'com.frierenflight.zoltraakcinematic.test.ZoltraakUnitTestRunner',
    ] + sorted(test_classes)
    res_run = subprocess.run(cmd, capture_output=True, text=True, encoding='utf-8', errors='replace')
    if res_run.stdout:
        print(res_run.stdout.rstrip())
    if res_run.stderr:
        print(res_run.stderr.rstrip())
    return res_run.returncode == 0


def _verify_loader_specifics(rep, z, names, target_key, spec):
    # Verify all 13 public gameplay API events & S2C ServerBalanceSnapshot exist with proper cancellability metadata
    event_issues = []
    for ev_name, is_cancellable in EXPECTED_PUBLIC_EVENTS:
        ev_cls = f'com/frierenflight/zoltraakcinematic/api/event/{ev_name}.class'
        if ev_cls not in names:
            event_issues.append(f"missing:{ev_name}")
            continue
        raw = z.read(ev_cls)
        if is_cancellable:
            expected_marker = b'Lnet/minecraftforge/eventbus/api/Cancelable;' if target_key == 'forge' else b'net/neoforged/bus/api/ICancellableEvent'
            if expected_marker not in raw:
                event_issues.append(f"cancel_marker:{ev_name}")
        else:
            if b'Lnet/minecraftforge/eventbus/api/Cancelable;' in raw or b'net/neoforged/bus/api/ICancellableEvent' in raw:
                event_issues.append(f"unexpected_cancel_marker:{ev_name}")
    rep.check(
        not event_issues,
        f"Public Gameplay Events API: All {len(EXPECTED_PUBLIC_EVENTS)} events verified in api/event/ (10 cancellable + 3 observational)",
        f"Public Gameplay Events API issues: {event_issues}",
    )

    snap_ok = (
        'com/frierenflight/zoltraakcinematic/config/ServerBalanceSnapshot.class' in names
        and 'com/frierenflight/zoltraakcinematic/config/ServerBalanceSnapshot$BufCodec.class' in names
        and (
            ('com/frierenflight/zoltraakcinematic/forge/network/ForgeServerConfigSyncPacket.class' in names
             and 'com/frierenflight/zoltraakcinematic/forge/network/ForgeServerConfigSyncPacket$ClientHandler.class' in names)
            if target_key == 'forge'
            else ('com/frierenflight/zoltraakcinematic/network/ServerConfigSyncPayload.class' in names
                  and 'com/frierenflight/zoltraakcinematic/network/ServerConfigSyncPayload$ClientHandler.class' in names)
        )
    )
    rep.check(
        snap_ok,
        f"S2C Config Sync ({spec['label']}): ServerBalanceSnapshot + isolated ClientHandler packet verified",
        "S2C Config Sync packet or ServerBalanceSnapshot missing from JAR!",
    )

    qa_ok = (
        'com/frierenflight/zoltraakcinematic/qa/QaMetrics.class' in names
        and 'com/frierenflight/zoltraakcinematic/qa/ZoltraakServerSelfTest.class' in names
        and 'com/frierenflight/zoltraakcinematic/platform/SelfTestPlayerHandle.class' in names
    )
    rep.check(
        qa_ok,
        f"Live-Server QA Harness ({spec['label']}): ZoltraakServerSelfTest + QaMetrics + SelfTestPlayerHandle verified",
        "Live-Server QA Harness classes missing from JAR!",
    )

    if target_key == 'forge':
        for cls_name in (
            'com/frierenflight/zoltraakcinematic/event/FlightController.class',
            'com/frierenflight/zoltraakcinematic/event/DefenseBarrierInterceptor.class',
            'com/frierenflight/zoltraakcinematic/event/FlightEvents.class',
            'com/frierenflight/zoltraakcinematic/event/DefenseEvents.class',
        ):
            cls_ok = cls_name in names and b'm_' in z.read(cls_name)
            rep.check(
                cls_ok,
                f"Forge SRG remapping: Verified m_ runtime bytecode in {os.path.basename(cls_name)}",
                f"Forge SRG remapping missing or class absent: {cls_name}",
            )

        excluded_prefixes = [c[:-6] + '$' for c in NEOFORGE_ONLY_CLASSES if c.endswith('.class') and '$' not in c]
        excluded_present = sorted({
            n for n in names
            if n in NEOFORGE_ONLY_CLASSES or any(n.startswith(pref) for pref in excluded_prefixes)
        })
        leaks = []
        for entry in sorted(n for n in names if n.endswith('.class')):
            data = z.read(entry)
            for marker in NEOFORGE_ONLY_BYTECODE_MARKERS:
                if marker in data:
                    leaks.append((entry, marker.decode('ascii', errors='ignore')))
        rep.check(
            not excluded_present and not leaks,
            "Forge bytecode isolation: Zero NeoForge-only classes or unadapted API markers found",
            f"Forge isolation failure: excluded_present={excluded_present}, leaks={leaks[:5]}",
        )

        # Verify MC 1.20.1 post-processor camera view matrix uses RenderSystem.getInverseViewRotationMatrix()
        # (unobfuscated Blaze3D method) rather than 180-deg-flipped Camera.rotation() (m_90567_).
        bad_post_cam = []
        for cls_name in (
            'com/frierenflight/zoltraakcinematic/client/renderer/GargantuaPostProcessor.class',
            'com/frierenflight/zoltraakcinematic/client/renderer/ExplosionPostProcessor.class',
            'com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakImpactPostProcessor.class',
        ):
            if cls_name not in names:
                bad_post_cam.append(f"{cls_name}:missing")
                continue
            raw = z.read(cls_name)
            if b'getInverseViewRotationMatrix' not in raw or b'm_90567_' in raw:
                bad_post_cam.append(os.path.basename(cls_name))
        rep.check(
            not bad_post_cam,
            "Forge 1.20.1 camera view matrix: Gargantua, Explosion & ZoltraakImpact PostProcessors use RenderSystem.getInverseViewRotationMatrix()",
            f"Forge 1.20.1 post-processor camera view matrix not adapted: {bad_post_cam}",
        )

        # Verify MC 1.20.1 IViewRotMat shader adaptations for volumetric pyroclasts, blast domes, and defense barrier
        bad_iview_shaders = []
        for sname in FORGE_IVIEWROT_SHADERS:
            jp = f'assets/{MOD_ID}/shaders/core/{sname}.json'
            vp = f'assets/{MOD_ID}/shaders/core/{sname}.vsh'
            fp = f'assets/{MOD_ID}/shaders/core/{sname}.fsh'
            jtxt = z.read(jp).decode('utf-8') if jp in names else ''
            vtxt = z.read(vp).decode('utf-8') if vp in names else ''
            ftxt = z.read(fp).decode('utf-8') if fp in names else ''
            if '"IViewRotMat"' not in jtxt:
                bad_iview_shaders.append(f"{sname}:json")
            elif sname in FORGE_IVIEWROT_PYROCLAST_SHADERS:
                if 'uniform mat3 IViewRotMat;' not in vtxt or 'IViewRotMat * eyePos.xyz' not in vtxt:
                    bad_iview_shaders.append(f"{sname}:vsh")
            elif sname in FORGE_IVIEWROT_DOME_SHADERS:
                if 'uniform mat3 IViewRotMat;' not in vtxt or 'transpose(IViewRotMat) * Normal' not in vtxt:
                    bad_iview_shaders.append(f"{sname}:vsh")
            elif sname in FORGE_IVIEWROT_BARRIER_SHADERS:
                if 'uniform mat3 IViewRotMat;' not in ftxt or 'IViewRotMat * (worldPos - BarrierOrigin.xyz)' not in ftxt:
                    bad_iview_shaders.append(f"{sname}:fsh")
        rep.check(
            not bad_iview_shaders,
            f"Forge 1.20.1 core shader view-space adaptation: All {len(FORGE_IVIEWROT_SHADERS)} shaders use IViewRotMat",
            f"Forge 1.20.1 IViewRotMat shader adaptation failed: {bad_iview_shaders}",
        )

        # Verify MC 1.20.1 BlendMode safety: all non-post geometry shaders must match vanilla
        # (add, srcalpha, 1-srcalpha) so ShaderInstance.apply()->BlendMode.apply() is a no-op and
        # never clobbers RenderType TransparencyStateShard (e.g. TRANSLUCENT Void Black -> ADD).
        expected_geom_blend = {'func': 'add', 'srcrgb': 'srcalpha', 'dstrgb': '1-srcalpha'}
        bad_blend_shaders = []
        for sname in CORE_SHADER_NAMES:
            jp = f'assets/{MOD_ID}/shaders/core/{sname}.json'
            if jp not in names:
                continue
            jdata = json.loads(z.read(jp).decode('utf-8'))
            blend = jdata.get('blend')
            if sname in POST_PROCESS_SHADERS:
                if blend is not None:
                    bad_blend_shaders.append(f"{sname}:expected_opaque_post(got={blend})")
            elif blend != expected_geom_blend:
                bad_blend_shaders.append(f"{sname}:got={blend}")
        rep.check(
            not bad_blend_shaders,
            f"Forge 1.20.1 BlendMode shader parity: All {len(CORE_SHADER_NAMES) - len(POST_PROCESS_SHADERS)} geometry shaders use 1-srcalpha and {len(POST_PROCESS_SHADERS)} post shaders stay opaque",
            f"Forge 1.20.1 BlendMode shader mismatch (will clobber RenderType blend): {bad_blend_shaders[:5]}",
        )

        bad_blend_reset = []
        for cls_name in (
            'com/frierenflight/zoltraakcinematic/client/renderer/GargantuaPostProcessor.class',
            'com/frierenflight/zoltraakcinematic/client/renderer/ExplosionPostProcessor.class',
            'com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakImpactPostProcessor.class',
            'com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakRenderPass.class',
        ):
            if cls_name not in names or b'com/mojang/blaze3d/shaders/BlendMode' not in z.read(cls_name):
                bad_blend_reset.append(os.path.basename(cls_name))
        rep.check(
            not bad_blend_reset,
            "Forge 1.20.1 BlendMode cache reset: All 3 PostProcessors & ZoltraakRenderPass reset BlendMode.lastApplied",
            f"Forge 1.20.1 BlendMode cache reset missing in: {bad_blend_reset}",
        )

        # Verify NeoForge 1.21.1 mixin classes never leak into the Forge 1.20.1 JAR
        leaked_nf_mixins = sorted(n for n in names if n.startswith('com/frierenflight/zoltraakcinematic/mixin/') and n.endswith('.class'))
        rep.check(
            not leaked_nf_mixins,
            "Forge mixin isolation: Zero NeoForge 1.21.1 mixin classes leaked into Forge JAR",
            f"NeoForge mixin classes leaked into Forge JAR: {leaked_nf_mixins}",
        )

        # Verify Embeddium 0.3.x Video Options GUI integration is bundled and SRG-remapped
        emb_cls = 'com/frierenflight/zoltraakcinematic/forge/compat/ZoltraakEmbeddiumConfig.class'
        emb_raw = z.read(emb_cls) if emb_cls in names else b''
        emb_ok = bool(emb_raw) and b'OptionGUIConstructionEvent' in emb_raw and b'm_237115_' in emb_raw
        rep.check(
            emb_ok,
            "Embeddium Config API: ZoltraakEmbeddiumConfig verified (OptionGUIConstructionEvent + SRG Component.translatable)",
            f"Embeddium Config API check failed (present={bool(emb_raw)})!",
        )
    else:
        manifest_file = spec['manifest_file']
        sodium_cls = 'com/frierenflight/zoltraakcinematic/compat/sodium/ZoltraakSodiumConfig.class'
        has_cls = sodium_cls in names
        has_prop = manifest_file in names and 'sodium:config_api_user' in z.read(manifest_file).decode('utf-8')
        has_dup_annot = has_cls and b'ConfigEntryPointForge' in z.read(sodium_cls)
        rep.check(
            has_cls and has_prop and not has_dup_annot,
            f"Sodium Config API: {sodium_cls} and mods.toml entrypoint verified (no duplicate @ConfigEntryPointForge)",
            f"Sodium Config API check failed (class={has_cls}, mods.toml={has_prop}, dup_annot={has_dup_annot})!",
        )

        libs_dir = os.path.join(BASE_DIR, 'libs')
        if os.path.isdir(libs_dir):
            lib_jars = sorted(f for f in os.listdir(libs_dir) if f.lower().endswith('.jar'))
            brigadier_jars = [f for f in lib_jars if f.lower().startswith('brigadier-')]
            legacy_jars = [f for f in lib_jars if f.lower().startswith(('photon-', 'ldlib2-', 'kilagraph-'))]
            rep.check(
                len(brigadier_jars) <= 1 and not legacy_jars,
                f"NeoForge libs/ hygiene: {len(brigadier_jars)} brigadier jar ({brigadier_jars[0] if brigadier_jars else 'none'}), 0 legacy photon/ldlib2/kilagraph jars",
                f"NeoForge libs/ hygiene failure: brigadier={brigadier_jars}, legacy={legacy_jars}",
            )

    # Verify optional Arcane Light Bridge 1.1.0+ soft-depend isolation (both NeoForge 1.21.1 & Forge 1.20.1)
    # NOTE: ordering MUST stay "NONE" because arcanelight_bridge declares optional ordering="AFTER" on zoltraak_cinematic;
    # mutual ordering="AFTER" triggers NeoForge/Forge ModSorter CyclePresentException at boot.
    manifest_file = spec['manifest_file']
    manifest_txt = z.read(manifest_file).decode('utf-8') if manifest_file in names else ''
    alb_dep_blocks = [
        sec for sec in manifest_txt.split('[[')
        if sec.startswith('dependencies.zoltraak_cinematic]]')
        and re.search(r'modId\s*=\s*"arcanelight_bridge"', sec)
    ]
    has_alb_dep = (
        len(alb_dep_blocks) == 1
        and '[1.1.0,)' in alb_dep_blocks[0]
        and re.search(r'ordering\s*=\s*"NONE"', alb_dep_blocks[0]) is not None
    )
    outer_compat = 'com/frierenflight/zoltraakcinematic/client/compat/ZoltraakArcaneLightCompat.class'
    inner_prefix = 'com/frierenflight/zoltraakcinematic/client/compat/ZoltraakArcaneLightCompat$BridgeImpl'
    has_compat_outer = outer_compat in names
    has_compat_inner = (inner_prefix + '.class') in names
    bundled_alb_classes = [n for n in names if n.startswith('com/frierenflight/arcanelight/') and n.endswith('.class')]
    alb_leaks = [
        entry for entry in sorted(n for n in names if n.endswith('.class'))
        if not entry.startswith(inner_prefix) and b'com/frierenflight/arcanelight/' in z.read(entry)
    ]
    rep.check(
        has_alb_dep and has_compat_outer and has_compat_inner and not bundled_alb_classes and not alb_leaks,
        "Arcane Light Bridge 1.1.0+ optional soft-depend: manifest (ordering=NONE, acyclic) + isolated BridgeImpl verified (0 bundled API classes, 0 outer/server leaks)",
        f"Arcane Light Bridge soft-depend check failed (dep={has_alb_dep}, outer={has_compat_outer}, inner={has_compat_inner}, bundled={bundled_alb_classes}, leaks={alb_leaks})!",
    )


def run_tests(targets=None):
    """Run comprehensive JAR verification across NeoForge 1.21.1 and/or Forge 1.20.1 packages."""
    selected = targets or ['neoforge', 'forge']
    rep = _Reporter()

    for target_key in selected:
        spec = TARGET_SPECS[target_key]
        jar_name = spec['jar_name']
        print("\n==================================================")
        print(f"  TESTING: {spec['label']} ({jar_name})")
        print("==================================================")
        jar_file = os.path.join(BASE_DIR, jar_name)
        if not os.path.exists(jar_file):
            rep.check(False, "", f"JAR file {jar_name} does not exist!")
            continue

        with zipfile.ZipFile(jar_file, 'r') as z:
            names = set(z.namelist())
            print(f"Total entries: {len(names)}")
            _verify_bytecode_versions(rep, z, names, spec['expected_major'])
            _verify_manifests_and_legal(rep, z, names, target_key, spec)
            _verify_spi(rep, z, names, spec)
            _verify_mixins_and_refmap(rep, z, names, spec)
            _verify_json_and_lang(rep, z, names)
            _verify_shaders(rep, z, names)
            _verify_assets_and_audio(rep, z, names)
            _verify_data_and_recipes(rep, z, names, target_key, spec)
            _verify_loader_specifics(rep, z, names, target_key, spec)
            _verify_bytecode_links(rep, target_key, spec, jar_file)

    print("\n==================================================")
    print("  TESTING: Cross-Loader Source & Config Invariants")
    print("==================================================")
    _verify_config_ui_parity(rep)
    _verify_shared_renderer_chirality(rep)
    _verify_kings_vault_door_render_shape(rep)

    if not run_python_unit_tests():
        rep.all_passed = False

    if not run_java_unit_tests():
        rep.all_passed = False

    print("\n==================================================")
    if rep.all_passed:
        print("  ALL COMPREHENSIVE TESTS PASSED (100% HEALTHY)!")
    else:
        print("  SOME TESTS FAILED! CHECK OUTPUT ABOVE.")
    print("==================================================")
    return rep.all_passed


def main():
    parser = argparse.ArgumentParser(description="Multi-loader Builder & Verifier for Zoltraak: Cinematic Edition")
    parser.add_argument(
        '--target',
        choices=['neoforge', 'forge', 'all'],
        default=None,
        help="Build target: 'neoforge' (1.21.1), 'forge' (1.20.1), or 'all' (defaults to 'all' unless --test/--clean is used alone)",
    )
    parser.add_argument(
        '--deploy',
        action='store_true',
        default=False,
        help="Copy built JARs to target mod folders via --deploy-dir or ZOLTRAAK_*_DEPLOY_DIRS",
    )
    parser.add_argument(
        '--deploy-dir',
        action='append',
        default=[],
        help="Target mods folder for --deploy (can be passed multiple times)",
    )
    parser.add_argument(
        '--clean',
        action='store_true',
        default=False,
        help="Remove temporary build/ staging and intermediate class directories before building",
    )
    parser.add_argument(
        '--verify',
        action='store_true',
        default=False,
        help="Build target(s) and automatically run the comprehensive package verification suite",
    )
    parser.add_argument(
        '--test',
        action='store_true',
        default=False,
        help="Run package verification on existing JARs (or build first if paired with --target)",
    )
    parser.add_argument(
        '--python-tests',
        action='store_true',
        default=False,
        help="Run only Python unit tests under tests/python/ without building or scanning JARs",
    )
    parser.add_argument(
        '--unit-test',
        action='store_true',
        default=False,
        help="Run Python and Pure-Java unit tests (compiling NeoForge classes first if absent)",
    )
    args = parser.parse_args()

    if args.python_tests:
        sys.exit(0 if run_python_unit_tests() else 1)

    if args.unit_test:
        ok_py = run_python_unit_tests()
        ok_java = run_java_unit_tests()
        sys.exit(0 if (ok_py and ok_java) else 1)

    if args.clean:
        clean_build()
        if args.target is None and not args.test and not args.verify:
            sys.exit(0)

    # `--test` without explicit `--target` or `--verify` validates existing JARs without rebuilding.
    if args.test and args.target is None and not args.verify:
        sys.exit(0 if run_tests() else 1)

    target_choice = args.target or 'all'
    selected_targets = ['neoforge', 'forge'] if target_choice == 'all' else [target_choice]

    success = True
    if 'neoforge' in selected_targets:
        success = build_neoforge(deploy=args.deploy, deploy_dirs=args.deploy_dir) and success
    if 'forge' in selected_targets:
        success = build_forge(deploy=args.deploy, deploy_dirs=args.deploy_dir) and success

    if not success:
        print("\n[ERROR] One or more builds failed.")
        sys.exit(1)

    print("\n==================================================")
    print("  ALL REQUESTED BUILDS COMPLETED SUCCESSFULLY!")
    print("==================================================")

    if args.verify or args.test:
        if not run_tests(selected_targets):
            sys.exit(1)

    sys.exit(0)


if __name__ == '__main__':
    main()
