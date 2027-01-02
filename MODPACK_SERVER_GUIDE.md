# Zoltraak: Cinematic Edition — Modpack & Server Customization Guide

> **Version:** `3.2.0` • **Supported:** NeoForge `1.21.1` & Forge `1.20.1` • **Mod ID:** `zoltraak_cinematic`
>
> A comprehensive reference defining the exact **customization scope**, **configuration boundaries**, **datapack hooks**, **KubeJS / Java Event API**, **server operation presets**, and **modpack licensing rules** for modpack developers and dedicated server administrators.
>
> - Looking for every TOML key description, client visual slider, or FPS / shader preset? See **[`CONFIG_GUIDE.md`](CONFIG_GUIDE.md)**.
> - Looking for internal rendering architecture, shaders, or multi-loader build details? See **[`ARCHITECTURE.md`](ARCHITECTURE.md)**.

---

## 1. Customization Scope Matrix

Use this matrix to see **what can be customized**, **which layer controls it**, and **when changes take effect**:

| Customization Goal | Mechanism / Location | Applies When | Notes |
| :--- | :--- | :--- | :--- |
| Spell damage multipliers, ranges, splash radii, Convergent curves, barrage speed/homing, barrier HP/duration, Flight mana drain, boss stats, relic bonuses, PvP multiplier, dimension locks, entity caps | `config/zoltraak_cinematic-common.toml` (`104` options incl. internal `configVersion`) | **Live reload** *(30 client-visible fields auto-sync via S2C Protocol v2)* | See [`CONFIG_GUIDE.md`](CONFIG_GUIDE.md) for all 104 keys. Swap held slot once to refresh Frieren's Staff attribute modifiers after live reload. |
| Per-spell **Enable/Disable**, **Cooldown**, **Mana Cost multiplier**, **Spell Power multiplier**, **Max Level**, **Min Rarity**, **Allow Scroll Forge Crafting** | `config/irons_spellbooks-server.toml` (`[Spells."zoltraak_cinematic:<id>"]`) | Server restart / config reload | Managed by **Iron's Spells 'n Spellbooks**, not `zoltraak_cinematic-common.toml`. See [Section 4](#4-layer-2--per-spell-balance-via-irons-spellbooks). |
| Block protection against Zoltraak drilling & Explosion craters | Datapack Block Tags (`#zoltraak_cinematic:beam_unbreakable`, `#zoltraak_cinematic:explosion_unbreakable`) | `/reload` | Evaluated alongside claim mods, Bedrock, Obsidian-tier hardness, and containers. |
| Mob immunity to Gargantua pull/blast, all mod spells, or Chronos Time Watch; custom boss classification | Datapack Entity Type Tags (`4` tags) | `/reload` | See [Section 5.1](#51-datapack-tags-9-mod-tags). |
| Scroll Forge focus items for Ordinary Magic & Black Hole schools | Datapack Item Tags (`#zoltraak_cinematic:ordinary_magic_focus`, `#zoltraak_cinematic:black_hole_focus`) | `/reload` | Automatically wired into `#irons_spellbooks:school_focus`. |
| Crafting recipes & bound scroll recipes (`19` recipes) | Datapack `recipe(s)/` or KubeJS `ServerEvents.recipes` | `/reload` | Crafted scrolls must output `irons_spellbooks:scroll` for Inscription Table compatibility. |
| Boss drops, King's Tomb chest loot, block drops (`6` loot tables) | Datapack `loot_table(s)/` or LootJS | `/reload` | Multiplayer bonus boss drops are toggled via `[server_rules].qualRaidBonusDrops`. |
| Curios slot assignments (`charm`, `necklace`, `ring`, `spellbook`) | Datapack `data/curios/tags/item(s)/` | `/reload` | See [Section 5.4](#54-curios-slot-integration). |
| **Ruins of the King's Tomb** spawn distance, biomes, structure exclusion, or disabling natural spawn | Datapack `worldgen/structure/` & `worldgen/structure_set/` | **New worlds / ungenerated chunks** | `minSpawnDistanceBlocks` / `maxSpawnDistanceBlocks` in TOML are informational only — override the `structure_set` JSON to change worldgen radius. |
| Conditional gameplay rules, GameStages boss/vault gating, region-specific nerfs, dynamic Flight mana scaling, Spiegel Clone overrides | **12 Native Server Events** (`com.frierenflight.zoltraakcinematic.api.event.*`) via **KubeJS** or **Java Addon** | `/reload` *(KubeJS)* / restart *(Java)* | Posted natively to `NeoForge.EVENT_BUS` (1.21.1) and `MinecraftForge.EVENT_BUS` (1.20.1). See [Section 6](#6-layer-4--public-server-events-api-kubejs--java-addons). |
| Item/entity/GUI/scroll textures, localization (`en_us` / `th_th`), custom `.ogg` audio | Standard **Resource Pack** | `F3 + T` *(client)* | Original `.png` and `.ogg` assets may also be freely extracted/modified under [`LICENSE`](LICENSE). |
| Client visuals (glow, shader quality, 1st-person beam/barrier/circle views, flashes, shake, cutscenes, volume) | `config/zoltraak_cinematic-client.toml` (`35` options) | **Real-time** *(per client)* | Modpacks may ship a default `zoltraak_cinematic-client.toml`, while letting players tune it in-game via `\`, Mods menu, or Sodium/Embeddium Video Settings. |

### Intentionally Fixed / Out of Scope (Non-Configurable Boundaries)

To prevent modpack developers from hunting for toggles that do not exist, the following behaviors are **intentionally fixed in code**:

1. **Gargantua Terrain & World-Time Safety:** Gargantua **never** pulls/breaks blocks and **never** mutates server world time. There is no config to enable terrain destruction on Gargantua.
2. **Defense Barrier Mode Ratio (`0.75×`):** The 360° Geodesic Dome (`X`) always trades **25% durability** (`0.75×` capacity) compared to the Front Directional Shield (`Z`, `1.0×`), uses the same base mana cost, and allows a free (`0 MP`) `Z → X` conversion within `<= 20` ticks (`1.0s`) that preserves remaining HP percentage without healing or extending duration. *(Overall HP and duration scale via `[barrier].hpScale` and `[barrier].durationTicks`; per-hit absorption can be modified dynamically via `DefenseBarrierAbsorbEvent`.)*
3. **Scroll Hotkey Anti-Exploit Guard:** The `X`, `Z`, and `V` hotkeys scan equipped spellbooks (Curios/hands) and—if `allowInventorySpellbookHotkeys = true`—non-scroll spellbooks in inventory, but **always exclude single-use scrolls** to prevent infinite unconsumed casts.
4. **Mirror Clone Built-in Safety Floor:** `[spiegel].mirrorCloneBlacklistedSpells` appends to—and never disables—the mod's built-in teleport, summon, and ultimate spell guards on Mirror Clones.
5. **Client Shaders, Procedural Geometry & Bytecode:** The 31 GLSL 150 core shaders (`assets/zoltraak_cinematic/shaders/core/*`), procedural rendering pipelines, and Java/Mixin code are **All Rights Reserved** under [`LICENSE`](LICENSE) and are not supported as modpack override targets.

---

## 2. NeoForge 1.21.1 vs Forge 1.20.1 Differences

Because **Zoltraak: Cinematic Edition** supports both loaders from a single source trunk, verify these exact path and syntax differences whenever authoring Datapacks or KubeJS scripts:

| Feature | NeoForge `1.21.1` | Forge `1.20.1` |
| :--- | :--- | :--- |
| **Recipe directory** | `data/zoltraak_cinematic/recipe/*.json` | `data/zoltraak_cinematic/recipes/*.json` |
| **Recipe result format** | `"result": { "id": "...", "count": 1, "components": { ... } }` | `"result": { "item": "...", "count": 1, "nbt": { ... } }` |
| **Loot Table directory** | `data/zoltraak_cinematic/loot_table/**/*.json` | `data/zoltraak_cinematic/loot_tables/**/*.json` |
| **Block Tag directory** | `data/zoltraak_cinematic/tags/block/*.json` | `data/zoltraak_cinematic/tags/blocks/*.json` |
| **Item Tag directory** | `data/<ns>/tags/item/*.json` | `data/<ns>/tags/items/*.json` |
| **Entity Type Tag directory** | `data/zoltraak_cinematic/tags/entity_type/*.json` | `data/zoltraak_cinematic/tags/entity_types/*.json` |
| **Structure Tag directory** | `data/zoltraak_cinematic/tags/worldgen/structure/*.json` | `data/zoltraak_cinematic/tags/worldgen/structure/*.json` *(identical)* |
| **Worldgen JSON directory** | `data/zoltraak_cinematic/worldgen/{structure,structure_set}/` | `data/zoltraak_cinematic/worldgen/{structure,structure_set}/` *(identical)* |
| **Common tag namespace** | `#c:*` (e.g., `#c:bosses`) | `#forge:*` (e.g., `#forge:bosses`) |
| **KubeJS native event hook** | `NativeEvents.onEvent('com.frierenflight...Event', event => { ... })` | `ForgeEvents.onEvent('com.frierenflight...Event', event => { ... })` |
| **Java Event Bus** | `NeoForge.EVENT_BUS` | `MinecraftForge.EVENT_BUS` |
| **Canceling an Event** | `event.setCanceled(true)` | `event.setCanceled(true)` |

---

## 3. Layer 1 — Server Config (`zoltraak_cinematic-common.toml`) & S2C Sync

`config/zoltraak_cinematic-common.toml` is organized into **11 sections** plus the root-level internal `configVersion` key (**`104` options total**):
`[gargantua]`, `[flight]`, `[beams]`, `[barrage]`, `[barrier]`, `[qual_boss]`, `[items]`, `[explosion_magic]`, `[server_rules]`, `[spiegel]`, and `[kings_tomb]`.

### Automatic `configVersion` Smart Migration
- Starting in `v3.2.0`, `zoltraak_cinematic-common.toml` tracks an internal root-level `configVersion` key (current schema: `1`; missing key treated as legacy `0` after `SPEC.correct()`).
- On boot and live reload, **non-destructive value-checked migration** updates only *untouched legacy defaults* (e.g., `v0 -> v1` upgrades `beams.convergentMaxDamageMultiplier` from `2.85` to `8.0`) and logs every change, while preserving any customized server/modpack values and advancing `configVersion` once.
- **Modpack Packaging Tip:** Launch your pack once after updating `zoltraak_cinematic` so your shipped `config/zoltraak_cinematic-common.toml` already contains the current `configVersion` (preventing a one-time rewrite of player-side custom comments on first launch). Read-only `/config` mounts are handled gracefully without crashing startup.

### S2C Config Sync Behavior
- On dedicated servers, the **server's** `zoltraak_cinematic-common.toml` is authoritative.
- **30 client-relevant gameplay fields** (spell ranges, damage scales, splash/blast radii, Convergent charge/interval/mana/damage/splash curves, barrage homing/interval/lifetime/range, barrier HP/duration, flight base drain/save/auto-fly, Explosion cast time/range, and Frieren's Staff bonuses) are automatically pushed to remote clients via S2C `ServerConfigSyncPayload` / `ForgeServerConfigSyncPacket` (**Protocol `v2`**) on player join and on live TOML reload.
- Clients do **not** need matching `common.toml` files to see accurate tooltips, cast preview rings, or client-predicted ranges.

### Ready-to-Use Server & Modpack Profiles

#### Profile 1 — Safe SMP / PvP-Balanced Server
```toml
[beams]
  beamBreakBlocks = false
  protectAllies = true

[explosion_magic]
  explosionBreakBlocks = false

[server_rules]
  pvpDamageMultiplier = 0.35
  maxActiveGargantuasPerLevel = 1
  maxActiveExplosionsPerLevel = 2
  disabledUltimateDimensions = ["minecraft:overworld"]
  disabledFlightDimensions = ["minecraft:the_end"]
  allowInventorySpellbookHotkeys = false
  gargantuaMaxEntitiesPerTick = 96

[kings_tomb]
  allowBreakVaultWalls = false
  relockVaultOnPedestalReset = true
```

#### Profile 2 — Hardcore RPG / Endgame Modpack (High-Power Modded Gear)
```toml
[qual_boss]
  baseHealth = 1500.0
  healthPerPlayer = 600.0
  armor = 24.0
  armorToughness = 10.0
  damageScale = 1.35

[spiegel]
  spiegelCoreHealth = 60.0
  frierenEchoBaseHealth = 520.0
  frierenEchoHealthPerPlayer = 180.0
  frierenEchoDamageScale = 1.30
  mirrorCloneMaxHealthCap = 300.0
  spiegelPedestalResetSeconds = 600
  mirrorCloneBlacklistedSpells = ["modid:overpowered_wipe_spell"]
```

#### Profile 3 — Large-Population Server (TPS Protection)
```toml
[server_rules]
  maxActiveGargantuasPerLevel = 1
  maxActiveExplosionsPerLevel = 1
  gargantuaMaxEntitiesPerTick = 64

[spiegel]
  maxActiveSpiegelCoresPerLevel = 1
  mirrorCloneMaxPerCore = 2
  maxActivePlayerMirrorClonesPerLevel = 3
```

---

## 4. Layer 2 — Per-Spell Balance via Iron's Spellbooks

Core per-spell RPG parameters—**Enabled**, **Cooldown**, **Mana Cost multiplier**, **Spell Power multiplier**, **Max Level**, **Min Rarity**, and **Allow Scroll Forge Crafting**—are controlled by **Iron's Spells 'n Spellbooks** in:

```text
config/irons_spellbooks-server.toml
```

### Complete Spell Registry & Built-In Defaults (`11` Spells)

| Spell ID (`zoltraak_cinematic:...`) | School | Min Rarity | Max Lv | Default Cooldown | Base Mana (+/Lv) | Scroll Forge Craft | Dungeon Loot |
| :--- | :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| `zoltraak` | `ordinary_magic` | `EPIC` | `10` | `6.0s` | `45` (`+5`) | Yes | Yes |
| `convergent_zoltraak` | `ordinary_magic` | `LEGENDARY` | `1` | `0.0s`* | `54–108`* | No *(Recipe)* | No |
| `corrupted_zoltraak` | `ordinary_magic` | `EPIC` | `10` | `7.5s` | `60` (`+6`) | No *(Recipe)* | No |
| `corrupted_convergent_zoltraak` | `ordinary_magic` | `LEGENDARY` | `1` | `0.0s`* | `72–144`* | No *(Recipe)* | No |
| `zoltraak_barrage` | `ordinary_magic` | `EPIC` | `1` | `14.0s` | `14` *(continuous)* | Yes | Yes |
| `corrupted_barrage` | `ordinary_magic` | `EPIC` | `1` | `16.0s` | `18` *(continuous)* | No *(Recipe)* | No |
| `defense` | `ordinary_magic` | `UNCOMMON` | `10` | `10.0s` | `60` (`+6`) | Yes | Yes |
| `flight` | `ordinary_magic` | `RARE` | `5` | `1.0s` | `25` *(ignition)* | Yes | Yes |
| `mirror_clone` | `ordinary_magic` | `LEGENDARY` | `5` | `26.0s` | `140` (`+20`) | No *(Recipe)* | No |
| `gargantua` | `black_hole` | `LEGENDARY` | `1` | `600.0s` | `1000` | Yes (`Singularity Shard`) | No |
| `explosion` | `irons_spellbooks:fire` | `LEGENDARY` | `1` | `120.0s` | `1000` | No *(Recipe)* | No |

> **\*Convergent Spells Note:** `convergent_zoltraak` and `corrupted_convergent_zoltraak` use a `0.0s` Iron's Spellbooks spellbook cooldown by design so Hold-RMB charging stays continuous; their shot cadence (`convergentMinFireIntervalTicks`, default `10` ticks = `0.5s`), max charge time (`convergentMaxChargeTicks`, default `100` ticks = `5.0s`), and charge mana/damage/splash curves are configured under `[beams]` in `zoltraak_cinematic-common.toml`.

### Example `config/irons_spellbooks-server.toml` Override
```toml
[Spells."zoltraak_cinematic:gargantua"]
  Enabled = true
  CooldownInSeconds = 900.0
  ManaCostMultiplier = 1.5
  SpellPowerMultiplier = 0.8
  AllowCrafting = false   # Force players to use the Crafting Table recipe (or your custom progression)

[Spells."zoltraak_cinematic:explosion"]
  Enabled = false         # Completely disable Explosion Magic on this server
```

---

## 5. Layer 3 — Datapacks: Tags, Loot Tables, Recipes, Curios & Worldgen

All paths below show **NeoForge 1.21.1** singular paths first; apply the table in [Section 2](#2-neoforge-1211-vs-forge-1201-differences) for **Forge 1.20.1** plural paths.

### 5.1 Datapack Tags (`9` Mod Tags)

| Tag ID | Type | Default Contents | Gameplay Effect |
| :--- | :---: | :--- | :--- |
| `#zoltraak_cinematic:beam_unbreakable` | Block | `#minecraft:wither_immune`, `#minecraft:dragon_immune`, `qual_sealing_stone`, `tomb_warded_stone`, `kings_vault_door`, `kings_vault_door_part` | Blocks that Zoltraak beams can never drill through even when `beamBreakBlocks = true`. |
| `#zoltraak_cinematic:explosion_unbreakable` | Block | Same as `beam_unbreakable` | Blocks that Explosion volcanic craters can never carve or scorch even when `explosionBreakBlocks = true`. |
| `#zoltraak_cinematic:gargantua_immune` | Entity Type | Armor stands, falling blocks, markers, display/interaction entities, area effect clouds, all Zoltraak spell entities, `spiegel_core`, `frieren_echo` | Entities immune to Gargantua gravitational pull, tidal shear, and collapse detonation. |
| `#zoltraak_cinematic:spell_target_blacklist` | Entity Type | `minecraft:armor_stand`, `minecraft:marker` | Entities completely untargetable by beams, barrage homing/hits, Gargantua, Explosion blast, and Chronos Watch. *(Ideal for shopkeeper NPCs, quest NPCs, or companions.)* |
| `#zoltraak_cinematic:time_dilation_immune` | Entity Type | *(empty)* | Entities completely immune to **Chronos Time Watch** Slowness & Mining Fatigue. |
| `#zoltraak_cinematic:time_dilation_boss` | Entity Type | `qual_boss`, `spiegel_core`, `frieren_echo`, `ender_dragon`, `wither`, `warden`, optional `#c:bosses` / `#forge:bosses` | Entities classified as bosses (half duration & reduced Slowness amplifier from Chronos Watch; fallback also applies to any mob with `maxHealth >= 150`). |
| `#zoltraak_cinematic:ordinary_magic_focus` | Item | `zoltraak_cinematic:arcane_mana_crystal` | Focus items accepted by the Scroll Forge for `ordinary_magic` spells. |
| `#zoltraak_cinematic:black_hole_focus` | Item | `zoltraak_cinematic:singularity_shard` | Focus items accepted by the Scroll Forge for `black_hole` spells. |
| `#zoltraak_cinematic:kings_tomb` | Structure | `zoltraak_cinematic:ruins_of_the_kings_tomb` | Structure tag tracked by `King's Tomb Divining Mirror` (`kings_tomb_locator`). |

**Example — Protect custom NPCs from all Zoltraak spells & add a modded block to unbreakable tags:**
```json
// data/zoltraak_cinematic/tags/entity_type/spell_target_blacklist.json
// (Forge 1.20.1: data/zoltraak_cinematic/tags/entity_types/spell_target_blacklist.json)
{
  "replace": false,
  "values": [
    { "id": "easy_npc:humanoid", "required": false },
    { "id": "tacz:target_minecart", "required": false }
  ]
}
```

### 5.2 Loot Tables (`6` Files)

| Loot Table Path *(1.21.1 `loot_table/` • 1.20.1 `loot_tables/`)* | Purpose & Defaults |
| :--- | :--- |
| `data/zoltraak_cinematic/loot_table/entities/qual_boss.json` | Qual Boss solo base drops (`1× corruption_core`, `2–4× horn_of_corruption`). Multiplayer raid bonus drops are toggled via `[server_rules].qualRaidBonusDrops`. |
| `data/zoltraak_cinematic/loot_table/entities/spiegel_core.json` | Spiegel Core solo base drops (`2–3× spiegel_shard`, `3–6× amethyst_shard`). Multiplayer raid bonus shards also follow `[server_rules].qualRaidBonusDrops`. |
| `data/zoltraak_cinematic/loot_table/chests/kings_tomb_antechamber.json` | Side-room supply chests inside Ruins of the King's Tomb (Arcane Essence, Amethyst, Gold, Uncommon/Rare Ink, Golden Carrots, Paper). |
| `data/zoltraak_cinematic/loot_table/chests/kings_tomb_treasury.json` | Royal Treasury chests behind the `7×9` Vault Gate (guaranteed `1–2× spiegel_shard` + Arcane Mana Crystals, Epic/Legendary Ink, Mithril/Arcane Ingots, Diamonds, Echo Shards, Golden Apples). |
| `data/zoltraak_cinematic/loot_table/blocks/spiegel_pedestal.json` | Block drop when mining a player-placed `spiegel_pedestal`. |
| `data/zoltraak_cinematic/loot_table/blocks/tomb_warded_stone.json` | Block drop when mining `tomb_warded_stone` (if `allowBreakVaultWalls = true`). |

### 5.3 Recipes & Bound Scroll Recipes (`19` Files)

All `19` recipe IDs under `data/zoltraak_cinematic/recipe/` (1.21.1) or `recipes/` (1.20.1):
- **Progression & Gear (12):** `arcane_mana_crystal`, `singularity_shard`, `frieren_staff`, `ordinary_grimoire`, `elder_sage_grimoire`, `mirror_lotus_ring`, `mana_concealment_pendant`, `chronos_dilatation_watch`, `first_class_privilege`, `qual_sealing_stone`, `spiegel_pedestal`, `kings_tomb_locator`.
- **Bound Spell Scrolls (7):** `convergent_zoltraak_scroll`, `corrupted_convergent_zoltraak_scroll`, `corrupted_zoltraak_scroll`, `corrupted_barrage_scroll`, `explosion_scroll`, `gargantua_scroll`, `mirror_clone_scroll`.

> **Important for Bound Scroll Recipes:** Always output `irons_spellbooks:scroll` with the spell container payload so crafted scrolls work natively in Iron's Spellbooks' **Inscription Table**, **Arcane Anvil**, and **Alchemist Cauldron** (and automatically receive Zoltraak's animated 32×32 scroll artwork):

- **NeoForge 1.21.1** (`data/zoltraak_cinematic/recipe/explosion_scroll.json`):
  ```json
  "result": {
    "count": 1,
    "id": "irons_spellbooks:scroll",
    "components": {
      "irons_spellbooks:spell_container": {
        "maxSpells": 1,
        "spellWheel": false,
        "mustEquip": false,
        "data": [{ "id": "zoltraak_cinematic:explosion", "index": 0, "level": 1, "locked": true }]
      }
    }
  }
  ```
- **Forge 1.20.1** (`data/zoltraak_cinematic/recipes/explosion_scroll.json`):
  ```json
  "result": {
    "count": 1,
    "item": "irons_spellbooks:scroll",
    "nbt": {
      "irons_spellbooks:spell_container": {
        "maxSpells": 1,
        "spellWheel": false,
        "mustEquip": false,
        "data": [{ "id": "zoltraak_cinematic:explosion", "index": 0, "level": 1, "locked": true }]
      }
    }
  }
  ```

### 5.4 Curios Slot Integration

Zoltraak registers the `charm` Curios slot for players via `data/zoltraak_cinematic/curios/entities/zoltraak_entities.json` and assigns items through standard Curios item tags (`data/curios/tags/item/` on 1.21.1; `items/` on 1.20.1):
- `#curios:charm` → `chronos_dilatation_watch`, `first_class_privilege`
- `#curios:necklace` → `mana_concealment_pendant`, `corruption_core`
- `#curios:ring` → `mirror_lotus_ring`
- `#curios:spellbook` → `ordinary_grimoire`, `elder_sage_grimoire`

### 5.5 Ruins of the King's Tomb Worldgen Customization

**Ruins of the King's Tomb** (`zoltraak_cinematic:ruins_of_the_kings_tomb`) spawns **once per Overworld** using a custom `zoltraak_cinematic:unique_ring` placement that automatically:
1. Evaluates **25 deterministic Golden-Angle ring candidates** within `[min_distance_blocks, max_distance_blocks]`.
2. Scores each candidate across **5 footprint points** using Vanilla `Climate.Sampler` to prefer dry inland terrain (avoiding oceans, rivers, and extreme cliffs).
3. Avoids nearby major Vanilla & modded structure sets (`ConcentricRingsStructurePlacement` and `RandomSpreadStructurePlacement` with `spacing >= 16`) within a **5-chunk (80-block) radius**.
4. Probes 4 cardinal canyon orientations so the front ravine faces downhill on steep terrain (Terralith / Tectonic compatible), and validates biomes at `surfaceY` so underground cave-biome mods (e.g., Alex's Caves) never reject the tomb.

> **Important:** `[kings_tomb].minSpawnDistanceBlocks` and `maxSpawnDistanceBlocks` in `zoltraak_cinematic-common.toml` are informational defaults. To actually move, restrict, or disable the worldgen monument, override the Datapack files below **before creating a new world**:

#### Move Spawn Distance or Add an Exclusion Zone
Override `data/zoltraak_cinematic/worldgen/structure_set/ruins_of_the_kings_tomb.json`:
```json
{
  "structures": [
    {
      "structure": "zoltraak_cinematic:ruins_of_the_kings_tomb",
      "weight": 1
    }
  ],
  "placement": {
    "type": "zoltraak_cinematic:unique_ring",
    "salt": 778856519,
    "min_distance_blocks": 3000,
    "max_distance_blocks": 4000,
    "exclusion_zone": {
      "other_set": "minecraft:villages",
      "chunk_count": 8
    }
  }
}
```
*(Valid codec bounds: `min_distance_blocks` `256–8000`, `max_distance_blocks` `512–12000`, optional `frequency` `0.0–1.0`, optional `salt >= 0`, optional Vanilla `exclusion_zone`.)*

#### Restrict Allowed Biomes
Override `data/zoltraak_cinematic/worldgen/structure/ruins_of_the_kings_tomb.json`:
```json
{
  "type": "zoltraak_cinematic:ruins_of_the_kings_tomb",
  "biomes": "#minecraft:is_mountain",
  "step": "top_layer_modification",
  "spawn_overrides": {},
  "terrain_adaptation": "none"
}
```

#### Disable Natural Worldgen (Keep Craftable `Spiegel Mirror Pedestal` Only)
Set `"frequency": 0.0` in `data/zoltraak_cinematic/worldgen/structure_set/ruins_of_the_kings_tomb.json`. Players can still craft `zoltraak_cinematic:spiegel_pedestal` in Survival to fight Spiegel and obtain `Spiegel Crystal Shards`.

---

## 6. Layer 4 — Public Server Events API (KubeJS & Java Addons)

All **13** events live in package `com.frierenflight.zoltraakcinematic.api.event` and are posted natively to `NeoForge.EVENT_BUS` (NeoForge 1.21.1) and `MinecraftForge.EVENT_BUS` (Forge 1.20.1). Every event uses standard JavaBean getters/setters (`getXxx` / `isXxx` / `setXxx`) and `setCanceled(boolean)` when cancellable.

### Complete Reference (`13` Native Server Events)

| Event Class | Cancellable | Readable Properties | Mutable Properties (Clamps) | Firing Semantics |
| :--- | :---: | :--- | :--- | :--- |
| `ZoltraakBeamImpactEvent` | **Yes** | `level`, `beam`, `caster`, `impactPos`, `didImpact`, `barrierHit`, `corrupted`, `greatBeam` | `damage` (`>= 0`), `splashRadius` (`>= 0`), `allowBlockBreaking` | Fired after read-only pre-raycast (even for mid-air shots where `didImpact == false`) and before barrier absorption, block drilling, or damage pulses. |
| `DefenseBarrierAbsorbEvent` | **Yes** | `level`, `barrier`, `owner`, `impactPoint`, `originalAmount`, `currentCapacity` | `absorbAmount` (`>= 0`) | Fired once per hit before barrier capacity is deducted. Canceling absorbs `0` damage, letting beams/splash/hits pass through. |
| `DefenseBarrierBreakEvent` | No | `level`, `barrier`, `owner`, `breakPoint`, `absorbedAmount` | *(read-only)* | Fired when a Defense Barrier shatters (`capacity <= 0.001`). |
| `GargantuaDetonateEvent` | **Yes** | `level`, `gargantua`, `caster`, `center`, `swallowedCount` | `blastDamage` (`>= 0`), `blastRadius` (`0..256.0`) | Fired right before Gargantua's final Supernova collapse damage resolution. |
| `ExplosionDetonateEvent` | **Yes** | `level`, `explosion`, `caster`, `center` | `baseDamage` (`>= 0`), `radius` (`0..128.0`), `breakBlocks`, `volcanicCrater` | Fired before Explosion damage and progressive 8-slice crater job (`radius` and `volcanicCrater` are snapshotted across all slices). |
| `FlightManaDrainEvent` | **Yes** | `level`, `player`, `spellLevel`, `heightAboveGround`, `baseDrainPerTick` | `drainMultiplier` (`0.0..100.0`; cancel = `0.0`) | Fired on flight start / dimension change and refreshed at 1Hz (20 ticks) for non-Creative flyers. |
| `QualUnsealEvent` | **Yes** | `level`, `pos`, `player` | `denyMessage` (`@Nullable Component`) | Fired when a player activates a Qual Sealing Stone. Canceling blocks awakening, shows `denyMessage`, and returns `CONSUME` (no double-fire). |
| `QualPhaseChangeEvent` | No | `level`, `qual`, `oldPhase`, `newPhase` | *(read-only)* | Fired when Qual transitions between combat phases (`1..4`). |
| `SpiegelAwakenEvent` | **Yes** | `level`, `pos`, `player` | `denyMessage` (`@Nullable Component`) | Fired when a player activates a Spiegel Mirror Pedestal. Canceling prevents awakening and displays `denyMessage`. |
| `SpiegelCloneSpawnEvent` | **Yes** | `level`, `core`, `sourcePlayer`, `frierenEcho`, `copiedSpellIds` | `maxHealth` (`10.0..2048.0`) | Fired before a `MirrorCloneEntity` or `FrierenEchoEntity` joins a Spiegel encounter. |
| `SpiegelCoreShatterEvent` | No | `level`, `core`, `breaker`, `blindspotKill`, `participatingPlayerCount` | *(read-only)* | Fired when `SpiegelCoreEntity` is shattered. |
| `KingsVaultUnlockEvent` | **Yes** | `level`, `doorPos`, `pedestalPos` | *(cancellable only)* | Fired right before a dungeon-bound `7×9` King's Vault Gate unseals after its linked Spiegel Core shatters. Canceling keeps the Royal Treasury sealed. |

---

### KubeJS Cookbook (`kubejs/server_scripts/zoltraak_rules.js`)

> On **NeoForge 1.21.1**, use `NativeEvents.onEvent(...)`. On **Forge 1.20.1**, replace `NativeEvents.onEvent` with `ForgeEvents.onEvent`. Always cancel with `event.setCanceled(true)`.

#### 1. Stage-Gate Qual, Spiegel & the King's Vault Gate
```javascript
NativeEvents.onEvent('com.frierenflight.zoltraakcinematic.api.event.QualUnsealEvent', event => {
    if (!event.player.stages.has('chapter_3_complete')) {
        event.setDenyMessage(Text.red('Complete Chapter 3 before unsealing Qual!'))
        event.setCanceled(true)
    }
})

NativeEvents.onEvent('com.frierenflight.zoltraakcinematic.api.event.SpiegelAwakenEvent', event => {
    if (event.player && !event.player.stages.has('defeated_qual')) {
        event.setDenyMessage(Text.lightPurple('Defeat Qual before challenging Spiegel!'))
        event.setCanceled(true)
    }
})

// Record a stage automatically when a player shatters Spiegel Core
NativeEvents.onEvent('com.frierenflight.zoltraakcinematic.api.event.SpiegelCoreShatterEvent', event => {
    if (event.breaker && event.breaker.isPlayer()) {
        event.breaker.stages.add('defeated_spiegel')
    }
})
```

#### 2. Protect Spawn City from Ultimates & Beam Drilling
```javascript
NativeEvents.onEvent('com.frierenflight.zoltraakcinematic.api.event.ZoltraakBeamImpactEvent', event => {
    let pos = event.impactPos
    if (Math.hypot(pos.x(), pos.z()) < 250) {
        event.setAllowBlockBreaking(false)
        event.setSplashRadius(Math.min(event.splashRadius, 4.0))
    }
})

NativeEvents.onEvent('com.frierenflight.zoltraakcinematic.api.event.ExplosionDetonateEvent', event => {
    let c = event.center
    if (Math.hypot(c.x(), c.z()) < 250) {
        event.setBreakBlocks(false)
        event.setVolcanicCrater(false)
        event.setBaseDamage(event.baseDamage * 0.25)
    }
})
```

#### 3. Custom Dimension Flight Mana Scaling
```javascript
NativeEvents.onEvent('com.frierenflight.zoltraakcinematic.api.event.FlightManaDrainEvent', event => {
    let dim = String(event.level.dimension().location())
    if (dim === 'minecraft:the_nether') {
        event.setDrainMultiplier(1.5) // +50% Flight mana cost in the Nether
    } else if (dim === 'my_pack:sky_sanctuary') {
        event.setCanceled(true)       // Free Flight in a sky hub dimension
    }
})
```

#### 4. Cap Spiegel Clone HP & Defense Barrier Absorption
```javascript
NativeEvents.onEvent('com.frierenflight.zoltraakcinematic.api.event.SpiegelCloneSpawnEvent', event => {
    if (!event.frierenEcho && event.maxHealth > 120.0) {
        event.setMaxHealth(120.0)
    }
})

NativeEvents.onEvent('com.frierenflight.zoltraakcinematic.api.event.DefenseBarrierAbsorbEvent', event => {
    if (event.absorbAmount > 150.0) {
        event.setAbsorbAmount(150.0) // Cap single-hit barrier drain
    }
})
```

### Java Addon Integration Example (NeoForge 1.21.1 / Forge 1.20.1)
```java
@SubscribeEvent
public static void onGargantuaDetonate(GargantuaDetonateEvent event) {
    if (event.getBlastRadius() > 48.0) {
        event.setBlastRadius(48.0);
    }
    if (event.getSwallowedCount() >= 25) {
        event.setBlastDamage(event.getBlastDamage() * 1.25f);
    }
}
```

---

## 7. Layer 5 — Server Operations, Compatibility & Pre-Launch QA

### Claim & Grief-Protection Mod Compatibility
- **Safe out of the box:** `beamBreakBlocks = false`, `explosionBreakBlocks = false`, and Gargantua never breaks terrain or alters world time.
- When block breaking is opted into, both Zoltraak drilling and Explosion crater carving:
  1. Require `/gamerule mobGriefing true`.
  2. Respect Vanilla Spawn Protection (`MinecraftServer#isUnderSpawnProtection`).
  3. Fire standard `BlockEvent.BreakEvent` (per block) and `ExplosionEvent.Detonate` (for Explosion craters), automatically honoring **FTB Chunks**, **Cadmus**, **Flan**, **Open Parties and Claims (OPAC)**, and **WorldGuard** plugins/mods.
  4. Never break Bedrock, Obsidian-tier resistance blocks, containers/BlockEntities, or blocks in `#zoltraak_cinematic:beam_unbreakable` / `#zoltraak_cinematic:explosion_unbreakable`.

### Ecosystem Mod Compatibility Notes
- **Worldgen & Structure Mods:** `UniqueRingPlacement` and `KingsTombStructure` use 100% public Vanilla APIs (`Climate.Sampler`, `ChunkGeneratorStructureState`, `WORLD_SURFACE_WG`, thread-safe state caches) — compatible with **Terralith**, **Tectonic**, **Biomes O' Plenty**, **Regions Unexplored**, **Alex's Caves**, **YUNG's Better Structures**, **When Dungeons Arise**, and **C2ME**.
- **Third-Party Flight Mods:** `FlightController` tracks only its own flight grant per player and preserves external `mayfly` / `CREATIVE_FLIGHT` permissions from Angel Rings, jetpacks, or other flight mods when Zoltraak Flight ends.
- **Shaders & Performance Mods:** Full compatibility with **Sodium** (NeoForge 1.21.1), **Embeddium** (Forge 1.20.1, guarded cleanly against forks), **Iris**, **Oculus**, and optional **Arcane Light Bridge (`1.1.0+`)** for native HDR PBR dynamic lighting & 3D voxel shadows.

### Operator Commands & Pre-Launch Dedicated Server QA

| Command | Permission | Purpose |
| :--- | :---: | :--- |
| `/singularity` or `/zoltraak singularity` | OP Lv.2 | Summons a Gargantua black hole at crosshair target. |
| `/gargantua` or `/zoltraak gargantua` | OP Lv.2 | Alias for `/singularity`. |
| `/zoltraak selftest` | OP Lv.4 / Console | Runs the **13-case** live-server integration suite inside an isolated `7×7` force-loaded sky arena (aborts safely if real players or blocks occupy the arena) with full config/block/entity/drop rollback and `[ZOLTRAAK-QA]` log output. |
| `/zoltraak stress standard [maxP95Mspt]` | OP Lv.4 / Console | 200-tick combat load benchmark (`80` high-HP mobs + Gargantua + Explosion + Barrier), reporting `avg` / `p50` / `p95` / `max` MSPT, heap delta, and post-cleanup entity leaks. |
| `/zoltraak stress raid [maxP95Mspt]` | OP Lv.4 / Console | Heavy raid benchmark (`200` high-HP mobs + `2×` Gargantua + `2×` Explosion + `4×` Barrier + Qual Boss + `24`-bolt Barrage volleys). |

**Recommended Pre-Launch Checklist for Server Admins:**
1. Tune `config/zoltraak_cinematic-common.toml` and `config/irons_spellbooks-server.toml` (and apply any Datapacks / KubeJS scripts).
2. Boot a staging server with your full modpack and run `/zoltraak selftest` followed by `/zoltraak stress standard` from the console.
3. Verify `[ZOLTRAAK-QA]` reports `0` failed cases, `0` leaked entities, and `p95` MSPT comfortably below `50.0ms` (20 TPS budget) on your target hardware.

---

## 8. Resource Packs, Audio & Modpack Licensing Boundaries

Full terms live in **[`LICENSE`](LICENSE)** (`All Rights Reserved` by `Aling7788565`). For modpack authors and server owners:

- **Explicitly Permitted:**
  - Bundling **unmodified official compiled JAR releases** in public or private Minecraft modpacks (CurseForge, Modrinth, private servers/launchers).
  - Shipping custom TOML configs, Datapacks (tags, recipes, loot tables, worldgen JSONs), Resource Packs, KubeJS scripts, or companion server addons that subscribe to `com.frierenflight.zoltraakcinematic.api.event.*`.
  - Extracting, modifying, reusing, and redistributing the mod's **original `.png` textures/icons/UI** (`assets/zoltraak_cinematic/textures/**/*.png`, `logo.png`) and **original `.ogg` sound effects** (`assets/zoltraak_cinematic/sounds/*.ogg`).
- **Not Permitted:**
  - Modifying, patching, re-uploading, or mirroring standalone mod JARs or source code outside official distribution channels.
  - Copying, decompiling for code reuse, or redistributing Java source/bytecode, Mixins, GLSL 150 core shaders (`assets/zoltraak_cinematic/shaders/core/*`), or build scripts.

---

## 9. Appendix — Complete Registry ID Reference (`zoltraak_cinematic`)

- **Schools (`2`):** `ordinary_magic`, `black_hole`
- **Spells (`11`):** `zoltraak`, `convergent_zoltraak`, `corrupted_zoltraak`, `corrupted_convergent_zoltraak`, `zoltraak_barrage`, `corrupted_barrage`, `defense`, `flight`, `mirror_clone`, `gargantua`, `explosion`
- **Attributes (`4`):** `zoltraak_spell_power`, `zoltraak_magic_resist`, `black_hole_spell_power`, `black_hole_magic_resist`
- **Mob Effects (`1`):** `flight`
- **Damage Types (`2`):** `gargantua`, `explosion`
- **Entities (`10`):** `zoltraak_beam`, `zoltraak_charge_circle`, `zoltraak_barrage_projectile`, `defense_barrier`, `qual_boss`, `gargantua`, `explosion`, `spiegel_core`, `mirror_clone`, `frieren_echo`
- **Blocks (`5`):** `qual_sealing_stone`, `spiegel_pedestal`, `tomb_warded_stone`, `kings_vault_door`, `kings_vault_door_part`
- **Items (`23`):** `frieren_staff`, `ordinary_grimoire`, `elder_sage_grimoire`, `mirror_lotus_ring`, `mana_concealment_pendant`, `corruption_core`, `chronos_dilatation_watch`, `first_class_privilege`, `arcane_mana_crystal`, `singularity_shard`, `horn_of_corruption`, `spiegel_shard`, `qual_sealing_stone`, `qual_spawn_egg`, `spiegel_pedestal`, `spiegel_spawn_egg`, `kings_tomb_locator`, `kings_vault_door`, `tomb_warded_stone`, `gargantua_scroll`, `corrupted_zoltraak_scroll`, `corrupted_barrage_scroll`, `explosion_scroll`
- **Worldgen (`3`):** Structure `ruins_of_the_kings_tomb`, Placement `unique_ring`, Structure Tag `#zoltraak_cinematic:kings_tomb`
