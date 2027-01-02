<!-- Copyright (c) 2026 Aling7788565. All Rights Reserved. -->
# Zoltraak: Cinematic Edition v4.0 — Configuration Guide

> **Version:** `4.0.0-beta.1` • **Platform:** Minecraft `26.4` ("Deep Freeze") / NeoForge `26.4+` (Vulkan 1.2+ Renderpearl & OpenGL Fallback, JDK 25) • **Dependencies:** Zero Required Third-Party Mods • **Total Options:** `139` (`35` Client + `104` Common/Server)
>
> A complete player, server-admin, and modpack developer handbook covering every configuration option, Standalone Arcane Core controls, operator commands, ready-to-use presets, Datapack tags, the 13 Public Gameplay Events API (`ZoltraakNeoForgeEvents`), and Vulkan / OpenGL / Iris `1.12.5` troubleshooting.

---

## 1. Quick Start: Understanding the Two Config Files

Settings are split into **two TOML files** inside `.minecraft/config/` (or `<server>/config/` on dedicated servers) so every player can tune visuals and audio locally without altering server gameplay balance:

| Config File | What It Controls | How to Edit | Takes Effect |
| :--- | :--- | :--- | :--- |
| **`zoltraak_cinematic-client.toml`**<br>*(35 options — Per-Player Visuals & Audio)* | Spell glow, Gargantua HDR raymarch quality, first-person barrier/circle/beam views, cutscenes, camera shake, flashes, Explosion charge particles, mod audio volume | Press **`\` (Backslash)** in-game, open **Mods → Zoltraak → Config**, or open **Video Settings → Zoltraak** when **Sodium `0.9.4+`** is installed | **Instantly in real time** (no restart required; affects only your client) |
| **`zoltraak_cinematic-common.toml`**<br>*(104 options — Gameplay & Server Balance)* | Spell damage, ranges, charge timing, Hold-RMB Convergent scaling & mana curves, blast radii, PvP multiplier, per-dimension spell/ultimate/flight blacklists, active Ultimate caps, optional block breaking & penetration depth, Flight mana scaling, Barrier HP, Qual & Spiegel boss/clone/relic stats, Ruins of the King's Tomb & Vault Gate rules, staff/watch bonuses | Edit `config/zoltraak_cinematic-common.toml` with any text editor | **Live-reloaded & auto-synced (`31` client-relevant fields, Protocol `v4`)** to remote SMP clients on login and file save *(swap held slot once to refresh Frieren's Staff modifiers)* |

> **Tip:** All `5` keybinds use Minecraft 26.4's **SDL** `KeyMapping` system under **Options → Controls → Key Binds → Zoltraak: Cinematic Edition**. If `\` is inconvenient on your keyboard layout, rebind **Open Zoltraak Settings** there or use **Video Settings → Zoltraak** with Sodium `0.9.4+`.

---

## 2. Standalone Arcane Core Controls & Keybinds (Zero External Magic Mods Required)

In v4.0, **Zoltraak: Cinematic Edition** ships with its own **Standalone Arcane Core** — you do **not** need Iron's Spells 'n Spellbooks, GeckoLib, or Curios API installed.

### Default SDL Keybinds (`zoltraak_cinematic:keybinds`)
| Key | Action | Behavior |
| :---: | :--- | :--- |
| **`R`** | **Cast / Cancel Selected Spell** | Casts the currently selected spell from your held Staff or Grimoire (press again while channeling/casting to cancel). |
| **`C`** | **Cycle Selected Spell** | Tap `C` to advance to the next inscribed spell (`Shift + C` cycles backward), or **Hold `C` + Mouse Wheel Scroll** to cycle rapidly while holding a Staff or Grimoire. |
| **`X`** | **Defensive Magic** | Single tap: directional prismatic hex shield • Double tap (`≤ 350ms`) or `Sneak + X`: **360° Geodesic Crystal Dome**. Scans your held/equipped Grimoire (and main inventory when `allowInventorySpellbookHotkeys = true`). |
| **`V`** | **Toggle Flight Magic** | Toggles 3D aerial Flight Magic on/off (requires `flight` inscribed in a carried Grimoire/Staff). |
| **`\`** | **Open Zoltraak Settings** | Opens the live **6-Tab Visual & Audio Configuration Studio** (`ZoltraakConfigScreen`). |
| **`Spacebar`** | **Skip Cutscene** | Immediately skips any active third-person Great Zoltraak or Gargantua cutscene camera track. |

### Casting, Grimoire Inscription & Curios-Optional Relics
- **Cast from Staff / Grimoire**: Hold `Frieren's Staff`, `Grimoire of Ordinary Magic` (`10` slots), or `Grimoire of the Elder Sage` (`12` slots) and press **Right-Click** or **`R`**.
- **Open Built-in Arcane Grimoire & Relic UI**: **`Sneak + Right-Click`** while holding any Grimoire or `Frieren's Staff` (or plain **Right-Click** on an empty Grimoire). Inside you can:
  - Place any `zoltraak_cinematic:spell_scroll` into the **Scroll Input Slot** and click **Inscribe** to learn it permanently.
  - Click any inscribed spell in the right drawer to select it, or click **`×`** to extract unlocked spells back into scrolls.
  - Equip the **5 Relics** into the **4 built-in Relic Slots** (`R` Ring, `N` Necklace, `C` Charm, `E` Extra) — works with **zero external mods**! *(Relics also activate from your Offhand/Hotbar, or from Curios slots automatically if Curios `10.0+` is installed.)*
- **Quick-Inscribe Shortcut**: Hold a `Spell Scroll` in one hand and a Grimoire/Staff in the other, then **`Sneak + Right-Click`** to inscribe immediately without opening the UI.
- **Hold-RMB / Click-LMB Convergent Zoltraak**: Select `Convergent Zoltraak` or `Corrupted Convergent Zoltraak`, **Hold Right-Click** to manifest the persistent 3D magic circle and condense charge (`0.0s → 5.0s`), and **Click Left-Click** repeatedly (`0.50s` shot cooldown) to discharge beams scaled to your current charge. Releasing Right-Click without firing costs `0` mana.
- **Mirror Clone 2-Stage Recast Swap**: Cast `Mirror Clone` once to summon your allied water-mirror decoy; cast it a second time while active to swap positions, unleash a 5-block shatter burst, and gain **4.0s of Blindspot Stealth**.

---

## 3. Recommended Presets

### Preset A — Maximum FPS / Low-End GPU (Vulkan or OpenGL Fallback)
- **In-Game (`\` → Shaders & Explosion tabs):**
  - `blackHoleQuality` = `"LOW"` *(56 adaptive geodesic steps at native full resolution — biggest FPS boost with zero grain)*
  - `diskSize` = `14.0` *(smaller accretion disk pixel footprint)*
  - `lightBending` = `false` *(disables fullscreen gravitational lensing distortion)*
  - `worldGlow` = `"OFF"` *(disables screen-space terrain & water lighting pass)*
  - Reduce Explosion charge particles: `goldSparkCount = 40`, `fourPointStarCount = 16`, `parabolaStreamCount = 16`, `crossRayCount = 2`, `suctionLineCount = 8`

### Preset B — Eye Comfort / Anti-Motion Sickness / Clear Crosshair
- **In-Game (`\` → Barrier, Camera & Shaders tabs):**
  - `barrierView` = `"EDGE_ONLY"`, `barrierOpacity` = `0.20` *(keeps crosshair 100% clear)*
  - `circleView` = `"EDGE_ONLY"`, `circleOpacity` = `0.25`
  - `screenFlash` = `false`
  - `cameraShake` = `false`
  - `cutsceneCamera` = `false` *(you can also press **Spacebar** to skip any single cutscene)*
  - `flightTilt` = `false`
  - `colorFringe` = `false`

### Preset C — Iris `1.12.5+` Vulkan Shaderpack Users
- **In-Game (`\` → Shaders & Glow tabs):**
  - Keep `worldGlow` = `"SHADERS_ONLY"` *(default — automatically cooperates with `IrisRenderpearlBridge` via Renderpearl `GpuTextureView`; if **Arcane Light Bridge `1.1.0+`** is installed, dynamic PBR terrain/water lighting automatically routes through GPU ABI v2.0 with zero double-brightening)*.
  - If your shaderpack has aggressive bloom, open the **Glow** tab and lower individual spell sliders to `50%–75%` (`0.50`–`0.75`).
  - Set `blackHoleQuality` = `"MEDIUM"` (`81` steps) or `"LOW"` (`56` steps) alongside heavy Vulkan shaderpacks.

### Preset D — Safe SMP / Anti-Griefing Server
- **Built-in Safe Defaults:** Out of the box, **Gargantua never pulls/breaks terrain blocks and never mutates world time**, and both `beamBreakBlocks` and `explosionBreakBlocks` default to **`false`**. Recommended SMP config in `config/zoltraak_cinematic-common.toml`:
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
  ```

### Preset E — Relaxed / Casual Flight
- **In `config/zoltraak_cinematic-common.toml`:**
  ```toml
  [flight]
    baseManaPerSec = 15.0
    scaleCostWithMotion = false
    autoFlyInAir = false
  ```

---

## 4. Client Config Reference (`zoltraak_cinematic-client.toml` — 35 Options)

All `35` client keys are editable live via **`\`** (`ZoltraakConfigScreen`, 6 tabs), **Mods → Zoltraak → Config**, or **Video Settings → Zoltraak** (with **Sodium `0.9.4+`**).

### 4.1 `[visuals]` — First-Person Views, Camera & Screen FX (11 Options)
*(In-game tabs: **Barrier** and **Camera**)*

| TOML Key | Default | Range / Values | Description |
| :--- | :---: | :---: | :--- |
| `barrierView` | `"CENTER_FADE"` | `CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL` | Controls how your own **Defense Barrier** renders in first-person (other players always see the full shield). |
| `barrierOpacity` | `0.35` | `0.0` – `1.0` | First-person barrier opacity (`0.0` = visible only when struck, `1.0` = full opacity). |
| `circleView` | `"CENTER_FADE"` | `CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL` | Controls how your own **Zoltraak magic circle** renders in first-person to keep aiming unobstructed. |
| `circleOpacity` | `0.45` | `0.0` – `1.0` | First-person magic circle opacity. |
| `firstPersonBeamStyle` | `"STAFF_BEAM"` | `STAFF_BEAM`, `WORLD_POV`, `OVER_SHOULDER` | Controls first-person **Zoltraak / Corrupted Zoltraak** framing:<br>• `STAFF_BEAM` *(Default)*: Fires from your right-hand staff with true constant-radius 3D perspective toward your crosshair<br>• `WORLD_POV`: Exact world-space circle & full-scale beam ahead of you with near-mouth sightline clarity<br>• `OVER_SHOULDER`: Smooth over-shoulder glide revealing your character, circle, and beam while preserving your FOV |
| `screenFlash` | `true` | `true` / `false` | Enables brief bright screen flashes on Zoltraak discharges and huge blasts. |
| `flashStrength` | `1.0` | `0.0` – `1.0` | Screen flash brightness multiplier (`0.0` = off, `1.0` = full). |
| `cameraShake` | `true` | `true` / `false` | Enables recoil kick and harmonic camera shake on beams, barrages, and explosions. |
| `shakeStrength` | `1.0` | `0.0` – `3.0` | Camera shake strength multiplier (`1.0` = normal, `3.0` = strong). |
| `flightTilt` | `true` | `true` / `false` | Adds subtle aerodynamic camera roll when turning during Flight Magic. |
| `cutsceneCamera` | `true` | `true` / `false` | Plays choreographed camera orbit/zoom cutscenes during Great Zoltraak and Gargantua *(press **Spacebar** anytime to skip)*. |

#### First-Person View Modes (`barrierView` & `circleView`)
| Mode | Visual Behavior | Best For |
| :--- | :--- | :--- |
| **`CENTER_FADE`** *(Default)* | Smoothly fades around the crosshair while keeping outer runes/hexes vivid | Balanced style & visibility |
| **`MINIMAL`** | Subtle low-profile lattice/ring that flashes brighter on impact | Light visual feedback |
| **`EDGE_ONLY`** | Outer border/frame only; crosshair center is 100% clear | PvP & boss fights |
| **`FULL`** | Full opacity and full rune/hex pattern | Screenshots & cinematics |

*(Legacy values `"LIGHT"` and `"PERIMETER"` are normalized automatically to `"MINIMAL"` and `"EDGE_ONLY"`.)*

### 4.2 `[shaders]` — Renderpearl Shader Quality & Optical Effects (6 Options)
*(In-game tab: **Shaders**)*

| TOML Key | Default | Range / Values | GPU Impact | Description |
| :--- | :---: | :---: | :---: | :--- |
| `blackHoleQuality` | `"MEDIUM"` | `LOW`, `MEDIUM`, `HIGH`, `ULTRA` | **Very High** | Gargantua Pass 1 Adaptive Schwarzschild Geodesic integration steps at 100% native resolution (`LOW`: `56`, `MEDIUM`: `81`, `HIGH`: `96`, `ULTRA`: `116`). |
| `diskSize` | `22.0` | `8.0` – `40.0` | **High** | Outer radius of Gargantua's glowing accretion disk (in gravitational radii $r_g$). |
| `lensFlares` | `true` | `true` / `false` | Low | Adds horizontal anamorphic lens flare streaks across bright beam cores and black hole highlights. |
| `lightBending` | `true` | `true` / `false` | Medium | Enables gravitational lensing warping background terrain and sky around Gargantua. |
| `colorFringe` | `true` | `true` / `false` | Very Low | Adds subtle RGB chromatic aberration at screen edges during major blasts. |
| `worldGlow` | `"SHADERS_ONLY"` | `SHADERS_ONLY`, `ALWAYS`, `OFF` | Medium | Controls spell glow lighting on terrain & water (routes automatically to native PBR/voxel shadows when **Arcane Light Bridge** is installed, or built-in Renderpearl screen-space lighting otherwise):<br>• `SHADERS_ONLY`: Active only when an Iris shaderpack is enabled<br>• `ALWAYS`: Always active in Vanilla Vulkan & OpenGL<br>• `OFF`: Disabled for maximum FPS |

### 4.3 `[audio]` — Sound Settings (1 Option)
*(In-game tab: **Audio**)*

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `modSoundVolume` | `1.0` | `0.0` – `2.0` | Master volume multiplier for all Zoltraak spells, beams, bosses, and black hole audio (`0.0` = muted, `1.0` = 100%, `2.0` = 200%). |

### 4.4 `[glow]` — Per-Spell Glow Brightness (7 Options)
*(In-game tab: **Glow** — `0.0` = `0%` off, `1.0` = `100%` normal, `2.0` = `200%` HDR overbright)*

| TOML Key | Default | Range | Affects |
| :--- | :---: | :---: | :--- |
| `zoltraak` | `1.0` | `0.0` – `2.0` | Standard Zoltraak, Corrupted Zoltraak, and Convergent Zoltraak beams & charging circles |
| `greatZoltraak` | `1.0` | `0.0` – `2.0` | Crouch-charged Great Zoltraak large beams |
| `barrage` | `1.0` | `0.0` – `2.0` | 24-circle barrage arrays and rapid bolts |
| `barrier` | `1.0` | `0.0` – `2.0` | Defense Barrier seams, impact sparks, and Mirror Refraction panes *(shield silhouette remains faintly visible at `0%`)* |
| `gargantua` | `1.0` | `0.0` – `2.0` | Gargantua accretion disk, core glow, and pre-cast aiming reticle |
| `qual` | `1.0` | `0.0` – `2.0` | Qual boss dark mana wisps, Cataclysmic vortex, Sealing Stone ritual, Spiegel Core SDF v3 crystal/aura/lighting, Spiegel Pedestal ritual, and Mirror Clone/Refraction world lights |
| `explosion` | `1.0` | `0.0` – `2.0` | Explosion Magic sky vortex rings, strike beam, and blast dome |

### 4.5 `[explosion]` — Explosion Magic Charge Particles & Visual Scale (10 Options)
*(In-game tab: **Explosion** — purely visual; never alters server blast damage or crater size)*

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `goldSparkCount` | `160` | `20` – `320` | Rising golden spark dots orbiting the caster while chanting. |
| `fourPointStarCount` | `64` | `8` – `160` | 4-point stars spiraling around the caster while chanting. |
| `parabolaStreamCount` | `64` | `8` – `160` | Sparks/stars arcing upward into the sky vortex funnel. |
| `crossRayCount` | `6` | `0` – `12` | Intersecting golden cross-ray axes through the staff ring (`0` = off; each axis draws 2 rays). |
| `suctionLineCount` | `28` | `0` – `60` | Inward suction energy trails pulled into the staff ring during charge. |
| `skyFlareStrength` | `1.35` | `0.0` – `2.5` | Horizontal lens flare intensity across sky vortex rings (`0.0` = off). |
| `particleScale` | `1.15` | `0.5` – `2.0` | Size multiplier for Explosion charging particles and flares. |
| `skyRingHeight` | `1.0` | `0.5` – `2.5` | Vertical altitude multiplier for the 8 stacked sky magic rings. |
| `skyRingScale` | `1.0` | `0.4` – `2.5` | Horizontal radius multiplier for the 8 stacked sky magic rings. |
| `blastDomeScale` | `1.0` | `0.6` – `2.0` | Visual scale multiplier for the fireball dome, shockwaves, and dust plumes. |

---

## 5. Common / Server Config Reference (`zoltraak_cinematic-common.toml` — 104 Options)

Located at `config/zoltraak_cinematic-common.toml`. On multiplayer servers, **`31` client-relevant fields** are automatically synced via S2C `ServerConfigSyncPayload` (Protocol `v4`) on player join and live TOML reload so tooltips, cast previews, and client predictions always match the server.

> **Time Units:** `20 ticks = 1 second` (e.g., `100 ticks = 5.0s`, `240 ticks = 12.0s`, `1200 ticks = 60.0s`).

### 5.1 `[gargantua]` — Gargantua Black Hole (8 Options)
*(Pulls mobs, players, projectiles, and dropped items only — never pulls/breaks blocks and never mutates world time.)*

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `pullRadius` | `100.0` | `10.0` – `300.0` | Gravity pull radius in blocks *(S2C synced)*. |
| `pullStrength` | `0.12` | `0.01` – `2.0` | Inward gravitational pull acceleration applied to nearby targets. |
| `tidalDamage` | `0.08` | `0.01` – `1.0` | Tidal damage per `0.4s` near the event horizon (fraction of target Max HP; `0.08` = 8%). |
| `blastDamage` | `800.0` | `10.0` – `10000.0` | Base damage of the final Supernova collapse detonation *(S2C synced)*. |
| `blastRadius` | `32.0` | `5.0` – `200.0` | Final explosion radius in blocks. |
| `castRange` | `56.0` | `16.0` – `128.0` | Crosshair aiming range in blocks when casting Gargantua or running `/gargantua` *(S2C synced)*. |
| `lifetimeTicks` | `1200` | `200` – `2400` | Total lifetime of a summoned Gargantua in ticks (`1200` = `60.0s`). |
| `maxTidalDamageCap` | `200.0` | `10.0` – `10000.0` | Maximum tidal damage per `0.4s` tick near the accretion disk. |

### 5.2 `[flight]` — Flight Magic (10 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `baseManaPerSec` | `30.0` | `5.0` – `200.0` | Base mana cost per second at Flight level 1 *(S2C synced)*. |
| `manaSavePerLevel` | `3.0` | `0.0` – `10.0` | Mana saved per second for each extra spell level *(S2C synced)*. |
| `scaleCostWithMotion` | `true` | `true` / `false` | Increases mana drain when flying fast or high above ground (speed and altitude bonuses combine additively). |
| `speedCostPower` | `1.8` | `1.0` – `3.0` | Curve exponent for extra mana drain at high flying speed. |
| `maxSpeedScale` | `3.0` | `1.0` – `20.0` | Maximum speed multiplier cap. |
| `heightCostPower` | `1.7` | `1.0` – `3.0` | Curve exponent for extra mana drain when flying high above ground. |
| `maxHeightScale` | `4.0` | `1.0` – `30.0` | Maximum altitude multiplier cap. |
| `emptyManaSafeTicks` | `70` | `0` – `200` | Slow Falling ticks granted if mana runs out midair (`70` = `3.5s`; `0` = disabled). |
| `autoFlyInAir` | `true` | `true` / `false` | Automatically engages flight in midair while Flight is active *(ignored when mounted, Elytra-gliding, swimming, or climbing)* *(S2C synced)*. |
| `showFlightHud` | `true` | `true` / `false` | Shows the live 16-bit Winged Frieren Flight Magic Status HUD. |

### 5.3 `[beams]` — Zoltraak, Convergent & Great Zoltraak Beams (19 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `beamRange` | `128.0` | `16.0` – `256.0` | Max range in blocks for standard and Corrupted Zoltraak *(S2C synced)*. |
| `greatBeamRange` | `192.0` | `32.0` – `512.0` | Max range in blocks for crouch-charged Great Zoltraak *(S2C synced)*. |
| `beamChargeTicks` | `18` | `8` – `30` | Pre-fire charge telegraph duration in ticks before Standard/Corrupted Zoltraak fires (`18` = `0.90s`). |
| `beamDamageScale` | `1.0` | `0.1` – `10.0` | Global damage multiplier for all Zoltraak beams *(S2C synced)*. |
| `beamSplashRadius` | `12.0` | `0.0` – `32.0` | Splash damage radius in blocks when Standard/Corrupted Zoltraak strikes an obstacle *(S2C synced)*. |
| `greatBeamSplashRadius` | `21.0` | `0.0` – `48.0` | Splash damage radius in blocks when Great Zoltraak strikes an obstacle *(S2C synced)*. |
| `corruptedBarrierMultiplier` | `1.5` | `1.0` – `5.0` | Barrier absorption multiplier for Corrupted Zoltraak beams and Corrupted Barrage bolts. |
| `breakShieldOnHit` | `true` | `true` / `false` | Disables blocking targets' vanilla shields on beam hit. |
| `blackWitherTicks` | `120` | `0` – `600` | Wither duration in ticks applied by Corrupted Zoltraak (`120` = `6.0s`). |
| `protectAllies` | `true` | `true` / `false` | Prevents beams and AoEs from hitting teammates, allies, or tamed pets. |
| `beamBreakBlocks` | `false` | `true` / `false` | Allows beams to drill blocks when `mobGriefing` and claim protection allow *(default `false`)*. |
| `beamBreakRadius` | `1.25` | `0.5` – `4.0` | Tunnel carving radius in blocks for standard beams (Great Zoltraak scales by `1.85×`). |
| `beamBreakDepth` | `2` | `1` – `8` | Max solid blocks a standard beam can penetrate when `beamBreakBlocks = true` (Great Zoltraak multiplies by `2×`). |
| `convergentMaxChargeTicks` | `100` | `20` – `200` | Max Hold-RMB charge duration in ticks for Convergent Zoltraak (`100` = `5.0s`) *(S2C synced)*. |
| `convergentMinFireIntervalTicks` | `10` | `2` – `40` | Per-player rapid-fire shot cooldown in ticks between Left-Click shots (`10` = `0.50s`) *(S2C synced)*. |
| `convergentBaseManaMultiplier` | `1.2` | `1.0` – `3.0` | Base mana cost multiplier at `0%` charge *(S2C synced)*. |
| `convergentFullChargeManaMultiplier` | `2.4` | `1.0` – `6.0` | Full-charge (`5.0s`) mana cost multiplier *(S2C synced)*. |
| `convergentMaxDamageMultiplier` | `2.85` | `1.0` – `6.0` | Maximum damage multiplier at full `5.0s` charge *(S2C synced)*. |
| `convergentMaxSplashMultiplier` | `1.35` | `0.55` – `4.0` | Maximum splash radius multiplier at full `5.0s` charge relative to `beamSplashRadius` *(S2C synced)*. |

### 5.4 `[barrage]` — 24-Circle Rapid Barrage (7 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `homingStrength` | `0.34` | `0.0` – `1.0` | Steering turn strength toward locked targets *(S2C synced)*. |
| `projectileSpeed` | `3.12` | `0.5` – `6.0` | Flight speed of barrage bolts in blocks per tick. |
| `lifeTicks` | `60` | `20` – `200` | Max bolt lifetime in ticks (`60` = `3.0s`) *(S2C synced)*. |
| `fireIntervalTicks` | `14` | `4` – `30` | Ticks per full 24-circle sequential rapid-fire sweep *(S2C synced)*. |
| `damageScale` | `1.0` | `0.1` – `5.0` | Global damage multiplier for barrage bolts *(S2C synced)*. |
| `splashRadius` | `1.2` | `0.0` – `4.0` | Splash damage radius in blocks around bolt impact. |
| `maxRange` | `64.0` | `16.0` – `128.0` | Maximum travel range in blocks for barrage bolts *(S2C synced)*. |

### 5.5 `[barrier]` — Defensive Magic Barrier (4 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `hpScale` | `1.0` | `0.1` – `10.0` | Health multiplier for directional hex shields and 360° geodesic domes *(S2C synced)*. |
| `durationTicks` | `240` | `60` – `1200` | Base barrier duration in ticks (`240` = `12.0s`) *(S2C synced)*. |
| `blockArrows` | `true` | `true` / `false` | Deflects arrows, tridents, and standard physical projectiles. |
| `blockMagic` | `true` | `true` / `false` | Blocks incoming hostile magic projectiles and Zoltraak beams. |

### 5.6 `[qual_boss]` — Qual, Elder Sage of Corruption (9 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `baseHealth` | `750.0` | `200.0` – `10000.0` | Qual's solo base max health. |
| `healthPerPlayer` | `350.0` | `0.0` – `2000.0` | Bonus max health added for each nearby challenger. |
| `armor` | `18.0` | `0.0` – `100.0` | Qual's base armor. |
| `armorToughness` | `6.0` | `0.0` – `50.0` | Qual's base armor toughness. |
| `damageScale` | `1.0` | `0.1` – `5.0` | Global damage multiplier for Qual boss attacks. |
| `restMinTicks` | `200` | `60` – `400` | Minimum pause ticks after Qual finishes barrage (`200` = `10s`). |
| `restMaxTicks` | `240` | `80` – `600` | Maximum pause ticks after Qual finishes barrage (`240` = `12s`). |
| `resetDistance` | `96.0` | `32.0` – `256.0` | Distance in blocks before Qual resets/despawns back into the sealing stone. |
| `cataclysmicCooldownTicks` | `400` | `100` – `2400` | Cooldown in ticks between Phase 4 Cataclysmic Barrage casts (`400` = `20.0s`). |

### 5.7 `[items]` — Staves & Relics (5 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `staffCastSpeedBonus` | `0.10` | `0.0` – `1.0` | Cast speed bonus granted by **Frieren's Staff** (`0.10` = +10%) *(S2C synced)*. |
| `staffManaRegenBonus` | `0.15` | `0.0` – `2.0` | Mana regen multiplier bonus granted by **Frieren's Staff** (`0.15` = +15%) *(S2C synced)*. |
| `watchRadius` | `16.0` | `4.0` – `64.0` | Bubble radius in blocks for **Chronos Time Watch**. |
| `watchDurationTicks` | `200` | `20` – `400` | Slow-time duration in ticks (`200` = `10.0s`; bosses get reduced duration/amplifier). |
| `watchCooldownSec` | `60` | `10` – `600` | Cooldown in seconds for **Chronos Time Watch**. |

### 5.8 `[explosion_magic]` — Explosion Magic (12 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `explosionDamageScale` | `1.0` | `0.1` – `5.0` | Damage multiplier for Explosion Magic detonation *(S2C synced)*. |
| `explosionRadius` | `22.0` | `8.0` – `48.0` | Maximum blast damage and crater radius in blocks *(S2C synced)*. |
| `explosionBreakBlocks` | `false` | `true` / `false` | Carves a custom parabolic volcanic crater when `mobGriefing` and claim protection allow *(default `false`)*. |
| `explosionCraterDepth` | `6.0` | `1.0` – `16.0` | Maximum crater depth in blocks at the epicenter. |
| `explosionVolcanicCrater` | `true` | `true` / `false` | Scorches the carved crater with molten magma fissures, basalt, blackstone, and deepslate. |
| `explosionCraterFire` | `true` | `true` / `false` | Ignites scattered surface flames across the scorched crater. |
| `explosionDrainMana` | `true` | `true` / `false` | Drains all remaining mana to `0` on cast in non-Creative modes. |
| `explosionExhaustionEnabled` | `true` | `true` / `false` | Applies brief post-cast exhaustion debuffs in non-Creative modes. |
| `explosionExhaustionTicks` | `100` | `20` – `400` | Duration in ticks of post-cast exhaustion (`100` = `5.0s`). |
| `explosionCastTimeTicks` | `110` | `40` – `240` | Chanting/cast time in ticks before release (`110` = `5.5s`) *(S2C synced)*. |
| `explosionAnimationScale` | `1.0` | `0.5` – `2.5` | Duration multiplier for launch, sky strike, and aftermath VFX. |
| `explosionCastRange` | `72.0` | `16.0` – `160.0` | Maximum aiming range in blocks for Explosion target selection *(S2C synced)*. |

### 5.9 `[server_rules]` — SMP Server Balance, Caps & Dimension Rules (9 Options)

| TOML Key | Default | Range / Type | Description |
| :--- | :---: | :---: | :--- |
| `pvpDamageMultiplier` | `1.0` | `0.0` – `5.0` | Global damage multiplier when any Zoltraak spell damages another player in PvP (`0.0` disables PvP spell damage). |
| `maxActiveGargantuasPerLevel` | `2` | `0` – `16` | Max simultaneous Gargantua singularities allowed per dimension (`0` = unlimited). |
| `maxActiveExplosionsPerLevel` | `3` | `0` – `16` | Max simultaneous Explosion Magic entities allowed per dimension (`0` = unlimited). |
| `disabledSpellDimensions` | `[]` | `List<String>` | Dimension IDs (e.g., `["minecraft:the_end"]`) where non-Creative players cannot cast Zoltraak spells. |
| `disabledUltimateDimensions` | `[]` | `List<String>` | Dimension IDs where non-Creative players cannot cast Gargantua or Explosion Magic. |
| `disabledFlightDimensions` | `[]` | `List<String>` | Dimension IDs where non-Creative players cannot enable or sustain Flight Magic. |
| `allowInventorySpellbookHotkeys` | `true` | `true` / `false` | Allows `X` (Defense) and `V` (Flight) hotkeys to scan Grimoires in main inventory. |
| `qualRaidBonusDrops` | `true` | `true` / `false` | Grants extra Horn of Corruption / Corruption Core / Spiegel Shard drops on multi-player boss defeats. |
| `gargantuaMaxEntitiesPerTick` | `128` | `16` – `1024` | Max entities pulled per tick by a single Gargantua vortex (prioritizes Players > Living/Bosses > Projectiles > Items when capped). |

### 5.10 `[spiegel]` — Spiegel (Water-Mirror Demon), Frieren Echo, Mirror Spells & Privilege Relic (17 Options)

| TOML Key | Default | Range / Type | Description |
| :--- | :---: | :---: | :--- |
| `spiegelEnabled` | `true` | `true` / `false` | Master switch for the Spiegel Mirror Pedestal awakening ritual and Water-Mirror Demon encounter. |
| `spiegelCoreHealth` | `30.0` | `10.0` – `500.0` | Base max HP of the fragile `SpiegelCoreEntity` crystal core. |
| `spiegelExposedSeconds` | `30` | `5` – `120` | Seconds the crystal shield remains shattered after defeating `FrierenEchoEntity`. |
| `spiegelBlindspotStrikeEnabled` | `true` | `true` / `false` | Allows stealth players (`ManaConcealmentPendant` or Mirror Clone Swap Stealth) to strike Spiegel Core during Frieren Echo's Mana Detection Blindspot. |
| `spiegelBlindspotMaxDamage` | `10.0` | `2.0` – `100.0` | Max damage Spiegel Core can take during a single Blindspot window. |
| `frierenEchoBaseHealth` | `260.0` | `80.0` – `2000.0` | Solo base max HP of `FrierenEchoEntity`. |
| `frierenEchoHealthPerPlayer` | `90.0` | `0.0` – `500.0` | Additional `FrierenEchoEntity` max HP per extra nearby challenger. |
| `frierenEchoDamageScale` | `1.0` | `0.25` – `3.0` | Spell power and telekinetic crush damage multiplier for `FrierenEchoEntity`. |
| `mirrorCloneMaxHealthCap` | `180.0` | `50.0` – `1000.0` | SMP safety ceiling on copied `MirrorCloneEntity` max HP. |
| `mirrorCloneMaxPerCore` | `3` | `0` – `8` | Max simultaneous player `MirrorCloneEntity` instances maintained by one Spiegel Core. |
| `maxActiveSpiegelCoresPerLevel` | `2` | `0` – `16` | Max simultaneous Spiegel encounters allowed per dimension. |
| `spiegelPedestalResetSeconds` | `300` | `0` – `7200` | SMP cooldown in seconds before a `DORMANT` Spiegel Pedestal can be recharged with an `Arcane Mana Crystal`. |
| `mirrorCloneBlacklistedSpells` | `[]` | `List<String>` | Additional spell IDs blocked from being copied by Mirror Clones. |
| `mirrorRefractionReflectMultiplier` | `1.25` | `0.5` – `2.5` | Base damage multiplier when **Mirror Refraction** reflects projectiles or Zoltraak beams *(S2C synced)*. |
| `maxActivePlayerMirrorClonesPerLevel` | `6` | `0` – `32` | Max simultaneous player-summoned Mirror Clones allowed per dimension. |
| `mirrorCloneSummonDamageScale` | `0.45` | `0.10` – `1.50` | Spell power multiplier for player-summoned Mirror Clones. |
| `firstClassPrivilegeCooldownRefundTicks` | `30` | `0` – `200` | Ticks refunded from active `Defense Magic` & `Mirror Refraction` cooldowns (`30` = `1.5s`; `0` disables passive). |

### 5.11 `[kings_tomb]` — Ruins of the King's Tomb & Royal Vault Gate (4 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `allowBreakVaultWalls` | `false` | `true` / `false` | Allows Survival players to mine `Tomb Warded Stone` enclosing the Royal Treasury (`false` by default). |
| `relockVaultOnPedestalReset` | `false` | `true` / `false` | Recharging a dungeon-bound Spiegel Pedestal closes and relocks its linked `7×9` Bronze Vault Gate. |
| `minSpawnDistanceBlocks` | `1500` | `256` – `8000` | Informational default minimum distance in blocks from `(0, 0)` for King's Tomb placement (controlled at world creation via structure set JSON). |
| `maxSpawnDistanceBlocks` | `1700` | `512` – `12000` | Informational default maximum distance in blocks from `(0, 0)` for King's Tomb placement. |

---

## 6. Operator & Server QA Commands

| Command | Permission | Description |
| :--- | :---: | :--- |
| `/gargantua` or `/singularity` | Gamemaster (OP Lv.2) | Summons a Gargantua black hole at your crosshair target (respecting `castRange` and `lifetimeTicks`). |
| `/zoltraak gargantua` / `/zoltraak singularity` | Gamemaster (OP Lv.2) | Namespaced alias for `/gargantua`. |
| `/zoltraak selftest` | Owner (OP Lv.4 / Console) | Executes the **14-case** live Dedicated Server integration suite in an isolated 7×7 force-loaded sky arena with automatic block/entity/config rollback and `[ZOLTRAAK-QA]` log markers. |
| `/zoltraak stress [standard\|raid] [maxP95Mspt]` | Owner (OP Lv.4 / Console) | Runs a 200-tick multi-entity combat load benchmark reporting `avg`/`p50`/`p95`/`max` MSPT, heap delta, and `entities_after_cleanup`. |

---

## 7. Modpack & Datapack Customization (Tags, Loot Tables & Public Events API)

All Datapack paths follow Minecraft 26.4 / NeoForge 26.4 singular registry folder conventions (`tags/block`, `tags/entity_type`, `tags/item`, `damage_type`, `loot_table`, `recipe`, `worldgen/structure`):

| Datapack Resource | Purpose |
| :--- | :--- |
| `#zoltraak_cinematic:beam_unbreakable` *(Block Tag)* | Blocks Zoltraak beams can never carve even when `beamBreakBlocks = true`. |
| `#zoltraak_cinematic:explosion_unbreakable` *(Block Tag)* | Blocks Explosion craters can never carve or scorch even when `explosionBreakBlocks = true`. |
| `#zoltraak_cinematic:gargantua_immune` *(Entity Type Tag)* | Entities immune to Gargantua pull, tidal shear, and collapse blast. |
| `#zoltraak_cinematic:spell_target_blacklist` *(Entity Type Tag)* | Entities untargetable by Zoltraak beams, Barrage, Gargantua, Explosion, and Chronos Watch. |
| `#zoltraak_cinematic:time_dilation_immune` *(Entity Type Tag)* | Entities immune to Chronos Time Watch Slowness & Mining Fatigue. |
| `#zoltraak_cinematic:time_dilation_boss` *(Entity Type Tag)* | Entities classified as bosses for reduced Chronos Time Watch duration/amplifier. |
| `#zoltraak_cinematic:relics` & `#zoltraak_cinematic:*_focus` *(Item Tags)* | Custom item tags for Standalone Relics and the 3 Arcane School focus catalysts (`ordinary_magic_focus`, `black_hole_focus`, `crimson_fire_focus`). |
| `data/zoltraak_cinematic/damage_type/*.json` | 5 custom DamageTypes (`zoltraak`, `corrupted_zoltraak`, `gargantua`, `explosion`, `mirror_magic`). |
| `data/zoltraak_cinematic/loot_table/entities/{qual_boss,spiegel_core}.json` | Boss base loot tables (`chests/kings_tomb_{antechamber,treasury}.json` for dungeon chests). |

### Public Server Gameplay Events API (`ZoltraakNeoForgeEvents` — 13 Events)

All **13** server-side gameplay events are pure-Java domain objects under `com.frierenflight.zoltraakcinematic.api.event.*` posted onto `NeoForge.EVENT_BUS` via **`ZoltraakNeoForgeEvents`** wrapper classes (`event.getPayload()` returns the domain event, and cancellable wrappers implement `ICancellableEvent` with `event.setCanceled(true)`):

| NeoForge Wrapper (`ZoltraakNeoForgeEvents.*`) | Pure Payload (`api.event.*`) | Cancellable | Key Modifiable Fields on `getPayload()` |
| :--- | :--- | :---: | :--- |
| `BeamImpact` | `ZoltraakBeamImpactEvent` | Yes | `damage`, `splashRadius`, `allowBlockBreaking` |
| `BarrierAbsorb` | `DefenseBarrierAbsorbEvent` | Yes | `absorbAmount` |
| `BarrierBreak` | `DefenseBarrierBreakEvent` | No | *(read-only)* |
| `GargantuaDetonate` | `GargantuaDetonateEvent` | Yes | `blastDamage`, `blastRadius` (`<= 256.0`) |
| `ExplosionDetonate` | `ExplosionDetonateEvent` | Yes | `baseDamage`, `radius` (`<= 128.0`), `breakBlocks`, `volcanicCrater` |
| `FlightManaDrain` | `FlightManaDrainEvent` | Yes | `drainMultiplier` *(cancel = `0.0`)* |
| `QualUnseal` | `QualUnsealEvent` | Yes | `denyMessage` |
| `QualPhaseChange` | `QualPhaseChangeEvent` | No | *(read-only: `oldPhase`, `newPhase`)* |
| `SpiegelAwaken` | `SpiegelAwakenEvent` | Yes | `denyMessage` |
| `SpiegelCloneSpawn` | `SpiegelCloneSpawnEvent` | Yes | `maxHealth` (`10..2048`) |
| `SpiegelCoreShatter` | `SpiegelCoreShatterEvent` | No | *(read-only: `blindspotKill`, `participatingPlayerCount`)* |
| `MirrorRefractionReflect` | `MirrorRefractionReflectEvent` | Yes | `damageMultiplier` (`0.1` – `3.0`), `isBeamReflection()`, `isMeleeParry()` |
| `KingsVaultUnlock` | `KingsVaultUnlockEvent` | Yes | `denyMessage` |

Example **NeoForge 26.4 Java Addon** listener:
```java
NeoForge.EVENT_BUS.addListener((ZoltraakNeoForgeEvents.ExplosionDetonate event) -> {
    ExplosionDetonateEvent payload = event.getPayload();
    payload.setBaseDamage(payload.getBaseDamage() * 0.5f);
    payload.setVolcanicCrater(false);
});

NeoForge.EVENT_BUS.addListener((ZoltraakNeoForgeEvents.QualUnseal event) -> {
    event.getPayload().setDenyMessage("You must unlock the Demon Era before unsealing Qual!");
    event.setCanceled(true);
});
```

---

## 8. Frequently Asked Questions (Vulkan, OpenGL Fallback, Iris & Standalone Core)

1. **Q: Does v4.0 work on both Vulkan (MC 26.4 default) and OpenGL Fallback?**
   - **A:** Yes! Every shader is compiled through Mojang's **Shaderc → SPIR-V** pipeline (`128/128` dual-macro `glslc` passes) and handles both Vulkan `Z ∈ [0, 1]` and OpenGL `Z ∈ [-1, 1]` via `#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE`, with zero raw OpenGL calls anywhere in the mod.

2. **Q: Does v4.0 work with Iris `1.12.5+` Vulkan shaderpacks and Sodium `0.9.4+`?**
   - **A:** Yes! `IrisRenderpearlBridge` reads Iris `1.12.5+`'s Renderpearl `GpuTextureView` depth targets directly (isolated behind `ModList.get().isLoaded("iris")`), and `ZoltraakSodiumConfig` integrates all 35 client options cleanly into Sodium `0.9.4+` Video Settings (`[modproperties.zoltraak_cinematic] "sodium:config_api_user"`). Neither mod is required.

3. **Q: Do I need Iron's Spells 'n Spellbooks, GeckoLib, or Curios API installed?**
   - **A:** **No!** v4.0 has **zero required third-party dependencies**. Spells, mana, cooldowns, recasts, Grimoire inscription, and the 4 built-in Relic Slots run natively in Standalone Arcane Core, and Qual Boss runs on the built-in Pure-Java Bedrock Keyframe Engine. Curios `10.0+` is purely optional.

4. **Q: Why don't I see damage or block-breaking options when pressing `\` in-game?**
   - **A:** The in-game `\` Studio UI edits **`zoltraak_cinematic-client.toml`** (per-player visuals, shaders, camera, audio). All server/gameplay balance options live in **`config/zoltraak_cinematic-common.toml`** and auto-sync (`31` fields) to remote SMP players.

5. **Q: Why don't Zoltraak, Explosion, or Gargantua break blocks by default?**
   - **A:** **Gargantua never breaks blocks**, and `beamBreakBlocks` / `explosionBreakBlocks` default to **`false`** to protect builds. Enable them in `config/zoltraak_cinematic-common.toml` (with `mobGriefing = true`); claim/protection mods, containers, Bedrock, Obsidian, and unbreakable tags are always respected.

6. **Q: Gargantua or Explosion causes GPU frame drops. What should I tune first?**
   - **A:** Press **`\`** → **Shaders**: set `blackHoleQuality = "LOW"` (`56` steps), `diskSize = 14.0`, `worldGlow = "OFF"`, `lightBending = false`, and lower particle counts in the **Explosion** tab. If your GPU does not support `RGBA16_FLOAT` render attachments, `GargantuaPostProcessor` falls back automatically to `RGBA8_UNORM`.
