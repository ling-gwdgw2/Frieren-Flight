<!-- Copyright (c) 2026 Aling7788565. All Rights Reserved. -->
# Zoltraak: Cinematic Edition v4.0 — Vulkan & Multi-Backend Client Visual QA Guide

**Target Instance:** `F:\CurseForge\Instances\26.4` (Minecraft `26.4` "Deep Freeze" • NeoForge `26.4.0.34-beta+` • JDK 25)  
**Target Artifact:** `zoltraak_cinematic-neoforge-26.4-4.0.0-beta.1.jar`  
**Vulkan SDK Validation Tool:** `C:\VulkanSDK\1.4.370.0\Bin\vkconfig.exe`

This runbook verifies visual parity, Reverse-Z correctness, Vulkan NDC depth safety, VRAM cleanup, and gameplay ergonomics across all **3 graphics backends/modes** before final public release.

---

## 1. Deploy Verified JAR & Enable Khronos Vulkan Validation Layers

### Step 1A — Deploy Built JAR into CurseForge `26.4`
```powershell
cd "F:\project\Minecraft my mod\Zoltraak Cinematic\Zoltraak Cinematic Edition 26.4 Vulkan"
python build_v4.py --deploy
```
Confirm only stale `zoltraak_cinematic-*.jar` files were replaced in `F:\CurseForge\Instances\26.4\mods\` and that `sodium`, `iris`, and any other installed mods remain untouched.

### Step 1B — Enable Khronos Vulkan Validation Layers (`vkconfig.exe`)
1. Launch **`C:\VulkanSDK\1.4.370.0\Bin\vkconfig.exe`** **before** starting Minecraft 26.4.
2. Under **Vulkan Loader Configuration**, select the **`Validation`** preset (enable **Core Checks**, **Synchronization Validation**, and **Object Lifetimes**; route output to **Debug Output / Standard Output** or a dedicated log file such as `vk_validation.log`).
3. Keep `vkconfig.exe` running while launching `F:\CurseForge\Instances\26.4` in **Prefer Vulkan** mode.
4. After completing Section 3 (including window resize, Overworld ↔ Nether dimension swap, and clean game exit), verify **0 validation errors and 0 leaked Vulkan objects**:
```powershell
# Inspect latest MC client log + optional vk_validation.log
$log = "F:\CurseForge\Instances\26.4\logs\latest.log"
Select-String -Path $log -Pattern "VUID-|Validation Error|UNASSIGNED-|VK_ERROR|ShaderCompileException|PipelineValidator|ZoltraakCinematic"
```
**Pass Criteria:**
- **0** `VUID-*` / `Validation Error` / `VK_ERROR_*` / `ShaderCompileException` / `PipelineValidator` entries.
- **0** leaked `VkImage`, `VkImageView`, `VkBuffer`, `VkSampler`, or `VkDeviceMemory` warnings on clean shutdown (confirming `AutoCloseable` cleanup in `GargantuaPostProcessor`, `ExplosionPostProcessor`, `ZoltraakImpactPostProcessor`, and `ZoltraakRenderPass`).

> **Note:** Disable the `Validation` preset in `vkconfig.exe` after QA for normal high-FPS gameplay.

---

## 2. 3-Mode Visual Parity Matrix

Run the Section 3 checklist in a fresh Creative test world (`Superflat` or `Default` Overworld) across all **3 modes** and verify 1:1 visual parity:

| Mode | Graphics Backend / Setup | Key Things to Verify |
| :--- | :--- | :--- |
| **Mode 1 — Prefer Vulkan (Default)** | Video Settings → Graphics Backend: **Vulkan** (Shaderpack OFF) + `vkconfig` Validation ON | Reverse-Z depth testing, `RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` (`[0, 1]`), 6-mip `RGBA16_FLOAT` HDR Gargantua, 0 validation errors, 0 VRAM leaks |
| **Mode 2 — Prefer OpenGL Fallback** | Video Settings → Graphics Backend: **OpenGL** (Shaderpack OFF) | SPIRV-Cross `GlPipelineRecompiler` push constants (`_push_constants`), OpenGL `[-1, 1]` NDC depth reconstruction & pyroclast near-clip parity, identical orientation (no Y-flip) |
| **Mode 3 — Iris `1.12.5` Vulkan Shaderpack + Sodium `0.9.4`** | Graphics Backend: **Vulkan**, Iris `1.12.5` shaderpack **ENABLED**, Sodium `0.9.4` installed | `IrisRenderpearlBridge` `GpuTextureView` depth occlusion (`depthtex0`/`depthtex1`), `AfterWeather` emissive pass, `worldGlow = SHADERS_ONLY`, and **Video Settings → Zoltraak** (`ZoltraakSodiumConfig`) live slider sync |

---

## 3. Copy-Paste In-Game Visual QA Checklist (8 Test Blocks)

### Quick Setup Commands (Grant Staff, Grimoires, Relics & Scrolls)
```mcfunction
/give @s zoltraak_cinematic:frieren_staff
/give @s zoltraak_cinematic:elder_sage_grimoire
/give @s zoltraak_cinematic:ordinary_grimoire
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:zoltraak",level:5}]
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:corrupted_zoltraak",level:5}]
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:convergent_zoltraak",level:1}]
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:corrupted_convergent_zoltraak",level:1}]
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:zoltraak_barrage",level:5}]
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:defense",level:5}]
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:flight",level:5}]
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:explosion",level:1}]
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:gargantua",level:1}]
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:mirror_refraction",level:5}]
/give @s zoltraak_cinematic:spell_scroll[zoltraak_cinematic:spell_scroll={spell_id:"zoltraak_cinematic:mirror_clone",level:5}]
```

---

### Check 1 — Reverse-Z First-Person Beams & Defense Barrier Dome (0 Far-Clipping)
1. Press **`\`** → **Barrier** tab and test all 3 `firstPersonBeamStyle` options (`STAFF_BEAM`, `WORLD_POV`, `OVER_SHOULDER`) while casting `zoltraak`, `corrupted_zoltraak`, and crouch-charged **Great Zoltraak** (`Sneak + Cast`).
2. Tap **`X`** (directional hex shield) and double-tap **`X`** (360° Geodesic Dome); cycle `barrierView` (`CENTER_FADE` / `MINIMAL` / `EDGE_ONLY` / `FULL`).
3. **Verify:**
   - Distant beam segments (`128m–192m`) and far edges of the 360° Defense Barrier show **zero far-plane clipping or Z-fighting** (`CompareOp.GREATER_THAN_OR_EQUAL`).
   - Beams are properly occluded behind solid foreground walls/pillars, while still visible through water/clouds (`AfterLevel` deferred replay).
   - Corrupted Zoltraak displays the `#05030A` Void-Black Fresnel core + indigo sparks + outer Ice-Cyan sheath (`48B` push constants intact on both Vulkan & OpenGL).

### Check 2 — Pyroclast Clouds From INSIDE the Cloud (`explosion_pyroclast` & `zoltraak_pyroclast`)
1. Fire `zoltraak` / `corrupted_zoltraak` at a nearby wall or ground `4–6` blocks away and immediately walk/fly **straight inside** the expanding 3D cel-shaded pyroclast impact sphere.
2. Cast **`explosion`** at your feet (`10–15` blocks ahead) and fly **inside** the rising mushroom cloud & pyroclast cap.
3. **Verify:**
   - **Zero near-plane disappearance or black cutouts** when the camera sits inside the pyroclast mesh (`RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` + `ProjMat[3][2]` projection-aware clamp: under MC 26.4 default **Reverse-Z** `ProjMat[3][2] > 0.0`, `gl_Position.z = 0.98 * gl_Position.w` on Vulkan / `0.96 * gl_Position.w` on OpenGL; under **Forward-Z** `ProjMat[3][2] <= 0.0`, `0.02 * gl_Position.w` on Vulkan / `-0.96 * gl_Position.w` on OpenGL).
   - 3-band cel-shaded volume looks identical between Vulkan and OpenGL fallback.

### Check 3 — Gargantua HDR 6-Mip Bloom, Depth Occlusion & VRAM Lifecycle Cleanup
1. Aim at a mountain/building `30–50` blocks away and run:
   ```mcfunction
   /zoltraak gargantua
   ```
   *(Also cast `gargantua` via Grimoire/Staff to verify the 4.0s incantation cutscene camera, dual-arm `PlayerModelPoseMixin` channeling posture in 3rd-person, `Spacebar` cutscene skip, and horizon preview disk/sphere.)*
2. While Gargantua is active:
   - Strafe behind a foreground stone pillar/tree to test **depth occlusion** (foreground blocks cleanly occlude the black hole and accretion disk — no X-ray bleed or inverted depth!).
   - **Resize the Minecraft window** (drag corner or toggle `F11` fullscreen twice) while Gargantua is rendering.
   - Change `blackHoleQuality` (`LOW` → `ULTRA`) and `diskSize` live via `\`.
   - Teleport to the Nether and back (`/execute in minecraft:the_nether run tp @s ~ ~ ~` → `/execute in minecraft:overworld run tp @s ~ ~ ~`) to trigger `LevelEvent.Unload` VRAM cleanup, then cast `/zoltraak gargantua` again.
3. **Verify:**
   - Smooth, banding-free 6-mip `RGBA16_FLOAT` HDR bloom, gravitational light bending, and Relativistic Hypernova collapse jets.
   - Zero crash, flicker, black frame, or `vkconfig` validation/leak warning across window resize, `F11`, and dimension switches.

### Check 4 — Explosion Magic Firelight, God Rays & Sky Eclipse
1. Cast **`explosion`** during **daytime** (`/time set noon`) targeting open terrain `35–50` blocks away, then repeat at **night** (`/time set midnight`).
2. **Verify:**
   - 8 stacked sky vortex circles, rising golden sparks/stars, 3D Heavens Pillar, `"Ma"` vacuum implosion, daytime **Sky Eclipse**, radial shockwave refraction + RGB fringe, volumetric god rays, and terrain firelight all align accurately with world depth (no inverted Y-axis or offset firelight on Vulkan vs OpenGL).
   - Under Iris `1.12.5`, confirm firelight and shockwave blend cleanly without washed-out double-brightening.

### Check 5 — Spiegel Core SDF v3 (All 5 States), Mirror Clone Sheen, Frieren Echo & King's Tomb Vault Gate
1. Locate and inspect the unique 1-per-world dungeon:
   ```mcfunction
   /locate structure zoltraak_cinematic:ruins_of_the_kings_tomb
   ```
   Teleport to the returned coordinates, descend into the **Spiegel Rotunda**, and right-click the **Spiegel Mirror Pedestal** (or summon directly with `/summon zoltraak_cinematic:spiegel_core ~ ~2 ~`).
2. **Verify all 5 `spiegel_core_sdf` (`112B` push-constant) visual states:**
   - **`SEALED`**: Faceted amethyst crystal with Gothic filigree, suspended counter-rotating heart, 2 counter-tilted 3D seal rings, and 1–4 orbiting clone satellite shards (inspect from above AND from directly underneath — zero dark silhouette normal bug!).
   - **`DEFLECT_FLASH`**: Hit the sealed core to trigger the Sakuga silhouette flash & diagonal cross-slashes.
   - **`BLINDSPOT`**: Fight **Frieren Echo** to Phase 2 (`<60% HP`) to verify ice-cyan expanded seal rings + harmonic warning ripples + Unified `0.80x` Spiegel Boss Bar crystal badge & `2.2s` Blindspot spotlight.
   - **`EXPOSED`**: Defeat Frieren Echo to verify vanished seal rings + glowing crimson-magenta core cracks + `30s` countdown bar.
   - **`SHATTER_DEATH`**: Shatter the exposed core to verify 8-octant cleavage burst and automatic unsealing of the `7×9` **King's Vault Gate** (`KingsVaultDoorRenderer`, twin bronze astrolabe leaves parting smoothly over `2.5s`).
3. **Verify `MirrorHumanoidRenderer` (`MirrorHumanoidRenderState` fix):**
   - **Frieren Echo** renders with the `64×64` slim `frieren_echo.png` skin (NOT vanilla Steve!) and holds `Frieren's Staff`.
   - **Mirror Clone** copies your exact player skin & slim/wide arm width with the `32B` `mirror_clone` liquid-mercury Fresnel sheen shader.

### Check 6 — Qual Boss Built-In Pure-Java Keyframe Engine (Zero GeckoLib)
1. Place `zoltraak_cinematic:qual_sealing_stone` and right-click it to watch the 5-second unsealing fire column + magic circle ritual, or summon Qual directly:
   ```mcfunction
   /summon zoltraak_cinematic:qual_boss ~ ~1 ~
   ```
2. **Verify:**
   - Full sculpted `94`-cube / `27`-bone Qual rig renders cleanly with **zero inverted faces / missing limbs / broken UV seams**.
   - All **6 animation clips** (`idle`, `hover`, `cast_beam`, `cast_barrage`, `cast_cataclysmic`, `death`) interpolate smoothly without snapping.
   - **3D head tracking** follows nearby players smoothly within `±45°` pitch / `±30°` yaw.
   - Full-bright **emissive glowmask** (`qual_boss_glowmask.png`) illuminates eyes & palm runes cleanly in darkness (`/time set midnight`).
   - Compact `0.80x` 16-bit Qual Boss Bar displays 4-phase Demon-Eye crown and Phase 4 animated void-plasma bar.

### Check 7 — Convergent Zoltraak Hold-RMB/Click-LMB, Crosshair Gauge & Mirror Clone Recast Swap
1. Inscribe `convergent_zoltraak` and `corrupted_convergent_zoltraak` into your Grimoire/Staff.
2. **Hold Right-Click** and watch the persistent anime-scale 3D magic circle + 16-bit **Crosshair Charge Gauge** fill from `0.0s → 5.0s` (with `30%`/`70%` tier pips and mana affordability cap notch).
3. **Click Left-Click** at `10%`, `50%`, and `100%` charge to confirm continuous thickness/VFX scaling, recoil-welded zero-gap beam emergence, and the `0.50s` rechamber sweep. Release RMB without firing to confirm `0` mana spent.
4. Cast **`mirror_clone`** (Cast 1 spawns allied decoy) → cast **`mirror_clone`** again (Cast 2 swaps positions + 5-block shatter burst + Blindspot Stealth) and watch the Standalone Arcane HUD Recast indicator update cleanly.
5. Cast **`mirror_refraction`** (`16B` push-constant octagonal water-mirror shader) and verify hostile projectiles & beams reflect cleanly.

### Check 8 — Arcane Grimoire UI, 12 Animated Scrolls, 5 Relics, 5 Tooltip Themes, Sodium `0.9.4` & SDL Keybinds
1. Grant all 5 Relics:
   ```mcfunction
   /give @s zoltraak_cinematic:mirror_lotus_ring
   /give @s zoltraak_cinematic:mana_concealment_pendant
   /give @s zoltraak_cinematic:corruption_core
   /give @s zoltraak_cinematic:chronos_dilatation_watch
   /give @s zoltraak_cinematic:first_class_privilege
   ```
2. **`Sneak + Right-Click`** your Grimoire/Staff to open **`ArcaneGrimoireScreen`**:
   - Inscribe scrolls, scroll/select spells in the right drawer, extract an unlocked spell (`×`), and slot relics into the **4 built-in Relic Slots** (`R`, `N`, `C`, `E`).
3. Open the **Zoltraak: Cinematic Edition** Creative Tab and hover over items to verify:
   - All **12** `spell_scroll` variants animate smoothly with distinct 12-frame `32×32` textures (Data-Driven `SelectItemModelProperty`, zero fallback scroll unless unconfigured).
   - Both `qual_spawn_egg` and `spiegel_spawn_egg` display their bespoke `32×32` textures.
   - All **5** 16-bit tooltip themes render cleanly without clipped Thai/English text (`ZOLTRAAK` Gold Crescent, `CORRUPTED` Qual Horns, `GARGANTUA` Astrolabe, `EXPLOSION` Crimson Spire, `SPIEGEL` Silver-Amethyst).
4. Test all **5 SDL keybinds** (`R` cast/cancel, `C` / `Hold C + Scroll` cycle spell, `X` defense, `V` flight + Winged Frieren Flight HUD, `\` 6-tab Studio Config UI) and open **Options → Video Settings → Zoltraak** under **Sodium `0.9.4`** to verify live slider persistence.

---

## 4. Sign-Off Record Template

| Test Mode | Checks 1–8 Pass? | Vulkan Validation Errors | VRAM Leaks on Resize/Unload/Exit | Notes |
| :--- | :---: | :---: | :---: | :--- |
| **Prefer Vulkan (Default)** | ☐ | ☐ `0` | ☐ `0` | |
| **Prefer OpenGL Fallback** | ☐ | N/A | ☐ `0` | |
| **Iris `1.12.5` + Sodium `0.9.4`** | ☐ | ☐ `0` | ☐ `0` | |
