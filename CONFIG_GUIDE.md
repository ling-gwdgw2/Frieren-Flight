# Zoltraak: Cinematic Edition — Player Configuration Guide

> **Version:** `3.2.0` • **Minecraft:** NeoForge `1.21.1` & Forge `1.20.1` • **Total Options:** `139` (`35` Visual/Audio + `104` Gameplay incl. internal `configVersion`)
>
> A simple, easy-to-follow guide to customizing visuals, sound, performance, and gameplay in **Zoltraak: Cinematic Edition** — no coding required.
>
> *Are you a modpack creator or server developer looking for Datapacks, Recipes, Loot Tables, Worldgen, Iron's Spellbooks per-spell configs, or KubeJS/Server Events? See **[`MODPACK_SERVER_GUIDE.md`](MODPACK_SERVER_GUIDE.md)** instead.*

---

## Quick Navigation
- [1. Where to Change Settings](#1-where-to-change-settings)
- [2. Ready-to-Use Presets (FPS, Eye Comfort, Shaders, SMP, Easy Flight)](#2-ready-to-use-presets)
- [3. Visual & Audio Settings (`\` In-Game Menu — 35 Options)](#3-visual--audio-settings-zoltraak_cinematic-clienttoml--35-options)
- [4. Gameplay & Difficulty Settings (`common.toml` — 104 Options)](#4-gameplay--difficulty-settings-zoltraak_cinematic-commontoml--104-options)
- [5. Common Questions (FAQ)](#5-common-questions-faq)

---

## 1. Where to Change Settings

Settings are split into **two simple files** inside your `.minecraft/config/` folder so you can freely adjust graphics and volume without changing server gameplay rules:

| What You Want to Change | File Name | How to Edit | When It Applies |
| :--- | :--- | :--- | :--- |
| **Visuals, Shaders, Camera & Sound**<br>*(35 options — only affects your screen)* | `zoltraak_cinematic-client.toml` | Press **`\` (Backslash)** in-game, go to **Mods → Zoltraak → Config**, or open **Video Settings → Zoltraak** *(if using Sodium or Embeddium)* | **Instantly** — no restart needed |
| **Spell Damage, Flight, Bosses & Server Rules**<br>*(104 options — gameplay balance)* | `zoltraak_cinematic-common.toml` | Open `.minecraft/config/zoltraak_cinematic-common.toml` with Notepad or any text editor and save | **Live-reloaded** when saved *(on multiplayer servers, the server's file is used and syncs tooltips automatically)* |

> **Keyboard Tip:** If `\` is inconvenient on your keyboard layout, you can rebind **Open Zoltraak Settings** in **Options → Controls → Key Binds** (under *Zoltraak: Cinematic Edition*).

---

## 2. Ready-to-Use Presets

Not sure where to start? Pick the setup that best fits how you play:

### Preset A — Better FPS / Low-End PC
Open the in-game menu (**`\`**) → **Shaders** & **Explosion** tabs:
- `blackHoleQuality` = `"LOW"` *(biggest FPS boost during Gargantua while keeping the image crisp)*
- `diskSize` = `14.0` *(smaller black hole ring uses less GPU)*
- `lightBending` = `false` *(turns off background screen warping around the black hole)*
- `worldGlow` = `"OFF"` *(turns off spell lighting on nearby ground and water)*
- Lower Explosion charge particles: `goldSparkCount = 40`, `fourPointStarCount = 16`, `parabolaStreamCount = 16`, `crossRayCount = 2`, `suctionLineCount = 8`

### Preset B — Clear Crosshair / Eye Comfort / Less Motion
Open the in-game menu (**`\`**) → **Barrier**, **Camera**, & **Shaders** tabs:
- `barrierView` = `"EDGE_ONLY"` and `barrierOpacity` = `0.20` *(shows only the outer edge of your shield so your aim is 100% clear)*
- `circleView` = `"EDGE_ONLY"` and `circleOpacity` = `0.25` *(keeps your magic circle out of the center of your screen)*
- `screenFlash` = `false` *(turns off bright screen flashes on blasts)*
- `cameraShake` = `false` *(turns off screen shake and beam recoil)*
- `cutsceneCamera` = `false` *(turns off automatic spell cutscenes — you can also press **Spacebar** anytime to skip a single cutscene)*
- `flightTilt` = `false` *(keeps the camera level when turning in flight)*
- `colorFringe` = `false` *(turns off color-split edge effects during explosions)*

### Preset C — Shaderpack Users (Iris / Oculus + Complementary, BSL, Photon, Bliss, Solas)
Open the in-game menu (**`\`**) → **Shaders** & **Glow** tabs:
- Keep `worldGlow` = `"SHADERS_ONLY"` *(default — automatically turns on terrain/water spell lighting when shaders are active, and works seamlessly with **Arcane Light Bridge** if installed)*
- If spells look too bright with your shaderpack's bloom, open the **Glow** tab and lower individual spell sliders to `50%–75%` (`0.50`–`0.75`).
- Set `blackHoleQuality` = `"MEDIUM"` or `"LOW"` if you use a heavy shader profile.

### Preset D — Safe Multiplayer / No Griefing
By default, **Gargantua never breaks blocks or changes world time**, and both **Zoltraak** and **Explosion** block breaking are already **OFF (`false`)**. For extra PvP and server safety, edit `config/zoltraak_cinematic-common.toml`:
```toml
[beams]
  beamBreakBlocks = false       # Already false by default
  protectAllies = true          # Prevents hitting teammates and tamed pets

[explosion_magic]
  explosionBreakBlocks = false  # Already false by default

[server_rules]
  pvpDamageMultiplier = 0.35    # Makes PvP spell damage 35% as strong (default 1.0)
  maxActiveGargantuasPerLevel = 1
  maxActiveExplosionsPerLevel = 2
  disabledUltimateDimensions = ["minecraft:overworld"]
  disabledFlightDimensions = ["minecraft:the_end"]
```

### Preset E — Easier / Casual Flight
Edit `config/zoltraak_cinematic-common.toml`:
```toml
[flight]
  baseManaPerSec = 15.0         # Cuts flight mana cost in half (default: 30.0/sec)
  scaleCostWithMotion = false   # No extra mana cost for flying fast or high up
  autoFlyInAir = false          # (Optional) Double-tap Space to fly instead of auto-hovering
```

---

## 3. Visual & Audio Settings (`zoltraak_cinematic-client.toml` — 35 Options)

All of these can be adjusted live in-game by pressing **`\`**, opening **Mods → Zoltraak → Config**, or going to **Video Settings → Zoltraak** (Sodium / Embeddium).

### 3.1 Barrier & Camera (`[visuals]` — 11 Options)

| Setting Name | Default | Allowed Values | What It Does |
| :--- | :---: | :---: | :--- |
| `barrierView` | `"CENTER_FADE"` | `CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL` | How your own Defense Barrier looks in first-person *(other players always see the full shield)*. See table below. |
| `barrierOpacity` | `0.35` | `0.0` – `1.0` | How solid or see-through your own shield looks in first-person (`0.0` = faint until hit, `1.0` = fully opaque). |
| `circleView` | `"CENTER_FADE"` | `CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL` | How your own Zoltraak magic circle looks in first-person so it doesn't block your aim. |
| `circleOpacity` | `0.45` | `0.0` – `1.0` | How solid or see-through your magic circle looks in first-person. |
| `firstPersonBeamStyle` | `"STAFF_BEAM"` | `STAFF_BEAM`, `WORLD_POV`, `OVER_SHOULDER` | How your Zoltraak beam is framed in first-person:<br>• `STAFF_BEAM` *(Default)*: Fires cleanly from your right-hand staff toward your crosshair<br>• `WORLD_POV`: Shows the full centered magic circle and beam directly ahead of you<br>• `OVER_SHOULDER`: Smoothly pulls the camera behind your shoulder while casting so you can see your character and full beam |
| `screenFlash` | `true` | `true` / `false` | Turns brief bright screen flashes on or off during beams and big explosions *(turn off if sensitive to flashes)*. |
| `flashStrength` | `1.0` | `0.0` – `1.0` | How bright screen flashes are (`0.5` = half brightness). |
| `cameraShake` | `true` | `true` / `false` | Turns recoil and explosion screen shake on or off. |
| `shakeStrength` | `1.0` | `0.0` – `3.0` | How strong camera shake feels (`1.0` = normal, `3.0` = intense). |
| `flightTilt` | `true` | `true` / `false` | Slightly tilts the camera when banking left or right during Flight Magic. |
| `cutsceneCamera` | `true` | `true` / `false` | Plays dramatic camera angles when casting Great Zoltraak and Gargantua *(press **Spacebar** anytime to skip)*. |

#### Quick Look: First-Person View Modes (`barrierView` & `circleView`)
| Mode | What You See | Best For |
| :--- | :--- | :--- |
| **`CENTER_FADE`** *(Default)* | Fades out around your crosshair while keeping the outer details clear | Balanced look and aiming |
| **`MINIMAL`** | Light, subtle outline that brightens when blocking a hit | Minimal screen clutter |
| **`EDGE_ONLY`** | Outer border only — center of your screen is 100% clear | PvP and boss fights |
| **`FULL`** | Full detail and brightness everywhere | Screenshots and showcases |

*(Older config values `"LIGHT"` and `"PERIMETER"` still work and automatically convert to `"MINIMAL"` and `"EDGE_ONLY"`.)*

---

### 3.2 Shaders & Optical Effects (`[shaders]` — 6 Options)

| Setting Name | Default | Allowed Values | FPS Impact | What It Does |
| :--- | :---: | :---: | :---: | :--- |
| `blackHoleQuality` | `"MEDIUM"` | `LOW`, `MEDIUM`, `HIGH`, `ULTRA` | **Very High** | Controls how detailed Gargantua's black hole rendering is. Lowering this gives the biggest FPS boost without making the image pixelated. |
| `diskSize` | `22.0` | `8.0` – `40.0` | **High** | How wide Gargantua's glowing ring appears. Smaller values improve FPS. |
| `lensFlares` | `true` | `true` / `false` | Low | Adds cinematic horizontal light streaks on bright beams and the black hole. |
| `lightBending` | `true` | `true` / `false` | Medium | Warps the sky and terrain behind Gargantua like real gravity lensing. |
| `colorFringe` | `true` | `true` / `false` | Very Low | Adds a subtle color-split effect near screen edges during major blasts. |
| `worldGlow` | `"SHADERS_ONLY"` | `SHADERS_ONLY`, `ALWAYS`, `OFF` | Medium | Lights up nearby ground and water with spell colors:<br>• `SHADERS_ONLY`: Only active when a shaderpack is on<br>• `ALWAYS`: Active even in vanilla Minecraft<br>• `OFF`: Disabled for maximum FPS |

---

### 3.3 Audio (`[audio]` — 1 Option)

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `modSoundVolume` | `1.0` | `0.0` – `2.0` | Master volume for all mod spells, beams, bosses, and explosions (`0.0` = muted, `1.0` = normal, `2.0` = double volume). |

---

### 3.4 Spell Glow Brightness (`[glow]` — 7 Options)

Adjust how bright each spell glows (`0.0` = `0%` off, `1.0` = `100%` normal, `2.0` = `200%` extra bright). Helpful if your shaderpack makes certain spells look too bright or too dim.

| Setting Name | Default | Range | Affects |
| :--- | :---: | :---: | :--- |
| `zoltraak` | `1.0` | `0.0` – `2.0` | Standard Zoltraak, Corrupted Zoltraak, and Convergent Zoltraak beams & magic circles |
| `greatZoltraak` | `1.0` | `0.0` – `2.0` | Crouch-charged Great Zoltraak beams |
| `barrage` | `1.0` | `0.0` – `2.0` | 24-circle Rapid Barrage arrays and bolts |
| `barrier` | `1.0` | `0.0` – `2.0` | Defense Barrier glow seams and hit sparks *(shield outlines remain visible even at `0%`)* |
| `gargantua` | `1.0` | `0.0` – `2.0` | Gargantua glowing ring, core, and aiming reticle |
| `qual` | `1.0` | `0.0` – `2.0` | Qual boss aura, Sealing Stone ritual, Spiegel crystal core & pedestal, and Mirror Clone glow *(crystal outline stays visible even at `0%`)* |
| `explosion` | `1.0` | `0.0` – `2.0` | Explosion Magic sky rings, strike beam, and fireball dome |

---

### 3.5 Explosion Visuals (`[explosion]` — 10 Options)

> **Visuals only:** These sliders change how Explosion Magic *looks* and how smooth it runs — they **never** change blast damage or crater size.

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `goldSparkCount` | `160` | `20` – `320` | Rising golden sparks around you while chanting. |
| `fourPointStarCount` | `64` | `8` – `160` | Spinning 4-point stars spiraling around you while chanting. |
| `parabolaStreamCount` | `64` | `8` – `160` | Energy sparks arcing up into the sky rings while chanting. |
| `crossRayCount` | `6` | `0` – `12` | Golden light rays crossing through your staff ring (`0` = off). |
| `suctionLineCount` | `28` | `0` – `60` | Rainbow energy trails pulling into your staff ring while charging. |
| `skyFlareStrength` | `1.35` | `0.0` – `2.5` | Brightness of the wide flare across the sky magic rings (`0.0` = off). |
| `particleScale` | `1.15` | `0.5` – `2.0` | Size multiplier for Explosion charging sparks and stars. |
| `skyRingHeight` | `1.0` | `0.5` – `2.5` | How high the stacked sky magic rings float above the target. |
| `skyRingScale` | `1.0` | `0.4` – `2.5` | How wide the stacked sky magic rings are. |
| `blastDomeScale` | `1.0` | `0.6` – `2.0` | Visual size of the fireball dome, shockwave, and dust cloud *(visual only)*. |

---

## 4. Gameplay & Difficulty Settings (`zoltraak_cinematic-common.toml` — 104 Options)

You can find this file at `.minecraft/config/zoltraak_cinematic-common.toml` (or `server/config/` on a server). You don't need to touch everything — just edit the options you want!

> **Helpful Notes:**
> - **Automatic Default Upgrades (`configVersion`):** The top-level `configVersion` key is managed automatically by the mod (do not edit it manually). When a new update adjusts a default balance value, untouched old defaults are upgraded automatically while any value you customized yourself is preserved.
> - **Time is in ticks:** `20 ticks = 1 second` (for example, `120 ticks = 6 seconds`, `240 ticks = 12 seconds`).
> - **Multiplayer Sync:** On multiplayer servers, the server's settings control gameplay and automatically sync tooltips, spell ranges, staff bonuses, and blast preview sizes to all players *(if you change Frieren's Staff bonuses while in-game, switch hotbar slots once to see the updated stats)*.

### 4.1 Gargantua Black Hole (`[gargantua]` — 8 Options)
*(Gargantua only pulls mobs, players, projectiles, and dropped items — it never breaks blocks or changes the time of day.)*

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `pullRadius` | `100.0` | `10.0` – `300.0` | How far away (in blocks) the black hole pulls mobs, players, projectiles, and items. |
| `pullStrength` | `0.12` | `0.01` – `2.0` | How strongly targets are pulled inward. |
| `tidalDamage` | `0.08` | `0.01` – `1.0` | Percent of Max HP dealt every `0.4s` near the center (`0.08` = 8% of Max HP). |
| `blastDamage` | `800.0` | `10.0` – `10000.0` | Base damage of the final collapse explosion *(grows up to 2× stronger as it swallows targets)*. |
| `blastRadius` | `32.0` | `5.0` – `200.0` | Explosion radius (in blocks) of the final collapse. |
| `castRange` | `56.0` | `16.0` – `128.0` | How far away (in blocks) you can aim and summon Gargantua. |
| `lifetimeTicks` | `1200` | `200` – `2400` | How long Gargantua lasts before collapsing (`1200` = 60 seconds). |
| `maxTidalDamageCap` | `200.0` | `10.0` – `10000.0` | Maximum tidal damage per tick near the center (prevents one-shotting ultra-high-HP modded bosses). |

---

### 4.2 Flight Magic (`[flight]` — 10 Options)
> **How Flight Mana Cost Works:** Higher spell levels save mana per second. By default (`scaleCostWithMotion = true`), flying fast or very high above the ground uses extra mana. If you run out of mana mid-air, you automatically get **Slow Falling** so you land safely.

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `baseManaPerSec` | `30.0` | `5.0` – `200.0` | Base mana used per second at Flight Level 1. |
| `manaSavePerLevel` | `3.0` | `0.0` – `10.0` | Mana per second saved for each higher Flight spell level (never drops below `1.0`/sec). |
| `scaleCostWithMotion` | `true` | `true` / `false` | If `true`, sprinting, fast flying, and soaring high above the ground cost extra mana. |
| `speedCostPower` | `1.8` | `1.0` – `3.0` | How sharply mana cost ramps up as you fly faster. |
| `maxSpeedScale` | `3.0` | `1.0` – `20.0` | Maximum mana cost multiplier from speed. |
| `heightCostPower` | `1.7` | `1.0` – `3.0` | How sharply mana cost ramps up the higher you fly above the ground. |
| `maxHeightScale` | `4.0` | `1.0` – `30.0` | Maximum mana cost multiplier from altitude. |
| `emptyManaSafeTicks` | `70` | `0` – `200` | How long Slow Falling lasts if your mana runs out mid-air (`70` = 3.5 seconds; `0` = off). |
| `autoFlyInAir` | `true` | `true` / `false` | Automatically hovers when you jump into the air with Flight active *(won't interrupt horses, Elytra, swimming, or ladders)*. Turn off to use standard double-tap Space. |
| `showFlightHud` | `true` | `true` / `false` | Shows the winged Flight status bar (mana drain, height, speed) above your health/mana bar. |

---

### 4.3 Zoltraak, Convergent & Great Zoltraak Beams (`[beams]` — 19 Options)

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `beamRange` | `128.0` | `16.0` – `256.0` | Maximum range (in blocks) of standard and Corrupted Zoltraak. |
| `greatBeamRange` | `192.0` | `32.0` – `512.0` | Maximum range (in blocks) of crouch-charged Great Zoltraak. |
| `beamChargeTicks` | `18` | `8` – `30` | Short warm-up time before single Zoltraak fires (`18` = 0.9 seconds), giving targets a fair moment to react with a shield. |
| `beamDamageScale` | `1.0` | `0.1` – `10.0` | Overall damage multiplier for all Zoltraak beams (`0.5` = half damage, `2.0` = double). |
| `beamSplashRadius` | `12.0` | `0.0` – `32.0` | Area damage radius (in blocks) when standard or Corrupted Zoltraak hits something (`0.0` = direct hit only). |
| `greatBeamSplashRadius` | `21.0` | `0.0` – `48.0` | Area damage radius (in blocks) when Great Zoltraak hits something (`0.0` = direct hit only). |
| `corruptedBarrierMultiplier` | `1.5` | `1.0` – `5.0` | Extra damage multiplier that Corrupted Zoltraak & Corrupted Barrage deal to Defense Barriers (`1.5` = breaks shields 50% faster). |
| `breakShieldOnHit` | `true` | `true` / `false` | Allows Zoltraak beams to disable vanilla Minecraft shields on hit. |
| `blackWitherTicks` | `120` | `0` – `600` | How long the Wither effect from Corrupted Zoltraak lasts (`120` = 6 seconds). |
| `protectAllies` | `true` | `true` / `false` | Prevents your spells from hurting teammates, allies, or tamed pets. |
| `beamBreakBlocks` | `false` | `true` / `false` | Lets beams carve through solid blocks when `mobGriefing` is enabled *(off by default to protect builds; never breaks Bedrock, Obsidian, or chests/containers)*. |
| `beamBreakRadius` | `1.25` | `0.5` – `4.0` | Tunnel width (in blocks) carved when `beamBreakBlocks = true` *(Great Zoltraak is `1.85×` wider)*. |
| `beamBreakDepth` | `2` | `1` – `8` | How many solid blocks deep a standard beam can drill when `beamBreakBlocks = true` *(Great Zoltraak drills `2×` deeper)*. |
| `convergentMaxChargeTicks` | `100` | `20` – `200` | Maximum Hold-Right-Click charge time for Convergent Zoltraak (`100` = 5.0 seconds). |
| `convergentMinFireIntervalTicks` | `10` | `2` – `40` | Shortest pause between Left-Click shots while holding Convergent Zoltraak (`10` = 0.5 seconds). |
| `convergentBaseManaMultiplier` | `1.2` | `1.0` – `3.0` | Mana cost multiplier for firing Convergent Zoltraak at `0%` charge *(releasing without firing costs `0` mana)*. |
| `convergentFullChargeManaMultiplier` | `2.4` | `1.0` – `6.0` | Mana cost multiplier for firing Convergent Zoltraak at `100%` full charge. |
| `convergentMaxDamageMultiplier` | `8.0` | `1.0` – `12.0` | Damage multiplier at `100%` full charge for Convergent Zoltraak (`8.0` = `128` Human / `160` Corrupted base damage). |
| `convergentMaxSplashMultiplier` | `1.35` | `0.55` – `4.0` | Splash radius multiplier at `100%` full charge for Convergent Zoltraak. |

---

### 4.4 Rapid Barrage (`[barrage]` — 7 Options)

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `homingStrength` | `0.34` | `0.0` – `1.0` | How tightly barrage bolts curve toward locked targets (`0.0` = straight, `1.0` = sharp homing). |
| `projectileSpeed` | `3.12` | `0.5` – `6.0` | How fast barrage bolts travel (blocks per tick). |
| `lifeTicks` | `60` | `20` – `200` | How long each bolt stays in the air before fading (`60` = 3 seconds). |
| `fireIntervalTicks` | `14` | `4` – `30` | How fast the 24 magic circles sweep through a volley (`14` = 0.7 seconds; lower = faster fire rate). |
| `damageScale` | `1.0` | `0.1` – `5.0` | Overall damage multiplier for barrage bolts. |
| `splashRadius` | `1.2` | `0.0` – `4.0` | Small splash radius around each bolt impact (`0.0` = direct hit only). |
| `maxRange` | `64.0` | `16.0` – `128.0` | Maximum distance (in blocks) barrage bolts can travel and lock onto targets. |

---

### 4.5 Defense Barrier (`[barrier]` — 4 Options)

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `hpScale` | `1.0` | `0.1` – `10.0` | Overall durability multiplier for both the Front Shield (`Z`) and 360° Dome (`X`) *(the 360° Dome always has 75% of the Front Shield's durability)*. |
| `durationTicks` | `240` | `60` – `1200` | Base shield duration at Level 1 (`240` = 12 seconds; grows longer at higher spell levels). |
| `blockArrows` | `true` | `true` / `false` | Allows Defense Barriers to block arrows, tridents, and physical projectiles. |
| `blockMagic` | `true` | `true` / `false` | Allows Defense Barriers to block enemy spells, beams, and magic projectiles. |

---

### 4.6 Qual Boss (`[qual_boss]` — 9 Options)

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `baseHealth` | `750.0` | `200.0` – `10000.0` | Qual's base Max HP when fought solo. |
| `healthPerPlayer` | `350.0` | `0.0` – `2000.0` | Extra Max HP added for each additional nearby player (within 48 blocks). |
| `armor` | `18.0` | `0.0` – `100.0` | Qual's base Armor rating. |
| `armorToughness` | `6.0` | `0.0` – `50.0` | Qual's base Armor Toughness. |
| `damageScale` | `1.0` | `0.1` – `5.0` | Overall damage multiplier for all of Qual's attacks. |
| `restMinTicks` | `200` | `60` – `400` | Shortest pause after Qual finishes a barrage volley (`200` = 10 seconds). |
| `restMaxTicks` | `240` | `80` – `600` | Longest pause after Qual finishes a barrage volley (`240` = 12 seconds). |
| `resetDistance` | `96.0` | `32.0` – `256.0` | Distance (in blocks) before Qual stops chasing if all players run away. |
| `cataclysmicCooldownTicks` | `400` | `100` – `2400` | Cooldown between Qual's Phase 4 Cataclysmic Barrage attacks (`400` = 20 seconds). |

---

### 4.7 Staves & Relics (`[items]` — 5 Options)

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `staffCastSpeedBonus` | `0.10` | `0.0` – `1.0` | Cast speed bonus from **Frieren's Staff** (`0.10` = +10% faster casting). |
| `staffManaRegenBonus` | `0.15` | `0.0` – `2.0` | Mana regeneration bonus from **Frieren's Staff** (`0.15` = +15% faster mana regen). |
| `watchRadius` | `16.0` | `4.0` – `64.0` | Bubble radius (in blocks) of the **Chronos Time Watch** time-slow ability. |
| `watchDurationTicks` | `200` | `20` – `400` | How long enemies stay slowed (`200` = 10 seconds; bosses are slowed for half as long). |
| `watchCooldownSec` | `60` | `10` – `600` | Cooldown (in seconds) before you can activate the **Chronos Time Watch** again. |

---

### 4.8 Explosion Magic (`[explosion_magic]` — 12 Options)

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `explosionDamageScale` | `1.0` | `0.1` – `5.0` | Overall damage multiplier for Explosion Magic. |
| `explosionRadius` | `22.0` | `8.0` – `48.0` | Blast damage and crater radius (in blocks). |
| `explosionBreakBlocks` | `false` | `true` / `false` | Carves a volcanic crater when `mobGriefing` is enabled *(off by default to protect builds; respects land claims, spawn protection, Bedrock, Obsidian, and chests)*. |
| `explosionCraterDepth` | `6.0` | `1.0` – `16.0` | How deep the center of the crater is (in blocks). |
| `explosionVolcanicCrater` | `true` | `true` / `false` | Turns the crater floor into scorched blackstone, basalt, and glowing magma cracks. |
| `explosionCraterFire` | `true` | `true` / `false` | Leaves scattered flames across the crater *(requires `explosionVolcanicCrater = true`)*. |
| `explosionDrainMana` | `true` | `true` / `false` | Drains all remaining mana to `0` after casting in Survival mode. |
| `explosionExhaustionEnabled` | `true` | `true` / `false` | Applies brief exhaustion (Slowness, Weakness, Mining Fatigue) after casting in Survival mode. |
| `explosionExhaustionTicks` | `100` | `20` – `400` | How long post-cast exhaustion lasts (`100` = 5 seconds). |
| `explosionCastTimeTicks` | `110` | `40` – `240` | Chanting / charge time before Explosion fires (`110` = 5.5 seconds). |
| `explosionAnimationScale` | `1.0` | `0.5` – `2.5` | How long the explosion animation plays (`1.0` = ~11 seconds, `2.0` = extra slow & dramatic). |
| `explosionCastRange` | `72.0` | `16.0` – `160.0` | Maximum distance (in blocks) you can target with Explosion Magic. |

---

### 4.9 Multiplayer & Server Rules (`[server_rules]` — 9 Options)

| Setting Name | Default | Allowed Values | What It Does |
| :--- | :---: | :---: | :--- |
| `pvpDamageMultiplier` | `1.0` | `0.0` – `5.0` | Damage multiplier when a mod spell hits another player (`0.0` = no PvP spell damage; `0.5` = half PvP damage). |
| `maxActiveGargantuasPerLevel` | `2` | `0` – `16` | Max active Gargantuas allowed at the same time per dimension (`0` = unlimited). |
| `maxActiveExplosionsPerLevel` | `3` | `0` – `16` | Max active Explosion casts allowed at the same time per dimension (`0` = unlimited). |
| `disabledSpellDimensions` | `[]` | List of dimension IDs | Dimensions (e.g., `["minecraft:the_end"]`) where Survival players cannot cast mod spells or use Flight. |
| `disabledUltimateDimensions` | `[]` | List of dimension IDs | Dimensions where Survival players cannot cast Gargantua or Explosion Magic. |
| `disabledFlightDimensions` | `[]` | List of dimension IDs | Dimensions where Survival players cannot use Flight Magic *(entering while flying safely lands you with Slow Falling)*. |
| `allowInventorySpellbookHotkeys` | `true` | `true` / `false` | Allows `X` (360° Dome), `Z` (Front Shield), and `V` (Flight) to work with a spellbook in your backpack (`false` requires it to be equipped in your Curios slot or held in hand). |
| `qualRaidBonusDrops` | `true` | `true` / `false` | Drops extra boss materials when multiple players defeat Qual or Spiegel together. |
| `gargantuaMaxEntitiesPerTick` | `128` | `16` – `1024` | Max mobs/items pulled per tick by one Gargantua (helps keep servers lag-free in crowded areas). |

---

### 4.10 Spiegel Boss, Mirror Clone & Privilege Relic (`[spiegel]` — 16 Options)

| Setting Name | Default | Range / Values | What It Does |
| :--- | :---: | :---: | :--- |
| `spiegelEnabled` | `true` | `true` / `false` | Enables or disables the Spiegel Mirror Pedestal boss fight. |
| `spiegelCoreHealth` | `30.0` | `10.0` – `500.0` | Max HP of the Spiegel Crystal Core. |
| `spiegelExposedSeconds` | `30` | `5` – `120` | How many seconds the Crystal Core stays vulnerable after you defeat the Frieren Echo. |
| `spiegelBlindspotStrikeEnabled` | `true` | `true` / `false` | Lets stealth players (wearing the Mana Concealment Pendant or using Mirror Clone Swap) damage the Crystal Core during Frieren Echo's brief blindspot window. |
| `spiegelBlindspotMaxDamage` | `10.0` | `2.0` – `100.0` | Maximum damage a player can deal to the Crystal Core in one blindspot window. |
| `frierenEchoBaseHealth` | `260.0` | `80.0` – `2000.0` | Frieren Echo's base Max HP in a solo fight. |
| `frierenEchoHealthPerPlayer` | `90.0` | `0.0` – `500.0` | Extra Max HP added to Frieren Echo for each extra player in the arena (capped at `620.0`). |
| `frierenEchoDamageScale` | `1.0` | `0.25` – `3.0` | Overall damage multiplier for Frieren Echo's attacks. |
| `mirrorCloneMaxHealthCap` | `180.0` | `50.0` – `1000.0` | Maximum HP a Mirror Clone can copy from a player (prevents unkillable clones with modded health boosts). |
| `mirrorCloneMaxPerCore` | `3` | `0` – `8` | Max player Mirror Clones one Spiegel boss can summon at once (`0` = no player clones). |
| `maxActiveSpiegelCoresPerLevel` | `2` | `0` – `16` | Max simultaneous Spiegel fights per dimension (`0` = unlimited). |
| `spiegelPedestalResetSeconds` | `300` | `0` – `7200` | Cooldown (in seconds) before a dormant Spiegel Pedestal can be recharged with an Arcane Mana Crystal (`300` = 5 minutes). |
| `mirrorCloneBlacklistedSpells` | `[]` | List of spell IDs | Extra spell IDs (e.g., `["modid:spell_name"]`) that Mirror Clones are never allowed to copy. |
| `maxActivePlayerMirrorClonesPerLevel` | `6` | `0` – `32` | Max player-summoned Mirror Clones allowed at the same time per dimension (`0` = unlimited). |
| `mirrorCloneSummonDamageScale` | `0.45` | `0.10` – `1.50` | How strong a player-summoned Mirror Clone's spells are compared to yours (`0.45` = 45% of your spell power). |
| `firstClassPrivilegeCooldownRefundTicks` | `30` | `0` – `200` | Cooldown time refunded on Defense Magic when **First-Class Mage Privilege** triggers (`30` = 1.5 seconds; `0` = off). |

---

### 4.11 Ruins of the King's Tomb (`[kings_tomb]` — 4 Options)

| Setting Name | Default | Range | What It Does |
| :--- | :---: | :---: | :--- |
| `allowBreakVaultWalls` | `false` | `true` / `false` | Lets Survival players mine the **Tomb Warded Stone** protecting the Royal Treasury (`false` = you must defeat Spiegel to unlock the vault). |
| `relockVaultOnPedestalReset` | `false` | `true` / `false` | If `true`, recharging the dungeon's Spiegel Pedestal closes and relocks the giant Vault Gate for the next group. |
| `minSpawnDistanceBlocks` | `1500` | `256` – `8000` | Default minimum distance from `(0, 0)` where the unique King's Tomb spawns *(to change this for a new world, see `MODPACK_SERVER_GUIDE.md`)*. |
| `maxSpawnDistanceBlocks` | `1700` | `512` – `12000` | Default maximum distance from `(0, 0)` where the unique King's Tomb spawns *(to change this for a new world, see `MODPACK_SERVER_GUIDE.md`)*. |

---

## 5. Common Questions (FAQ)

1. **Why don't I see damage, block breaking, or boss HP when I press `\` in-game?**
   The `\` menu only changes your own screen and sound (`zoltraak_cinematic-client.toml`). Gameplay settings live in `config/zoltraak_cinematic-common.toml`.

2. **Why don't Zoltraak, Explosion, or Gargantua break blocks?**
   To keep your builds safe, **Gargantua never breaks blocks**, and block breaking for **Zoltraak** and **Explosion** is turned **off by default**. If you want destruction turned on, set `beamBreakBlocks = true` or `explosionBreakBlocks = true` in `config/zoltraak_cinematic-common.toml` and make sure `/gamerule mobGriefing` is `true`.

3. **I changed `zoltraak_cinematic-common.toml` on my PC, why didn't it change on my friend's server?**
   In multiplayer, the **server's** `config/zoltraak_cinematic-common.toml` is always in charge. Ask the server owner to edit it on the server.

4. **Gargantua or Explosion drops my FPS — what should I turn down first?**
   Press **`\`** and change these in order for the biggest FPS boost:
   1. **Shaders tab:** Set `blackHoleQuality` to `"LOW"` and `diskSize` to `14.0`
   2. **Shaders tab:** Turn `worldGlow` to `"OFF"` and `lightBending` to `false`
   3. **Explosion tab:** Lower `goldSparkCount`, `fourPointStarCount`, and `parabolaStreamCount`

5. **Why does Flight Magic keep hovering automatically when I jump? How do I turn that off?**
   Set `autoFlyInAir = false` under `[flight]` in `config/zoltraak_cinematic-common.toml` to use normal double-tap Space flight instead.

6. **My Defense Barrier blocks my view in first-person.**
   Press **`\`** → **Barrier** tab → set **Barrier View** to **`EDGE_ONLY`** (or lower **Barrier Opacity** to `15%–25%`). Other players will still see your full shield.

7. **How do I skip or turn off spell camera cutscenes?**
   Press **Spacebar** anytime to skip a cutscene, or press **`\`** → **Camera** tab → turn **Cutscene Camera** (`cutsceneCamera`) off permanently.

8. **Can I change a specific spell's mana cost, cooldown, or disable one spell?**
   Yes! Individual spell mana, cooldowns, max levels, and enable/disable toggles are managed in **`config/irons_spellbooks-server.toml`**. See **[`MODPACK_SERVER_GUIDE.md`](MODPACK_SERVER_GUIDE.md#4-layer-2--per-spell-balance-via-irons-spellbooks)** for copy-paste examples.

---

## 6. Modpack Makers & Server Developers

If you are building a **modpack** or customizing a **dedicated server** with **Datapacks**, **Recipes**, **Loot Tables**, **King's Tomb Worldgen**, **Iron's Spellbooks Spell Overrides**, **KubeJS Scripts**, or **Server Events**, head over to:

- **[`MODPACK_SERVER_GUIDE.md`](MODPACK_SERVER_GUIDE.md)** — Full Customization Scope Matrix, NeoForge `1.21.1` vs Forge `1.20.1` path reference, all Datapack tags/loot/recipes/worldgen examples, all `13` Native Server Events + KubeJS Cookbook, pre-launch QA commands, and modpack licensing rules.
