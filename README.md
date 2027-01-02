<!-- Copyright (c) 2026 Aling7788565. All Rights Reserved. -->
# Zoltraak: Cinematic Edition v4.0

<p align="center">
  <img src="src/main/resources/logo.png" alt="Zoltraak: Cinematic Edition Logo" width="160" height="160" />
</p>

<p align="center">
  <strong>Cinematic Zoltraak (一般攻撃魔法 - ゾルトラーク), Defensive Magic, Flight, Explosion Magic, Spiegel &amp; Relativistic Black Hole Spells — Rebuilt Native for Minecraft 26.4 Vulkan / Renderpearl</strong><br>
  <em>เวอร์ชัน 4.0.0-beta.1 — รองรับ Minecraft 26.4 ("Deep Freeze") / NeoForge 26.4 / Vulkan 1.2+ (Renderpearl) / JDK 25 แบบ Standalone 100% ไม่ต้องลงม็อดเสริมใด ๆ</em>
</p>

<p align="center">
  <a href="https://www.minecraft.net/"><img src="https://img.shields.io/badge/Minecraft-26.4%20Deep%20Freeze-brightgreen.svg" alt="Minecraft 26.4 Deep Freeze" /></a>
  <a href="https://neoforged.net/"><img src="https://img.shields.io/badge/NeoForge-26.4%2B-orange.svg" alt="NeoForge 26.4+" /></a>
  <a href="https://www.vulkan.org/"><img src="https://img.shields.io/badge/Graphics-Vulkan%201.2%2B%20%7C%20OpenGL%20Fallback-red.svg" alt="Vulkan 1.2+ & OpenGL Fallback" /></a>
  <a href="https://adoptium.net/"><img src="https://img.shields.io/badge/Java-JDK%2025-blue.svg" alt="JDK 25" /></a>
  <a href="#requirements--installation--ความต้องการระบบและการติดตั้ง"><img src="https://img.shields.io/badge/Required%20Deps-ZERO%20Standalone-success.svg" alt="Zero Required Dependencies" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-All%20Rights%20Reserved-critical.svg" alt="License: All Rights Reserved" /></a>
</p>

---

## Overview / ภาพรวมม็อด v4.0

**Zoltraak: Cinematic Edition v4.0** (`zoltraak_cinematic`, `4.0.0-beta.1`) is a generational clean-room rewrite for **Minecraft Java Edition 26.4 ("Deep Freeze")**, **NeoForge 26.4**, **Mojang Renderpearl (Vulkan 1.2+ default with automatic OpenGL fallback)**, and **JDK 25** — inspired by *Sousou no Frieren* (*Frieren: Beyond Journey's End*) and *KonoSuba: God's Blessing on This Wonderful World!*.

### Zero Required Third-Party Dependencies (100% Standalone on Pure NeoForge 26.4)
- **Built-In Standalone Arcane Core (`arcane/**`)**: No Iron's Spells 'n Spellbooks required. Includes **3 Arcane Schools** (`ordinary_magic`, `black_hole`, `crimson_fire`), **10 Player Attributes**, **12 Spells across 5 Cast Modes**, persistent NeoForge `AttachmentType` Mana/Cooldown/Recast state, unified `DataComponent` Spell Scrolls, **Arcane Grimoire & Relic Inscription UI**, and `ArcaneSpellcasterMob` AI for bosses and clones.
- **Built-In Pure-Java Qual Boss Bedrock Keyframe Engine (`logic/geo/*`)**: No GeckoLib required. Parses `qual_boss.geo.json` (`1.12.0`: `27` bones, `94` integer-UV cubes, `256×256` box-UV) and `qual_boss.animation.json` (`1.8.0`: `6` combat clips) directly in zero-dependency Java 25 with `±45°`/`±30°` 3D head tracking and a full-bright emissive glowmask pass.
- **Curios-Optional Relics (`IRelicSlotProvider`)**: No Curios API required. All **5 Relics** equip directly inside the **4 built-in Relic Slots** (`Ring`, `Necklace`, `Charm`, `Extra`) in the Arcane Grimoire UI (or activate from Offhand/Hotbar) — and automatically integrate with **Curios `10.0+`** via zero-import soft reflection if installed.
- **Optional Soft-Depend Ecosystem**:
  - **Iris Shaders `1.12.5+`** (Vulkan Renderpearl `GpuTextureView` depth bridge via `IShaderPackBridge`)
  - **Sodium `0.9.4+`** (native Video Settings → Zoltraak Config API integration)
  - **Curios API `10.0+`** (optional dedicated accessory slots)
  - **Arcane Light Bridge `1.1.0+`** (optional Zero-GC GPU ABI v2.0 dynamic PBR lighting & 3D voxel shadows)

### Vulkan 1.2+ / Renderpearl Graphics Highlights (Zero Raw OpenGL)
- **32 Core GLSL `330+` SPIR-V Shaders (`64` `.vsh`/`.fsh`, `0` legacy `.json`) → 43 Immutable `RenderPipeline`s**: Precompiled via Mojang's **Shaderc → SPIR-V** pipeline (`128/128` dual-macro offline `glslc` passes) with native Reverse-Z (`CompareOp.GREATER_THAN_OR_EQUAL`), `#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` dual-backend parity across Vulkan (`[0, 1]`) and OpenGL fallback (`[-1, 1]`), and **9 Tier-2 `layout(push_constant)` shaders (`16B–112B <= 128B`)**.
- **6-Mip `RGBA16_FLOAT` HDR Gargantua & Zero-GL Post-Processing**: All `3` fullscreen post-processors (`GargantuaPostProcessor`, `ExplosionPostProcessor`, `ZoltraakImpactPostProcessor`) and `ZoltraakRenderPass` run 100% on `com.mojang.renderpearl` (`GpuDevice`, `CommandEncoder`, `RenderPass`, `MappableRingBuffer`, `Std140Builder`, `AutoCloseable` VRAM cleanup) with **0 raw OpenGL / `GlStateManager` calls**.
- **MC 26.4 Client Modernization**: Strict entity-free `RenderState` extraction/submission across all **11 `EntityRenderer`s** and **3 `BlockEntityRenderer`s**, **24** MC 26.4 Client Item Definitions (`assets/zoltraak_cinematic/items/*.json`) with data-driven `SelectItemModelProperty` switching all **12** 12-frame animated spell scrolls, **2** bespoke `32×32` spawn egg textures, `GuiGraphicsExtractor` 16-bit HUD/Tooltips/Grimoire/Config Studio, **SDL** `KeyMapping.Category` (`0` GLFW), **19** mono 44.1 kHz `.ogg` audio files (`25` sound events), and **398** EN/TH localization keys (`100%` parity).

---

## Feature Showcase / ฟีเจอร์หลัก

### 1. 12 Spells Across 3 Standalone Schools & 5 Cast Modes
| Spell ID | Display Name | School | Cast Mode | Highlights |
| :--- | :--- | :--- | :---: | :--- |
| `zoltraak` | **Zoltraak: Frieren Blast** | `ordinary_magic` | `INSTANT` | Ruler-straight analytic 3D volumetric ray-capsule beam (and crouch-charged Great Zoltraak variant) with Ice-Cyan / Periwinkle crystalline borders, 3 switchable 1st-person beam styles, 3D cel-shaded pyroclast impact, and Sakuga impact frame. |
| `convergent_zoltraak` | **Zoltraak: Convergent Blast** | `ordinary_magic` | `HOLD_RMB_CONVERGENT` | Lv.1 Legendary Hold-RMB / Click-LMB upgrade: hold RMB to manifest a persistent full anime-scale 3D magic circle and condense charge (`0.0s → 5.0s`), then LMB-fire repeatedly (`0.50s` shot cooldown) scaling beam thickness (`0.80×–4.85×`), damage (`1.0×–2.85×`), splash (`0.55×–1.35×`), and VFX (`0` mana spent if released without firing). |
| `corrupted_zoltraak` | **Corrupted Zoltraak: Qual** | `ordinary_magic` | `INSTANT` | Qual's forbidden light-devouring void beam (`#05030A` 3D Fresnel core + cold indigo sparks + Ice-Cyan sheath) with `1.5×` barrier shattering and Wither. |
| `corrupted_convergent_zoltraak` | **Corrupted Zoltraak: Convergent Abyss** | `ordinary_magic` | `HOLD_RMB_CONVERGENT` | Lv.1 Legendary Hold-RMB / Click-LMB Corrupted Zoltraak scaling Wither-inflicting, barrier-shattering void beams continuously to charge duration. |
| `zoltraak_barrage` | **Zoltraak: Rapid Barrage** | `ordinary_magic` | `CONTINUOUS` | Halo arc of 24 full-detail procedural SDF magic circles unleashing rapid homing light lances with over-shoulder camera glide. |
| `corrupted_barrage` | **Corrupted Zoltraak: Rapid Barrage** | `ordinary_magic` | `CONTINUOUS` | Corrupted reversed-border rapid barrage engineered to overwhelm barriers and inflict Wither. |
| `defense` | **Defensive Magic (防御魔法)** | `ordinary_magic` | `INSTANT` | Prismatic crystal glass hex shield (`61` cells) or **360° Geodesic Crystal Dome** (`492` cells / `1,470` edges) with elastic impact recoil, glass fractures, and 3D tumbling crystal shatter (`80B` push-constant shader). |
| `flight` | **Flight Magic (飛行魔法)** | `ordinary_magic` | `INSTANT` | Free 3D aerial flight with altitude/speed mana scaling, Winged Frieren Flight HUD, midair empty-mana Slow Falling safety, and banking camera roll. |
| `gargantua` | **Gargantua: Event Horizon** | `black_hole` | `LONG` | 4.0s incantation summoning a relativistic Kerr black hole rendered via a 4-pass **6-mip `RGBA16_FLOAT` HDR** pipeline (Adaptive Schwarzschild Geodesic, zero terrain/time mutation) ending in an Analytic Relativistic Hypernova with helical GRB jets. |
| `explosion` | **Explosion Magic** | `crimson_fire` | `LONG` | 5.5s Crimson Demon incantation channeling 8 stacked sky vortex rings before unleashing a 3D Heavens Pillar, `"Ma"` implosion, 3D pyroclast mushroom cloud, daytime Sky Eclipse, god rays, optional volcanic crater (`false` by default), and full mana drain. |
| `mirror_refraction` | **Mirror Refraction (鏡面反射)** | `ordinary_magic` | `INSTANT` | Deploys an angled crystal-water mirror (`16B` push-constant SDF) reflecting hostile projectiles & **Zoltraak beams** (`maxBounces = 2`, `1.25×` base multiplier) and parrying frontal melee strikes (`-45%` + knockback). |
| `mirror_clone` | **Mirror Clone (水鏡分身)** | `ordinary_magic` | `RECAST` | Built-in 2-stage **Recast Swap**: Cast 1 summons an allied water-mirror decoy casting sanitized copies of your spells (`0.45×` spell power); Cast 2 swaps positions with the clone, triggers a 5-block shatter burst, and grants **4.0s of Blindspot Stealth**. |

### 2. Two Signature Bosses & Colossal 1-Per-World Dungeon
- **Qual, Elder Sage of Corruption (`qual_boss`)**: Multi-phase aerial boss (`750` base HP + `350`/player) powered by the **Built-in Pure-Java Bedrock Keyframe Engine** (`27` bones, `94` cubes, `6` clips, `±45°`/`±30°` head tracking, emissive glowmask, 4-goal AI), awakened via the 5-second **`Qual's Sealing Stone`** ritual and framed by a compact `0.80x` 16-bit Boss Bar.
- **Spiegel, Water-Mirror Demon (`spiegel_core`, `frieren_echo`, `mirror_clone`)**: Asymmetric 3-entity boss encounter featuring the **Full Raymarched SDF v3 `spiegel_core_sdf`** (`112B` push constants, 5 states, Snell IOR `1.544` amethyst refraction, 3D seal rings, `1..4` clone shards, 8-octant shatter), Dual-Path vulnerability via the 3-phase **`Frieren Echo`** (`frieren_echo.png` slim skin) or Mana Detection Blindspot stealth strikes, SMP-clamped **`Mirror Clones`** (`32B` `mirror_clone` water-mirror sheen), 3-state repeatable **`Spiegel Mirror Pedestal`**, and Unified `0.80x` 16-bit Spiegel Boss Bar.
- **Ruins of the King's Tomb (`zoltraak_cinematic:ruins_of_the_kings_tomb`)**: Unique 1-per-world Overworld subterranean cathedral (`1,500–1,700` blocks from `(0, 0)`, O(1) MC 26.4 `UniqueRingPlacement` on `AbstractSpreadingStructurePlacement`, `117`-block vertical stack across Cliff Facade, B1 Catacomb Maze, B2 Abyssal Sanctuary, B3-A Basilica, B3-B Spiegel Rotunda, and B3-C Royal Treasury) sealed by the monumental `7×9` (`63`-block) **King's Vault Gate** (`KingsVaultDoorRenderer`) and tracked with the **King's Tomb Divining Mirror**.

### 3. 24 Items, Built-In Arcane Grimoire UI & Visual Studio (`139` Config Options)
- **Casting Implements & Scrolls**: `Frieren's Staff` (`4` spell slots + live cast-speed/mana-regen bonuses), `Grimoire of Ordinary Magic` (`10` slots), `Grimoire of the Elder Sage` (`12` slots), unified `Spell Scroll` (`zoltraak_cinematic:spell_scroll` switching all `12` 32×32 animated scroll strips data-driven via `SpellScrollSelectProperty`), plus `4` legacy-compatible bound scroll items.
- **5 Curios-Optional Relics**: `Ring of the Mirror Lotus`, `Mana Concealment Pendant`, `Qual's Core of Corruption`, `Chronos Time Watch` (Time Dilation bubble), and `First-Class Mage Privilege` (`+10%` Cast Speed, `+10%` CDR, `+100` Max Mana, `1.5s` defensive cooldown refund).
- **Catalysts, Dungeon & Boss Items**: `Arcane Mana Crystal`, `Singularity Shard`, `Horn of Corruption`, `Spiegel Crystal Shard`, `King's Tomb Divining Mirror`, `Qual's Sealing Stone`, `Spiegel Mirror Pedestal`, `Tomb Warded Stone`, `King's Vault Gate`, `Qual Spawn Egg`, and `Spiegel Spawn Egg` (with bespoke `32×32` textures).
- **UI, HUD & Tooltips**: Built-in **Arcane Grimoire & Relic Inscription Screen**, **6-Tab Live Visual Studio (`\`)**, **Sodium `0.9.4` Video Settings**, **5-Theme 16-Bit Pixel-Art Tooltip Frames**, **Standalone Arcane Mana/Cast/Recast HUD**, **Winged Frieren Flight HUD**, and **Convergent Crosshair Charge Gauge**.

---

## Quick Start & Controls / วิธีเริ่มต้นใช้งานและปุ่มลัด

### Default SDL Keybinds
| Key | Action | Notes |
| :---: | :--- | :--- |
| **`R`** | **Cast / Cancel Selected Spell** | Casts active spell from held Staff or Grimoire; press again during cast to cancel |
| **`C`** | **Cycle Selected Spell** | Tap `C` (or `Shift+C` reverse), or **Hold `C` + Mouse Scroll** to cycle rapidly |
| **`X`** | **Defensive Magic** | Single tap: directional hex shield • Double tap (`≤ 350ms`) or `Sneak+X`: **360° Geodesic Dome** |
| **`V`** | **Toggle Flight Magic** | Enables/disables 3D aerial Flight Magic |
| **`\`** | **Open Zoltraak Settings** | Opens the live 6-tab visual/audio configuration studio (see [`CONFIG_GUIDE.md`](CONFIG_GUIDE.md)) |
| **`Spacebar`** | **Skip Cutscene** | Immediately skips any active Great Zoltraak or Gargantua cutscene camera track |

### Casting, Inscribing Scrolls & Equipping Relics
1. **Open Arcane Grimoire UI**: Hold any Grimoire or `Frieren's Staff` and press **`Sneak + Right-Click`** (or plain **Right-Click** on an empty Grimoire).
2. **Inscribe / Extract Scrolls**: Drop any `Spell Scroll` into the Scroll Slot and click **Inscribe** (or hold a scroll in one hand + Grimoire/Staff in the other and **`Sneak + Right-Click`** to quick-inscribe!). Click spells in the right drawer to select them, or click **`×`** to extract unlocked spells back into scrolls.
3. **Equip the 5 Relics (Zero Curios Required)**: Place relics into the **4 built-in Relic Slots** (`R` Ring, `N` Necklace, `C` Charm, `E` Extra) inside the Arcane Grimoire UI — or carry them in your Offhand/Hotbar (if Curios `10.0+` is installed, Curios slots also work automatically).
4. **Cast Spells**: Press **Right-Click** or **`R`** while holding your Staff or Grimoire.
   - **Hold-RMB Convergent Zoltraak**: Select `Convergent Zoltraak` / `Corrupted Convergent Zoltraak`, **Hold Right-Click** to charge (`0.0s → 5.0s`), and **Click Left-Click** repeatedly (`0.50s` shot cooldown) to fire beams scaled to your charge.
   - **Recast Swap Mirror Clone**: Cast `Mirror Clone` once to summon your clone, then cast again while active to swap positions + shatter + gain `4.0s` Blindspot Stealth.
5. **Crafting Progression (`20` Recipes, Zero External Mod Ingredients)**: Craft `Arcane Mana Crystal`, `Grimoire of Ordinary Magic`, `Mana Concealment Pendant`, `Qual's Sealing Stone`, `Spiegel Mirror Pedestal`, `King's Tomb Divining Mirror`, `Frieren's Staff`, `Elder Sage Grimoire`, `Singularity Shard`, all `5` Relics, and all `8` craftable high-tier/upgrade `Spell Scrolls` directly at a vanilla Crafting Table (all `12` spell scrolls are also listed in the dedicated **Zoltraak: Cinematic Edition** Creative Tab).

### Operator & QA Commands
- `/gargantua`, `/singularity`, `/zoltraak gargantua`, `/zoltraak singularity` *(OP Lv.2)* — Summons a Gargantua black hole at your crosshair target.
- `/zoltraak selftest` *(OP Lv.4 / Console)* — Runs all **14** live-server integration test cases in an isolated force-loaded sky arena with full rollback and `[ZOLTRAAK-QA]` reporting.
- `/zoltraak stress [standard|raid] [maxP95Mspt]` *(OP Lv.4 / Console)* — Runs a 200-tick multi-entity combat stress benchmark reporting `avg`/`p50`/`p95`/`max` MSPT, heap delta, and `entities_after_cleanup`.

---

## Requirements & Installation / ความต้องการระบบและการติดตั้ง

| Requirement | Supported Version |
| :--- | :--- |
| **Minecraft** | `26.4` ("Deep Freeze") |
| **Mod Loader** | **NeoForge `26.4+`** (`26.4.0.34-beta` verified) |
| **Java Runtime** | **JDK 25** (Eclipse Temurin `25.0.5.1-LTS` verified) |
| **Graphics Backend** | **Vulkan 1.2+** (MC 26.4 default via Renderpearl) **or OpenGL Fallback** |
| **Required Third-Party Mods** | **NONE (0)** — 100% Standalone! |
| **Optional Companion Mods** | **Iris `1.12.5+`** (Vulkan shaderpacks), **Sodium `0.9.4+`** (Video Settings UI), **Curios `10.0+`**, **Arcane Light Bridge `1.1.0+`** |

### Installation
1. Install **Minecraft 26.4** with **NeoForge `26.4+`** on **Java 25**.
2. Drop `zoltraak_cinematic-neoforge-26.4-4.0.0-beta.1.jar` into your `.minecraft/mods/` folder (no other mods required).
3. Launch Minecraft 26.4!

---

## Building, Verifying, Deploying & Live Server QA

v4.0 uses a clean-room zero-pip Python 3 build & 6-Gate verification suite ([`build_v4.py`](build_v4.py)) with JDK 25, Vulkan SDK `glslc`, OW2 ASM `9.11`, and an automated headless Dedicated Server 26.4 QA runner ([`tools_v4/run_server_test_v4.py`](tools_v4/run_server_test_v4.py)).

### Prerequisites
- **Python 3.10+** (zero `pip` packages required)
- **JDK 25** (`JAVA25_HOME` or `--jdk25`)
- **Vulkan SDK `1.4+`** (`VULKAN_SDK` or `--glslc` pointing to `glslc.exe` for Gate 2 offline SPIR-V validation)
- Sync local MC 26.4 / NeoForge 26.4 / OW2 ASM `9.11` / optional Iris & Sodium compile-only JARs from your CurseForge installation into gitignored `libs_26_4/` and `tools_v4/asm/`:

```powershell
# 1. Sync compile-only 26.4 libraries & optional Iris/Sodium JARs (one-time)
python tools_v4/sync_libs_26_4.py

# 2. Clean build + ALL 6 Hard Gates (19/19 checks: JDK 25, 128-pass Dual-Macro SPIR-V, 43-Pipeline Sync, OW2 ASM 9.11 Bytecode/Zero-GL/Lifecycle/Dist-Leak, Assets/Lang/Data, 145 Pure-Java + 41 Python Unit Tests = 186 total)
python build_v4.py --clean --verify

# 3. Run fast Pure-Java (145 tests, 15 suites, 0 external JARs) & Python (41 tests) suites standalone
python build_v4.py --unit-test
python -m unittest discover -s tests_v4/python -v

# 4. Deploy verified JAR to CurseForge 26.4 client mods folder (defaults to F:\CurseForge\Instances\26.4\mods, replaces only stale zoltraak_cinematic-*.jar & verifies SHA-256)
python build_v4.py --deploy

# 5. Bootstrap & run LIVE headless Dedicated Server 26.4 QA (14/14 selftest + 200-tick MSPT stress, ZERO third-party mods)
python tools_v4/run_server_test_v4.py --server-dir build/server_26_4 --bootstrap-server --stress-preset standard
python tools_v4/run_server_test_v4.py --server-dir build/server_26_4 --stress-preset raid
# Or via build_v4.py wrapper:
python build_v4.py --live-server-qa
```

### Verified Phase 5 QA Snapshot (`4.0.0-beta.1`, Pure NeoForge `26.4.0.34-beta`, 0 Third-Party Mods)
- **6-Gate Build & Verifier (`build_v4.py --clean --verify`)**: **`19/19` checks PASS**, `246` Java 25 sources → `420` classes (major `<= 69`), `32/32` shaders (`128/128` Dual-Macro SPIR-V), `0` OW2 ASM `9.11` / GL / GLFW / GeckoLib / ISS / dist leaks, **`186/186` automated unit tests** (`145` Pure-Java across `15` suites + `41` Python).
- **Live Headless Dedicated Server 26.4 QA (`tools_v4/run_server_test_v4.py`)**: **`14/14` `/zoltraak selftest` PASS**, `0` fatal/datapack/Mixin/mod errors or warnings, `entities_after_cleanup = 0`:
  - **Standard Stress (200 ticks)**: `avg = 2.07 ms`, `p50 = 1.20 ms`, `p95 = 5.27 ms` (`<= 35.0 ms` budget), `max = 51.16 ms`, `heap_delta = +39.1 MB`, boot `1.611 s`.
  - **Raid Stress (200 ticks — 200 mobs, 2 Gargantuas, 2 Explosions, 4 Barriers, Qual + 24-bolt barrages)**: `avg = 6.94 ms`, `p50 = 3.92 ms`, `p95 = 18.34 ms` (`<= 35.0 ms` budget), `max = 66.05 ms`, `heap_delta = +158.1 MB`, boot `1.554 s`.

---

## Documentation / เอกสารประกอบในโปรเจกต์

- **[`ARCHITECTURE.md`](ARCHITECTURE.md)**: Complete v4.0 technical architecture, Standalone Arcane Core, Built-in Qual Bedrock Keyframe Engine, 32 SPIR-V Shaders / 43 Renderpearl Pipelines, 6-Mip HDR Gargantua, `IShaderPackBridge`, 6-Gate build/ASM verifier, and verified QA metrics.
- **[`CONFIG_GUIDE.md`](CONFIG_GUIDE.md)**: Complete handbook covering all `139` config options (`35` Client + `104` Common), SDL keybinds, presets, operator commands, Datapack tags, `13` Public Gameplay Events (`ZoltraakNeoForgeEvents`), and Vulkan/Iris FAQ.
- **[`CHANGELOG.md`](CHANGELOG.md)**: Release notes for `4.0.0-beta.1` and Phase 0–5 engineering milestones.
- **[`docs/VULKAN_CLIENT_QA_GUIDE.md`](docs/VULKAN_CLIENT_QA_GUIDE.md)**: Step-by-step Vulkan Validation Layer (`vkconfig`) and 3-Mode Client Visual Parity QA runbook (`Prefer Vulkan`, `Prefer OpenGL`, `Iris 1.12.5 + Sodium 0.9.4`).
- **[`docs/MC_26_4_BYTECODE_CONTRACTS.md`](docs/MC_26_4_BYTECODE_CONTRACTS.md)**: `javap`-verified MC 26.4 / NeoForge 26.4 / Renderpearl / Iris 1.12.5 / Sodium 0.9.4 bytecode contracts.
- **[`MIGRATION_BLUEPRINT.md`](MIGRATION_BLUEPRINT.md)**: Full v3.2.0 → v4.0 migration blueprint and Phase 0–5 completion tracker.
- **[`LICENSE`](LICENSE)** & **[`NOTICE.txt`](NOTICE.txt)**: Proprietary `All Rights Reserved` license, clean-room asset inventory, third-party notices, and Thai summary.

---

## License, Permissions & Credits / ลิขสิทธิ์และสิทธิ์การใช้งาน

**Zoltraak: Cinematic Edition** is published as **Source-Available** under **All Rights Reserved** — `Copyright (c) 2026 Aling7788565. All Rights Reserved.`

| Use Case | Permitted? | Details |
| :--- | :---: | :--- |
| **General Players (Full Gameplay)** | **YES (Free)** | Free, unrestricted access to all spells, bosses, dungeons, items, and shaders, plus servers, videos, and livestreams. |
| **Modpacks (Public / Private)** | **YES** | Unmodified official compiled mod JARs may be included in public or private Minecraft modpacks (CurseForge, Modrinth, etc.). |
| **Original Sound & Image Files** | **YES** | Original `.ogg` audio files (`12` synthesized files) and original `.png` textures (`textures/`, `logo.png`, excluding user-supplied `frieren_echo.png`) may be used, modified, and redistributed freely *(7 Pixabay-derived `.ogg` files remain under Pixabay Content License; see [`NOTICE.txt`](NOTICE.txt))*. |
| **Copying, Cloning, or Redistributing Code** | **NO** | Copying, imitating/cloning, decompiling for reuse, modifying, or redistributing any mod **code** (Java 25 source/bytecode, Mixins, Shaderc/SPIR-V GLSL shaders, built-in keyframe engine, build/QA scripts) — or re-uploading standalone copies of the mod JAR/code — is strictly prohibited. |

### สรุปสิทธิ์การใช้งาน (ภาษาไทย)
- **ผู้เล่นทั่วไป**: เข้าถึงฟีเจอร์และเนื้อหาในเกมได้เต็มรูปแบบ (ฟรี) รวมถึงเล่นบนเซิร์ฟเวอร์ ทำคลิปวิดีโอ หรือไลฟ์สตรีมได้
- **Modpack**: อนุญาตให้นำไฟล์ JAR ทางการที่ไม่ได้แก้ไขดัดแปลงไปรวมใน Modpack ทั้งแบบสาธารณะและส่วนตัวได้
- **ไฟล์เสียงและรูปภาพ**: อนุญาตให้นำไฟล์เสียงต้นฉบับ (`12` ไฟล์ `.ogg`) และไฟล์รูปภาพ/เท็กซ์เจอร์ต้นฉบับ (`.png`, `logo.png`) ไปใช้งาน ดัดแปลง หรือเผยแพร่ต่อได้ตามต้องการ
- **ข้อแม้เพียงประการเดียว (Code)**: ไม่อนุญาตให้คัดลอก code ลอกเลียน ถอดรหัสเพื่อนำโค้ดไปใช้ซ้ำ แก้ไขดัดแปลง หรือเผยแพร่ซ้ำซึ่ง code ของม็อด (Java 25, bytecode, Mixins, GLSL/SPIR-V Shaders, สคริปต์) และห้ามอัปโหลด/เผยแพร่ตัวม็อดหรือซอร์สโค้ดแบบเดี่ยวซ้ำโดยไม่ได้รับอนุญาตเป็นลายลักษณ์อักษร

### Fan Work Disclaimer & Ecosystem Acknowledgments
- **Ecosystem**: Minecraft `26.4` & Renderpearl (Mojang AB / Microsoft Corporation), [NeoForge](https://neoforged.net/), and optional soft-depend compatibility with [Iris Shaders](https://modrinth.com/mod/iris) (`1.12.5+`), [Sodium](https://modrinth.com/mod/sodium) (`0.9.4+`), [Curios](https://github.com/TheIllusiveC4/Curios) (`10.0+`), and Arcane Light Bridge (`1.1.0+`).
- **Non-Commercial Fan Work**: Inspired by *"Sousou no Frieren"* created by Kanehito Yamada and Tsukasa Abe, and *"KonoSuba: God's Blessing on This Wonderful World!"* created by Natsume Akatsuki and Kurone Mishima. Not an official product of Mojang AB, Microsoft Corporation, Shogakukan, Madhouse, Kadokawa Corporation, or Studio Deen.
