# Zoltraak: Cinematic Edition — Configuration Guide

> **Version:** `3.2.0` • **Supported:** NeoForge `1.21.1` & Forge `1.20.1` • **Total Options:** `139` (`35` Client + `104` Common/Server)
>
> A complete, player-friendly guide to every configuration option in **Zoltraak: Cinematic Edition**, including ready-to-use presets for low-end PCs, Iris/Oculus shaderpacks, anti-griefing SMP servers, and eye comfort.

---

## 1. Quick Start: Understanding the Two Config Files

This mod splits its settings into **two separate TOML files** inside `.minecraft/config/` (or `server/config/` on dedicated servers) so each player can freely customize visuals and audio without changing server gameplay balance:

| Config File | What It Controls | How to Edit | Takes Effect |
| :--- | :--- | :--- | :--- |
| **`zoltraak_cinematic-client.toml`**<br>*(35 options — Per-Player Visuals & Audio)* | Spell glow, black hole shader quality, first-person barrier/circle/beam views, cutscenes, camera shake, flashes, Explosion particles, mod volume | Press **`\` (Backslash)** in-game, open **Mods → Zoltraak → Config**, or open **Video Settings → Zoltraak** (**Sodium** / **Embeddium**) | **Instantly in real time** (no restart required; affects only your screen) |
| **`zoltraak_cinematic-common.toml`**<br>*(104 options — Gameplay & Server Balance)* | Spell damage, ranges, charge timing, Convergent Hold-RMB scaling/mana multipliers, blast radii, PvP multiplier, per-dimension spell/ultimate/flight blacklists, active Ultimate caps, optional block breaking & penetration depth, Flight mana scaling, Barrier HP, Qual & Spiegel boss/clone/relic stats, Ruins of the King's Tomb & Vault Gate rules, staff/watch bonuses | Edit `config/zoltraak_cinematic-common.toml` with any text editor | **Live-reloaded & auto-synced (31 client-relevant fields)** to remote SMP clients on join and file save *(swap held slot once to refresh Frieren's Staff modifiers)* |

> **Tip:** If the default `\` key does not work on your keyboard layout, rebind **Open Zoltraak Settings** under **Options → Controls → Key Binds** (*Zoltraak: Cinematic Edition* category), or adjust all 35 client options directly inside **Options → Video Settings** when using **Sodium** (NeoForge) or **Embeddium** (Forge).

---

## 2. Recommended Presets

Not sure where to start? Pick the preset that matches your setup:

### Preset A — Maximum FPS / Low-End GPU (Performance)
- **In-Game (`\` → Shaders & Explosion tabs):**
  - `blackHoleQuality` = `"LOW"` *(reduces Gargantua Pass 1 adaptive geodesic integration to `56` steps at full native resolution — biggest FPS gain with zero grain/pixelation)*
  - `diskSize` = `14.0` *(smaller accretion disk footprint)*
  - `lightBending` = `false` *(disables fullscreen gravitational lensing distortion)*
  - `worldGlow` = `"OFF"` *(disables terrain & water spell lighting)*
  - Lower Explosion charge particles: `goldSparkCount = 40`, `fourPointStarCount = 16`, `parabolaStreamCount = 16`, `crossRayCount = 2`, `suctionLineCount = 8`

### Preset B — Eye Comfort / Anti-Motion Sickness / Clear Crosshair
- **In-Game (`\` → Barrier, Camera & Shaders tabs):**
  - `barrierView` = `"EDGE_ONLY"`, `barrierOpacity` = `0.20` *(only the outer shield rim is shown; crosshair center is 100% clear)*
  - `circleView` = `"EDGE_ONLY"`, `circleOpacity` = `0.25` *(magic circles stay out of your sightline)*
  - `screenFlash` = `false` *(disables bright full-screen blast flashes)*
  - `cameraShake` = `false` *(disables recoil kick and explosion shake)*
  - `cutsceneCamera` = `false` *(disables automatic cutscene camera takeover — you can also press **Spacebar** anytime to skip a single cutscene)*
  - `flightTilt` = `false` *(disables banking camera roll when turning in flight)*
  - `colorFringe` = `false` *(disables RGB chromatic aberration at screen edges)*

### Preset C — Shaderpack Users (Iris / Oculus + Photon / Bliss / Complementary / BSL / Solas)
- **In-Game (`\` → Shaders & Glow tabs):**
  - Keep `worldGlow` = `"SHADERS_ONLY"` *(default — automatically enables spell terrain/water lighting when a shaderpack is active; if **Arcane Light Bridge `1.1.0+`** is installed, Zoltraak automatically hands off terrain/PBR lighting, 3D voxel shadows, and water/glass reflections to ALB's native GPU ABI v2.0 pipeline with zero double-brightening)*
  - If spells look overly bright under your shaderpack's bloom, open the **Glow** tab and lower individual spell sliders to `50%–75%` (`0.50`–`0.75`).
  - Set `blackHoleQuality` = `"MEDIUM"` (`81` geodesic steps) or `"LOW"` (`56` geodesic steps) if running heavy shader profiles.

### Preset D — Safe SMP / Anti-Griefing Server
- **Built-in Safe Defaults:** Out of the box, **Gargantua never pulls/breaks blocks and never alters server world time**, and both `beamBreakBlocks` and `explosionBreakBlocks` default to **`false`**. Recommended SMP balance & protection settings:
  ```toml
  [beams]
    beamBreakBlocks = false       # Already false by default (set true for 2-4 block penetration)
    protectAllies = true          # Protects teammates and tamed pets from friendly fire
  [explosion_magic]
    explosionBreakBlocks = false  # Already false by default (set true for 4-tick volcanic craters)
  [server_rules]
    pvpDamageMultiplier = 0.35    # Scale spell damage in PvP (default 1.0 = unchanged)
    maxActiveGargantuasPerLevel = 1
    maxActiveExplosionsPerLevel = 2
    disabledUltimateDimensions = ["minecraft:overworld"]
    disabledFlightDimensions = ["minecraft:the_end"]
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

## 3. Client Config Reference (`zoltraak_cinematic-client.toml` — 35 Options)

All options below can be edited live in-game via **`\`**, **Mods → Zoltraak → Config**, or **Sodium / Embeddium Video Settings**.

### 3.1 `[visuals]` — First-Person Views, Camera & Screen FX (11 Options)
*(Located in the **Barrier** and **Camera** tabs in-game)*

| TOML Key | Default | Range / Values | Description |
| :--- | :---: | :---: | :--- |
| `barrierView` | `"CENTER_FADE"` | `CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL` | Controls how your own **Defense Barrier** renders in first-person (other players always see the full shield). See comparison table below. |
| `barrierOpacity` | `0.35` | `0.0` – `1.0` | First-person barrier opacity (`0.0` = barely visible until struck, `1.0` = full opacity). |
| `circleView` | `"CENTER_FADE"` | `CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL` | Controls how your own **Zoltraak magic circle** renders in first-person to keep aiming unobstructed. |
| `circleOpacity` | `0.45` | `0.0` – `1.0` | First-person magic circle opacity. |
| `firstPersonBeamStyle` | `"STAFF_BEAM"` | `STAFF_BEAM`, `WORLD_POV`, `OVER_SHOULDER` | Controls how your own **Standard / Corrupted Zoltraak beam** is framed in first-person:<br>• `STAFF_BEAM` *(Default)*: Fires from your right-hand staff with true constant-radius 3D perspective tapering cleanly toward your crosshair/horizon<br>• `WORLD_POV`: Uses the exact world-space magic circle & full-scale beam centered ahead of you with subtle near-mouth sightline clarity<br>• `OVER_SHOULDER`: Smoothly pulls the camera behind your right shoulder during casting so you see your character, full magic circle, and beam, preserving your own FOV |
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
| `blackHoleQuality` | `"MEDIUM"` | `LOW`, `MEDIUM`, `HIGH`, `ULTRA` | **Very High** | Gargantua Pass 1 Adaptive Schwarzschild Geodesic integration quality (all tiers render at 100% native resolution with zero grain/banding): `LOW` (`56` steps), `MEDIUM` (`81` steps), `HIGH` (`96` steps), `ULTRA` (`116` steps). |
| `diskSize` | `22.0` | `8.0` – `40.0` | **High** | Outer radius of Gargantua's glowing accretion ring (in gravitational radii $r_g$). Larger rings cover more screen pixels and cost more GPU. |
| `lensFlares` | `true` | `true` / `false` | Low | Adds horizontal anamorphic lens flare streaks across bright beam cores and black hole highlights. |
| `lightBending` | `true` | `true` / `false` | Medium | Enables gravitational lensing that warps background scenery and sky behind Gargantua. |
| `colorFringe` | `true` | `true` / `false` | Very Low | Adds subtle RGB chromatic aberration around screen edges during major blasts. |
| `worldGlow` | `"SHADERS_ONLY"` | `SHADERS_ONLY`, `ALWAYS`, `OFF` | Medium | Controls spell glow lighting on nearby terrain and water (automatically routes to native PBR/voxel-shadow lighting when **Arcane Light Bridge** is installed, or built-in screen-space lighting otherwise):<br>• `SHADERS_ONLY`: Active only when Iris/Oculus shaders are enabled<br>• `ALWAYS`: Always active, even in vanilla rendering<br>• `OFF`: Disabled for maximum FPS |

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
| `zoltraak` | `1.0` | `0.0` – `2.0` | Standard Zoltraak, Corrupted Zoltraak, and upgraded Convergent Zoltraak beams & charging circles |
| `greatZoltraak` | `1.0` | `0.0` – `2.0` | Crouch-charged Great Zoltraak large beams |
| `barrage` | `1.0` | `0.0` – `2.0` | 24-circle barrage arrays and rapid bolts |
| `barrier` | `1.0` | `0.0` – `2.0` | Defense Barrier glowing seams, impact sparks, and **Mirror Refraction** water-mirror panes *(shield silhouettes remain faintly visible even at `0%`)* |
| `gargantua` | `1.0` | `0.0` – `2.0` | Gargantua accretion disk, core glow, and pre-cast aiming reticle |
| `qual` | `1.0` | `0.0` – `2.0` | Qual boss dark mana wisps, charge vortex, Sealing Stone ritual, plus **Spiegel Core** (Full Raymarched SDF v3 crystal, 3-layer sunburst aura, Iris Phase 1 feathered HDR bloom & ABI v2.0 `POINT`+`RING` dynamic lighting; crystal silhouette stays visible at `0%`), **Spiegel Pedestal** awakening ritual, and **Mirror Refraction / Clone** world lighting |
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

## 4. Gameplay / Server Config Reference (`zoltraak_cinematic-common.toml` — 104 Options)

Located at `config/zoltraak_cinematic-common.toml`. On multiplayer servers, **31 client-visible gameplay fields** (spell ranges, damage scales, splash/blast radii, Convergent charge/interval/mana/damage/splash curves, barrage homing/interval/lifetime, barrier HP/duration, flight mana/auto-fly, mirror refraction multiplier, and Frieren's Staff bonuses) are automatically synced via S2C `ServerConfigSyncPayload` / `ForgeServerConfigSyncPacket` (Protocol `v2`) on player login and live TOML reload so tooltips, cast preview rings, and client-predicted projectiles always match the server (Singleplayer / LAN hosts read `SPEC` directly with zero overlay).

> **Time Units:** `20 ticks = 1 second` (e.g., `120 ticks = 6s`, `240 ticks = 12s`).

### 4.1 `[gargantua]` — Gargantua Black Hole (8 Options)

*(Gargantua pulls mobs, players, projectiles, and dropped items only — it never pulls/destroys terrain blocks and never mutates server world time.)*

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `pullRadius` | `100.0` | `10.0` – `300.0` | Gravitational pull radius (in blocks) affecting mobs, players, projectiles, and items *(S2C synced)*. |
| `pullStrength` | `0.12` | `0.01` – `2.0` | Base inward gravitational acceleration strength. |
| `tidalDamage` | `0.08` | `0.01` – `1.0` | Periodic tidal damage every 0.4s near the event horizon (as a fraction of target Max HP; `0.08` = 8%). |
| `blastDamage` | `800.0` | `10.0` – `10000.0` | Base damage of the final Supernova collapse detonation (scales up to +100% with swallowed mass) *(S2C synced)*. |
| `blastRadius` | `32.0` | `5.0` – `200.0` | Spherical radius (in blocks) of the final Supernova detonation. |
| `castRange` | `56.0` | `16.0` – `128.0` | Crosshair aiming range in blocks when casting Gargantua or running `/gargantua` (open-sky distance scales proportionally as `castRange × 44/56`) *(S2C synced)*. |
| `lifetimeTicks` | `1200` | `200` – `2400` | Total lifetime of a summoned Gargantua in ticks (`1200` = 60.0s). |
| `maxTidalDamageCap` | `200.0` | `10.0` – `10000.0` | Maximum tidal damage per 0.4s tick near the accretion disk (before `spellPowerMult`). |

---

### 4.2 `[flight]` — Flight Magic (10 Options)

> **How Flight Mana Drain Works:**
> 1. **Base drain per second** = `max(1.0, baseManaPerSec - (SpellLevel - 1) * manaSavePerLevel)` *(higher spell levels reduce mana cost)*.
> 2. **Motion & altitude scaling (`scaleCostWithMotion = true`)**: Flying faster than `0.10` blocks/tick or higher than `3` blocks above ground adds a speed multiplier (capped at `maxSpeedScale`) and an altitude multiplier (capped at `maxHeightScale`). Both combine **additively** (`1 + (speedMult - 1) + (heightMult - 1)`) so high-speed + high-altitude flight never explodes multiplicatively.
> 3. **Empty mana safety**: Running out of mana mid-air grants Slow Falling for `emptyManaSafeTicks` so you land safely.

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `baseManaPerSec` | `30.0` | `5.0` – `200.0` | Base mana drain per second at Flight level 1 *(S2C synced)*. |
| `manaSavePerLevel` | `3.0` | `0.0` – `10.0` | Mana per second saved for each additional spell level (minimum floor is `1.0` mana/sec) *(S2C synced)*. |
| `scaleCostWithMotion` | `true` | `true` / `false` | Enables extra mana cost when flying fast, sprinting, climbing rapidly, or soaring high above terrain. |
| `speedCostPower` | `1.8` | `1.0` – `3.0` | Curve exponent for extra mana drain at high flying speed. |
| `maxSpeedScale` | `3.0` | `1.0` – `20.0` | Maximum speed multiplier cap. |
| `heightCostPower` | `1.7` | `1.0` – `3.0` | Curve exponent for extra mana drain at high altitude above ground. |
| `maxHeightScale` | `4.0` | `1.0` – `30.0` | Maximum altitude multiplier cap. |
| `emptyManaSafeTicks` | `70` | `0` – `200` | Slow Falling duration in ticks if mana runs out mid-air (`70` ticks = 3.5s; `0` = disabled). |
| `autoFlyInAir` | `true` | `true` / `false` | Automatically engages flight whenever airborne with the Flight effect active *(ignored while mounted, Elytra-gliding, swimming, or on ladders)* *(S2C synced)*. |
| `showFlightHud` | `true` | `true` / `false` | Displays the live 16-bit pixel-art Winged Frieren Flight Magic Status HUD (mana reserve gauge, 3-state wing medallion, mana drain/sec, height above ground, and speed multiplier) cleanly above Vanilla armor/hearts and Iron's Spellbooks Mana Bar. |

---

### 4.3 `[beams]` — Zoltraak, Convergent Zoltraak & Great Zoltraak Beams (19 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `beamRange` | `128.0` | `16.0` – `256.0` | Maximum beam range (in blocks) for standard and Corrupted Zoltraak *(S2C synced)*. |
| `greatBeamRange` | `192.0` | `32.0` – `512.0` | Maximum beam range (in blocks) for crouch-charged Great Zoltraak *(S2C synced)*. |
| `beamChargeTicks` | `18` | `8` – `30` | Pre-fire charge telegraph duration in ticks before single Zoltraak / Corrupted Zoltraak discharges (`18` ticks = 0.90s), giving defenders a fair reaction window to deploy Defensive Magic. |
| `beamDamageScale` | `1.0` | `0.1` – `10.0` | Global damage multiplier for all Zoltraak beams *(S2C synced; reflected in spell tooltips)*. |
| `beamSplashRadius` | `12.0` | `0.0` – `32.0` | Splash damage radius (in blocks) when standard/Corrupted Zoltraak strikes an obstacle (`0.0` disables splash safely) *(S2C synced)*. |
| `greatBeamSplashRadius` | `21.0` | `0.0` – `48.0` | Splash damage radius (in blocks) when Great Zoltraak strikes an obstacle (`0.0` disables splash safely) *(S2C synced)*. |
| `corruptedBarrierMultiplier` | `1.5` | `1.0` – `5.0` | Barrier absorption multiplier for Corrupted Zoltraak beams (both direct hits and wide edge grazes via `DefenseBarrierInterceptor`) and Corrupted Barrage bolts; Corrupted beams shatter barriers faster and pierce overflow damage through, whereas Human beams stop cleanly at an intercepted barrier with zero splash leak. |
| `breakShieldOnHit` | `true` | `true` / `false` | Allows Zoltraak beams to disable blocking players' vanilla Shields on hit. |
| `blackWitherTicks` | `120` | `0` – `600` | Wither duration in ticks inflicted by Corrupted Zoltraak (`120` ticks = 6.0s). |
| `protectAllies` | `true` | `true` / `false` | Prevents beams, barrages, Gargantua, and Explosion from damaging teammates, allies, or tamed pets. |
| `beamBreakBlocks` | `false` | `true` / `false` | Allows beams to penetrate and carve blocks when `mobGriefing` is enabled *(disabled by default to protect builds; never breaks Bedrock, Obsidian, or containers/BlockEntities; solid walls block direct and splash beam damage unless carved open first)*. |
| `beamBreakRadius` | `1.25` | `0.5` – `4.0` | Carving cross-section radius (in blocks) for standard beams (Great Zoltraak multiplies this by `1.85×`). |
| `beamBreakDepth` | `2` | `1` – `8` | Max solid blocks a standard/Corrupted Zoltraak beam can penetrate when `beamBreakBlocks = true` (Great Zoltraak multiplies this by `2×`, i.e., `2`–`4` blocks by default; never carves grass trenches when firing through open air). |
| `convergentMaxChargeTicks` | `100` | `20` – `200` | Maximum Hold-RMB charge duration in ticks for `Convergent Zoltraak` and `Corrupted Convergent Zoltraak` (`100` ticks = `5.0s`) *(S2C synced)*. |
| `convergentMinFireIntervalTicks` | `10` | `2` – `40` | Per-player rapid-fire shot cooldown in ticks between Left-Click shots (`10` ticks = `0.50s`; enforced across RMB release/re-open; zero spellbook cooldown; charge keeps climbing during cooldown) *(S2C synced)*. |
| `convergentBaseManaMultiplier` | `1.2` | `1.0` – `3.0` | Mana cost multiplier at `0%` charge relative to Lv.1 standard `zoltraak` / `corrupted_zoltraak` (`1.2×` default = `54`/`72 MP`; deducted only on LMB fire) *(S2C synced)*. |
| `convergentFullChargeManaMultiplier` | `2.4` | `1.0` – `6.0` | Mana cost multiplier at `100%` (`5.0s`) full charge relative to Lv.1 standard `zoltraak` / `corrupted_zoltraak` (`2.4×` default = `108`/`144 MP`) *(S2C synced)*. |
| `convergentMaxDamageMultiplier` | `2.85` | `1.0` – `6.0` | Full-charge (`5.0s`) spell power damage multiplier for Lv.1 Legendary Convergent Zoltraak beams (`1.0×` at `0%` scaling smoothly to `2.85×` at `100%`: `16→45.6` Human, `20→57.0` Corrupted) *(S2C synced)*. |
| `convergentMaxSplashMultiplier` | `1.35` | `0.55` – `4.0` | Full-charge (`5.0s`) splash radius multiplier relative to `beamSplashRadius` (`0.55×` = `6.6m` at `0%` scaling smoothly to `1.35×` = `16.2m` at `100%`) *(S2C synced)*. |

---

### 4.4 `[barrage]` — 24-Circle Rapid Barrage (7 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `homingStrength` | `0.34` | `0.0` – `1.0` | Steering turn rate toward locked targets (`0.0` = straight bolts, `1.0` = instant homing) *(S2C synced)*. |
| `projectileSpeed` | `3.12` | `0.5` – `6.0` | Flight speed of barrage bolts in blocks per tick. |
| `lifeTicks` | `60` | `20` – `200` | Maximum flight lifetime of each bolt in ticks (`60` ticks = 3.0s) *(S2C synced)*. |
| `fireIntervalTicks` | `14` | `4` – `30` | Ticks per full 24-circle sequential rapid-fire sweep (`14` ticks = 0.7s; lower = faster firing) *(S2C synced)*. |
| `damageScale` | `1.0` | `0.1` – `5.0` | Global damage multiplier for barrage bolts *(S2C synced; reflected in spell tooltips)*. |
| `splashRadius` | `1.2` | `0.0` – `4.0` | Splash damage radius (in blocks) around bolt impact (`0.0` = direct hit only). |
| `maxRange` | `64.0` | `16.0` – `128.0` | Maximum travel range in blocks for barrage bolts (auto-target acquisition and unguided aim ray scale to `maxRange × 0.875`) *(S2C synced)*. |

---

### 4.5 `[barrier]` — Defensive Magic Barrier (4 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `hpScale` | `1.0` | `0.1` – `10.0` | Absorption health multiplier for both directional hex shields and 360° geodesic domes *(S2C synced)*. |
| `durationTicks` | `240` | `60` – `1200` | Base barrier duration in ticks (`240` ticks = 12.0s; increases with spell level) *(S2C synced)*. |
| `blockArrows` | `true` | `true` / `false` | Allows barriers to intercept arrows, tridents, and standard physical projectiles *(enforced on both projectile interception and incoming damage events)*. |
| `blockMagic` | `true` | `true` / `false` | Allows barriers to intercept incoming hostile magic projectiles, beams, and magic spell damage *(takes precedence over `blockArrows` for magic projectiles)*. |

---

### 4.6 `[qual_boss]` — Qual, Elder Sage of Corruption (9 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `baseHealth` | `750.0` | `200.0` – `10000.0` | Qual's base maximum health for a solo fight (Iron's Spells / Vanilla balanced). |
| `healthPerPlayer` | `350.0` | `0.0` – `2000.0` | Bonus maximum health added for each additional nearby player (within 48 blocks). |
| `armor` | `18.0` | `0.0` – `100.0` | Qual's base Armor value. |
| `armorToughness` | `6.0` | `0.0` – `50.0` | Qual's base Armor Toughness value. |
| `damageScale` | `1.0` | `0.1` – `5.0` | Global damage multiplier for Qual's beams, barrage bolts, and Phase 4 Cataclysmic Barrage. |
| `restMinTicks` | `200` | `60` – `400` | Minimum rest pause (in ticks) after Qual completes a barrage volley (`200` ticks = 10s). |
| `restMaxTicks` | `240` | `80` – `600` | Maximum rest pause (in ticks) after Qual completes a barrage volley (`240` ticks = 12s). |
| `resetDistance` | `96.0` | `32.0` – `256.0` | Distance (in blocks) beyond which Qual drops aggro if all players leave range. |
| `cataclysmicCooldownTicks` | `400` | `100` – `2400` | Cooldown in ticks between Qual's Phase 4 Cataclysmic Barrage casts (`400` ticks = 20.0s; honored on save/load). |

---

### 4.7 `[items]` — Staves & Curios Relics (5 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `staffCastSpeedBonus` | `0.10` | `0.0` – `1.0` | Cast time reduction bonus granted by **Frieren's Staff** (`0.10` = +10% faster casting) *(S2C synced)*. |
| `staffManaRegenBonus` | `0.15` | `0.0` – `2.0` | Mana regeneration multiplier bonus granted by **Frieren's Staff** (`0.15` = +15%) *(S2C synced)*. |
| `watchRadius` | `16.0` | `4.0` – `64.0` | Spherical bubble radius (in blocks) of the **Chronos Time Watch** active ability. |
| `watchDurationTicks` | `200` | `20` – `400` | Time-slow duration in ticks (`200` ticks = 10.0s; bosses receive half duration and reduced amplifier). |
| `watchCooldownSec` | `60` | `10` – `600` | Cooldown in seconds for the **Chronos Time Watch**. |

---

### 4.8 `[explosion_magic]` — Explosion Magic (12 Options)

| TOML Key | Default | Range | Description |
| :--- | :---: | :---: | :--- |
| `explosionDamageScale` | `1.0` | `0.1` – `5.0` | Damage multiplier for Explosion Magic detonation (~`1200` center damage at `1.0` and base spell power `600`) *(S2C synced)*. |
| `explosionRadius` | `22.0` | `8.0` – `48.0` | Maximum blast damage and crater radius (in blocks) *(S2C synced)*. |
| `explosionBreakBlocks` | `false` | `true` / `false` | Carves a custom 2-pass parabolic volcanic crater (4 carve slices + 4 volcanic scorch slices) when `mobGriefing` and claim/spawn protection allow *(disabled by default to protect builds; flying dark boulders are purely shader VFX)*. |
| `explosionCraterDepth` | `6.0` | `1.0` – `16.0` | Maximum crater depth (in blocks) at the detonation epicenter. |
| `explosionVolcanicCrater` | `true` | `true` / `false` | Scorches the carved crater with a molten magma core, branching magma fissures, and blackstone/basalt/deepslate. |
| `explosionCraterFire` | `true` | `true` / `false` | Ignites scattered surface flames across the volcanic crater *(requires `explosionVolcanicCrater = true`)*. |
| `explosionDrainMana` | `true` | `true` / `false` | Drains all remaining mana to `0` after casting in non-Creative modes. |
| `explosionExhaustionEnabled` | `true` | `true` / `false` | Applies brief post-cast exhaustion debuffs (Slowness, Weakness, Mining Fatigue) in non-Creative modes. |
| `explosionExhaustionTicks` | `100` | `20` – `400` | Duration of post-cast exhaustion in ticks (`100` ticks = 5.0s). |
| `explosionCastTimeTicks` | `110` | `40` – `240` | Incantation / chant duration in ticks before release (`110` ticks = 5.5s) *(S2C synced)*. |
| `explosionAnimationScale` | `1.0` | `0.5` – `2.5` | Post-cast animation duration multiplier (`1.0` = ~11.0s detonation sequence, `2.0` = ultra-cinematic slow burn). |
| `explosionCastRange` | `72.0` | `16.0` – `160.0` | Maximum aiming range (in blocks) for both server Explosion targeting and the client sky-ring preview *(S2C synced)*. |

---

### 4.9 `[server_rules]` — SMP Server Balance, Caps & Dimension Rules (9 Options)

| TOML Key | Default | Range / Type | Description |
| :--- | :---: | :---: | :--- |
| `pvpDamageMultiplier` | `1.0` | `0.0` – `5.0` | Global damage multiplier applied whenever any mod spell damages another player in PvP (also enforced if a Gargantua/Explosion/Barrage caster logs out or changes dimensions before detonation/impact; `0.0` disables PvP spell damage; Defense Barrier absorption remains `1.0×`). |
| `maxActiveGargantuasPerLevel` | `2` | `0` – `16` | Maximum simultaneous Gargantua singularities allowed per dimension (`0` = unlimited; checked at pre-cast and before mana/cooldown deduction at cast completion, enforced for Survival and Creative casters; OP `/gargantua` commands remain available). |
| `maxActiveExplosionsPerLevel` | `3` | `0` – `16` | Maximum simultaneous Explosion Magic entities allowed per dimension (`0` = unlimited; checked at pre-cast and before mana/cooldown deduction at cast completion, enforced for Survival and Creative casters). |
| `disabledSpellDimensions` | `[]` | `List<String>` | Dimension IDs (e.g., `["minecraft:the_end"]`) where non-Creative players cannot cast any mod spells or sustain Flight *(Creative bypasses; Qual Boss is unaffected)*. |
| `disabledUltimateDimensions` | `[]` | `List<String>` | Dimension IDs where non-Creative players cannot cast Gargantua or Explosion Magic *(Creative bypasses)*. |
| `disabledFlightDimensions` | `[]` | `List<String>` | Dimension IDs where non-Creative players cannot enable or sustain Flight Magic *(Creative bypasses; turning Flight OFF is always allowed; flying into a dimension in `disabledFlightDimensions` or `disabledSpellDimensions` auto-disables Flight with Slow Falling)*. |
| `allowInventorySpellbookHotkeys` | `true` | `true` / `false` | Allows the `X` (Defense) and `V` (Flight) hotkeys to scan spellbooks stored in the main inventory (`false` restricts hotkeys to Curios spellbook slot and held hands). |
| `qualRaidBonusDrops` | `true` | `true` / `false` | Grants bonus Horn of Corruption / Corruption Core drops when multiple players participate in defeating Qual *(solo base drops always come from `loot_table(s)/entities/qual_boss.json`)*. |
| `gargantuaMaxEntitiesPerTick` | `128` | `16` – `1024` | Maximum entities pulled per tick by a single Gargantua vortex (zero-sort fast path when `<= cap`; prioritizes Players > Living/Bosses > Projectiles > Items when capped). |

---

### 4.10 `[spiegel]` — Spiegel (Water-Mirror Demon), Frieren Echo, Mirror Spells & Privilege Relic (17 Options)

| TOML Key | Default | Range / Type | Description |
| :--- | :---: | :---: | :--- |
| `spiegelEnabled` | `true` | `true` / `false` | Master switch enabling the Spiegel Mirror Pedestal awakening ritual and Water-Mirror Demon encounter. |
| `spiegelCoreHealth` | `30.0` | `10.0` – `500.0` | Base max HP of the fragile `SpiegelCoreEntity` crystal core. |
| `spiegelExposedSeconds` | `30` | `5` – `120` | Duration (seconds) the crystal mirror shield remains shattered after defeating `FrierenEchoEntity`. |
| `spiegelBlindspotStrikeEnabled` | `true` | `true` / `false` | Allows stealth challengers (wearing `ManaConcealmentPendant` or active Blindspot Stealth) to pierce the crystal shield during Frieren Echo's `1.5s` Mana Detection Blindspot. |
| `spiegelBlindspotMaxDamage` | `10.0` | `2.0` – `100.0` | Maximum damage `SpiegelCoreEntity` can take during a single Blindspot window (prevents rapid-barrage 1-shotting). |
| `frierenEchoBaseHealth` | `260.0` | `80.0` – `2000.0` | Solo base max HP of `FrierenEchoEntity`. |
| `frierenEchoHealthPerPlayer` | `90.0` | `0.0` – `500.0` | Additional `FrierenEchoEntity` max HP per extra challenger in the arena (capped at `620.0`). |
| `frierenEchoDamageScale` | `1.0` | `0.25` – `3.0` | Spell power and Phase 3 "Height of Magic" telekinetic crush damage multiplier for `FrierenEchoEntity`. |
| `mirrorCloneMaxHealthCap` | `180.0` | `50.0` – `1000.0` | SMP safety ceiling on copied `MirrorCloneEntity` max HP regardless of modded player HP. |
| `mirrorCloneMaxPerCore` | `3` | `0` – `8` | Maximum simultaneous player `MirrorCloneEntity` instances maintained by a single Spiegel Core (`0` disables player clones). |
| `maxActiveSpiegelCoresPerLevel` | `2` | `0` – `16` | Maximum simultaneous Spiegel encounters allowed per dimension (`0` = unlimited). |
| `spiegelPedestalResetSeconds` | `300` | `0` – `7200` | Cooldown (seconds) before a `DORMANT` Spiegel Pedestal can be recharged with an `Arcane Mana Crystal`. |
| `mirrorCloneBlacklistedSpells` | `[]` | `List<String>` | Additional spell IDs (e.g. `["modid:spell_name"]`) blocked from being copied by `MirrorCloneEntity` on top of built-in teleport/summon/ultimate safety guards. |
| `mirrorRefractionReflectMultiplier` | `1.25` | `0.5` – `2.5` | Base damage multiplier applied when **Mirror Refraction** reflects an incoming projectile or Zoltraak beam back at its attacker *(S2C synced)*. |
| `maxActivePlayerMirrorClonesPerLevel` | `6` | `0` – `32` | Maximum simultaneous player-summoned `MirrorCloneEntity` instances (`mirror_clone` spell) allowed per dimension (`0` = unlimited). |
| `mirrorCloneSummonDamageScale` | `0.45` | `0.10` – `1.50` | Spell power multiplier for player-summoned Mirror Clones relative to the caster's Spell Power. |
| `firstClassPrivilegeCooldownRefundTicks` | `30` | `0` – `200` | Ticks refunded from active `Defense Magic` & `Mirror Refraction` cooldowns when **First-Class Mage Privilege** triggers (`30` ticks = `1.5s`; `0` disables passive). |

---

### 4.11 `[kings_tomb]` — Ruins of the King's Tomb & Royal Vault Gate (4 Options)

| TOML Key | Default | Range / Type | Description |
| :--- | :---: | :---: | :--- |
| `allowBreakVaultWalls` | `false` | `true` / `false` | Allows Survival players to mine `Tomb Warded Stone` enclosing the Royal Treasury (`false` by default for anti-cheese protection). |
| `relockVaultOnPedestalReset` | `false` | `true` / `false` | When `true`, recharging a dungeon-bound Spiegel Pedestal on SMP closes and relocks its linked `7×9` Bronze Vault Gate (safely ejecting doorway/treasury entities). |
| `minSpawnDistanceBlocks` | `1500` | `256` – `8000` | Minimum distance in blocks from `(0, 0)` for the unique 1-per-world **Ruins of the King's Tomb** (applied via datapack/world creation). |
| `maxSpawnDistanceBlocks` | `1700` | `512` – `12000` | Maximum distance in blocks from `(0, 0)` for the unique 1-per-world **Ruins of the King's Tomb** (applied via datapack/world creation). |

---

## 5. Frequently Asked Questions (FAQ & Troubleshooting)

1. **Q: Why don't I see damage, block-breaking, or boss HP options when pressing `\` in-game?**
   - **A:** The in-game `\` screen edits **`zoltraak_cinematic-client.toml`** (per-player visuals, shaders, camera, and audio) so players can tune graphics live without overriding server rules. All gameplay balance options live in **`config/zoltraak_cinematic-common.toml`**.

2. **Q: Why don't Zoltraak, Explosion, or Gargantua break blocks out of the box?**
   - **A:** To protect player builds and server TPS, **Gargantua never pulls or breaks blocks**, and both `beamBreakBlocks` and `explosionBreakBlocks` default to **`false`**. To opt in to block carving for Zoltraak (2–4 blocks penetration) or Explosion (custom volcanic crater), set `beamBreakBlocks = true` or `explosionBreakBlocks = true` in `config/zoltraak_cinematic-common.toml` and ensure `/gamerule mobGriefing` is `true`. Beams and craters automatically respect vanilla spawn protection, claim/protection mods (`BlockEvent.BreakEvent` / `ExplosionEvent.Detonate` including FTB Chunks, Cadmus, Flan, OPAC, and WorldGuard), containers/BlockEntities, Bedrock, Obsidian-tier blocks, and Datapack tags (`#zoltraak_cinematic:beam_unbreakable` / `#zoltraak_cinematic:explosion_unbreakable`).

3. **Q: I edited `zoltraak_cinematic-common.toml` on my PC, but nothing changed on my friend's server.**
   - **A:** On multiplayer servers, the **server's** `config/zoltraak_cinematic-common.toml` governs gameplay for all players and automatically syncs 31 client-facing values (tooltips, staff stats, cast ranges, blast radii, Convergent scaling/interval/mana multipliers, barrage homing, mirror refraction multiplier) to remote clients on login and live config reload. Ask the server admin to edit the file on the server *(for Frieren's Staff bonus reloads, swap your held hotbar slot once so vanilla refreshes attribute modifiers)*.

4. **Q: Gargantua or Explosion causes heavy FPS drops on my PC. What should I lower first?**
   - **A:** Lower settings in this order for the largest gains:
     1. Set `blackHoleQuality = "LOW"` (`56` adaptive geodesic steps) and `diskSize = 14.0`
     2. Set `worldGlow = "OFF"` and `lightBending = false`
     3. Reduce `goldSparkCount`, `fourPointStarCount`, and `parabolaStreamCount` in the **Explosion** tab

5. **Q: Why does Flight Magic automatically keep me hovering when I jump, and how do I turn that off?**
   - **A:** That is `autoFlyInAir = true` under `[flight]` (designed for seamless mid-air takeoff while staying out of the way of mounts, Elytra, water, and ladders). Set `autoFlyInAir = false` in `zoltraak_cinematic-common.toml` if you prefer standard double-tap Space flight control.

6. **Q: My Defense Barrier blocks my view in first-person during boss fights.**
   - **A:** Press **`\`** → **Barrier** tab → switch **Barrier View** to **`EDGE_ONLY`** (or lower **Barrier Opacity** to `15%–25%`). Other players still see the full shield.

7. **Q: How do I skip or permanently disable spell camera cutscenes?**
   - **A:** Press **Spacebar** at any time during a cutscene to skip it immediately, or press **`\`** → **Camera** tab → disable **Cutscene Camera** (`cutsceneCamera = false`) to turn cutscenes off permanently.

---

## 6. Modpack & Datapack Customization (Tags, Loot Table & Public Events API)

Modpack developers can customize block protection, vortex/spell immunity, Chronos Watch boss scaling, and Qual Boss drops via standard **Datapacks** or **KubeJS / LootJS** (on **NeoForge 1.21.1** use singular paths `tags/block`, `tags/entity_type`, `loot_table`; on **Forge 1.20.1** use plural paths `tags/blocks`, `tags/entity_types`, `loot_tables`):

| Datapack Resource | Purpose |
| :--- | :--- |
| `#zoltraak_cinematic:beam_unbreakable` *(Block Tag)* | Blocks that Zoltraak beams can never drill through even when `beamBreakBlocks = true`. |
| `#zoltraak_cinematic:explosion_unbreakable` *(Block Tag)* | Blocks that Explosion craters can never carve or scorch even when `explosionBreakBlocks = true`. |
| `#zoltraak_cinematic:gargantua_immune` *(Entity Type Tag)* | Entities immune to Gargantua pull, tidal shear, and collapse blast *(defaults include armor stands, markers, display/hologram entities, and spell entities)*. |
| `#zoltraak_cinematic:spell_target_blacklist` *(Entity Type Tag)* | Entities completely untargetable by Zoltraak beams, Barrage homing/hits, Gargantua, Explosion blast, and Chronos Watch. |
| `#zoltraak_cinematic:time_dilation_immune` *(Entity Type Tag)* | Entities completely immune to Chronos Time Watch Slowness & Mining Fatigue. |
| `#zoltraak_cinematic:time_dilation_boss` *(Entity Type Tag)* | Entities classified as bosses for reduced Chronos Time Watch duration/amplifier *(includes optional `#c:bosses` / `#forge:bosses`, with `maxHealth >= 150` fallback)*. |
| `data/zoltraak_cinematic/loot_table(s)/entities/qual_boss.json` | Controls Qual Boss's solo base drops (`1× Corruption Core`, `2–4× Horn of Corruption`); multiplayer raid bonus drops can be toggled via `[server_rules].qualRaidBonusDrops`. |
| `data/zoltraak_cinematic/loot_table(s)/entities/spiegel_core.json` | Controls Spiegel Core's solo base drops (`2–3× Spiegel Crystal Shard`, `3–6× Amethyst Shard`); multiplayer raid bonus shards scale via `[server_rules].qualRaidBonusDrops`. |

### Public Server Gameplay Events API (`com.frierenflight.zoltraakcinematic.api.event.*` — Java Addons & KubeJS)

All **13** server-side gameplay events are posted natively to `NeoForge.EVENT_BUS` (NeoForge 1.21.1) and `MinecraftForge.EVENT_BUS` (Forge 1.20.1) with JavaBean getters/setters (`getXxx`/`isXxx`/`setXxx`) and `setCanceled(boolean)` — zero extra dependencies required:

| Event Class | Cancellable | Modifiable Properties | Notes |
| :--- | :---: | :--- | :--- |
| `ZoltraakBeamImpactEvent` | Yes | `damage`, `splashRadius`, `allowBlockBreaking` | Fired after read-only pre-raycast (even for mid-air shots) and before barrier absorption, drilling, and pulse ticks. |
| `DefenseBarrierAbsorbEvent` | Yes | `absorbAmount` | Fired before barrier HP is deducted (single-fire guaranteed on both NeoForge 1.21.1 and Forge 1.20.1; canceling lets beams and splash pass through). |
| `DefenseBarrierBreakEvent` | No | *(read-only)* | Fired when a Defense Barrier shatters (`capacity <= 0.001`). |
| `GargantuaDetonateEvent` | Yes | `blastDamage`, `blastRadius` (`<= 256.0`) | Fired right before Gargantua's final Supernova damage resolution. |
| `ExplosionDetonateEvent` | Yes | `baseDamage`, `radius` (`<= 128.0`), `breakBlocks`, `volcanicCrater` | Fired before Explosion damage and multi-tick crater carving (`radius` and `volcanicCrater` are snapshotted across all 8 crater slices). |
| `FlightManaDrainEvent` | Yes | `drainMultiplier` *(cancel = `0.0`)* | Fired immediately on flight start / dimension change and cached at 1Hz (20 ticks) for non-Creative players to scale authoritative server-side flight mana drain. |
| `QualUnsealEvent` | Yes | `denyMessage` (`@Nullable Component`) | Fired when a player activates a Qual Sealing Stone; returns `CONSUME` on cancel so it never double-fires. |
| `QualPhaseChangeEvent` | No | *(read-only)* | Fired when Qual transitions between combat phases (`1..4`). |
| `SpiegelAwakenEvent` | Yes | `denyMessage` (`@Nullable Component`) | Fired when a player activates a Spiegel Mirror Pedestal; canceling prevents awakening and displays `denyMessage`. |
| `SpiegelCloneSpawnEvent` | Yes | `maxHealth` (`10..2048`) | Fired before a `MirrorCloneEntity` or `FrierenEchoEntity` joins a Spiegel encounter (`copiedSpellIds` readable). |
| `SpiegelCoreShatterEvent` | No | *(read-only)* | Fired when `SpiegelCoreEntity` is shattered (`breaker`, `blindspotKill`, `participatingPlayerCount`). |
| `MirrorRefractionReflectEvent` | Yes | `damageMultiplier` (`0.1` – `3.0`) | Fired before `MirrorRefractionEntity` reflects a projectile, bounces a Zoltraak beam (`isBeamReflection()`), or parries a frontal melee hit (`isMeleeParry()`); listeners can inspect `mirrorOwner`/`incomingEntity`/`incomingAttacker`, adjust `setDamageMultiplier(float)`, or cancel to let the incoming hit bypass the mirror. |
| `KingsVaultUnlockEvent` | Yes | `denyMessage` (`@Nullable Component`) | Fired when shattering a dungeon-bound `SpiegelCoreEntity` triggers the monumental `7×9` King's Vault Gate to unseal; canceling keeps the Royal Treasury sealed. |

Example **KubeJS** script (use `NativeEvents.onEvent` on NeoForge 1.21.1 or `ForgeEvents.onEvent` on Forge 1.20.1, and always call `event.setCanceled(true)`):
```javascript
// Gate Qual Boss behind a player stage and cut Explosion damage in half
NativeEvents.onEvent('com.frierenflight.zoltraakcinematic.api.event.QualUnsealEvent', event => {
    if (!event.player.stages.has('unlocked_qual')) {
        event.setDenyMessage(Text.red('You must complete Chapter 3 before unsealing Qual!'))
        event.setCanceled(true)
    }
})

NativeEvents.onEvent('com.frierenflight.zoltraakcinematic.api.event.ExplosionDetonateEvent', event => {
    event.setBaseDamage(event.baseDamage * 0.5)
    event.setVolcanicCrater(false)
})
```
