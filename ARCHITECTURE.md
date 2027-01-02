<!-- Copyright (c) 2026 Aling7788565. All Rights Reserved. -->
# Zoltraak: Cinematic Edition v4.0 — Architecture & Technical Specification

**Version:** `4.0.0-beta.1` | **Minecraft:** `26.4` ("Deep Freeze", Unobfuscated) | **Mod Loader:** NeoForge `26.4+` (`26.4.0.34-beta`) | **Graphics:** Vulkan `1.2+` (Default) & OpenGL Fallback via Mojang Renderpearl | **Runtime:** JDK `25` (Bytecode Major `69`) | **Required Third-Party Dependencies:** `0` (100% Standalone)

> Related documentation:
> [README.md](README.md) • [CONFIG_GUIDE.md](CONFIG_GUIDE.md) • [CHANGELOG.md](CHANGELOG.md) • [docs/VULKAN_CLIENT_QA_GUIDE.md](docs/VULKAN_CLIENT_QA_GUIDE.md) • [docs/MC_26_4_BYTECODE_CONTRACTS.md](docs/MC_26_4_BYTECODE_CONTRACTS.md) • [MIGRATION_BLUEPRINT.md](MIGRATION_BLUEPRINT.md) • [LICENSE](LICENSE) • [NOTICE.txt](NOTICE.txt)

---

## 1. Executive Summary & v4.0 Inventory

**Zoltraak: Cinematic Edition v4.0** is a clean-room generational rewrite of `zoltraak_cinematic` designed around four non-negotiable engineering pillars:

1. **Zero Required Third-Party Dependencies**: Boots and runs completely standalone on pure NeoForge `26.4` via the built-in **Standalone Arcane Core (`arcane/**`)**, built-in **Pure-Java Qual Boss Bedrock Keyframe Engine (`logic/geo/*`)**, and Curios-optional **`IRelicSlotProvider`**.
2. **Vulkan-First, Zero-OpenGL Renderpearl Graphics**: Eliminates all `269` lines of legacy LWJGL `GL11..30` / `GlStateManager` code. Every world shader, HDR bloom pass, post-processor, and shaderpack bridge routes through `com.mojang.renderpearl` (`GpuDevice`, `CommandEncoder`, `RenderPass`, `GpuTextureView`, `MappableRingBuffer`, `Std140Builder`) and **Shaderc → SPIR-V** (`128/128` dual-macro passes covering both Vulkan `Z ∈ [0, 1]` and OpenGL `Z ∈ [-1, 1]`).
3. **Strict Entity-Free Extraction / Submission Split**: All `11` `EntityRenderer`s, `3` `BlockEntityRenderer`s, `ZoltraakRenderPass`, and `PlayerModelPoseMixin` extract immutable `RenderState` snapshots during extraction and hold **0 live `Entity` / `BlockEntity` / `Level` references** during GPU submission.
4. **Pure-Java Domain Isolation & 6-Gate Hard Verification**: Core domain math (`logic/*`, `logic/geo/*`, `arcane/logic/*`, `api/light/*`, `api/event/*`) compiles with zero Minecraft/NeoForge JARs and is guarded by `build_v4.py`'s **6 Hard Gates**, OW2 ASM `9.11` `BytecodeLinkVerifierV4`, Pure-Java + Python automated unit suites, and live headless Dedicated Server `26.4` QA (`tools_v4/run_server_test_v4.py`).

### Verified Codebase Inventory Snapshot (`4.0.0-beta.1`)
| Dimension | Verified v4.0 Count | Notes |
| :--- | :---: | :--- |
| **Java Main Sources → Classes** | **`246` files → `420` classes** | JDK 25 `--release 25` (max classfile major `69`), `0` SRG / `0` refmaps |
| **Core SPIR-V Shaders / Pipelines** | **`32` shaders (`64` `.vsh`/`.fsh`, `0` `.json`) → `43` `RenderPipeline`s** | `17` Tier-1, `9` Tier-2 (`16B–112B` push constants), `6` Tier-3 (`std140` post), `4` aux world |
| **Standalone Magic System** | **`3` Schools • `10` Attributes • `12` Spells (`5` Cast Modes)** | `INSTANT`, `CONTINUOUS`, `LONG`, `RECAST`, `HOLD_RMB_CONVERGENT` |
| **Items & Client Item Defs** | **`24` Items • `24` `items/*.json` • `12` Animated Scrolls** | Data-driven `SpellScrollSelectProperty` + `2` bespoke `32×32` spawn eggs |
| **Entities / Blocks / Worldgen** | **`11` Entities (`11` Renderers) • `5` Blocks (`3` BERs) • `1` Unique Dungeon** | `ruins_of_the_kings_tomb` via `UniqueRingPlacement` (`AbstractSpreadingStructurePlacement`) |
| **Config / Network / Events** | **`139` Options (`35` Client + `104` Common) • `6` Payloads (`v4`) • `13` Events** | `31` S2C-synced balance fields; `ZoltraakNeoForgeEvents` bus wrappers |
| **Data, Audio, Textures & Lang** | **`20` Recipes • `6` Loot • `5` DamageTypes • `19` `.ogg` (`25` Events) • `62` PNGs • `398` EN/TH Keys** | `100%` EN/TH parity; `0` Iron's Spells or GeckoLib data refs |
| **Client Mixins** | **`2` Client-Only (`4` Verified Targets, `require = 0`)** | `CameraMixin` & `PlayerModelPoseMixin` (`0` server Mixins) |

---

## 2. High-Level v4.0 System Architecture

```mermaid
flowchart TB
    subgraph Entrypoints ["Dual-Dist Entrypoints & Config (Zero Server Dist Leaks)"]
        CommonMod["ZoltraakCinematicMod (COMMON/SERVER)"]
        ClientMod["ZoltraakClientMod (@Mod Dist.CLIENT)"]
        CommonCfg["ZoltraakCommonConfigSpec (104 Keys) + S2C Snapshot (31 Fields)"]
        ClientCfg["ZoltraakClientConfigSpec (35 Keys)"]
        CommonMod --> CommonCfg
        ClientMod --> ClientCfg
    end

    subgraph Arcane_Core ["Standalone Arcane Core (arcane/** — Zero ISS)"]
        SPI["IArcaneBackend SPI -> StandaloneArcaneBackend"]
        PlayerData["AttachmentType ArcanePlayerData (Mana, Cooldowns, Cast, Recasts, 4 Relic Slots)"]
        Spells["12 Registered Spells (5 Cast Modes) & 3 Schools & 10 Attributes"]
        CastMgr["ServerCastManager + ArcaneDamageResolver + ArcaneSpellcasterMob"]
        Grimoire["DataComponent SpellContainerData / SpellScrollData + ArcaneGrimoireMenu"]
        Relics["IRelicSlotProvider -> StandaloneRelicSlotProvider (4 Built-In Slots + Optional Curios)"]
        SPI --> PlayerData
        SPI --> Spells
        SPI --> CastMgr
        Spells --> Grimoire
        PlayerData --> Relics
    end

    subgraph Pure_Domain ["Pure-Java Domain Core (Zero MC/NeoForge JARs)"]
        Logic["logic/* (15 Classes: SpellMath, ChargeMath, Barrier, Spiegel, KingsTomb, VulkanRenderMath)"]
        GeoEngine["logic/geo/* (8 Classes: Bedrock 1.12.0 Geo + 1.8.0 Keyframe Engine for Qual Boss)"]
        LightABI["api/light/* (Arcane Light Bridge GPU ABI v2.0)"]
        EventsAPI["api/event/* (13 Pure-Java Events + ZoltraakNeoForgeEvents Wrappers)"]
    end

    subgraph World_Content ["World Content, Bosses, Worldgen & Protocol v4"]
        Entities["11 Entities (QualBoss, SpiegelCore, FrierenEcho, MirrorClone, Beams, Gargantua, Explosion, Barrier)"]
        Dungeon["Ruins of the King's Tomb (UniqueRingPlacement + 5 Blocks / 3 BlockEntities)"]
        Network["ModCinematicNetworking (Protocol v4: 4 C2S + 2 Dist-Safe S2C Payloads)"]
        QA["ZoltraakServerSelfTest (14 Cases + 200-Tick MSPT Stress)"]
    end

    subgraph Renderpearl_Client ["Renderpearl / Vulkan 1.2+ Client Pipeline (Zero Raw OpenGL)"]
        Extract["ExtractLevelRenderStateEvent -> Immutable ZoltraakLevelRenderState"]
        Pipelines["ZoltraakRenderPipelines (43 Pipelines / 32 Core SPIR-V Shaders)"]
        Renderers["11 EntityRenderers (incl. Qual Keyframe & MirrorHumanoidRenderState) + 3 BERs"]
        Pass["ZoltraakRenderPass (AfterWeather + OitTranslucent + AfterLevel Deferred Replay)"]
        Post["Post-Processors: Gargantua 6-Mip RGBA16_FLOAT HDR, Explosion, Sakuga Impact"]
        Bridge["IShaderPackBridge (VanillaRenderpearlBridge + Optional Iris 1.12.5 GpuTextureView)"]
        UX["GuiGraphicsExtractor: ArcaneGrimoireScreen, 6-Tab Config UI, HUD, 5-Theme Tooltips, SDL Input, Sodium 0.9.4"]
        Extract --> Pass
        Renderers --> Pass
        Pipelines --> Pass
        Pipelines --> Post
        Pass --> Post
        Post --> Bridge
        ClientMod --> Renderers
        ClientMod --> UX
    end

    CommonMod --> Arcane_Core
    CommonMod --> World_Content
    Arcane_Core --> Pure_Domain
    World_Content --> Pure_Domain
    ClientMod --> Renderpearl_Client
    Network --> Arcane_Core
    Network --> Renderpearl_Client
```

---

## 3. Standalone Arcane Core (`arcane/**`)

The Standalone Arcane Core replaces Iron's Spells 'n Spellbooks with a clean, server-authoritative magic engine isolated behind [`IArcaneBackend`](src/main/java/com/frierenflight/zoltraakcinematic/arcane/IArcaneBackend.java) (`ArcaneServices.get()`):

```mermaid
flowchart LR
    Input["Client Input (RMB / R / C / X / V / Hold-RMB+LMB)"] --> NetC2S["4 C2S Payloads (ArcaneCastAction, DefenseCast, FlightToggle, ZoltraakChargeAction)"]
    NetC2S --> CastMgr["ServerCastManager & SpellRuleChecks (PvP, Dimension Blacklists, Active Caps)"]
    CastMgr --> State["ArcanePlayerData (NeoForge AttachmentType, copyOnDeath)"]
    State --> Modes{"5 Cast Modes"}
    Modes --> M1["INSTANT (5): zoltraak, corrupted_zoltraak, defense, flight, mirror_refraction"]
    Modes --> M2["CONTINUOUS (2): zoltraak_barrage, corrupted_barrage"]
    Modes --> M3["LONG (2): gargantua, explosion"]
    Modes --> M4["RECAST (1): mirror_clone (ArcaneRecastTracker Cast 1 -> Cast 2 Swap)"]
    Modes --> M5["HOLD_RMB_CONVERGENT (2): convergent_zoltraak, corrupted_convergent_zoltraak"]
    State --> NetS2C["ArcaneStateSyncPayload (2-Arg Dist-Safe playToClient)"]
    NetS2C --> Hud["ZoltraakHudRenderer (Mana / Cast / Recast / Selected Spell HUD)"]
```

### Core Components
- **Player Persistence (`ModCinematicAttachments.ARCANE_PLAYER_DATA`)**: NeoForge `AttachmentType<ArcanePlayerData>` (`MapCodec` serialization + `copyOnDeath`) tracking current mana, selected spell slot, active cast timer (`ArcaneCastState`), per-spell cooldowns (`ArcaneCooldowns`), active 2-stage recasts (`ArcaneRecastTracker`), and **4 built-in Relic Slots** (`ArcaneRelicLoadout`: `ring`, `necklace`, `charm`, `extra`).
- **Schools & Attributes**: `ModCinematicSchools` registers `ordinary_magic`, `black_hole`, and `crimson_fire`. `ModCinematicAttributes` registers `10` synced `RangedAttribute`s (`max_mana`, `mana_regen`, `spell_power`, `cast_time_reduction`, `cooldown_reduction`, `spell_resist`, `zoltraak_spell_power`, `zoltraak_magic_resist`, `black_hole_spell_power`, `black_hole_magic_resist`) attached to `EntityTypes.PLAYER`.
- **MC 26.4 `DataComponent` Items & Inscription UI**:
  - `ModCinematicDataComponents` defines `spell_container` (`SpellContainerData` on `OrdinaryGrimoireItem` [10 slots], `ElderSageGrimoireItem` [12 slots], `FrierenStaffItem` [4 slots]), `spell_scroll` (`SpellScrollData`: `spell_id`, `level`, `locked` on `zoltraak_cinematic:spell_scroll`), and `casting_implement`.
  - `ArcaneGrimoireMenu` + `ArcaneGrimoireScreen` (`Sneak+RMB` on any Staff/Grimoire) let players inscribe scrolls, select/extract spells, and manage the 4 built-in Relic Slots without any external table block.
- **Spellcaster Mobs & Mirror Clone Snapshot SPI**:
  - `ArcaneSpellcasterMob extends PathfinderMob` provides cast state, cooldowns, and spellcasting pose hooks for `QualBossEntity`, `FrierenEchoEntity`, and `MirrorCloneEntity`.
  - `StandaloneSpellSnapshotProvider` implements `ISpellSnapshotProvider`, extracting inscribed spells from a target player's `SpellContainerData` and sanitizing them through pure-Java `MirrorCloneProfile`.
- **Curios-Optional Relics (`StandaloneRelicSlotProvider`)**: Checks optional Curios `10.0+` via zero-import reflection when `ModList.get().isLoaded("curios")`, and always supports the 4 built-in `ArcanePlayerData` relic slots + Offhand/Hotbar fallback so all 5 Relics work out of the box with 0 third-party mods.
- **Protocol `v4` Networking (`ModCinematicNetworking`)**: Registers `4` C2S payloads (`ArcaneCastActionPayload`, `DefenseCastPayload`, `FlightTogglePayload`, `ZoltraakChargeActionPayload`) and `2` S2C payloads (`ArcaneStateSyncPayload`, `ServerConfigSyncPayload` syncing `31` balance fields). S2C payloads use NeoForge 26.4's 2-argument `playToClient(Type, StreamCodec)` paired with client-only `RegisterClientPayloadHandlersEvent` in `ZoltraakClientMod`, guaranteeing **0 dedicated-server dist leaks**.

---

## 4. Built-In Qual Boss Bedrock Geo & Keyframe Engine (`logic/geo/*`, Zero GeckoLib)

Rather than depending on GeckoLib, v4.0 implements a zero-dependency Pure-Java Bedrock geometry and keyframe animation engine under [`logic/geo/`](src/main/java/com/frierenflight/zoltraakcinematic/logic/geo/) (`8` classes, verified by `8` unit tests in `QualGeoKeyframeTest`):

- **Parsers (`MiniJson`, `BedrockGeoParser`, `BedrockAnimationParser`)**: Parse `assets/zoltraak_cinematic/geo/entity/qual_boss.geo.json` (`format_version 1.12.0`: `27` topologically ordered bones, `94` cubes, `256×256` integer box-UV) and `animations/entity/qual_boss.animation.json` (`format_version 1.8.0`: `6` clips — `idle`, `hover`, `cast_beam`, `cast_barrage`, `cast_cataclysmic`, `death`) directly from MC `ResourceManager` with classpath fallback.
- **Evaluator (`BedrockKeyframeEvaluator`)**: Interpolates position/rotation/scale keyframes, applies clamped **3D head tracking (`±45°` pitch, `±30°` yaw)**, and computes parent-before-child column-major `4×4` world bone matrices.
- **Submission (`QualBossRenderer`)**: Extracts immutable `QualBossRenderState` (0 live `Entity` refs), converts Bedrock pixel-space bone matrices to MC block-space via chirality-preserving conjugation $M_{\text{mc}} = S(\tfrac{1}{16}) \cdot M_x \cdot M_{\text{br}} \cdot M_x$ ($M_x = \operatorname{diag}(-1, 1, 1)$, $\det = +1$, zero winding flip), emits all `94` 6-face box-UV cubes across both base cutout (`RenderTypes.entityCutout(qual_boss.png)`) and full-bright emissive glowmask (`RenderTypes.eyes(qual_boss_glowmask.png)`) passes via `SubmitNodeCollector#submitCustomGeometry`, and appends Qual's procedural dark-mana wisps, Cataclysmic vortex, and teleport shockwave ring.

---

## 5. Renderpearl / Vulkan 1.2+ Graphics Pipeline & 32 Core SPIR-V Shaders

```mermaid
flowchart TB
    subgraph Shader_Build ["Offline & Runtime SPIR-V Pipeline"]
        GLSL["32 Core GLSL 330+ Shaders (64 .vsh/.fsh, 0 .json)"]
        Glslc["Shaderc / glslc --target-env=vulkan1.2 (Dual-Macro: Vulkan [0,1] + OpenGL [-1,1])"]
        Vulkan["Vulkan 1.2+ Native SPIR-V (Default)"]
        OpenGL["OpenGL Fallback via SPIRV-Cross (GlPipelineRecompiler)"]
        GLSL --> Glslc
        Glslc --> Vulkan
        Glslc --> OpenGL
    end

    subgraph Frame_Execution ["Per-Frame Renderpearl Execution (Zero Raw OpenGL)"]
        F1["1. RenderFrameEvent.Pre: Reset Deferred Queues"]
        F2["2. ExtractLevelRenderStateEvent: Immutable ZoltraakLevelRenderState (Entities, Lights, Matrices)"]
        F3["3. Entity/BER submit(): Tier-1 via SubmitNodeCollector | Tier-2 via submitDeferredDraw (<=128B Push Constants)"]
        F4["4. AfterWeather / OitTranslucent: Iris Phase-1 Emissives & Charge/Preview Callbacks"]
        F5["5. AfterLevel: (a) Gargantua 6-Mip RGBA16_FLOAT HDR -> (b) Deferred World Replay -> (c) Explosion Post -> (d) Sakuga Impact Post"]
        Bridge["IShaderPackBridge -> GpuTextureView (VanillaRenderpearlBridge / IrisRenderpearlBridge 1.12.5)"]
        F1 --> F2 --> F3 --> F4 --> F5
        Bridge --> F5
    end
```

### 5.1 Complete 32-Shader / 43-Pipeline Matrix (`ZoltraakRenderPipelines`)
All `32` shaders use `#version 330`, `#extension GL_ARB_separate_shader_objects : require`, Mojang `#include <minecraft:...>`, explicit `layout(location = N)` across vertex inputs / varyings / fragment outputs, and Reverse-Z depth comparison (`CompareOp.GREATER_THAN_OR_EQUAL`) on world depth-tested passes:

| Tier | Shaders | Pipelines | Uniform Mechanism | Shader Stems |
| :--- | :---: | :---: | :--- | :--- |
| **Tier 1 — Standard World** | **17** | **22** *(blend variants)* | Vanilla `Projection` + `DynamicTransforms` (+ `Globals` / `Sampler0`) — **`0B`** custom | `barrage_fx`, `black_magic_circle`, `cinematic_flare`, `cinematic_singularity_corona`, `explosion_dome`, `explosion_dust_wave`, `explosion_pyroclast`, `explosion_vortex_ring`, `gargantua_disk_preview`, `gargantua_sphere_preview`, `magic_circle`, `rapid_zoltraak_bullet`, `unsealing_fire_column`, `unsealing_magic_circle`, `zoltraak_blast_dome`, `zoltraak_impact`, `zoltraak_pyroclast` |
| **Tier 2 — Custom Per-Entity** | **9** | **11** *(blend variants)* | **`layout(push_constant)`** (`16B–112B <= 128B` Vulkan guarantee) via `ZoltraakRenderPass#submitDeferredDraw` | `cinematic_photon_beam` (`48B`), `cinematic_abyssal_beam` (`48B`), `cinematic_great_photon` (`16B`), `cinematic_great_abyssal` (`16B`), `cinematic_plasma_plume` (`16B`), `defense_barrier` (`80B`), `mirror_clone` (`32B` + `Sampler0/1/2`), `mirror_refraction` (`16B`), `spiegel_core_sdf` (`112B`) |
| **Tier 3 — Fullscreen Post** | **6** | **6** | **`layout(std140)` UBO** via triple-buffered `MappableRingBuffer` + `Std140Builder`, 0-VBO fullscreen triangle `RenderPass#draw(3, 1, 0, 0)` | `gargantua` (`144B`), `gargantua_bloom_down` (`16B`), `gargantua_bloom_up` (`16B`), `gargantua_composite` (`144B`), `explosion_post` (`144B`), `zoltraak_impact_frame` (`352B`) |
| **Auxiliary World** | *(vanilla)* | **4** | Vanilla `core/position_color` & `core/position_tex_color` | `position_color_{additive,translucent}`, `magic_tex_{additive,translucent}` |
| **Total** | **32 Core** | **43 Static** | **100% SPIR-V Verified (`128/128` Dual-Macro Passes)** | `0` legacy `shaders/core/*.json` files |

### 5.2 Reverse-Z & Dual-Backend Depth Safety (`RENDERPEARL_DEPTH_IS_ZERO_TO_ONE`)
MC 26.4 `GlslCompiler` injects `#define RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` when `DeviceInfo#isZZeroToOne()` is `true` (Vulkan) and leaves it undefined on OpenGL fallback (`[-1, 1]`):
- **2 Pyroclast Shaders** (`explosion_pyroclast.vsh`, `zoltraak_pyroclast.vsh`): Branch dynamically on projection handedness (`ProjMat[3][2] > 0.0`) paired with `RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` (matching `VulkanRenderMath.pyroclastClipZ`) — under MC 26.4's default **Reverse-Z** (`ProjMat[3][2] > 0.0`), inside-cloud clip Z clamps to `0.98 * gl_Position.w` on Vulkan vs `0.96 * gl_Position.w` on OpenGL; under **Forward-Z** (`ProjMat[3][2] <= 0.0`), it clamps to `0.02 * gl_Position.w` on Vulkan vs `-0.96 * gl_Position.w` on OpenGL (preventing near-plane hardware discard on both backends).
- **4 Depth-Reconstructing Post Shaders** (`gargantua.fsh`, `gargantua_composite.fsh`, `explosion_post.fsh`, `zoltraak_impact_frame.fsh`): Reconstruct clip Z as `d` on Vulkan vs `d * 2.0 - 1.0` on OpenGL.
- **5 Depth-Biased World Shaders** (`cinematic_flare.vsh`, `zoltraak_impact.vsh`, `explosion_vortex_ring.vsh`, `explosion_dome.vsh`, `zoltraak_blast_dome.vsh`): Halve depth-bias offset under `RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` to match Vulkan's `[0, 1]` range.

### 5.3 6-Mip `RGBA16_FLOAT` HDR Gargantua, Post-Processors & `IShaderPackBridge`
- **`GargantuaPostProcessor`**: Allocates an adaptive `GpuFormat.RGBA16_FLOAT` HDR target (with automatic `RGBA8_UNORM` fallback) and ping-pong 6-mip bloom textures (`bloomDownEvenTex`/`OddTex`, `bloomUpEvenTex`/`OddTex`) with per-mip `GpuTextureView` slices (`GpuDevice#createTextureView(tex, mip, 1)`), eliminating `12` legacy OpenGL FBOs. Depth sampling uses an explicit `GpuSampler(CLAMP_TO_EDGE, NEAREST, maxLod=empty)` (zero `GL_TEXTURE_COMPARE_MODE` hacks).
- **`ExplosionPostProcessor` & `ZoltraakImpactPostProcessor`**: Copy the main color target via `CommandEncoder#copyTextureToTexture`, stream `144B` / `352B` `std140` UBOs through triple-buffered `MappableRingBuffer`s, and run with **0 GPU overhead** on idle frames.
- **Deterministic VRAM Lifecycle**: `ZoltraakClientMod` hooks `WindowResizeEvent`, `ClientPlayerNetworkEvent.LoggingOut`, `LevelEvent.Unload`, and `ClientStoppingEvent` to close and recreate/free every `GpuTexture`, `GpuTextureView`, `GpuSampler`, and `MappableRingBuffer` (`BytecodeLinkVerifierV4` enforces the lifecycle guard across all `4` Renderpearl-allocating classes).
- **`IShaderPackBridge` & Arcane Light Bridge ABI v2.0**: `ShaderPackBridgeManager` routes depth/shaderpack queries to `VanillaRenderpearlBridge` by default, or to isolated `IrisRenderpearlBridge` when Iris `1.12.5+` is loaded (`RenderTargets#getDepthTextureView(0/1)` returning Renderpearl `GpuTextureView` directly). `ZoltraakClientLightCollector` + `api/light/` + `ZoltraakArcaneLightCompat` stream physically calibrated `POINT`/`CAPSULE`/`SPOT`/`RING`/`DISC` lights to optional Arcane Light Bridge `1.1.0+`.

---

## 6. Client Modernization: Renderers, Item Definitions, GUI, Mixins, SDL & Sodium

- **11 `EntityRenderer`s & 3 `BlockEntityRenderer`s**:
  - **6 Spell / VFX EntityRenderers**: `ZoltraakRenderer` (dispatching `ZoltraakPhotonBeamRenderer`, `BlackZoltraakRenderer`, `GreatZoltraakRenderer`, `RapidZoltraakRenderer`), `ZoltraakChargeCircleRenderer`, `ZoltraakBarrageProjectileRenderer`, `DefenseBarrierRenderer` (Frequency-7 geodesic dome via `GeodesicDomeData`), `ExplosionMagicRenderer`, `GargantuaRenderer` + world-stage emitters (`ZoltraakBarrageArrayRenderer`, `ExplosionChargeRenderer`, `GargantuaPreviewRenderer`).
  - **5 Boss / Spiegel / Mirror EntityRenderers**: `QualBossRenderer` (Built-in Bedrock Keyframe Engine), `SpiegelCoreRenderer` (Two-Layer Depth-True Split Quad SDF v3, `112B` push constants), `MirrorHumanoidRenderer` (both `FrierenEchoEntity` and `MirrorCloneEntity` — using dedicated `MirrorHumanoidRenderState extends HumanoidRenderState` + `MirrorPlayerModel` so MC 26.4 `EntityRenderDispatcher#getRenderer(S)` never hijacks `AvatarRenderState` to vanilla `AvatarRenderer`!), and `MirrorRefractionRenderer` (`16B` push constants).
  - **3 `BlockEntityRenderer`s**: `QualSealingStoneRenderer`, `SpiegelPedestalRenderer`, and `KingsVaultDoorRenderer` (`7×9` Bronze Astrolabe Vault Gate).
- **24 Client Item Definitions (`assets/zoltraak_cinematic/items/*.json`)**: Replaces legacy `BakedModelWrapper` completely. `SpellScrollSelectProperty` registers `zoltraak_cinematic:spell_scroll` into `ClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE`, allowing `items/spell_scroll.json` (`minecraft:select`) to pick the exact `32×32` 12-frame animated scroll model for all `12` spells purely data-driven.
- **GUI, HUD, Tooltips & Sodium `0.9.4`**: All screens and overlays (`ArcaneGrimoireScreen`, `ZoltraakConfigScreen` 6 tabs, `ZoltraakHudRenderer` via `RegisterHudLayersEvent` + `CustomizeHudOverlayEvent.BossEventProgress`, `ZoltraakTooltipRenderer` 5 themes via `RenderTooltipEvent.Pre`) target MC 26.4 `GuiGraphicsExtractor` + `GuiPipeline.TEXTURED`. `ZoltraakSodiumConfig` implements Sodium `0.9.4+mc26.4` `ConfigEntryPoint`, discovered purely via `neoforge.mods.toml` `modproperties` (`"sodium:config_api_user"`) with **0 direct references** in `ZoltraakClientMod`.
- **SDL Input & 2 Non-Fatal Client Mixins**: `ZoltraakCinematicClientEvents` registers `5` SDL `KeyMapping`s under `KeyMapping.Category(zoltraak_cinematic:keybinds)` (`X`, `V`, `\`, `R`, `C`) with `0` GLFW imports. Only `2` non-fatal (`require = 0`) client-only Mixins exist: `CameraMixin` (`Camera#alignWithEntity(F)V` using native `Camera#setRotation(yaw, pitch, roll)`) and `PlayerModelPoseMixin` (`PlayerModel#setupAnim(AvatarRenderState)V` reading immutable `CasterPoseSnapshot` from `RegisterRenderStateModifiersEvent`).

---

## 7. Ruins of the King's Tomb Worldgen & Public Events API

- **Pure-Java Architecture (`KingsTombLayout`)**: Generates the complete `117`-block vertical stack (Cliff Canyon & 5-Pilaster Facade → B1 Catacomb Maze → B2 Abyssal Sanctuary → B3-A 2-Story Basilica → B3-B 61Ø Spiegel Rotunda → B3-C Warded Royal Treasury & `7×9` Bronze Vault Gate) with orientation-aware `putOriented` placement and piece-local `LocalBounds` chunk culling (`9` unit tests in `KingsTombTest`).
- **MC 26.4 `UniqueRingPlacement`**: Extends `RandomSpreadStructurePlacement` (`AbstractSpreadingStructurePlacement` superclass in MC 26.4, using `AbstractSpreadingStructurePlacement.FrequencyReductionMethod` and `.ExclusionZone`) with a `MapCodec` registered directly to `Registries.STRUCTURE_PLACEMENT`, guaranteeing deterministic O(1) 1-per-world placement at `1,500–1,700` blocks from `(0, 0)`. All `3` BlockEntities (`QualSealingStone`, `SpiegelPedestal`, `KingsVaultDoor`) serialize via MC 26.4 `ValueInput` / `ValueOutput`.
- **13 Public Server Gameplay Events (`api/event/*`)**: Pure-Java domain event objects (`ZoltraakBeamImpactEvent`, `DefenseBarrierAbsorbEvent`, `DefenseBarrierBreakEvent`, `ExplosionDetonateEvent`, `FlightManaDrainEvent`, `GargantuaDetonateEvent`, `KingsVaultUnlockEvent`, `MirrorRefractionReflectEvent`, `QualPhaseChangeEvent`, `QualUnsealEvent`, `SpiegelAwakenEvent`, `SpiegelCloneSpawnEvent`, `SpiegelCoreShatterEvent`) posted onto `NeoForge.EVENT_BUS` via `ZoltraakNeoForgeEvents` wrappers (`10` `ICancellableEvent`, `3` read-only).

---

## 8. Clean-Room 6-Gate Build, OW2 ASM `9.11` Verifier & Live QA Architecture

```mermaid
flowchart LR
    Src["src/main/java (246 Java 25 Files)"] --> G1["Gate 1: javac --release 25 (420 Classes, major 69)"]
    Shd["32 Shaders (64 .vsh/.fsh)"] --> G2["Gate 2: Dual-Macro glslc SPIR-V (128/128) + Vulkan NDC Guard"]
    G2 --> G3["Gate 3: Shader <-> 43 RenderPipelines Sync & Push Constant <=128B"]
    G1 --> Pkg["Package zoltraak_cinematic-neoforge-26.4-4.0.0-beta.1.jar"]
    G3 --> Pkg
    Pkg --> G4["Gate 4: BytecodeLinkVerifierV4 (OW2 ASM 9.11: Links, 0 GL/GLFW/Gecko/ISS/Dist Leaks, VRAM Lifecycle, 4 Mixin Targets)"]
    Pkg --> G5["Gate 5: 24 Items, 12 Scrolls, 20 Recipes, 398 EN/TH Lang, 19 .ogg, Qual Geo/Anim, Legal/Docs"]
    G4 --> G6["Gate 6: 145 Pure-Java Tests (15 Suites, 0 External JARs) + Python Unit/Mutation Suite"]
    G5 --> G6
    G6 --> Live["Live Headless Dedicated Server 26.4 QA (tools_v4/run_server_test_v4.py: 14/14 Selftest + 200-Tick MSPT Stress, 0 Third-Party Mods)"]
```

### Phase 5 Automated & Live Dedicated Server 26.4 Verification Metrics
- **Build & 6 Hard Gates (`python build_v4.py --clean --verify`)**: **Exit `0` — `19/19` checks PASS (`0` failed)**:
  - **Gate 1 (`JDK 25 --release 25`)**: `246` main sources → `420` `.class` files (`max major 69 <= 69`, `0` errors).
  - **Gate 2 & 3 (`SPIR-V & RenderPipelines`)**: `32/32` core shaders (`64` `.vsh`/`.fsh`, `0` `.json`) → `128/128` dual-macro `glslc` SPIR-V passes (`18` MC 26.4 includes); `43` static pipelines synced (`32/32` stems, all Tier-2 push constants `16B–112B <= 128B`).
  - **Gate 4 (`BytecodeLinkVerifierV4`, OW2 ASM `9.11`)**: `420` classes (`277` server-safe, `4` Renderpearl-allocating passing VRAM lifecycle guard), `31,850` method / `19,796` field / `1,270` indy refs, `4/4` Mixin targets verified, **`0` errors**, `0` raw OpenGL / `GlStateManager` / `ShaderInstance` / `ResourceLocation` / GLFW / GeckoLib / ISS / server dist leaks (`28` isolated optional compile-only refs across Iris `1.12.5` + Sodium `0.9.4`).
  - **Gate 5 (`Assets, Data & Legal`)**: `156/156` JSON/MCMETA clean, `24/24` `items/*.json`, `12/12` spells in `spell_scroll.json`, `20/20` recipes (`8/8` bound `SpellScrollData` scrolls), `0` `irons_spellbooks`/`geckolib` refs across `61` data JSONs, `6` loot tables, `5` custom damage types, `2` King's Tomb worldgen JSONs, `398/398` EN/TH keys (`100%` parity, `0` blanks), `19/19` mono Vorbis `.ogg` (`25/25` sound events), `qual_boss.{geo,animation}.json` (`27` bones, `94` cubes, `6` clips), `pack.mcmeta` (`resource=104`, `data=129`), `logo.png`, `zoltraak_cinematic.mixins.json` (`JAVA_25`), `LICENSE` + `NOTICE.txt` (JAR root & `META-INF/`) + `6/6` root docs verified.
  - **Gate 6a (`Pure-Java Unit Tests`, `0` external JARs)**: **`145/145` PASS** across **`15` suites** (`70` pure-Java main + `18` test files: `ArcaneCoreTest` 11, `BossAndConfigUiTest` 14, `CinematicCameraTest` 9, `DefenseBarrierGeometryTest` 7, `ExplosionChargeBufferContractTest` 8, `FlightMechanicsTest` 8, `KingsTombTest` 9, `LightBridgeApiTest` 14, `QualGeoKeyframeTest` 8, `SpellMathAndDamageTest` 25, `SpiegelPhaseATest` 6, `SpiegelPhaseBTest` 4, `SpiegelVisualMathTest` 5, `VulkanShaderContractTest` 12, `ZoltraakChargeMathTest` 5).
  - **Gate 6b (`Python Unit & Mutation Tests`)**: **`41/41` PASS** (`tests_v4/python/test_build_v4.py`, **`186/186` total automated unit tests**).
- **Live Headless Dedicated Server 26.4 QA (`tools_v4/run_server_test_v4.py`, NeoForge `26.4.0.34-beta`, JDK 25, `0` third-party mods)**:
  - **Selftest Suite**: **`14/14` PASS** (`datapack_tags_and_loot`, `pvp_damage_scaling`, `barrier_absorb_and_break_events`, `beam_impact_event_and_zero_splash`, `explosion_detonate_event_slices` [`carved=183`], `gargantua_detonate_event` [`modifiedDealt=23.6`], `flight_mana_drain_event_and_blacklist`, `qual_unseal_and_phase_events` [`phases=2,3,4`], `dimension_rules_and_active_caps`, `spiegel_phase_a_live_hooks`, `spiegel_phase_b_spells_and_relic`, `spiegel_phase_c_d_live_hooks`, `kings_tomb_worldgen_and_vault_door`, `convergent_zoltraak_live_hooks`).
  - **200-Tick Standard Stress (`--stress-preset standard`)**: Boot `1.611 s` (`9.38 s` wall) • `avg = 2.07 ms`, `p50 = 1.20 ms`, `p95 = 5.27 ms` (budget `<= 35.0 ms`), `max = 51.16 ms`, `server_avg = 1.00 ms`, `heap_delta = +39.1 MB`, `entities_after_cleanup = 0`.
  - **200-Tick Raid Stress (`--stress-preset raid`)**: Boot `1.554 s` (`9.08 s` wall) • `avg = 6.94 ms`, `p50 = 3.92 ms`, `p95 = 18.34 ms` (budget `<= 35.0 ms`), `max = 66.05 ms`, `server_avg = 3.26 ms`, `heap_delta = +158.1 MB`, `entities_after_cleanup = 0`.
  - **Log Hygiene**: `0` fatal/datapack/recipe/loot/worldgen/Mixin/mod errors, `0` mod warnings, `0` leftover temporary QA worlds.
