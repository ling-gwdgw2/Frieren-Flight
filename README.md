# Zoltraak: Cinematic Edition

<p align="center">
  <img src="logo.png" alt="Zoltraak: Cinematic Edition Logo" width="160" height="160" />
</p>

<p align="center">
  <strong>Cinematic Zoltraak (一般攻撃魔法 - ゾルトラーク), Defensive Magic, Flight, Explosion Magic &amp; Relativistic Black Hole Spells for Iron's Spells 'n Spellbooks</strong><br>
  <em>เวอร์ชัน 3.2.0 — รองรับทั้ง Minecraft NeoForge 1.21.1 และ Forge 1.20.1 พร้อมเอนจินเรนเดอร์และ GLSL 150 Shaders ในตัว 100%</em>
</p>

<p align="center">
  <a href="https://www.minecraft.net/"><img src="https://img.shields.io/badge/Minecraft-1.21.1%20%7C%201.20.1-brightgreen.svg" alt="Minecraft 1.21.1 | 1.20.1" /></a>
  <a href="https://neoforged.net/"><img src="https://img.shields.io/badge/NeoForge-21.1%2B-orange.svg" alt="NeoForge 21.1+" /></a>
  <a href="https://files.minecraftforge.net/"><img src="https://img.shields.io/badge/Forge-47%2B-blue.svg" alt="Forge 47+" /></a>
  <a href="https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks"><img src="https://img.shields.io/badge/Requires-Iron's%20Spells%20'n%20Spellbooks-6f42c1.svg" alt="Requires Iron's Spells 'n Spellbooks" /></a>
  <a href="https://modrinth.com/mod/iris"><img src="https://img.shields.io/badge/Compatible-Iris%20%2F%20Oculus%20%26%20Sodium-33c0ff.svg" alt="Iris / Oculus & Sodium Compatible" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-All%20Rights%20Reserved-red.svg" alt="License: All Rights Reserved" /></a>
</p>

---

## Overview / ภาพรวมม็อด

**Zoltraak: Cinematic Edition** (`zoltraak_cinematic`) is a non-commercial fan modification inspired by *Sousou no Frieren* (*Frieren: Beyond Journey's End*) and *KonoSuba: God's Blessing on This Wonderful World!*, built on top of **Iron's Spells 'n Spellbooks** for **NeoForge 1.21.1** and **Forge 1.20.1**.

In v3.2.0, all rendering, camera choreography, shaders, lighting, and audio run completely standalone without external particle-engine dependencies:
- **Procedural Vector Geometry (Blaze3D & JOML)**: Real-time dynamic ribbons, tapered cylinders, 6-layer Z-parallax procedural SDF magic circles, wide 24-circle barrage arrays, layered blast debris/embers, and Class-I Frequency-7 geodesic shields (`492` cells / `1,470` edges).
- **32 Original GLSL 150 Core Shaders (96 files)**: Studio MADHOUSE *Frieren* Ep. 3 **Analytic 3D Volumetric Ray-Capsule** surgical beams (12-triangle bounding boxes clipped flush to the magic circle plane with unified Ice-Cyan `#B7EBF9` / Periwinkle-Cobalt `#697BC1` / Cold Indigo-Violet `#8072D1` crystalline borders across both Pure-White Human and 2-pass Fresnel `#05030A` Void-Black Corrupted cores, plus 3 switchable 1st-person beam views: `STAFF_BEAM` / `WORLD_POV` / `OVER_SHOULDER`), 24 fps 4-stage motion choreography + Sakuga impact frame post-processor (`zoltraak_impact_frame`), 4-pass `GL_RGBA16F` relativistic black hole pipeline (`gargantua`, `gargantua_bloom_down`, `gargantua_bloom_up`, `gargantua_composite`), lensing previews, Adaptive Sphere-Traced flicker-free 3-band cel-shaded pyroclastic impacts & supersonic pressure domes + ground Mach collars (`zoltraak_pyroclast`, `zoltraak_blast_dome`, `zoltraak_impact`, `cinematic_plasma_plume`), stylized Explosion Magic pipelines (`explosion_dome`, `explosion_dust_wave`, `explosion_post`, `explosion_pyroclast`, `explosion_vortex_ring`), prismatic crystal hexagonal barriers, water-mirror clone sheen & octagonal refraction shaders (`mirror_clone`, `mirror_refraction`), **Full Raymarched SDF v3 Spiegel Core (`spiegel_core_sdf`)** (Two-Layer Depth-True Split Quad, tangent-space Gothic filigree relief, analytic Snell IOR `1.544` amethyst refraction + suspended inner heart, 3D seal rings, `1..4` clone satellite shards, exposed crimson cracks, and 8-octant shatter cleave), shockwaves, and unsealing rituals.
- **Universal `AFTER_LEVEL` Rendering, Iris/Oculus & Arcane Light Bridge ABI v2.0**: Universal deferred rendering prevents Vanilla water, ice, clouds, weather, and Fabulous! Graphics from occluding spells; automatic Iris/Oculus Dual-Pass Emissive Bridge (`ShaderCompatibility`, `ZoltraakRenderPass`), native Video Settings integration for **Sodium** (NeoForge 1.21.1) and **Embeddium** (Forge 1.20.1), and optional Zero-GC **Arcane Light Bridge (`1.1.0+`)** soft-depend streaming physically calibrated `POINT` / `CAPSULE` / `SPOT` / `RING` / `DISC` PBR lights, 3D voxel shadows, and water reflections directly to supported shaderpacks.
- **Signature 16-Bit Pixel-Art HUD, 5-Theme Tooltip Frames, 32×32 Animated Per-Spell Scrolls, 3D Remodels & Dark-Fantasy Spell Icons**: Includes bespoke zero-mixin compact `0.80x` (`182.4px` Vanilla-aligned) **16-bit pixel-art Boss Health Bars** for **Qual** (`228×28` atlas frame, curved bone horns, 4-phase Demon-Eye crown, animated Phase 4 void-plasma bar, delayed damage trail, and `75%/40%/20%` rim pips) and **Spiegel** (`spiegel_hud.png` **Unified Single Encounter Bar** intelligently merging **Frieren Echo** & **Spiegel Core** with an inline `5×7` crystal integrity badge, `2.2s` Blindspot Strike spotlight, and automatic `EXPOSED` countdown transition), a **Winged Frieren Flight Magic Status HUD (`176×26`)** (`textures/gui/zoltraak_hud.png`) + remastered `32×32` Frieren Wings Flight effect icon + a **16-bit Convergent Crosshair Charge Gauge** (`ZoltraakHudRenderer`), **5-theme 16-bit pixel-art tooltip frames** (`128×256` `ZoltraakTooltipRenderer` — Frieren Gold Crescent, Qual Bone Horns, Gargantua Black Hole Astrolabe, Crimson Demon Explosion, and **Spiegel Silver-Amethyst Water-Mirror**), clean-room **3D `java_block` remodels** for `frieren_staff` (`61` cubes), `qual_sealing_stone` (`49` cubes), and 3-state `spiegel_pedestal` + **Full Raymarched SDF v3 `spiegel_core_sdf`** (`SpiegelCoreRenderer`), cohesive hand-crafted `32×32` dark-fantasy spell icons (**12** icons), and **12** distinct `32×32` 12-frame animated spell scrolls (`ZoltraakScrollModelHandler`, zero mixins across NeoForge 1.21.1 & Forge 1.20.1) so players can distinguish every spell scroll in inventories, chests, and Scroll Forges at a glance without reading tooltips.
- **Keyframe Camera Rig & Custom Anime Audio Suite**: Smooth cutscene camera control (`CinematicRigController`) and **19** custom Mono 44.1 kHz `.ogg` sound assets covering Zoltraak, Gargantua, Explosion, Spiegel Boss, Mirror spells, and the Ruins of the King's Tomb Vault Gate (**25** sound events total: 18 custom `.ogg`-backed events + 7 Qual vanilla sound-event fallbacks), with full **English (`en_us`) & Thai (`th_th`)** localization (`347` keys) and 2-line RPG item tooltips (italic lore + clear usage hints).

---

## Key Features / ฟีเจอร์หลัก

### 1. Magic Schools & Spells (2 สายเวทเฉพาะ + สาย Fire, 12 คาถา)
| Spell ID | Display Name | School | Highlights |
| :--- | :--- | :--- | :--- |
| `zoltraak` | **Zoltraak: Frieren Blast** | `ordinary_magic` | Surgical ruler-straight 3D photonic beam (and colossal Great Zoltraak variant) with luminous Ice-Cyan & Royal Periwinkle-Cobalt crystalline border, Adaptive Sphere-Traced 3D cel-shaded pyroclast impact, supersonic pressure dome, and ground Mach vapor collar. |
| `convergent_zoltraak` | **Zoltraak: Convergent Blast** | `ordinary_magic` | Upgraded Lv.1 Legendary Hold-RMB / Click-LMB Zoltraak: hold Right-Click with a Staff or Spellbook to manifest a persistent full anime-scale 3D magic circle and condense charge up to `5.0s`, then Left-Click repeatedly (`0.5s` per-player shot cooldown, zero spellbook cooldown) to unleash beams scaled continuously in thickness (`0.80×–4.85×`), damage (`1.0×–2.85×`), hitbox (`1.20m–4.40m`), splash (`0.55×–1.35×`), and impact VFX (`1.2×–2.4×` mana per shot; releasing without firing costs `0` mana). |
| `corrupted_zoltraak` | **Corrupted Zoltraak: Qual** | `ordinary_magic` | Qual's forbidden light-devouring void beam (`#05030A` 3D Fresnel core + inner crackling cold indigo-violet sparks + outer luminous Ice-Cyan sheath) with armor-piercing damage, barrier shattering, abyssal cobalt-indigo 3D pyroclast impact, and Wither effect. |
| `corrupted_convergent_zoltraak` | **Corrupted Zoltraak: Convergent Abyss** | `ordinary_magic` | Upgraded Lv.1 Legendary Hold-RMB / Click-LMB Corrupted Zoltraak: hold Right-Click with a Staff or Spellbook to manifest a persistent full anime-scale abyssal circle and condense charge up to `5.0s`, then Left-Click repeatedly (`0.5s` per-player shot cooldown, zero spellbook cooldown) to fire Wither-inflicting, barrier-shattering void beams scaled to charge duration (`1.2×–2.4×` mana per shot). |
| `zoltraak_barrage` | **Zoltraak: Rapid Barrage** | `ordinary_magic` | Pop-In-On-Fire Halo Arc of full-detail procedural SDF circles unleashing compact `8.5m` Studio MADHOUSE light lances (zero-alloc batched `4–8` draw calls, `0.20s` fast decay, non-occluding spark Micro-Impacts, `55–85 Hz` impact micro-shake & smooth continuous `OVER_SHOULDER` camera glide). |
| `corrupted_barrage` | **Corrupted Zoltraak: Rapid Barrage** | `ordinary_magic` | Corrupted 2-Layer Reversed Border rapid barrage (`#05030A` Void Core + `#7463D5`/`#E0E7FF` inner sparks + `#ADECFC` outer Ice-Cyan sheath, `ELECTRIC_SPARK` micro-impacts) designed to pressure barriers and wither targets. |
| `defense` | **Defensive Magic (防御魔法)** | `ordinary_magic` | Deploys a *Frieren*-style prismatic crystal glass hex shield (`61` cells) or **360° Geodesic Crystal Dome** (`492` cells) with staggered hex-ripple assembly, elastic impact recoil, analytic glass fractures, and 3D tumbling crystal shard shatter, while still allowing offensive casting. |
| `flight` | **Flight Magic (飛行魔法)** | `ordinary_magic` | Free 3D aerial flight with dynamic mana consumption based on altitude and sprint speed, live 16-bit pixel-art Winged Frieren Flight Status HUD & `32×32` Flight icon, and camera turn-tilt. |
| `gargantua` | **Gargantua: Event Horizon** | `black_hole` | 4.0-second incantation summoning a supermassive black hole rendered with an **Adaptive Schwarzschild Geodesic** engine (zero grain, seamless edge-on parallax, fixed `8.0°` horizon-level tilt, 2-phase Keplerian flow), entity/projectile/item pull (zero terrain/time mutation), and an **Analytic Relativistic Hypernova** detonation with helical GRB polar jets. |
| `explosion` | **Explosion Magic** | `irons_spellbooks:fire` | 5.5-second Crimson Demon-style incantation channeling 8 stacked 4-archetype sky vortex circles before unleashing a 3D crossed Heavens Pillar, `"Ma"` Vacuum Implosion, Adaptive Sphere-Traced 3D mushroom cloud with sculpted 3D Wilson Mach condensation toroids, daytime Sky Eclipse & 2-beat Nakamura Sakuga impact frame, optional volcanic crater (`false` by default), full mana drain, and brief exhaustion. |
| `mirror_refraction` | **Mirror Refraction (鏡面反射)** | `ordinary_magic` | Deploys an angled water-mirror plane (`1.2s–2.0s`) that reflects hostile projectiles (4-tick/3-bolt Barrage grace window) and **Zoltraak beams** (`maxBounces = 2`) back at the caster with amplified damage (`1.25×` base), and parries frontal melee strikes (`-45%` + knockback). |
| `mirror_clone` | **Mirror Clone (水鏡分身)** | `ordinary_magic` | 2-stage summon + native ISS **Recast Swap**: Cast 1 conjures a player decoy casting sanitized copies of your spells (`0.45×` spell power); Cast 2 swaps your position with the clone, unleashes a 5-block shatter burst, and grants 4.0s of **Blindspot Stealth** for Spiegel Core stealth strikes. |

### 2. Boss Encounters & Awakening Rituals
- **Qual, Elder Sage of Corruption (`qual_boss`)**: Multi-phase aerial boss (`750` base HP + `350` HP per nearby player, Armor `18`, Toughness `6`) with an anime-faithful **94-cube / 27-bone sculpted GeckoLib 4 model** (`qual_boss.bbmodel` source rig), 16-bit `256×256` texture + restrained eye/palm glowmask, 6 fluid combat animations, and 4-tier combat AI (`QualCataclysmicGoal`, `QualAntiBarrierGoal` with anti-shield Shadow Blink, `QualCombatGoal`, `QualFollowPlayerGoal`).
- **Qual's Sealing Stone (`qual_sealing_stone`)**: Indestructible ritual monolith block that initiates a 5-second unsealing ceremony before awakening Qual.
- **Spiegel, Water-Mirror Demon (`spiegel_core`, `frieren_echo`, `mirror_clone`)**: Asymmetric 3-entity boss encounter featuring a **Full Raymarched SDF v3 `SpiegelCoreEntity`** (`30 HP`, `spiegel_core_sdf` Two-Layer Depth-True Split Quad with tangent-space filigree, Snell amethyst refraction, 3D seal rings, `1..4` clone shards, 8-octant shatter cleave, Iris Dual-Pass bloom scaled by `QUAL_GLOW`, ABI v2.0 `RING` shatter/seal lighting & dedicated `ServerBossEvent`), Dual-Path crystal vulnerability (defeat the 3-phase **`FrierenEchoEntity`** with Mana Detection Blindspot & Phase 3 *"Height of Magic"* telekinetic crush to expose the core for `30s`, or pierce the shield during Blindspot using `ManaConcealmentPendant` / `Mirror Clone` Swap Stealth), and SMP-clamped **`MirrorCloneEntity`** player mimics copying skins, armor, and sanitized Iron's Spells spellbooks rendered with the `mirror_clone` water-mirror GLSL shader.
- **Spiegel Mirror Pedestal (`spiegel_pedestal`)**: Bespoke 3-state 3D pedestal (`SEALED` / `ACTIVE` / `DORMANT`) with a 3.0-second water-mirror resonance ritual (`SpiegelPedestalRenderer`), SMP cooldown recharge via `Arcane Mana Crystal`, and `Spiegel Crystal Shard` drops.

### 3. Items, Curios, Relics & King's Tomb (`23` ไอเทม, `20` สูตรคราฟต์)
- **Staff & Spellbooks**: `Frieren's Staff` (`frieren_staff`), `Grimoire of Ordinary Magic` (`ordinary_grimoire`, 10 slots), `Grimoire of the Elder Sage` (`elder_sage_grimoire`, 12 slots)
- **Curios Relics**: `Ring of the Mirror Lotus` (`mirror_lotus_ring`), `Mana Concealment Pendant` (`mana_concealment_pendant`), `Qual's Core of Corruption` (`corruption_core`), `Chronos Time Watch` (`chronos_dilatation_watch` — activates a Time Dilation Field), `First-Class Mage Privilege` (`first_class_privilege` — Charm Curio with `+10%` Cast Speed, `+10%` CDR, `+100` Max Mana, and throttled `1.5s` defensive cooldown refund on `Defense Magic` & `Mirror Refraction`)
- **Focus Catalysts, Dungeon & Progression**: `Arcane Mana Crystal` (`arcane_mana_crystal`, Tier 1 Ordinary Magic Focus), `Singularity Shard` (`singularity_shard`, Tier 3 SMP-renewable Black Hole Focus), `Horn of Corruption` (`horn_of_corruption`), `Qual's Sealing Stone` (`qual_sealing_stone`), `Qual Spawn Egg` (`qual_spawn_egg`), `Spiegel Mirror Pedestal` (`spiegel_pedestal`), `Spiegel Crystal Shard` (`spiegel_shard`), `Spiegel Spawn Egg` (`spiegel_spawn_egg`), `King's Tomb Divining Mirror` (`kings_tomb_locator`), `King's Vault Gate` (`kings_vault_door`), `Tomb Warded Stone` (`tomb_warded_stone`)
- **Spiegel (Water-Mirror Demon) & Ruins of the King's Tomb**: Asymmetric 3-entity boss encounter (`spiegel_core`, `frieren_echo`, `mirror_clone`) inside the unique 1-per-world **Ruins of the King's Tomb** (`1,500–1,700` blocks from `(0, 0)`), featuring a **Full Raymarched SDF v3** crystal core (`spiegel_core_sdf`), Dual-Path vulnerability, SMP-clamped player Mirror Clones, a 3-state SMP-repeatable pedestal linked to the colossal `7×9` Royal Vault Gate, 3 water-mirror/crystal GLSL 150 shaders (`mirror_clone`, `mirror_refraction`, `spiegel_core_sdf`), Unified Compact `0.80x` 16-bit Spiegel Boss Bar, Tooltip Theme #5 (`SPIEGEL`), 8 custom synthesized Spiegel & Vault `.ogg` SFX, Tier 2.5 Mirror spells (`mirror_refraction`, `mirror_clone`), and the `First-Class Mage Privilege` charm relic.
- **Craftable Scrolls (Inscription Table Compatible)**: All 8 crafted scroll recipes (`convergent_zoltraak_scroll`, `corrupted_convergent_zoltraak_scroll`, `corrupted_zoltraak_scroll`, `corrupted_barrage_scroll`, `explosion_scroll`, `gargantua_scroll`, `mirror_refraction_scroll`, `mirror_clone_scroll`) output genuine `irons_spellbooks:scroll` stacks so they work natively with the **Inscription Table**, **Arcane Anvil**, and **Alchemist Cauldron** (legacy stacks auto-convert in your inventory while keeping spell level & count).

### 4. Visual Settings Studio, SMP Rules, S2C Config Sync & Public Gameplay Events API (`139` Options: `35` Client + `104` Common/Server)
- **In-Game Client Settings (Real-Time — `zoltraak_cinematic-client.toml`)**: Press `\` (**Backslash**, chosen to avoid colliding with Iris's default `K` key) or open **Mods → Zoltraak → Config** (or **Video Settings → Zoltraak** on **Sodium** / **Embeddium**) to tune first-person barrier/circle visibility (`CENTER_FADE` / `MINIMAL` / `EDGE_ONLY` / `FULL`), first-person Zoltraak beam framing (`STAFF_BEAM` / `WORLD_POV` / `OVER_SHOULDER`), per-spell glow brightness (`0%–200%`), Gargantua raymarch quality (`Low` to `Ultra`, 100% native full-res across all tiers), Explosion particle/flare counts, screen flashes, camera shake, cutscenes, and mod sound volume live without restarting.
- **SMP Server Balance, S2C Sync & Modpack Extensibility (`zoltraak_cinematic-common.toml`, Datapacks & `api/event/`)**: Configure spell damage/ranges/splash radii, `[server_rules]` (`pvpDamageMultiplier`, per-dimension active Ultimate caps, `disabledSpellDimensions` / `disabledUltimateDimensions` / `disabledFlightDimensions`, hotkey & raid drop toggles, and Gargantua vortex entity cap), `[spiegel]` boss/clone/pedestal/mirror-spell/privilege rules, `[kings_tomb]` dungeon & vault rules, optional block breaking (`beamBreakBlocks` & `explosionBreakBlocks` default to `false` and respect claim/spawn protection mods via `BreakEvent` & `ExplosionEvent.Detonate`), Flight mana scaling, Barrier durability, Qual boss stats, and relic bonuses — with **31 client-relevant values automatically synced to remote multiplayer clients** on join and live reload (Protocol `v2`). Modpack developers can further customize gameplay via **6 Datapack tags**, vanilla boss & dungeon loot tables (`entities/qual_boss.json`, `entities/spiegel_core.json`, `chests/kings_tomb_*.json`), and **13 native server events** under `com.frierenflight.zoltraakcinematic.api.event.*` for **Java Addons** and **KubeJS** (`NativeEvents` / `ForgeEvents`, using `event.setCanceled(true)`).
- **Need help with config options or modpack customization?** See **[`CONFIG_GUIDE.md`](CONFIG_GUIDE.md)** for all `139` options, visual/FPS presets, and FAQ, and **[`MODPACK_SERVER_GUIDE.md`](MODPACK_SERVER_GUIDE.md)** for the full modpack/server customization scope matrix, Iron's Spellbooks spell tuning, Datapacks/Worldgen/Recipes/Loot, KubeJS cookbook, and pre-launch QA benchmarks!

---

## Survival Progression / วิธีหาและคราฟต์สโครลในโหมด Survival

All spells integrate directly with **Iron's Spells 'n Spellbooks** progression (**Scroll Forge**, **Inscription Table**, and **Arcane Anvil**):

### Crafting Scrolls (3-Tier Progression)
| Tier / School | Spells | Acquisition Path | Ink / Loot Policy |
| :--- | :--- | :--- | :--- |
| **Tier 1 — Ordinary Magic** (`ordinary_magic`) | Defensive Magic, Flight, Zoltraak, Rapid Barrage | **Scroll Forge** using **`Arcane Mana Crystal`** *(crafted 2× from Arcane Essence, Amethyst & Arcane Ingot)* | Uncommon / Rare / Epic Ink • Lootable in dungeon chests |
| **Tier 2 — Forbidden Qual Magic** (`ordinary_magic`) | Corrupted Zoltraak, Corrupted Barrage | **Crafting Table** using Qual drops (`Horn of Corruption`) + `Arcane Mana Crystal` + Epic Ink | **Not lootable / gated off Scroll Forge** |
| **Tier 2.5 — Water-Mirror Spiegel & Convergent Upgrades** (`ordinary_magic`) | Mirror Refraction, Mirror Clone, **Convergent Zoltraak**, **Corrupted Convergent Zoltraak** | **Crafting Table** using Spiegel drops (`Spiegel Crystal Shard`) + `Arcane Mana Crystal` (+ `Horn of Corruption` for Corrupted Convergent) + Scroll + Epic/Legendary Ink | **Not lootable / gated off Scroll Forge** |
| **Tier 3 — Black Hole** (`black_hole`) | Gargantua: Event Horizon | **Scroll Forge** using **`Singularity Shard`** *(SMP-renewable: Nether Star, Dragonskin, Horn of Corruption, Echo Shards, Ender Runes)* or craft `Scroll of Black Hole` | Legendary Ink • **Not lootable** |
| **Tier 3 — Fire Ultimate** (`irons_spellbooks:fire`) | Explosion Magic | **Crafting Table** (`Scroll of Explosion Magic`: Fire Runes, Legendary Ink, Cinder Essence, Nether Star, Paper) | **Not lootable / gated off Scroll Forge** |

### Obtaining & Equipping Spells in Survival
1. **Tier 1 (Mid-Game / Human Era)**: Craft **`Arcane Mana Crystal`**, forge foundational Ordinary Magic scrolls at the **Scroll Forge**, and craft `Grimoire of Ordinary Magic` & `Mana Concealment Pendant` before crafting **Qual's Sealing Stone**.
2. **Tier 2 (Post-Qual Boss)**: Defeat **Qual, Elder Sage of Corruption** for `Horn of Corruption` & `Qual's Core of Corruption` to craft `Corrupted Zoltraak`/`Corrupted Barrage` scrolls, **Frieren's Staff** (uses `Artificer Cane`), **Grimoire of the Elder Sage**, and **Ring of the Mirror Lotus** (uses `Mithril Ingot` — no `Silver Ring` RNG).
3. **Tier 2.5 (Spiegel Water-Mirror Trial)**: Craft **`Spiegel Mirror Pedestal`**, awaken & shatter **Spiegel** (`SpiegelCoreEntity` + `FrierenEchoEntity`) to harvest **`Spiegel Crystal Shards`**, and craft `Mirror Refraction`, `Mirror Clone`, and the **`First-Class Mage Privilege`** Charm Curio *(recharge dormant pedestals with `Arcane Mana Crystal` after cooldown)*.
4. **Tier 3 (Endgame Ultimate, SMP-Renewable)**: Forge **`Singularity Shard`** (replaces single-world `Dragon Egg`) to unlock `Scroll of Black Hole` (or Scroll Forge `Gargantua`), `Chronos Time Watch`, and craft `Scroll of Explosion Magic`.
5. **Inscribe & Upgrade**: Place scrolls into the **Inscription Table** to keep them permanently in a spellbook, and upgrade compatible levels (`1..10`) at the **Arcane Anvil** with matching Ink.

> **สรุปสั้นๆ สำหรับโหมด Survival (4 ขั้น)**: **ขั้น 1 (Mid-Game)** คราฟต์ **`Arcane Mana Crystal`** ใช้เป็น Focus ที่ Scroll Forge ทำเวทพื้นฐาน (`Defense`, `Flight`, `Zoltraak`, `Rapid Barrage` — ยังสุ่มเจอกล่องดันเจี้ยนได้) และสร้าง `Ordinary Grimoire` / `Mana Concealment Pendant` • **ขั้น 2 (หลังปราบบอส Qual)** ใช้ `Horn`/`Core of Corruption` คราฟต์คัมภีร์ `Corrupted*`, `Frieren's Staff`, `Elder Sage Grimoire` และ `Mirror Lotus Ring` • **ขั้น 2.5 (บททดสอบชปีเกล)** สร้าง `Spiegel Mirror Pedestal` โค่นชปีเกลเก็บ `Spiegel Crystal Shard` มาคราฟต์ `Mirror Refraction`, `Mirror Clone` และตรา `First-Class Mage Privilege` • **ขั้น 3 (Endgame)** คราฟต์ **`Singularity Shard`** (แทน `Dragon Egg` ฟองเดียวบน SMP) เพื่อทำ `Gargantua` / `Chronos Watch` และคราฟต์ `Scroll of Explosion Magic` บนโต๊ะคราฟต์ (เวทต้องห้าม เวทกระจก และ Ultimate ทั้ง 6 เวทไม่สุ่มตกในกล่องดันเจี้ยน)

---

## Controls & Commands / ปุ่มลัดและคำสั่ง

### Default Keybindings
| Key | Action | Notes |
| :---: | :--- | :--- |
| **`X`** | **Defensive Magic: 360° Dome** | Single press instantly deploys the 360° Geodesic Crystal Dome (no double-tap or front-shield flash) |
| **`Z`** | **Defensive Magic: Front Shield** | Single press instantly deploys the directional hexagonal shield in front (pressing `X` within 1s still converts cleanly to 360° Dome) |
| **`V`** | **Toggle Flight Magic** | Activates or deactivates 3D Flight Magic (requires `flight` in your equipped spellbook) |
| **`\`** | **Open Zoltraak Settings** | Opens the live visual/audio configuration studio (see [`CONFIG_GUIDE.md`](CONFIG_GUIDE.md)) |
| **`Spacebar`** | **Skip Cutscene** | Immediately skips any active Great Zoltraak or Gargantua camera cutscene |

### Operator Commands
- `/singularity` or `/zoltraak singularity` *(OP Lv.2)* — Summons a Gargantua black hole at your crosshair target.
- `/gargantua` or `/zoltraak gargantua` *(OP Lv.2)* — Summons a Gargantua black hole at your crosshair target.
- `/zoltraak selftest` *(OP Lv.4 / Console)* — Runs the **13-case** live-server integration test suite in an isolated 7×7 force-loaded sky arena (refuses if real players or blocks are present) with full config/block/entity/drop rollback and `[ZOLTRAAK-QA]` structured reporting.
- `/zoltraak stress [standard|raid] [maxP95Mspt]` *(OP Lv.4 / Console)* — Runs a 200-tick multi-entity combat load benchmark (`standard`: 80 high-HP mobs + Gargantua + Explosion + Barrier; `raid`: 200 high-HP mobs + 2× Gargantuas + 2× Explosions + 4× Barriers + Qual Boss + 24-bolt Barrage volleys) reporting `avg`/`p50`/`p95`/`max` MSPT, heap delta, and post-cleanup leak counts.

---

## Requirements & Installation / ความต้องการระบบและการติดตั้ง

### Supported Targets
| Platform | Minecraft | Mod Loader | Output Artifact |
| :--- | :---: | :---: | :--- |
| **NeoForge** | `1.21.1` | NeoForge `21.1+` | `zoltraak_cinematic-neoforge-1.21.1-3.2.0.jar` |
| **Forge** | `1.20.1` | Forge `47+` | `zoltraak_cinematic-forge-1.20.1-3.2.0.jar` |

### Dependencies
- **Required**:
  - [Iron's Spells 'n Spellbooks](https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks)
  - [GeckoLib](https://www.curseforge.com/minecraft/mc-mods/geckolib) *(required on both NeoForge 1.21.1 and Forge 1.20.1 for Qual Boss geometry & animations and `SpiegelCoreEntity` `GeoEntity` v3.x server compatibility; `SpiegelCoreRenderer` renders via procedural Full Raymarched SDF v3)*
  - [Curios API](https://www.curseforge.com/minecraft/mc-mods/curios) *(for Curio ring, necklace, charm, and spellbook slots)*
- **Optional / Supported**:
  - **Iris** / **Oculus** Shaders
  - **Arcane Light Bridge (`1.1.0+`)** *(optional companion mod — automatically enables native HDR PBR terrain lighting, 3D voxel shadows, and water/glass reflections across all spells via GPU ABI v2.0 with Zero-GC direct streaming and automatic fallback when absent)*
  - **Sodium** (native config integration on NeoForge 1.21.1) & **Embeddium** (native config integration on Forge 1.20.1)

### Installation Steps
1. Install Minecraft **1.21.1 (NeoForge)** or **1.20.1 (Forge)** along with the required dependencies above.
2. Place the matching `zoltraak_cinematic-*.jar` file into your `.minecraft/mods` directory.
3. Launch the game.

---

## Building from Source / วิธีการคอมไพล์จากซอร์สโค้ด

This repository uses a unified Python multi-loader build script ([`build_multiloader.py`](build_multiloader.py)) instead of Gradle.

### Prerequisites
- **Python 3**
- **JDK 21** (`javac`, `jar`, `java` on `PATH` or via `JAVA_HOME`) — Forge 1.20.1 bytecode is compiled with `-source 17 -target 17` and remapped to SRG via `tiny-remapper`
- Local dependency JARs placed in `libs/` (NeoForge 1.21.1) and `libs_forge/` (Forge 1.20.1), plus `tiny-remapper` / `asm` / `mapping-io` JARs and `mappings-srg.tiny` in `tools/remapper/` *(ignored in `.gitignore` to comply with Mojang EULA & mapping license terms)*

### Build & Verify
```bash
# Clean staging directory, build both NeoForge 1.21.1 and Forge 1.20.1 JARs, and run full verification + unit tests
python build_multiloader.py --clean --target all --verify

# Build a single loader and verify it
python build_multiloader.py --target neoforge --verify
python build_multiloader.py --target forge --verify

# Run the full verification suite standalone on existing JARs (ASM bytecode/Mixin links, shaders, config parity, Python + Java unit tests)
python build_multiloader.py --test

# Run fast Python (38) + Pure-Java (117) unit tests without rebuilding Forge
python build_multiloader.py --unit-test
python build_multiloader.py --python-tests

# Automated live Dedicated Server QA & MSPT stress runner (NeoForge 1.21.1 or Forge 1.20.1, zero external pip deps)
python tools/run_server_test.py --loader neoforge --server-dir "path/to/neoforge-1.21.1-server" --stress standard
python tools/run_server_test.py --loader forge --server-dir "path/to/forge-1.20.1-server" --stress raid

# Regenerate clean-room Qual & Spiegel GeckoLib/3D/SFX assets, 12x 32x32 spell icons & animated scrolls, 5-theme tooltip atlas, 16-bit Qual & Spiegel HUD/Boss Bar atlases + Flight icon & run 2D/3D QA
python tools/generate_qual_assets.py
python tools/generate_spiegel_assets.py
python tools/generate_spiegel_sfx.py
python tools/generate_spell_icons.py
python tools/generate_spell_scrolls.py
python tools/generate_tooltip_frames.py
python tools/generate_hud_assets.py
python tools/pixel_art_kit.py inspect "src/main/resources/assets/zoltraak_cinematic/textures/gui/spell_icons" --category spell_icon -v
python tools/model3d_kit.py validate "src/main/resources/assets/zoltraak_cinematic/models/item/frieren_staff.json"
```

Optional cleanup or deployment to local test instance folders:
```bash
# Remove temporary build/ staging and intermediate outputs
python build_multiloader.py --clean

python build_multiloader.py --target neoforge --deploy --deploy-dir "path/to/instance/mods"
# Or configure ZOLTRAAK_NEOFORGE_DEPLOY_DIRS / ZOLTRAAK_FORGE_DEPLOY_DIRS environment variables
```

---

## Documentation / เอกสารประกอบในโปรเจกต์

- **[`CONFIG_GUIDE.md`](CONFIG_GUIDE.md)**: Complete player & general config guide explaining all `139` options (`client.toml` + `common.toml`), recommended visual/FPS/SMP presets, and FAQ.
- **[`MODPACK_SERVER_GUIDE.md`](MODPACK_SERVER_GUIDE.md)**: Dedicated modpack developer & dedicated server handbook covering the customization scope matrix, NeoForge `1.21.1` vs Forge `1.20.1` packaging rules, Iron's Spellbooks per-spell tuning, all Datapack tags/loot/recipes/worldgen overrides, the `13` Native Server Events API + KubeJS cookbook, pre-launch QA benchmarking, licensing boundaries, and full registry ID appendix.
- **[`CHANGELOG.md`](CHANGELOG.md)**: Release history and detailed patch notes (v3.2.0, v3.1.0, v3.0.0, v2.0.3, v2.0.2, v2.0.1 & v2.0.0).
- **[`ARCHITECTURE.md`](ARCHITECTURE.md)**: Technical architecture, rendering pipeline, dual-loader staging, verification/testing suite, and entity/shader diagrams.
- **[`LICENSE`](LICENSE)**: Full proprietary license terms (`All Rights Reserved`) with explicit permissions and Thai summary.
- **[`NOTICE.txt`](NOTICE.txt)**: Clean-room originality statement, asset/shader/audio inventory, third-party exceptions, and fan work disclaimer.

---

## License, Permissions & Credits / ลิขสิทธิ์และสิทธิ์การใช้งาน

**Zoltraak: Cinematic Edition** is published as **Source-Available** under **All Rights Reserved** — Copyright (c) 2026 **Aling7788565**.

| Use Case | Permitted? | Details |
| :--- | :---: | :--- |
| **General Players (Full Gameplay)** | **YES (Free)** | Free, unrestricted access to all in-game features, spells, bosses, items, and shaders, plus servers, videos, and livestreams. |
| **Modpacks (Public / Private)** | **YES** | Unmodified official compiled mod JARs may be included in public or private Minecraft modpacks (CurseForge, Modrinth, etc.). |
| **Original Sound & Image Files** | **YES** | Original `.ogg` audio files (`sounds/`) and original `.png` textures (`textures/`, `logo.png`) may be used, modified, and redistributed freely as desired. |
| **Copying, Cloning, or Redistributing Code** | **NO** | Copying, imitating/cloning, decompiling for reuse, modifying, or redistributing any mod **code** (Java source/bytecode, Mixins, GLSL 150 shaders, build/tooling scripts) — or re-uploading standalone copies of the mod JAR/code — is strictly prohibited. |

### สรุปสิทธิ์การใช้งาน (ภาษาไทย)
- **ผู้เล่นทั่วไป**: เข้าถึงฟีเจอร์และเนื้อหาในเกมได้เต็มรูปแบบ (ฟรี) รวมถึงเล่นบนเซิร์ฟเวอร์ ทำคลิปวิดีโอ หรือไลฟ์สตรีมได้
- **Modpack**: อนุญาตให้นำไฟล์ JAR ทางการที่ไม่ได้แก้ไขดัดแปลงไปรวมใน Modpack ทั้งแบบสาธารณะและส่วนตัวได้
- **ไฟล์เสียงและรูปภาพ**: อนุญาตให้นำไฟล์เสียง (`.ogg`) และไฟล์รูปภาพ/เท็กซ์เจอร์ต้นฉบับ (`.png`, `logo.png`) ของม็อดไปใช้งาน ดัดแปลง หรือเผยแพร่ต่อได้ตามต้องการ
- **ข้อแม้เพียงประการเดียว (Code)**: ไม่อนุญาตให้คัดลอก code ลอกเลียน ถอดรหัสเพื่อนำโค้ดไปใช้ซ้ำ แก้ไขดัดแปลง หรือเผยแพร่ซ้ำซึ่ง code ของม็อด (Java, bytecode, Mixins, GLSL Shaders, สคริปต์) และห้ามอัปโหลด/เผยแพร่ตัวม็อดหรือซอร์สโค้ดแบบเดี่ยวซ้ำโดยไม่ได้รับอนุญาตเป็นลายลักษณ์อักษร

### Third-Party Exceptions & Acknowledgments
- **Ecosystem**: [Iron's Spells 'n Spellbooks](https://github.com/iron431/Irons-Spells-n-Spellbooks) by Iron431, [NeoForge](https://neoforged.net/), [Minecraft Forge](https://files.minecraftforge.net/), [GeckoLib](https://github.com/bernie-g/geckolib), [Curios](https://github.com/TheIllusiveC4/Curios), [Sodium](https://modrinth.com/mod/sodium), and [Iris](https://modrinth.com/mod/iris) / Oculus.
- **Fan Work Disclaimer**: Non-commercial fan modification inspired by *"Sousou no Frieren"* created by Kanehito Yamada and Tsukasa Abe, and *"KonoSuba: God's Blessing on This Wonderful World!"* (*Kono Subarashii Sekai ni Shukufuku wo!*) created by Natsume Akatsuki and Kurone Mishima. Not an official product of Mojang AB, Microsoft Corporation, Shogakukan, Madhouse, Kadokawa Corporation, or Studio Deen.
