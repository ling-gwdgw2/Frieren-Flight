# Zoltraak: Cinematic Edition — Configuration Guide

> **Version:** `2.0.2` • **Supported:** NeoForge `1.21.1` & Forge `1.20.1` • **Total Options:** `97` (`34` Client + `63` Common/Server)
>
> A complete, player-friendly guide to every configuration option in **Zoltraak: Cinematic Edition**, including ready-to-use presets for low-end PCs, Iris/Oculus shaderpacks, anti-griefing SMP servers, and eye comfort.

---

## 1. Quick Start: Understanding the Two Config Files

This mod splits its settings into **two separate TOML files** inside `.minecraft/config/` (or `server/config/` on dedicated servers) so each player can freely customize visuals and audio without changing server gameplay balance:

| Config File | What It Controls | How to Edit | Takes Effect |
| :--- | :--- | :--- | :--- |
| **`zoltraak_cinematic-client.toml`**<br>*(34 options — Per-Player Visuals & Audio)* | Spell glow, black hole shader quality, first-person barrier/circle views, cutscenes, camera shake, flashes, Explosion particles, mod volume | Press **`\` (Backslash)** in-game, open **Mods → Zoltraak → Config**, or open **Video Settings → Zoltraak** (**Sodium** / **Embeddium**) | **Instantly in real time** (no restart required; affects only your screen) |
| **`zoltraak_cinematic-common.toml`**<br>*(63 options — Gameplay & Server Balance)* | Spell damage, blast radii, block breaking / reconstruction, Flight mana scaling, Barrier HP, Qual boss stats, staff/watch bonuses | Edit `config/zoltraak_cinematic-common.toml` with any text editor | After **restarting the server/world** (on multiplayer, the server's file controls everyone) |

> **Tip:** If the default `\` key does not work on your keyboard layout, rebind **Open Zoltraak Settings** under **Options → Controls → Key Binds** (*Zoltraak: Cinematic Edition* category), or adjust all 34 client options directly inside **Options → Video Settings** when using **Sodium** (NeoForge) or **Embeddium** (Forge).

---

## 2. Recommended Presets

Not sure where to start? Pick the preset that matches your setup:

### Preset A — Maximum FPS / Low-End GPU (Performance)
- **In-Game (`\` → Shaders & Explosion tabs):**
  - `blackHoleQuality` = `"LOW"` *(reduces Gargantua raymarching from 72 to 32 steps — biggest FPS gain)*
  - `diskSize` = `14.0` *(smaller accretion disk footprint)*
  - `lightBending` = `false` *(disables fullscreen gravitational lensing distortion)*
  - `worldGlow` = `"OFF"` *(disables terrain & water spell lighting)*
  - Lower Explosion charge particles: `goldSparkCount = 40`, `fourPointStarCount = 16`, `parabolaStreamCount = 16`, `crossRayCount = 2`, `suctionLineCount = 8`
- **In `zoltraak_cinematic-common.toml`:**
  - Under `[gargantua]`, lower `maxDebrisBlocks = 40` (or set `tearBlocks = false` to stop spawning falling debris entities).

### Preset B — Eye Comfort / Anti-Motion Sickness / Clear Crosshair
- **In-Game (`\` → Barrier, Camera & Shaders tabs):**
  - `barrierView` = `"EDGE_ONLY"`, `barrierOpacity` = `0.20` *(only the outer shield rim is shown; crosshair center is 100% clear)*
  - `circleView` = `"EDGE_ONLY"`, `circleOpacity` = `0.25` *(magic circles stay out of your sightline)*
  - `screenFlash` = `false` *(disables bright full-screen blast flashes)*
  - `cameraShake` = `false` *(disables recoil kick and explosion shake)*
  - `cutsceneCamera` = `false` *(disables automatic cutscene camera takeover — you can also press **Spacebar** anytime to skip a single cutscene)*
  - `flightTilt` = `false` *(disables banking camera roll when turning in flight)*
  - `colorFringe` = `false` *(disables RGB chromatic aberration at screen edges)*

### Preset C — Shaderpack Users (Iris / Oculus + Complementary / BSL / Solas)
- **In-Game (`\` → Shaders & Glow tabs):**
  - Keep `worldGlow` = `"SHADERS_ONLY"` *(default — automatically enables spell terrain/water lighting when a shaderpack is active)*
  - If spells look overly bright under your shaderpack's bloom, open the **Glow** tab and lower individual spell sliders to `50%–75%` (`0.50`–`0.75`).
  - Set `blackHoleQuality` = `"MEDIUM"` (`72`) or `"LOW"` (`32`) if running heavy shader profiles.

### Preset D — Safe SMP / Anti-Griefing Server
- **In `zoltraak_cinematic-common.toml`:**
  ```toml
  [gargantua]
    tearBlocks = false            # Prevents lifting terrain blocks into orbiting debris
    reconstructBlocks = true      # (Optional) If tearBlocks = true, restores torn blocks when Gargantua ends
    setNightTime = false          # Prevents forcing the world clock to night
  [beams]
    beamBreakBlocks = false       # Prevents Zoltraak beams from carving tunnels
    protectAllies = true          # Protects teammates and tamed pets from friendly fire
  [explosion_magic]
    explosionBreakBlocks = false  # Prevents Explosion Magic from carving craters
  ```

### Preset E — Relaxed / Casual Flight
- **In `zoltraak_cinematic-common.toml`:**
  ```toml
  [flight]
    baseManaPerSec = 15.0         # Halves base Flight mana drain (default: 30.0/sec)
    scaleCostWithMotion = false   # Disables extra drain at high speed and high altitude
    autoFlyInAir = false          # (Optional) Require double-tap Space instead of auto-hovering when airborne
  ```

---

## 3. Client Config Reference (`zoltraak_cinematic-client.toml` — 34 Options)

All options below can be edited live in-game via **`\`**, **Mods → Zoltraak → Config**, or **Sodium / Embeddium Video Settings**.

### 3.1 `[visuals]` — First-Person Views, Camera & Screen FX (10 Options)
*(Located in the **Barrier** and **Camera** tabs in-game)*

| TOML Key | Default | Range / Values | Description |
| :--- | :---: | :---: | :--- |
| `barrierView` | `"CENTER_FADE"` | `CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL` | Controls how your own **Defense Barrier** renders in first-person (other players always see the full shield). See comparison table below. |
| `barrierOpacity` | `0.35` | `0.0` – `1.0` | First-person barrier opacity (`0.0` = barely visible until struck, `1.0` = full opacity). |
| `circleView` | `"CENTER_FADE"` | `CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL` | Controls how your own **Zoltraak magic circle** renders in first-person to keep aiming unobstructed. |
| `circleOpacity` | `0.45` | `0.0` – `1.0` | First-person magic circle opacity. |
| `screenFlash` | `true` | `true` / `false` | Enables brief bright screen flashes on Zoltraak discharges and major explosions *(turn off if sensitive to flashes)*. |
| `flashStrength` | `1.0` | `0.0` – `1.0` | Intensity multiplier for screen flash overlays (`0.5` = half brightness). |
| `cameraShake` | `true` | `true` / `false` | Enables recoil kickback and harmonic camera shake on beams, barrages, and explosions. |
| `shakeStrength` | `1.0` | `0.0` – `3.0` | Strength multiplier for camera shake (`1.0` = normal, `3.0` = intense). |
| `flightTilt` | `true` | `true` / `false` | Adds subtle aerodynamic camera roll when turning during Flight Magic. |
| `cutsceneCamera` | `true` | `true` / `false` | Plays choreographed camera cutscenes when casting Great Zoltraak and Gargantua *(press **Spacebar** anytime to skip)*. |

#### First-Person View Modes (`barrierView` & `circleView`)
| Mode | What You See in First-Person | Best For |
| :--- | :--- | :--- |
| **`CENTER_FADE`** *(Default)* | Fades out around the center crosshair while keeping outer details vivid | Balanced aesthetics and aiming visibility |
| **`MINIMAL`** | Subtle low-profile lattice/ring that brightens when blocking damage | Players who want light visual feedback |
| **`EDGE_ONLY`** | Outer border/frame only; center of the screen is 100% unobstructed | Competitive PvP & boss fights |
| **`FULL`** | Full brightness and full rune/hex pattern | Cinematics, screenshots, and showcases |

*(Legacy config values `"LIGHT"` and `"PERIMETER"` are still accepted and automatically map to `"MINIMAL"` and `"EDGE_ONLY"`.)*

---

### 3.2 `[shaders]` — Shader Quality & Optical Effects (6 Options)
*(Located in the **Shaders** tab in-game)*

| TOML Key | Default | Range / Values | FPS Impact | Description |
| :--- | :---: | :---: | :---: | :--- |
| `blackHoleQuality` | `"MEDIUM"` | `LOW`, `MEDIUM`, `HIGH`, `ULTRA` | **Very High** | Gargantua raymarching step count: `LOW` (`32`), `MEDIUM` (`72`), `HIGH` (`96`), `ULTRA` (`128`). Higher values sharpen the accretion disk at higher GPU cost. |
| `diskSize` | `22.0` | `8.0` – `40.0` | **High** | Outer radius of Gargantua's glowing accretion ring (in gravitational radii $r_g$). Larger rings cover more screen pixels and cost more GPU. |
| `lensFlares` | `true` | `true` / `false` | Low | Adds horizontal anamorphic lens flare streaks across bright beam cores and black hole highlights. |
| `lightBending` | `true` | `true` / `false` | Medium | Enables gravitational lensing that warps background scenery and sky behind Gargantua. |
| `colorFringe` | `true` | `true` / `false` | Very Low | Adds subtle RGB chromatic aberration around screen edges during major blasts. |
| `worldGlow` | `"SHADERS_ONLY"` | `SHADERS_ONLY`, `ALWAYS`, `OFF` | Medium | Controls spell glow lighting on nearby terrain and water:<br>• `SHADERS_ONLY`: Active only when Iris/Oculus shaders are enabled<br>• `ALWAYS`: Always active, even in vanilla rendering<br>• `OFF`: Disabled for maximum FPS |

---

### 3.3 `[audio]` — Sound Settings (1 Option)
*(Located in the **Audio** tab in-game)*

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `modSoundVolume` | `1.0` | `0.0` – `2.0` | Master volume multiplier for all Zoltraak spells, beams, boss sounds, and black hole audio (`0.0` = muted, `1.0` = 100%, `2.0` = 200%). |

---

### 3.4 `[glow]` — Per-Spell Glow Brightness (7 Options)
*(Located in the **Glow** tab in-game — `0.0` = `0%` off, `1.0` = `100%` normal, `2.0` = `200%` HDR overbright)*

| TOML Key | Default | Range | Affects |
| :--- | :---: | :---: | :--- |
| `zoltraak` | `1.0` | `0.0` – `2.0` | Standard Zoltraak and Corrupted Zoltraak beams |
| `greatZoltraak` | `1.0` | `0.0` – `2.0` | Crouch-charged Great Zoltraak large beams |
| `barrage` | `1.0` | `0.0` – `2.0` | 24-circle barrage arrays and rapid bolts |
| `barrier` | `1.0` | `0.0` – `2.0` | Defense Barrier glowing seams and impact sparks *(shield silhouettes remain faintly visible even at `0%`)* |
| `gargantua` | `1.0` | `0.0` – `2.0` | Gargantua accretion disk, core glow, and pre-cast aiming reticle |
| `qual` | `1.0` | `0.0` – `2.0` | Qual boss dark mana wisps, charge vortex, and Sealing Stone ritual glow |
| `explosion` | `1.0` | `0.0` – `2.0` | Explosion Magic sky vortex rings, strike beam, and blast dome |

---

### 3.5 `[explosion]` — Explosion Magic Charge Particles & Visual Scale (10 Options)
*(Located in the **Explosion** tab in-game — purely visual; these sliders **do not** change blast damage or crater size)*

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `goldSparkCount` | `160` | `20` – `320` | Number of rising golden spark dots (`•`) orbiting the caster while chanting. |
| `fourPointStarCount` | `64` | `8` – `160` | Number of 4-color 4-point stars (`✦`) spiraling around the caster while chanting. |
| `parabolaStreamCount` | `64` | `8` – `160` | Number of sparks/stars arcing upward in a parabolic stream toward the sky vortex rings. |
| `crossRayCount` | `6` | `0` – `12` | Number of intersecting golden cross-ray axes (`*`) through the staff rainbow ring *(each axis draws 2 rays; `0` = off)*. |
| `suctionLineCount` | `28` | `0` – `60` | Number of rainbow suction trails pulled inward into the staff ring during charge. |
| `skyFlareStrength` | `1.35` | `0.0` – `2.5` | Width and brightness of the horizontal lens flare across the sky vortex rings (`0.0` = off). |
| `particleScale` | `1.15` | `0.5` – `2.0` | Size multiplier for Explosion charging sparks, stars, cross-rays, and suction streaks. |
| `skyRingHeight` | `1.0` | `0.5` – `2.5` | Vertical altitude multiplier for the 8 stacked sky magic rings above the target (`1.0` ≈ ~69 blocks high at default radius). |
| `skyRingScale` | `1.0` | `0.4` – `2.5` | Horizontal radius multiplier for the 8 stacked sky magic rings. |
| `blastDomeScale` | `1.0` | `0.6` – `2.0` | Visual scale multiplier for the fireball dome, shockwaves, and dust plumes *(does not alter crater or damage radius)*. |

---

## 4. Gameplay / Server Config Reference (`zoltraak_cinematic-common.toml` — 63 Options)

Located at `config/zoltraak_cinematic-common.toml`. Restart the server/world after editing.

> **Time Units:** `20 ticks = 1 second` (e.g., `120 ticks = 6s`, `240 ticks = 12s`).

### 4.1 `[gargantua]` — Gargantua Black Hole (11 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `pullRadius` | `100.0` | `10.0` – `300.0` | Gravitational pull radius (in blocks) affecting mobs, players, projectiles, and items. |
| `pullStrength` | `0.12` | `0.01` – `2.0` | Base inward gravitational acceleration strength. |
| `tidalDamage` | `0.08` | `0.01` – `1.0` | Periodic tidal damage every 0.4s near the event horizon (as a fraction of target Max HP; `0.08` = 8%). |
| `blastDamage` | `800.0` | `10.0` – `10000.0` | Base damage of the final Supernova collapse detonation (scales up to +100% with swallowed mass). |
| `blastRadius` | `32.0` | `5.0` – `200.0` | Spherical radius (in blocks) of the final Supernova detonation. |
| `tearBlocks` | `true` | `true` / `false` | Allows Gargantua to lift nearby exposed surface blocks into orbiting debris. |
| `maxDebrisBlocks` | `180` | `0` – `1000` | Maximum blocks torn per cast to protect server TPS. |
| `reconstructBlocks` | `false` | `true` / `false` | Automatically restores torn surface blocks when Gargantua collapses, unloads, or on server shutdown. |
| `respectMobGriefing` | `true` | `true` / `false` | Respects vanilla `/gamerule mobGriefing` (disables block tearing when `mobGriefing` is `false`). |
| `setNightTime` | `true` | `true` / `false` | Automatically transitions daytime worlds to night on activation (without skipping a day if already deep night). |
| `nightTimeTicks` | `18000` | `13000` – `23000` | Target world time of day in ticks when `setNightTime` triggers (`13000` = dusk, `18000` = midnight). |

---

### 4.2 `[flight]` — Flight Magic (10 Options)

> **How Flight Mana Drain Works:**
> 1. **Base drain per second** = `max(1.0, baseManaPerSec - (SpellLevel - 1) * manaSavePerLevel)` *(higher spell levels reduce mana cost)*.
> 2. **Motion & altitude scaling (`scaleCostWithMotion = true`)**: Flying faster than `0.10` blocks/tick or higher than `3` blocks above ground adds a speed multiplier (capped at `maxSpeedScale`) and an altitude multiplier (capped at `maxHeightScale`). Both combine **additively** (`1 + (speedMult - 1) + (heightMult - 1)`) so high-speed + high-altitude flight never explodes multiplicatively.
> 3. **Empty mana safety**: Running out of mana mid-air grants Slow Falling for `emptyManaSafeTicks` so you land safely.

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `baseManaPerSec` | `30.0` | `5.0` – `200.0` | Base mana drain per second at Flight level 1. |
| `manaSavePerLevel` | `3.0` | `0.0` – `10.0` | Mana per second saved for each additional spell level (minimum floor is `1.0` mana/sec). |
| `scaleCostWithMotion` | `true` | `true` / `false` | Enables extra mana cost when flying fast, sprinting, climbing rapidly, or soaring high above terrain. |
| `speedCostPower` | `1.8` | `1.0` – `3.0` | Curve exponent for extra mana drain at high flying speed. |
| `maxSpeedScale` | `3.0` | `1.0` – `20.0` | Maximum speed multiplier cap. |
| `heightCostPower` | `1.7` | `1.0` – `3.0` | Curve exponent for extra mana drain at high altitude above ground. |
| `maxHeightScale` | `4.0` | `1.0` – `30.0` | Maximum altitude multiplier cap. |
| `emptyManaSafeTicks` | `70` | `0` – `200` | Slow Falling duration in ticks if mana runs out mid-air (`70` ticks = 3.5s; `0` = disabled). |
| `autoFlyInAir` | `true` | `true` / `false` | Automatically engages flight whenever airborne with the Flight effect active *(ignored while mounted, Elytra-gliding, swimming, or on ladders)*. |
| `showFlightHud` | `true` | `true` / `false` | Displays live mana drain/sec, height above ground, and speed multiplier on the action bar. |

---

### 4.3 `[beams]` — Zoltraak & Great Zoltraak Beams (9 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `beamRange` | `128.0` | `16.0` – `256.0` | Maximum beam range (in blocks) for standard and Corrupted Zoltraak. |
| `greatBeamRange` | `192.0` | `32.0` – `512.0` | Maximum beam range (in blocks) for crouch-charged Great Zoltraak. |
| `beamDamageScale` | `1.0` | `0.1` – `10.0` | Global damage multiplier for all Zoltraak beams. |
| `breakShieldOnHit` | `true` | `true` / `false` | Allows Zoltraak beams to disable blocking players' vanilla Shields on hit. |
| `beamKnockback` | `1.5` | `0.0` – `5.0` | Knockback strength applied by direct beam hits and impact blasts. |
| `blackWitherTicks` | `120` | `0` – `600` | Wither duration in ticks inflicted by Corrupted Zoltraak (`120` ticks = 6.0s). |
| `protectAllies` | `true` | `true` / `false` | Prevents beams, barrages, Gargantua, and Explosion from damaging teammates, allies, or tamed pets. |
| `beamBreakBlocks` | `true` | `true` / `false` | Allows beams to carve tunnels through blocks when `mobGriefing` is enabled *(never breaks Bedrock, Obsidian, or containers/BlockEntities)*. |
| `beamBreakRadius` | `1.25` | `0.5` – `4.0` | Tunnel carving radius (in blocks) for standard beams (Great Zoltraak multiplies this by `1.85×`). |

---

### 4.4 `[barrage]` — 24-Circle Rapid Barrage (6 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `homingStrength` | `0.34` | `0.0` – `1.0` | Steering turn rate toward locked targets (`0.0` = straight bolts, `1.0` = instant homing). |
| `projectileSpeed` | `3.12` | `0.5` – `6.0` | Flight speed of barrage bolts in blocks per tick. |
| `lifeTicks` | `60` | `20` – `200` | Maximum flight lifetime of each bolt in ticks (`60` ticks = 3.0s). |
| `fireIntervalTicks` | `14` | `4` – `30` | Delay in ticks between barrage volleys (`14` ticks = 0.7s). |
| `damageScale` | `1.0` | `0.1` – `5.0` | Global damage multiplier for barrage bolts. |
| `splashRadius` | `1.2` | `0.0` – `4.0` | Splash damage radius (in blocks) around bolt impact (`0.0` = direct hit only). |

---

### 4.5 `[barrier]` — Defensive Magic Barrier (4 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `hpScale` | `1.0` | `0.1` – `10.0` | Absorption health multiplier for both directional hex shields and 360° geodesic domes. |
| `durationTicks` | `240` | `60` – `1200` | Base barrier duration in ticks (`240` ticks = 12.0s; increases with spell level). |
| `blockArrows` | `true` | `true` / `false` | Allows barriers to intercept arrows, tridents, and standard physical projectiles. |
| `blockMagic` | `true` | `true` / `false` | Allows barriers to intercept incoming hostile magic projectiles. |

---

### 4.6 `[qual_boss]` — Qual, Elder Sage of Corruption (7 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `baseHealth` | `2000.0` | `200.0` – `10000.0` | Qual's base maximum health for a solo fight. |
| `healthPerPlayer` | `200.0` | `0.0` – `2000.0` | Bonus maximum health added for each additional nearby player (within 48 blocks). |
| `armor` | `30.0` | `0.0` – `100.0` | Qual's base Armor value. |
| `armorToughness` | `10.0` | `0.0` – `50.0` | Qual's base Armor Toughness value. |
| `restMinTicks` | `200` | `60` – `400` | Minimum rest pause (in ticks) after Qual completes a barrage volley (`200` ticks = 10s). |
| `restMaxTicks` | `240` | `80` – `600` | Maximum rest pause (in ticks) after Qual completes a barrage volley (`240` ticks = 12s). |
| `resetDistance` | `96.0` | `32.0` – `256.0` | Distance (in blocks) beyond which Qual drops aggro if all players leave range. |

---

### 4.7 `[items]` — Staves & Curios Relics (5 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `staffCastSpeedBonus` | `0.15` | `0.0` – `1.0` | Cast time reduction bonus granted by **Frieren's Staff** (`0.15` = +15% faster casting). |
| `staffManaRegenBonus` | `0.25` | `0.0` – `2.0` | Mana regeneration multiplier bonus granted by **Frieren's Staff** (`0.25` = +25%). |
| `watchRadius` | `16.0` | `4.0` – `64.0` | Spherical bubble radius (in blocks) of the **Chronos Time Watch** active ability. |
| `watchDurationTicks` | `200` | `20` – `400` | Time-slow duration in ticks (`200` ticks = 10.0s; bosses receive half duration and reduced amplifier). |
| `watchCooldownSec` | `60` | `10` – `600` | Cooldown in seconds for the **Chronos Time Watch**. |

---

### 4.8 `[explosion_magic]` — Explosion Magic (11 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `explosionDamageScale` | `1.0` | `0.1` – `5.0` | Damage multiplier for Explosion Magic detonation (~`1200` center damage at `1.0` and base spell power `600`). |
| `explosionRadius` | `22.0` | `8.0` – `48.0` | Maximum blast damage and crater radius (in blocks). |
| `explosionBreakBlocks` | `true` | `true` / `false` | Carves a parabolic crater and flings real rock debris when `mobGriefing` allows. |
| `explosionCraterDepth` | `6.0` | `1.0` – `16.0` | Maximum crater depth (in blocks) at the detonation epicenter. |
| `explosionVolcanicCrater` | `true` | `true` / `false` | Scorches the carved crater with a molten magma core, branching magma fissures, and blackstone/basalt/deepslate. |
| `explosionCraterFire` | `true` | `true` / `false` | Ignites scattered surface flames across the volcanic crater *(requires `explosionVolcanicCrater = true`)*. |
| `explosionDrainMana` | `true` | `true` / `false` | Drains all remaining mana to `0` after casting in non-Creative modes. |
| `explosionExhaustionEnabled` | `true` | `true` / `false` | Applies brief post-cast exhaustion debuffs (Slowness, Weakness, Mining Fatigue) in non-Creative modes. |
| `explosionExhaustionTicks` | `100` | `20` – `400` | Duration of post-cast exhaustion in ticks (`100` ticks = 5.0s). |
| `explosionCastTimeTicks` | `110` | `40` – `240` | Incantation / chant duration in ticks before release (`110` ticks = 5.5s). |
| `explosionAnimationScale` | `1.0` | `0.5` – `2.5` | Post-cast animation duration multiplier (`1.0` = ~11.0s detonation sequence, `2.0` = ultra-cinematic slow burn). |

---

## 5. Frequently Asked Questions (FAQ & Troubleshooting)

1. **Q: Why don't I see damage, block-breaking, or boss HP options when pressing `\` in-game?**
   - **A:** The in-game `\` screen edits **`zoltraak_cinematic-client.toml`** (per-player visuals, shaders, camera, and audio) so players can tune graphics live without overriding server rules. All gameplay balance options live in **`config/zoltraak_cinematic-common.toml`**.

2. **Q: I enabled `beamBreakBlocks` / `explosionBreakBlocks`, so why aren't blocks breaking?**
   - **A:** Check `/gamerule mobGriefing` in your world. Block carving respects `mobGriefing = false` (and Gargantua respects it while `respectMobGriefing = true`). Beams also intentionally skip containers/BlockEntities, Bedrock, and Obsidian-tier blocks.

3. **Q: I edited `zoltraak_cinematic-common.toml` on my PC, but nothing changed on my friend's server.**
   - **A:** On multiplayer servers, the **server's** `config/zoltraak_cinematic-common.toml` governs gameplay for all players. Ask the server admin to apply the change on the server and restart it.

4. **Q: Gargantua or Explosion causes heavy FPS drops on my PC. What should I lower first?**
   - **A:** Lower settings in this order for the largest gains:
     1. Set `blackHoleQuality = "LOW"` (`32` steps) and `diskSize = 14.0`
     2. Set `worldGlow = "OFF"` and `lightBending = false`
     3. Reduce `goldSparkCount`, `fourPointStarCount`, and `parabolaStreamCount` in the **Explosion** tab
     4. *(Server/Singleplayer)* Reduce `maxDebrisBlocks` to `40` or set `tearBlocks = false`

5. **Q: Why does Flight Magic automatically keep me hovering when I jump, and how do I turn that off?**
   - **A:** That is `autoFlyInAir = true` under `[flight]` (designed for seamless mid-air takeoff while staying out of the way of mounts, Elytra, water, and ladders). Set `autoFlyInAir = false` in `zoltraak_cinematic-common.toml` if you prefer standard double-tap Space flight control.

6. **Q: My Defense Barrier blocks my view in first-person during boss fights.**
   - **A:** Press **`\`** → **Barrier** tab → switch **Barrier View** to **`EDGE_ONLY`** (or lower **Barrier Opacity** to `15%–25%`). Other players still see the full shield.

7. **Q: How do I skip or permanently disable spell camera cutscenes?**
   - **A:** Press **Spacebar** at any time during a cutscene to skip it immediately, or press **`\`** → **Camera** tab → disable **Cutscene Camera** (`cutsceneCamera = false`) to turn cutscenes off permanently.
