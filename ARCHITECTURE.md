# Zoltraak: Cinematic Edition — Architecture & Technical Documentation

**Version:** 3.2.0 | **Minecraft:** 1.21.1 & 1.20.1 | **Mod Loaders:** NeoForge 21.1.248+ / Forge 47.3.0+ | **Target API:** Iron's Spells 'n Spellbooks

This document provides a comprehensive technical reference for **Zoltraak: Cinematic Edition** (`zoltraak_cinematic`), detailing the dual-loader build pipeline, domain registry, combat & singularity mechanics, Core GLSL 150 shader pipeline, Iris/Oculus Dual-Pass Emissive Bridge, cinematic camera choreography, real-time configuration UI, and official Sodium 0.8+ / Embeddium 0.3.x integration.

> Related project documentation:
> [README.md](README.md) • [CONFIG_GUIDE.md](CONFIG_GUIDE.md) • [CHANGELOG.md](CHANGELOG.md) • [LICENSE](LICENSE) • [NOTICE.txt](NOTICE.txt)

---

## 1. Executive Summary

**Zoltraak: Cinematic Edition** is a magic, combat, and visual effects mod inspired by *Sousou no Frieren* and *KonoSuba: God's Blessing on This Wonderful World!*, built upon **Iron's Spells 'n Spellbooks**, **GeckoLib**, and **Curios**. Its architecture emphasizes zero external particle-library lock-in, full cross-loader portability, and shader-pack compatibility:

- **Dual-Loader Trunk & Sparse Override Pipeline**: A single Python build orchestrator ([`build_multiloader.py`](build_multiloader.py)) compiles **186** NeoForge 1.21.1 Java classes with JDK 21 (`-source 21 -target 21`), then stages and adapts **161** shared trunk files alongside **28** Forge 1.20.1 adapter files (**189** staged Java files total, `85.2%` shared trunk reuse, targeting Java 17 bytecode via `-source 17 -target 17`) and remaps them to SRG via `tiny-remapper`.
- **Pure Domain Logic, Public Gameplay Events API, Live-Server QA Harness & Zero-Gradle Multi-Layer Verification**: Core spell math, Hold-RMB Convergent Zoltraak scaling math, visual-synced beam hitbox & capsule-throat geometry, boss progression, Spiegel encounter & SDF v3 visual math, mirror-spell math, King's Tomb Rework v2 orientation-aware/chunk-culled architecture, PvP/dimension rules, config layout, 31-field S2C balance snapshots (`ServerBalanceSnapshot`), QA tick-latency analytics (`qa/QaMetrics.java`), Light Bridge ABI packing, and 3D barrier intersection geometry are decoupled into **8** loader-neutral pure-Java domain classes under [`logic/`](src/main/java/com/frierenflight/zoltraakcinematic/logic/) (`SpellMath`, `ZoltraakChargeMath`, `BarrierGeometry`, `SpiegelEncounterMath`, `SpiegelVisualMath`, `MirrorCloneProfile`, `MirrorSpellMath`, `KingsTombLayout`), [`api/light/`](src/main/java/com/frierenflight/zoltraakcinematic/api/light/), and **13 native server gameplay events** under [`api/event/`](src/main/java/com/frierenflight/zoltraakcinematic/api/event/) (auto-adapted from `ICancellableEvent` to `@Cancelable` on Forge 1.20.1 for Java Addons & KubeJS), backed by an in-mod live Dedicated Server QA & Stress Harness ([`qa/ZoltraakServerSelfTest.java`](src/main/java/com/frierenflight/zoltraakcinematic/qa/ZoltraakServerSelfTest.java) + headless [`tools/run_server_test.py`](tools/run_server_test.py)), an offline **ASM 9.7.1 Bytecode, Mixin, `BufferSource` Lifecycle & Dedicated-Server Dist-Leak Verifier** ([`tools/verify/BytecodeLinkVerifier.java`](tools/verify/BytecodeLinkVerifier.java)), semantic data/shader/config parity checks, **38** Python unit tests ([`tests/python/test_build_adapter.py`](tests/python/test_build_adapter.py)), and **117** Pure-Java unit tests across **12** suites under `src/test/java/` (**155** automated unit tests total).
- **32 Procedural Core GLSL 150 Shaders (96 files)**: Dedicated fragment/vertex pipelines (Veil GLSL AST-recompiler safe, Forge 1.20.1 `BlendMode` parity) including a 4-pass `GL_RGBA16F` volumetric black hole & multi-octave HDR bloom chain (`gargantua`, `gargantua_bloom_down`, `gargantua_bloom_up`, `gargantua_composite`), pre-cast spatial horizon previews (`gargantua_disk_preview`, `gargantua_sphere_preview`), Sakuga Impact Frame & screen-space dynamic terrain lighting post-processor (`zoltraak_impact_frame`), Frequency-7 geodesic shields (`defense_barrier`), Qual's accretion corona (`cinematic_singularity_corona`), 24-circle barrage shockwaves (`barrage_fx`, `rapid_zoltraak_bullet`), pyroclastic blast shells (`zoltraak_blast_dome`, `zoltraak_pyroclast`), stylized Explosion Magic pipelines (`explosion_vortex_ring`, `explosion_dome`, `explosion_dust_wave`, `explosion_pyroclast`, `explosion_post`), water-mirror clone sheen & octagonal refraction SDF (`mirror_clone`, `mirror_refraction`), **Full Raymarched SDF v3 Spiegel Core (`spiegel_core_sdf`)** (Two-Layer Depth-True Split Quad, `112B <= 128B` `std140` push-constant spec, slim `POSITION_TEX_COLOR`, NDC/Vulkan-agnostic `.vsh`, tangent-space Gothic filigree, Snell IOR `1.544` refraction + suspended heart, O(1) Cyrus-Beck see-through 3D seal rings, `1..4` clone satellite shards, exposed crimson cracks & 8-octant shatter cleave), optical flares, plumes, and unsealing rituals.
- **Universal `AFTER_LEVEL` Deferred Pipeline, Iris/Oculus Bridge & Arcane Light Bridge ABI v2.0**: All 8 world effect renderers and fullscreen post-processors route through `ZoltraakRenderPass.shouldDefer()` -> `AFTER_LEVEL` in both Vanilla and Iris/Oculus (preventing water/cloud/Fabulous! occlusion while keeping GUI previews immediate), paired with Iris `RENDERTYPE_EYES_SHADER` Phase 1 (`AFTER_WEATHER`), Single-Source-of-Truth [`ZoltraakClientLightCollector`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakClientLightCollector.java), and optional Zero-GC soft-depend [`ZoltraakArcaneLightCompat`](src/main/java/com/frierenflight/zoltraakcinematic/client/compat/ZoltraakArcaneLightCompat.java) streaming physically calibrated `POINT`/`CAPSULE`/`SPOT`/`RING`/`DISC` PBR lights directly to **Arcane Light Bridge `1.1.0+`**.
- **Event-Driven Camera Rig & Minimal Non-Fatal Mixins**: Priority-based multi-phase cutscene playback ([`CinematicRigController`](src/main/java/com/frierenflight/zoltraakcinematic/client/cinematic/CinematicRigController.java)) driven by official loader client events ([`NeoForgeClientRenderHooks`](src/main/java/com/frierenflight/zoltraakcinematic/client/NeoForgeClientRenderHooks.java) / [`ForgeClientRenderHooks`](forge/src/main/java/com/frierenflight/zoltraakcinematic/forge/client/ForgeClientRenderHooks.java)) with zero game-renderer mixins, log-once reflection diagnostics, and non-fatal (`require = 0`) Mixins ([`PlayerModelPoseMixin`](src/main/java/com/frierenflight/zoltraakcinematic/mixin/PlayerModelPoseMixin.java) + zero-`@Shadow` [`CameraMixin`](src/main/java/com/frierenflight/zoltraakcinematic/mixin/CameraMixin.java) on NeoForge; Forge `PlayerModelPoseMixin` only on Forge).
- **Real-Time Studio UI & Sodium / Embeddium Integration**: Instant live-preview client tuning via the 6-tab [`ZoltraakConfigScreen`](src/main/java/com/frierenflight/zoltraakcinematic/client/gui/ZoltraakConfigScreen.java) (`\` key / Mod screen / Video Settings shortcut), native Sodium 0.8+ pages on NeoForge 1.21.1 ([`ZoltraakSodiumConfig`](src/main/java/com/frierenflight/zoltraakcinematic/compat/sodium/ZoltraakSodiumConfig.java)), and native Embeddium 0.3.x pages on Forge 1.20.1 ([`ZoltraakEmbeddiumConfig`](forge/src/main/java/com/frierenflight/zoltraakcinematic/forge/compat/ZoltraakEmbeddiumConfig.java)).

---

## 2. High-Level System Architecture

```mermaid
flowchart TB
    subgraph Core_And_Config ["Core Initializer & Dual-Tier Configuration"]
        ModEntry["ZoltraakCinematicMod / ZoltraakCinematicForgeMod"]
        CommonCfg["ZoltraakCinematicConfig (COMMON: 11 Sections, 104 Keys + S2C Overlay)"]
        ClientCfg["ZoltraakCinematicClientConfig (CLIENT: 5 Sections, 35 Keys)"]
        PlatformSPI["Services / IPlatformHelper (SPI)"]
        ModEntry --> CommonCfg
        ModEntry --> ClientCfg
        ModEntry --> PlatformSPI
    end

    subgraph Domain_And_Registries ["Domain & Deferred Registries"]
        Schools["ModCinematicSchools (ordinary_magic, black_hole) + Fire School"]
        Attributes["ModCinematicAttributes (4 Player Magic Attributes)"]
        Spells["ModCinematicSpells (12 Registered Spells)"]
        Items["ModCinematicItems (23 Items, Staves, Curios, Foci, Scrolls, Divining Mirror)"]
        Entities["ModCinematicEntities (11 Entities)"]
        BlocksFx["ModCinematicBlocks (5 Blocks) & ModCinematicWorldgen & Sounds (25: 18 custom [19 .ogg] + 7 Qual vanilla)"]
    end

    subgraph Combat_And_Entities ["Entities, Boss AI & Event Interception"]
        BeamEnt["ZoltraakCinematicBeamEntity"]
        BarrageEnt["ZoltraakBarrageProjectileEntity"]
        BarrierEnt["DefenseBarrierEntity & GeodesicDomeData (Freq-7)"]
        GargantuaEnt["GargantuaEntity (Kerr Singularity & Gravity Pull)"]
        ExplosionEnt["ExplosionMagicEntity & ExplosionDamage"]
        QualBoss["QualBossEntity (4-Goal AI + QualSealingStone)"]
        CombatEvents["FlightController, DefenseBarrierInterceptor, FlightEvents, DefenseEvents, ZoltraakDamage"]
    end

    subgraph Cinematic_And_Mixins ["Cinematic Camera, Event Hooks & Client Mixins"]
        Director["CinematicRigController & Cutscenes"]
        ScreenFx["GargantuaScreenFx & GargantuaShake"]
        RenderHooks["NeoForgeClientRenderHooks / ForgeClientRenderHooks"]
        Mixins["CameraMixin (NF, zero-@Shadow) & PlayerModelPoseMixin (NF/FG)"]
        RenderHooks --> Director
        RenderHooks --> ScreenFx
        Mixins --> Director
    end

    subgraph Rendering_Pipeline ["Client Rendering, Shaders & Light Bridge Pipeline"]
        RenderPass["ZoltraakRenderPass (Universal AFTER_LEVEL + Iris AFTER_WEATHER)"]
        ShaderComp["ShaderCompatibility (Iris / Oculus Hook)"]
        LightColl["ZoltraakClientLightCollector + api/light/ + ZoltraakArcaneLightCompat (ABI v2.0)"]
        GargPost["GargantuaPostProcessor (FBO Ping-Pong & Raymarch)"]
        ExpPost["ExplosionPostProcessor (Firelight, Shockwave, God Rays)"]
        ImpactPost["ZoltraakImpactPostProcessor (Sakuga Impact & Screen-Space Light Fallback)"]
        PreviewRend["GargantuaPreviewRenderer (Ground Disk + Laser + Epicenter)"]
        EntityRend["Beam, Array (24-Circle), Barrier, Explosion, Qual, Spiegel SDF v3 & Ritual Renderers"]
        Shaders["32 Core GLSL 150 Shaders (96 files: .json / .vsh / .fsh)"]
        RenderPass --> ShaderComp
        LightColl --> ImpactPost
        GargPost --> ShaderComp
        ExpPost --> ShaderComp
        ImpactPost --> ShaderComp
        GargPost --> PreviewRend
        RenderPass --> EntityRend
        EntityRend --> Shaders
        GargPost --> Shaders
        ExpPost --> Shaders
        ImpactPost --> Shaders
    end

    subgraph UI_And_Compat ["Config UI, Sodium & Embeddium Integration"]
        StudioUI["ZoltraakConfigScreen (6 Tabs, Real-Time Spec)"]
        SodiumAPI["ZoltraakSodiumConfig (sodium:config_api_user, 0x33C0FF)"]
        EmbeddiumAPI["ZoltraakEmbeddiumConfig (Forge, OptionGUIConstructionEvent)"]
        SodiumAPI --> StudioUI
        SodiumAPI --> ClientCfg
        EmbeddiumAPI --> ClientCfg
        StudioUI --> ClientCfg
    end

    subgraph Networking_Layer ["Client-Server Synchronization (Protocol v2)"]
        NFNet["ModCinematicNetworking (CustomPacketPayload)"]
        FGNet["ForgeNetworkHandler (SimpleChannel)"]
        Payloads["DefenseCastPayload, FlightTogglePayload, ZoltraakChargeActionPayload & S2C ServerConfigSync (31 fields)"]
        NFNet --> Payloads
        FGNet --> Payloads
    end

    ModEntry --> Domain_And_Registries
    Spells --> Combat_And_Entities
    PlatformSPI --> Networking_Layer
    ClientCfg --> Rendering_Pipeline
    ClientCfg --> Cinematic_And_Mixins
```

---

## 3. Multi-Loader Build & Compatibility Architecture

**Zoltraak: Cinematic Edition** targets both **NeoForge 1.21.1** and **Forge 1.20.1** from a single repository without Gradle workspace duplication. Orchestration is driven by [`build_multiloader.py`](build_multiloader.py).

```mermaid
flowchart LR
    subgraph Trunk ["Primary Source Trunk (NeoForge 1.21.1)"]
        NF_Src["src/main/java (186 Java files)"]
        NF_Res["src/main/resources (Assets, 32 Shaders, Data)"]
    end

    subgraph Forge_Overlay ["Sparse Forge Adapter Layer (1.20.1)"]
        FG_Exclude["Exclude 25 Trunk Paths (5 NF-Only, 2 NF Mixins, 18 Overrides)"]
        FG_Src["forge/src/main/java (28 Adapter Files)"]
        FG_Res["forge/src/main/resources (mods.toml, refmap, mixins, tags)"]
    end

    subgraph Compilers ["Dual-Target Compilation & Remapping"]
        JDK21["javac -source 21 -target 21 (Mojmap NeoForge)"]
        JDK17["javac -source 17 -target 17 (Mojmap Staging) -> Local SRG Remapper"]
    end

    subgraph Targets ["Production Artifacts"]
        NF_Jar["zoltraak_cinematic-neoforge-1.21.1-3.2.0.jar"]
        Forge_Jar["zoltraak_cinematic-forge-1.20.1-3.2.0.jar"]
    end

    NF_Src --> JDK21
    NF_Res --> NF_Jar
    JDK21 --> NF_Jar

    NF_Src --> FG_Exclude
    FG_Exclude --> JDK17
    FG_Src --> JDK17
    FG_Res --> Forge_Jar
    JDK17 --> Forge_Jar
```

### 3.1 Code Sharing & Staging Mechanics

- **Primary Trunk (`src/main/java`)**: Contains **186** Java source files written against Mojang mappings for NeoForge 1.21.1 (including pure-Java `api/light/` Light Bridge descriptors, **13 native server gameplay events** under `api/event/`, Pure-Java `logic/ZoltraakChargeMath.java`, `logic/SpiegelEncounterMath.java`, `logic/SpiegelVisualMath.java`, `logic/MirrorCloneProfile.java`, `logic/MirrorSpellMath.java`, & `logic/KingsTombLayout.java`, upgraded Hold-RMB/Click-LMB `ConvergentZoltraakSpell` / `CorruptedConvergentZoltraakSpell`, `ZoltraakChargeCircleEntity`, `ZoltraakChargeEvents`, `ZoltraakChargeActionPayload`, and Pre-Split `RenderState` `ZoltraakChargeCircleRenderer`, thin Iron's Spells adapter `compat/ISpellSnapshotProvider.java` / `IronsSpellSnapshotProvider.java`, thin Curios base `item/ZoltraakCurioItem.java` & `FirstClassPrivilegeItem.java`, `KingsTombLocatorItem.java`, Spiegel encounter & spell entities (`SpiegelCoreEntity`, `FrierenEchoEntity`, `MirrorCloneEntity`, `AbstractMirrorHumanoidEntity`, `FrierenEchoCombatGoal`, `MirrorRefractionEntity`), `MirrorRefractionSpell` & `MirrorCloneSpell`, `SpiegelPedestalBlock`/`BlockEntity`/`Helper`, `KingsVaultDoorBlock`/`PartBlock`/`BlockEntity`/`Helper`, `TombWardedStoneBlock`, `worldgen/*` (`KingsTombStructure`, `KingsTombStructurePiece`, `UniqueRingPlacement`), Pre-Split `RenderState` renderers (`MirrorHumanoidRenderer`, Full Raymarched SDF v3 `SpiegelCoreRenderer`, `MirrorRefractionRenderer`, `SpiegelPedestalRenderer`, `KingsVaultDoorRenderer`, `MirrorCloneSkinResolver`), `event/SpiegelEvents.java`, `event/KingsTombProtectionEvents.java`, `qa/QaMetrics.java` & `qa/ZoltraakServerSelfTest.java` live-server QA harness, `platform/SelfTestPlayerHandle.java`, `config/ServerBalanceSnapshot.java`, `spell/SpellRuleChecks.java`, `block/QualUnsealHelper.java`, `client/compat/ZoltraakArcaneLightCompat.java`, `client/gui/ZoltraakTooltipRenderer.java`, `client/gui/ZoltraakHudRenderer.java`, `client/renderer/ZoltraakScrollModelHandler.java`, `logic/SpellMath.java`, `logic/BarrierGeometry.java`, `event/FlightController.java`, `event/DefenseBarrierInterceptor.java`, `registry/ModCinematicTags.java`, `registry/ModCinematicWorldgen.java`, and `entity/` types `ZoltraakMode.java` and `IZoltraakVisualEntity.java`).
- **Exclusion Filter on Forge Staging**: When staging Forge 1.20.1, `build_multiloader.py` skips **25** trunk files total: **5** NeoForge-only files (`NeoForgePlatformHelper.java`, `ModCinematicNetworking.java`, `ServerConfigSyncPayload.java`, `ZoltraakSodiumConfig.java`, and `NeoForgeClientRenderHooks.java`), **2** NeoForge `mixin/` files (`CameraMixin.java`, `PlayerModelPoseMixin.java`), and **18** Forge override paths substituted from `forge/src/main/java`.
- **Sparse Adapter Layer (`forge/src/main/java` & `forge/src/main/resources`)**: Contains **28** Forge 1.20.1 Java files covering `ZoltraakCinematicForgeMod`, `ForgePlatformHelper`, `ForgeClientRenderHooks`, `ZoltraakEmbeddiumConfig`, `ForgeNetworkHandler` (`SimpleChannel` + `ForgeDefenseCastPacket`, `ForgeFlightTogglePacket`, `ForgeZoltraakChargeActionPacket`, `ForgeServerConfigSyncPacket`), `forge/mixin/PlayerModelPoseMixin`, and **18** identical-path override adapters (`ZoltraakCinematicMod`, `QualSealingStoneBlock`, `QualSealingStoneBlockEntity`, `SpiegelPedestalBlock`, `SpiegelPedestalBlockEntity`, `KingsVaultDoorBlock`, `KingsVaultDoorPartBlock`, `KingsVaultDoorBlockEntity`, `KingsTombLocatorItem`, `KingsTombStructure`, `KingsTombStructurePiece`, `UniqueRingPlacement`, `MirrorCloneSkinResolver`, thin `DefenseEvents` with `PendingAttackHandoff`, thin `FlightEvents`, `FrierenStaffItem`, `DefenseCastPayload`, `FlightTogglePayload`, `ZoltraakChargeActionPayload`), alongside Forge resources (`META-INF/mods.toml`, `pack.mcmeta`, `zoltraak_cinematic.forge.mixins.json`, `zoltraak_cinematic.forge.refmap.json`, and 1.20.1 tags).
- **Verified Reuse Breakdown**:
  - **161** files from `src/main/java` are adapted cleanly (`adapt_common_source_for_forge`, including `ICancellableEvent` → `@Cancelable`, `event.server.*`, `client.model.*`, `ModConfigEvent`, and `ServerLifecycleHooks`) and compiled into the Forge build alongside the **28** Forge-specific/overridden files (**189** staged Java source files total in Forge staging), representing **85.2%** shared trunk file reuse in the Forge compilation unit (`161 / 189`).
- **Resource & Packaging Adaptation**: During Forge staging, `build_multiloader.py` adapts 1.21+ resource structures sequentially via `adapt_forge_resource_path(...)` into MC 1.20.1 (`pack_format: 15`) layout (`data/zoltraak_cinematic/recipe/*.json` with `result.id` / `result.components` -> `recipes/*.json` with `result.item` / `result.nbt`, `data/zoltraak_cinematic/loot_table/` -> `loot_tables/`, `data/neoforge/tags/` -> `data/forge/tags/`, and `tags/{item,block,entity_type}` -> `tags/{items,blocks,entity_types}`), and passes `MixinConfigs: zoltraak_cinematic.forge.mixins.json` via `--manifest` into `jar --create` prior to SRG remapping.
- **Platform SPI Decoupling (`platform/`)**: Shared gameplay code calls [`Services.PLATFORM`](src/main/java/com/frierenflight/zoltraakcinematic/platform/Services.java) (`IPlatformHelper`), abstracting `getPlatformName`, `isClient`, `isModLoaded`, `getPartParent`, `sendDefenseCastToServer`, `sendFlightToggleToServer`, `syncPlayerMana`, `syncServerConfig`, `syncServerConfigToAll`, `applyStaffAttributes`, `canSpellBreakBlock`, `filterExplosionAffectedBlocks` (claim/protection mod & spawn-protection integration), `createSelfTestPlayer` (damageable, packet-safe `QaFakePlayer`), `getServerTickTimesNanos`, `hasLootTable`, `getRecipeResult`, `canStacksMerge`, `hasEquippedCurio` (bypassing Curios 9.5's same-tick `firstCurioCache`), and `tryEquipCurioForTest` across NeoForge 1.21.1 and Forge 1.20.1.

---

## 4. Directory & Package Structure

```text
Zoltraak Cinematic Edition 1.20.1-1.21.1/
├── build_multiloader.py                        # Dual-loader compiler, recipe/tag/SRG adapter, --clean, --deploy, --unit-test & --test/--verify suite
├── ARCHITECTURE.md                             # System architecture & technical specification (v3.2.0)
├── CONFIG_GUIDE.md                             # Player & server-admin config handbook (139 options + presets + KubeJS/Events + FAQ)
├── CHANGELOG.md                                # Version history & patch update notes
├── LICENSE                                     # Proprietary All Rights Reserved license with modpack & audio/image grants
├── NOTICE.txt                                  # Clean-room statement, asset inventory, third-party notices & disclaimers
├── README.md                                   # Project overview, feature list, installation, build & usage rights
├── tests/python/
│   └── test_build_adapter.py                   # 38 Python unit tests (Forge adapters, Convergent Zoltraak assets/adaptation, relative @argfile UTF-8/Cp1252/MS874, Phase 4 verifier mutation guards, Spiegel entity/loot/Phase C/D invariants, ICancellableEvent->@Cancelable, BlendMode/GLSL/lang guards, 20 recipes & 8 bound scrolls, Curios charm tag/entity slot, HUD/tooltip alpha checks, QA safety/log analyzer, ASM BufferSource & dist-leak mutation tests)
├── tools/
│   ├── generate_noise_tile.py                  # Procedural 512x512 seamless FBM/Worley/Blue-Noise generator
│   ├── generate_qual_assets.py                 # Anime-faithful Qual boss GeckoLib generator (94 integer-UV cubes, 27 bones, 256x256 texture/glowmask, 6 animations & .bbmodel)
│   ├── generate_spiegel_assets.py              # Clean-room 3-state 3D pedestal, 64x64 frieren_echo skin (guarded) & 32x32 shard/privilege items (legacy core gated by --regen-legacy-core)
│   ├── generate_spiegel_sfx.py                 # Pure-Python DSP + libvorbis clean-room generator for 8 Spiegel, Mirror & Vault .ogg sound effects
│   ├── generate_spell_icons.py                 # Clean-room 32x32 16-bit dark-fantasy spell icon generator (12 icons)
│   ├── generate_spell_scrolls.py               # Clean-room 32x32 16-bit 12-frame animated per-spell scroll generator (12 spells + fallback)
│   ├── generate_tooltip_frames.py              # Clean-room 128x256 5-theme 16-bit pixel-art tooltip frame atlas generator (+ SPIEGEL theme)
│   ├── generate_hud_assets.py                  # Clean-room 256x256 Qual/Flight HUD + 256x128 Dual Spiegel Boss Bar atlas + 32x32 Flight effect icon generator
│   ├── generate_focus_items.py                 # Clean-room 32x32 16-bit focus catalyst generator (arcane_mana_crystal & singularity_shard)
│   ├── pixel_art_kit.py                        # Zero-numpy 16-bit pixel art canvas & 2D/3D UV QA CLI
│   ├── model3d_kit.py                          # Zero-numpy java_block 3D builder, Vanilla validator & software renderer
│   ├── run_server_test.py                      # Headless Dedicated Server QA & MSPT stress auto-runner (NeoForge 1.21.1 & Forge 1.20.1, zero pip deps)
│   └── verify/BytecodeLinkVerifier.java        # Offline ASM 9.7.1 bytecode link, SRG, Mixin/refmap, BufferSource lifecycle & dedicated-server dist-leak verifier
├── forge/                                      # Sparse Forge 1.20.1 adapter layer (28 Java files + Forge resources)
│   └── src/main/
│       ├── java/com/frierenflight/zoltraakcinematic/
│       │   ├── ZoltraakCinematicMod.java       # Forge-adapted shared mod bootstrap
│       │   ├── block/, event/, item/, network/ # 1.20.1 signature adapters (thin FlightEvents & DefenseEvents with PendingAttackHandoff)
│       │   └── forge/
│       │       ├── ZoltraakCinematicForgeMod.java # Forge @Mod entrypoint, ModConfigEvent sync, ConfigScreenFactory & Embeddium hooks
│       │       ├── client/ForgeClientRenderHooks.java # Event-driven render/camera hooks + log-once reflection diagnostics
│       │       ├── compat/ZoltraakEmbeddiumConfig.java # Embeddium 0.3.x Video Options integration (OptionGUIConstructionEvent)
│       │       ├── mixin/PlayerModelPoseMixin.java # Forge 1.20.1 Mixin (1 file; require = 0; arm + sleeve sync)
│       │       ├── network/                    # SimpleChannel (protocol v2) & packet codecs (5 files incl. ForgeZoltraakChargeActionPacket & ForgeServerConfigSyncPacket)
│       │       └── platform/ForgePlatformHelper.java
│       └── resources/                          # mods.toml (${mod_version}), pack.mcmeta, forge mixins/refmap, 1.20.1 tags & SPI
└── src/
    ├── test/java/                              # Zero-dependency Pure-Java Unit Tests (110 tests across 12 suites; never bundled in JARs)
    │   └── com/frierenflight/zoltraakcinematic/test/ # ZoltraakUnitTestRunner, UnitTest, Assertions + 12 *Test.java suites (+ test-only shims)
    └── main/
        ├── java/com/frierenflight/zoltraakcinematic/ (186 Java files)
        │   ├── ZoltraakCinematicMod.java       # NeoForge @Mod entrypoint, ModConfigEvent sync, IConfigScreenFactory & lifecycle hooks
        │   ├── ZoltraakDamage.java             # Single-spot PvP scaling, multipart EnderDragonPart headshot, i-frame bypass & magic resistance
        │   ├── api/event/ (13 classes)         # Public Server Gameplay Events API (Java Addons & KubeJS; 10 cancellable + 3 observational)
        │   ├── api/light/ (7 classes)          # Dist-safe GPU ABI v1/v2 Light Bridge descriptors, packer & bridge registry
        │   ├── block/                          # QualSealingStoneBlock, QualUnsealHelper, SpiegelPedestalBlock, SpiegelPedestalHelper & block/entity/* (6 files)
        │   ├── client/ (3 files)
        │   │   ├── NeoForgeClientRenderHooks.java  # Event-driven render/camera hooks + log-once reflection diagnostics
        │   │   ├── QualClientHelper.java
        │   │   ├── ZoltraakCinematicClientEvents.java # Keybindings (X, V, \), audio volume scaling, HUD, ALB init & full unload cleanup
        │   │   ├── cinematic/                  # 9-class keyframe timeline rig & spell cutscenes
        │   │   │   ├── CinematicRigController.java / CameraTrack.java
        │   │   │   ├── CameraTransform.java / CameraRigFrame.java / CameraObstacleSolver.java
        │   │   │   ├── ZoltraakCutscenes.java / GargantuaCutscenes.java
        │   │   │   └── GargantuaCasterPose.java / GargantuaScreenFx.java
        │   │   ├── compat/ZoltraakArcaneLightCompat.java # Isolated Zero-GC optional soft-depend into Arcane Light Bridge 1.1.0+
        │   │   ├── gui/ZoltraakConfigScreen.java   # Real-time 6-tab Studio Config UI (compact viewport responsive)
        │   │   ├── gui/ZoltraakTooltipRenderer.java # Zero-mixin 5-theme 16-bit pixel-art custom tooltip frame renderer (NF & FG)
        │   │   ├── gui/ZoltraakHudRenderer.java     # Zero-mixin compact 0.80x 16-bit Qual & Unified Spiegel Boss Health Bars & Flight Status HUD renderer (NF & FG)
        │   │   ├── model/ (QualBossModel.java)
        │   │   └── renderer/ (35 classes)      # 32-shader registries, Iris bridge, light collector, raymarch, post-process, Spiegel SDF v3, Convergent Charge Circle & entity renderers
        │   │       ├── ZoltraakCinematicShaders.java / ZoltraakRenderTypes.java / ZoltraakRenderPass.java
        │   │       ├── ZoltraakClientLightCollector.java / ZoltraakImpactPostProcessor.java / ProceduralMagicCircleEmitter.java
        │   │       ├── GargantuaPostProcessor.java / GargantuaPreviewRenderer.java / ExplosionPostProcessor.java
        │   │       ├── ExplosionChargeRenderer.java / ExplosionMagicRenderer.java / ZoltraakImpactFx.java
        │   │       ├── DefenseBarrierRenderer.java / GeodesicDomeData.java / ShaderCompatibility.java
        │   │       └── Beam, Barrage, Boss, Spiegel (Core/Humanoid/Refraction/Pedestal), Stone, Shake & ColorTheme helpers
        │   ├── command/GargantuaCommands.java  # /singularity, /gargantua, /zoltraak {gargantua, singularity, selftest, stress}
        │   ├── compat/sodium/ZoltraakSodiumConfig.java # Official Sodium 0.6+/0.8+ ConfigEntryPoint
        │   ├── config/
        │   │   ├── ServerBalanceSnapshot.java      # Pure-Java 25-field clamped S2C config snapshot + isolated BufCodec
        │   │   ├── ZoltraakCinematicConfig.java    # COMMON config (11 sections, 104 keys + volatile dim caches & remote overlay)
        │   │   └── ZoltraakCinematicClientConfig.java # CLIENT config (5 sections, 35 keys + pure normalizers)
        │   ├── effect/FlightMobEffect.java
        │   ├── entity/ (21 classes)
        │   │   ├── DefenseBarrierEntity.java
        │   │   ├── ExplosionDamage.java & ExplosionMagicEntity.java
        │   │   ├── GargantuaDamage.java & GargantuaEntity.java
        │   │   ├── IZoltraakVisualEntity.java & ZoltraakMode.java
        │   │   ├── ZoltraakBarrageProjectileEntity.java, ZoltraakChargeCircleEntity.java & ZoltraakCinematicBeamEntity.java
        │   │   ├── boss/ (QualBossEntity + ai/ 4 goal classes)
        │   │   └── spiegel/ (SpiegelCoreEntity, FrierenEchoEntity, FrierenEchoCombatGoal, MirrorCloneEntity, AbstractMirrorHumanoidEntity, MirrorRefractionEntity)
        │   ├── event/ (7 classes: DefenseBarrierInterceptor, DefenseEvents, FlightController, FlightEvents, SpiegelEvents, KingsTombProtectionEvents, ZoltraakChargeEvents)
        │   ├── item/ (18 custom item, curio & relic classes incl. ZoltraakCurioItem, FirstClassPrivilegeItem & KingsTombLocatorItem)
        │   ├── logic/ (8 pure domain classes: SpellMath, ZoltraakChargeMath, BarrierGeometry, SpiegelEncounterMath, SpiegelVisualMath, MirrorCloneProfile, MirrorSpellMath, KingsTombLayout)
        │   ├── mixin/ (CameraMixin.java [zero @Shadow], PlayerModelPoseMixin.java [arm + sleeve sync])
        │   ├── network/ (ModCinematicNetworking, DefenseCastPayload, FlightTogglePayload, ZoltraakChargeActionPayload, ServerConfigSyncPayload)
        │   ├── platform/ (IPlatformHelper, SelfTestPlayerHandle, Services, platform/neoforge/NeoForgePlatformHelper)
        │   ├── qa/ (QaMetrics, ZoltraakServerSelfTest — 13-case live-server integration & 200-tick stress harness)
        │   ├── registry/ (10 DeferredRegister & Tag classes incl. ModCinematicWorldgen)
        │   ├── spell/ (10 AbstractSpell implementations + SpellRuleChecks)
        │   └── worldgen/ (KingsTombStructure, KingsTombStructurePiece, UniqueRingPlacement)
        └── resources/
            ├── META-INF/neoforge.mods.toml     # Mod manifest (${mod_version}), acyclic ALB soft-depend (ordering=NONE) & sodium:config_api_user
            ├── data/zoltraak_cinematic/        # 18 recipes (6 bound scrolls), 2 boss + 2 chest loot tables, worldgen JSONs, 6 gameplay tags, Curios charm slot binding (zoltraak_entities.json)
            └── assets/zoltraak_cinematic/
                ├── shaders/core/               # 96 files (32 GLSL 150 programs: .json, .vsh, .fsh)
                ├── textures/, models/, sounds/ (18 custom events [19 .ogg] + 7 Qual vanilla = 25 events), lang/ (en_us.json, th_th.json — 336 keys each)
                └── geo/, animations/           # GeckoLib Qual geometry/animations (legacy Spiegel Core files removed in v3.2.0)
```

> *Note: Local third-party dependency directories (`libs/`, `libs_forge/`, `libs_unused_backup/`, `tools/remapper/`) and compiled `.jar` outputs are excluded via `.gitignore`, are not part of this source repository, and remain governed by their respective third-party licenses/terms.*

---

## 5. Domain & Registry System

### 5.1 Magic Schools ([`ModCinematicSchools`](src/main/java/com/frierenflight/zoltraakcinematic/registry/ModCinematicSchools.java))

| School ID | Color Theme | Spell Power Attribute | Magic Resist Attribute |
| :--- | :---: | :--- | :--- |
| `zoltraak_cinematic:ordinary_magic` | `#00E5FF` (Cyan) | `zoltraak_spell_power` | `zoltraak_magic_resist` |
| `zoltraak_cinematic:black_hole` | `#8A2BE2` (Violet) | `black_hole_spell_power` | `black_hole_magic_resist` |

*(Additionally, `ExplosionSpell` binds to Iron's Spells 'n Spellbooks' native `irons_spellbooks:fire` school via `SchoolRegistry.FIRE_RESOURCE`.)*

### 5.2 Registered Attributes ([`ModCinematicAttributes`](src/main/java/com/frierenflight/zoltraakcinematic/registry/ModCinematicAttributes.java))

Four syncable `MagicPercentAttribute` traits (default `1.0D`, range `-100.0D` to `100.0D`) are attached to `EntityType.PLAYER`:
- `zoltraak_spell_power` / `zoltraak_magic_resist`
- `black_hole_spell_power` / `black_hole_magic_resist`

### 5.3 Spell Catalog & Balance Architecture ([`ModCinematicSpells`](src/main/java/com/frierenflight/zoltraakcinematic/registry/ModCinematicSpells.java))

| Spell ID | Class | School | Rarity / Max Lvl | Cast Type | Base Mana | Base Power | Cooldown | Tactical Behavior |
| :--- | :--- | :--- | :---: | :---: | :---: | :---: | :---: | :--- |
| `zoltraak` | `ZoltraakCinematicSpell` | `ordinary_magic` | EPIC / 10 | `INSTANT` | `200` (`+6/lvl`) | `80` (`+8/lvl`) | `4.0s` | Standard lance beam; Crouch triggers `ZoltraakMode.LARGE` (Great Zoltraak) with extended range and cutscene. |
| `corrupted_zoltraak` | `CorruptedZoltraakSpell` | `ordinary_magic` | EPIC / 10 | `INSTANT` | `250` (`+7/lvl`) | `100` (`+9/lvl`) | `4.5s` | Theme 1 (`HUMAN_KILLING`) abyssal beam inflicting Wither and armor-piercing damage. |
| `zoltraak_barrage` | `FernBarrageSpell` | `ordinary_magic` | EPIC / 1 | `CONTINUOUS` (`200t`) | `15` (`+2/lvl`) / `0.5s` | `5` (`+7/lvl`) | `1.5s` | Summons a 24-circle celestial array (`BARRAGE_INITIAL_DELAY=5t`, `fireIntervalTicks=14t`) firing homing light lances. |
| `corrupted_barrage` | `CorruptedBarrageSpell` | `ordinary_magic` | EPIC / 1 | `CONTINUOUS` (`80t`) | `20` (`+3/lvl`) / `0.5s` | `7` (`+8/lvl`) | `1.8s` | Capped 4.0s (`80t`) dark-matter rapid barrage (`colorTheme=1`). |
| `defense` | `DefensiveMagicSpell` | `ordinary_magic` | UNCOMMON / 10 | `INSTANT` | `200` (`+10/lvl`) | `150` (`+23/lvl`) | `10.0s` | Deploys directional hex Aegis or Crouch 360° Geodesic Dome; duration scales as `getBarrierDurationTicks() + (lvl-1)*22`. |
| `flight` | `FlightMagicSpell` | `ordinary_magic` | RARE / 5 | `INSTANT` | `25` ignition | `1` (`+1/lvl`) | `1.0s` | Toggles 3D flight (`0` mana to deactivate); continuous drain starts at `max(1.0, base - (lvl-1)*reduction)` via `FlightController.computeBaseManaPerSec`. |
| `gargantua` | `GargantuaSpell` | `black_hole` | LEGENDARY / 1 | `LONG` (`80t`) | `300` | `500` | `600.0s` | 4.0s incantation manifests a supermassive Kerr black hole at `computeTargetPosition`. |
| `explosion` | `ExplosionSpell` | `irons_spellbooks:fire` | LEGENDARY / 1 | `LONG` (`110t`) | `1000` | `600` (`+20/lvl`) | `120.0s` | 5.5s default chant (configurable via `explosionCastTimeTicks`, `72.0` block range) channels 8 stacked sky vortex rings, strikes from the sky zenith, detonates an expanding blast dome & volcanic crater, drains remaining mana to `0`, and applies brief exhaustion. |
| `mirror_refraction` | `MirrorRefractionSpell` | `ordinary_magic` | EPIC / 5 | `INSTANT` | `110` (`+15/lvl`) | `10` (`+2/lvl`) | `9.0s` | Deploys a short-lived angled crystal mirror (`1.2s–2.0s`) reflecting hostile projectiles (4t/3-bolt Barrage grace window) and Zoltraak beams (`maxBounces = 2`) at amplified damage (`1.25×` base) plus frontal Melee Parry (`-45%` + knockback). |
| `mirror_clone` | `MirrorCloneSpell` | `ordinary_magic` | LEGENDARY / 5 | `LONG` (`22t`) | `140` (`+20/lvl`) | `12` (`+3/lvl`) | `26.0s` | 2-stage native ISS Recast (`getRecastCount = 2`): Cast 1 summons a player-cloned decoy copying sanitized spells at scaled SMP power (`0.45×`); Cast 2 (Recast Swap) teleports to the clone, bursts a 5-block shatter AoE, and grants 4.0s Blindspot Stealth. |

### 5.4 Items, Curios & Relics ([`ModCinematicItems`](src/main/java/com/frierenflight/zoltraakcinematic/registry/ModCinematicItems.java))

All **23** registered items (all relics, boss drops, bound scrolls & endgame catalysts are `fireResistant()`):

1. `frieren_staff` (`FrierenStaffItem`): Epic `StaffItem` with `+10%` Spell Power, `+15%` Zoltraak Spell Power, `+150` Max Mana, `+10%` Cooldown Reduction, plus dynamically-evaluated Cast Time Reduction (`items.staffCastSpeedBonus`, default `+10%`) and Mana Regen (`items.staffManaRegenBonus`, default `+15%`) via `FrierenStaffItem#getDefaultAttributeModifiers` on both NeoForge and Forge.
2. `ordinary_grimoire` (`OrdinaryGrimoireItem`): 10-slot Rare `SpellBook` (`+10%` Zoltraak Spell Power, `+150` Max Mana, `+5%` Cooldown Reduction).
3. `elder_sage_grimoire` (`ElderSageGrimoireItem`): 12-slot Epic `SpellBook` (`+15%` Zoltraak Spell Power, `+5%` Spell Power, `+250` Max Mana, `+10%` Cooldown Reduction, `+10%` Cast Time Reduction).
4. `mirror_lotus_ring` (`MirrorLotusRingItem`): Epic Ring Curio (`+10%` Zoltraak Spell Power, `+10%` Cooldown Reduction, `+10%` Cast Time Reduction, `+100` Max Mana).
5. `mana_concealment_pendant` (`ManaConcealmentPendantItem`): Rare Necklace Curio (`+20%` Zoltraak Magic Resist, `+10%` Spell Resist, `+10%` Cast Time Reduction, `+75` Max Mana).
6. `corruption_core` (`CorruptionCoreItem`): Epic Necklace Curio (`+15%` Zoltraak Spell Power, `+125` Max Mana, `+15%` Mana Regen).
7. `chronos_dilatation_watch` (`ChronosDilatationWatchItem`): Epic Charm Curio (`+10%` Cooldown Reduction, `+15%` Black Hole Spell Power); right-clicking unleashes a spherical Time Dilation Field applying Slowness IV and Mining Fatigue IV to mobs (reduced to Slowness II / Mining Fatigue II for 50% duration on bosses, configured via `items.watchRadius`, `items.watchDurationTicks`, `items.watchCooldownSec`).
8. `horn_of_corruption` (`HornOfCorruptionItem`): Rare crafting catalyst dropped by Qual (`stacksTo(16)`).
9. `arcane_mana_crystal` (`ArcaneManaCrystalItem`): Uncommon Tier 1 crafting catalyst & **Ordinary Magic** Scroll Forge focus (`stacksTo(64)`).
10. `singularity_shard` (`SingularityShardItem`): Epic Tier 3 SMP-renewable crafting catalyst & **Black Hole** Scroll Forge focus (`stacksTo(16)`).
11. `corrupted_zoltraak_scroll` (`BoundSpellScrollItem`): Legacy-registered item retained for world/pack compatibility; crafting recipes and Creative tabs output genuine `irons_spellbooks:scroll` (`corrupted_zoltraak` Lv.1, `locked: true`) for native Inscription Table & Alchemist Cauldron compatibility, and legacy stacks auto-convert server-side preserving spell, upgraded level & count.
12. `corrupted_barrage_scroll` (`BoundSpellScrollItem`): Legacy-registered item retained for compatibility; crafting & Creative output inscribable `irons_spellbooks:scroll` (`corrupted_barrage` Lv.1, `locked: true`) with automatic legacy migration.
13. `explosion_scroll` (`BoundSpellScrollItem`): Legacy-registered item retained for compatibility; crafting & Creative output inscribable `irons_spellbooks:scroll` (`explosion` Lv.1, `locked: true`) with automatic legacy migration.
14. `gargantua_scroll` (`GargantuaScrollItem` extending `BoundSpellScrollItem`): Legacy-registered item retained for compatibility; crafting & Creative output inscribable `irons_spellbooks:scroll` (`gargantua` Lv.1, `locked: true`) with automatic legacy migration.
15. `qual_sealing_stone` (`QualSealingStoneBlockItem`): Epic BlockItem for `ModCinematicBlocks.QUAL_SEALING_STONE` with 2-line RPG lore and summoning instructions.
16. `qual_spawn_egg`: `DeferredSpawnEggItem` for `ModCinematicEntities.QUAL_BOSS`.
17. `spiegel_pedestal` (`SpiegelPedestalBlockItem`): Epic BlockItem for `ModCinematicBlocks.SPIEGEL_PEDESTAL` (SMP-repeatable awakening pedestal with `SEALED` → `ACTIVE` → `DORMANT` lifecycle).
18. `spiegel_shard` (`SpiegelShardItem`): Epic crafting catalyst dropped by `SpiegelCoreEntity` (`stacksTo(16)`).
19. `spiegel_spawn_egg`: `DeferredSpawnEggItem` for `ModCinematicEntities.SPIEGEL_CORE`.
20. `first_class_privilege` (`FirstClassPrivilegeItem` extending mod-owned [`ZoltraakCurioItem`](src/main/java/com/frierenflight/zoltraakcinematic/item/ZoltraakCurioItem.java)): Epic Charm Curio (`+10%` Cast Speed, `+10%` Cooldown Reduction, `+100` Max Mana, plus throttled `1.5s` cooldown refund on `Defense Magic` & `Mirror Refraction` upon successful barrier absorb or mirror deflection; enabled via `data/zoltraak_cinematic/curios/entities/zoltraak_entities.json`).
21. `kings_tomb_locator` (`KingsTombLocatorItem`): Divining Mirror locating the unique 1-per-world Ruins of the King's Tomb in the Overworld.
22. `tomb_warded_stone` (`BlockItem`): Unbreakable warded stone enclosing the Royal Treasury.
23. `kings_vault_door` (`BlockItem`): Controller item for the monumental `7×9` Bronze Star-Wheel Vault Gate.

### 5.5 Blocks, Mob Effects & Sound Registry

- **Blocks (`ModCinematicBlocks` — 5 blocks, 3 BlockEntities)**: `qual_sealing_stone` (`QualSealingStoneBlock` — indestructible, light level `6`, hosts `QualSealingStoneBlockEntity`), `spiegel_pedestal` (`SpiegelPedestalBlock` — hosts `SpiegelPedestalBlockEntity` with SMP cooldown recharge via `ArcaneManaCrystal` and Ruins of the King's Tomb vault linkage), `tomb_warded_stone` (`TombWardedStoneBlock` — `PushReaction.BLOCK`, `#wither_immune`, `#dragon_immune`), `kings_vault_door` (`KingsVaultDoorBlock` — `RenderShape.INVISIBLE`, hosts `KingsVaultDoorBlockEntity`), and `kings_vault_door_part` (`KingsVaultDoorPartBlock` — 62 structural filler cells).
- **Mob Effect (`ModCinematicMobEffects`)**: `flight` (`FlightMobEffect`, `BENEFICIAL`, color `#38D6F5`).
- **Sound Events (`ModCinematicSounds` — 25 events: 18 custom events backed by 19 bundled `.ogg` files + 7 Qual vanilla sound-event fallbacks)**: `zoltraak_fire` (`zoltraak_fire.ogg` / `zoltraak_fire_2.ogg`), `zoltraak_impact` (`zoltraak_impact.ogg`), `zoltraak_great_fire` (`zoltraak_great_fire.ogg`), `qual_spawn`, `qual_ambient`, `qual_hurt`, `qual_death`, `qual_phase_transition`, `qual_cataclysmic_charge`, `qual_teleport`, `singularity_charge` (`singularity_charge.ogg`), `singularity_active` (`singularity_active.ogg`), `singularity_explode` (`astral_singularity_collapse.ogg`), `explosion_charge` (`explosion_charge.ogg`), `explosion_launch` (`explosion_launch.ogg`), `explosion_pillar` (`explosion_pillar.ogg`), `explosion_detonate` (`explosion_detonate.ogg`), `spiegel_awaken` (`spiegel_awaken.ogg`), `spiegel_shield_deflect` (`spiegel_shield_deflect.ogg`), `spiegel_blindspot_chime` (`spiegel_blindspot_chime.ogg`), `spiegel_core_shatter` (`spiegel_core_shatter.ogg`), `mirror_refraction_cast` (`mirror_refraction_cast.ogg`), `mirror_clone_swap` (`mirror_clone_swap.ogg`), `kings_vault_locked` (`kings_vault_locked.ogg`), and `kings_vault_unseal` (`kings_vault_unseal.ogg`).

---

## 6. Entities, Boss System & Combat Mathematics

### 6.1 Damage Bypass, Multipart Headshots & Magic Resistance ([`ZoltraakDamage`](src/main/java/com/frierenflight/zoltraakcinematic/ZoltraakDamage.java), [`GargantuaDamage`](src/main/java/com/frierenflight/zoltraakcinematic/entity/GargantuaDamage.java), [`ExplosionDamage`](src/main/java/com/frierenflight/zoltraakcinematic/entity/ExplosionDamage.java))

- `ZoltraakDamage.apply(...)` applies `DamageSources.getResist(target, school)` only for non-`SpellDamageSource` custom damage types (avoiding double school resistance on ISS `SpellDamageSource`), and zeroes `target.invulnerableTime` strictly *before* `DamageSources.applyDamage(...)` when `rapid == true` so rapid spells register without stripping post-hit i-frames from unrelated attacks.
- `ZoltraakDamage.applyToHitEntity(...)` routes `EnderDragonPart` hits through `part.parentMob.hurt(part, source, amount)` (with `isPreferredPart(...)` prioritizing `"head"` in multi-part AOE/beam sweeps), preserving full 100% dragon headshot damage instead of collapsing to 25% body hits.
- `GargantuaDamage.source(...)` resolves `zoltraak_cinematic:gargantua` (`message_id: "gargantua"`) and `ExplosionDamage.source(...)` resolves `zoltraak_cinematic:explosion` (`message_id: "zoltraak_cinematic.explosion"` — isolated from Vanilla's `explosion` death message).

### 6.2 `ZoltraakCinematicBeamEntity`

- Synchronized entity (`clientTrackingRange(32)` = 512b) with `LIFETIME = 46` ticks (`2.3s`, `SINGLE`/`RAPID`) or `126` ticks (`6.3s`, `LARGE` via `SpellMath.beamMaxLifetimeForMode` to complete its `100..126` fade-out curve) and `FIRE_TICK = 18` ticks (`0.90s` default charge phase, configurable `8–30` via `beams.beamChargeTicks`).
- Replicates origin vectors (`DATA_ORIGIN_X/Y/Z`), aim vectors (`DATA_DIR_X/Y/Z`), authoritative lock latch (`DATA_TRANSFORM_LOCKED`), beam length, impact distance/normal, color theme (`0` = Ordinary Cyan, `1` = Corrupted Purple), `ZoltraakMode`, and Convergent charge ratio (preserved across `MirrorRefractionEntity` beam reflections). Piercing hitboxes match the analytic shader's luminous shoulder (`0.94 × visualScale`: `0.75m -> 4.56m` Convergent, `1.41m` Standard `SINGLE`, `0.94m` `RAPID`) and Great Zoltraak's solid 3D pillar (`6.65m`) via pure-Java `SpellMath.evaluateBeamAabbHit` (front-only Main Capsule + `<= 0.95m` Point-Blank Throat), paired with 2-point `COLLIDER` solid-wall occlusion (cached per-beam for stationary occluded mobs), `ZoltraakDamage.runWithOrigin` splash shield angle checks, latched `castByPlayer` PvP enforcement, and Human zero-leak vs. Corrupted `1.5×` shatter-pierce barrier parity. Block breaking (`beams.beamBreakBlocks`) defaults to `false`; when enabled with `mobGriefing = true`, solid penetration carving runs **before** direct & splash damage (opening LOS immediately on Tick 0) and is capped via `SpellMath.computeBeamMaxPenetrationBlocks` (`beams.beamBreakDepth`, default `2` blocks for Standard/Corrupted and `4` blocks for Great Zoltraak) with read-only centerline solid sampling and `isLoaded(bp)` guards so open-air shots never carve floor trenches.

### 6.3 `ZoltraakBarrageProjectileEntity`

- Guided projectile (`MAX_LIFETIME = 35` entity constant; configurable max flight lifetime via `barrage.lifeTicks`, default `60`) launched sequentially from the **24** celestial Halo Arc coordinates in `FernBarrageSpell.BARRAGE_CIRCLE_OFFSETS` (`5` Inner + `9` Mid + `10` Outer circles).
- Tracks `DATA_TARGET_ID`, projectile path history for compact `8.5m` batched zero-alloc rapid lances (`RapidZoltraakRenderer` + `ZoltraakRenderPass.finish()`, `4–8` draw calls/frame with `4.0t` fast visual fade & non-occluding 7-spark Micro-Impacts), `ELECTRIC_SPARK` hit bursts, per-impact `55–85 Hz` micro camera shake, and Pop-In-On-Fire full-detail SDF circle discharge rings (`ZoltraakBarrageArrayRenderer.onCircleFired`).

### 6.4 `DefenseBarrierEntity` & Frequency-7 Geodesic Dome

```
                     Incoming Attack Segment (from -> eyeTo / centerTo)
                                        │
                 DefenseEvents (EventPriority.LOW, AABB inflate 4.0)
                                        │
                       barrier.intersection(from, target)
                          ┌─────────────┴─────────────┐
                          ▼                           ▼
               MODE_DIRECTIONAL (0)             MODE_DOME (1)
          BARRIER_RADIUS = 2.8m sphere     DOME_RADIUS = 3.2m sphere
          61 Hex Cells (|q+r| <= 4)       Frequency-7 Goldberg Polyhedron
          CELL_RADIUS = 0.30m              492 Hex/Pent Cells, 1,470 Unique Edges
```

- **Server Interception & Geometry**: Thin loader adapters (`DefenseEvents` on NeoForge `LivingIncomingDamageEvent`, and Forge `LivingAttackEvent` pre-cancel for fully absorbed hits + `LivingHurtEvent` partial bleed-through) delegate to shared trunk [`DefenseBarrierInterceptor`](src/main/java/com/frierenflight/zoltraakcinematic/event/DefenseBarrierInterceptor.java) (`peekAbsorbableCapacity` & `intercept`). Ray-shield intersection delegates to loader-neutral [`BarrierGeometry`](src/main/java/com/frierenflight/zoltraakcinematic/logic/BarrierGeometry.java) (`61`-cell hex lattice & `3.2m` sphere dome), while `ZoltraakBarrageProjectileEntity` checks `DefenseBarrierEntity.tryInterceptBarrageBolt(...)` before projectile hit-scanning to eliminate tick-order races. Likewise, both `FlightEvents` adapters delegate flight state, mana sync, login/logout recovery, and `LivingAttackEvent`/`LivingIncomingDamageEvent` fall-damage cancellation to shared trunk [`FlightController`](src/main/java/com/frierenflight/zoltraakcinematic/event/FlightController.java).
- **Procedural Frequency-7 Mesh ([`GeodesicDomeData`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/GeodesicDomeData.java))**: Class-I Frequency-7 dual Goldberg subdivision (`generateDome(7)`) computes **492** dual cells and **1,470** deduplicated honeycomb edges directly at startup.
- **First-Person Ergonomics**: [`DefenseBarrierRenderer`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/DefenseBarrierRenderer.java) respects `visuals.barrierView` (`CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL`; accepting legacy aliases `LIGHT` -> `MINIMAL` and `PERIMETER` -> `EDGE_ONLY`) and `visuals.barrierOpacity` (default `0.35`) so full 360° domes remain optically clear around the player's camera sightline (paired with `visuals.circleView` / `visuals.circleOpacity` for magic circles in `ZoltraakRenderPass`).

### 6.5 `QualBossEntity` & 4-Goal Combat AI

- **Base Attributes**: `750.0` base HP (`+350.0` HP per additional nearby player via `SpellMath.computeQualScaledMaxHealth`), Armor `18.0`, Toughness `6.0`, Knockback Resist `0.8`, Follow Range `96.0`, Max Mana `6000.0`, Purple `ServerBossEvent` with screen darkening, music, and fog.
- **Hierarchical Goal Stack**:
  1. `QualCataclysmicGoal` (Phase 4, `<=20%` HP via `SpellMath.computeQualPhase`): `70`-tick (`3.5s`) motionless charge (`cataclysmicCooldownTicks = 400` / `20s`, persisted to NBT as `"CataclysmicCooldown"`), unleashing an empowered Cataclysmic Barrage overdrive.
  2. `QualAntiBarrierGoal` (Phase 2+): Detects `DefenseBarrierEntity` — executes horizontal-yaw **Shadow Blink** with 3-block vertical clearance validation behind players using `MODE_DIRECTIONAL`, or unleashes concentrated barrage/beam pressure against `MODE_DOME`.
  3. `QualCombatGoal`: Multi-phase spell rotation (`Zoltraak`, `Corrupted Zoltraak`, Barrages).
  4. `QualFollowPlayerGoal`: 3D aerial hover & pursuit with cave/Nether overhead ceiling clamping.
- **Unsealing Ritual**: Interacting with `QualSealingStoneBlock` (clamped `24px` `VoxelShape`) initiates a `5.0`-second ritual (`unsealing_magic_circle` & `unsealing_fire_column` shaders, calling `setChanged()` during ticks so ritual progress persists across chunk saves) before spawning `QualBossEntity`.

### 6.6 `GargantuaEntity` Relativistic Singularity System

`GargantuaEntity` models a rotating Kerr black hole parameterized with astrophysical ratios (`GRAVITATIONAL_RADIUS = 4.0f` blocks / `r_g`, `HORIZON_RADIUS = 1.8f` `r_g`, photon shadow `SHADOW_RADIUS = 5.196f` `r_g`, ISCO `DISK_INNER_RADIUS = 3.83f` `r_g`, `DISK_OUTER_RADIUS = 13.5f` `r_g`, `SPIN = 0.6f`):

- **Shared Crosshair Target, Math & Cave Protection**: `GargantuaSpell.computeTargetPosition(...)`, `SpellMath.computeGargantuaSpinAxis(...)` (shared by both `GargantuaSpell` and `GargantuaCommands`), `SpellMath.computeGargantuaPullProximity(...)`, `SpellMath.computeGargantuaBlastFalloff(...)` (strict spherical cutoff), `SpellMath.resolveGargantuaVisualAge(...)` (late-tracker sync), and `GargantuaEntity.applyGroundClearance(...)` align server spawning and client preview 1:1 while clamping spawn height safely beneath cave or indoor ceilings.
- **Zero Terrain Destruction & Server-Time Safety**: Pulls mobs, players, projectiles, and dropped items (explicitly skipping `FallingBlockEntity` in `isEntityImmuneToVortex`) with periodic tidal damage and final Supernova entity detonation, without tearing/modifying world blocks or mutating server world time (`setDayTime`) — guaranteeing zero chunk-rebuild lag and safe SMP operation.
- **Commands ([`GargantuaCommands`](src/main/java/com/frierenflight/zoltraakcinematic/command/GargantuaCommands.java))**: Permission-2 commands `/singularity`, `/gargantua`, `/zoltraak singularity`, `/zoltraak gargantua`; Permission-4 (Console/Admin) QA commands `/zoltraak selftest` and `/zoltraak stress [standard|raid] [maxP95Mspt]`.
- **160m Blast Flash Attenuation**: Supernova flash & camera trauma attenuate smoothly out to `160`–`240` blocks (`GargantuaScreenFx` & `GargantuaShake`).

### 6.7 `ExplosionMagicEntity` Stylized Detonation & Crater System

[`ExplosionSpell`](src/main/java/com/frierenflight/zoltraakcinematic/spell/ExplosionSpell.java) (`CAST_RANGE = 72.0`, default `castTime = 110` ticks / `5.5s`) spawns [`ExplosionMagicEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/ExplosionMagicEntity.java) at the targeted point upon completion:
- **Multi-Stage Incantation & Detonation Visuals**: During casting, [`ExplosionChargeRenderer`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ExplosionChargeRenderer.java) layers a 100%-transparent crimson ground seal, cyan Bezier mana streams, magenta staff orb bloom, rainbow staff ring, 4-color 4-point stars, and an **8-tier 4-archetype sky funnel** (`SpellMath.computeExplosionRingArchetypeSeed`, `skyRingHeight`, `skyRingScale`); upon release, [`ExplosionMagicRenderer`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ExplosionMagicRenderer.java) renders the diagonal trigger beam, apex flare, **3D crossed-plane Heavens Pillar**, `"Ma"` **Vacuum Implosion Singularity** (`SpellMath.computeExplosionImplosionCoreScale` + 24 inward needles), **Adaptive Sphere-Traced 3D Volumetric Mushroom Cloud** (`explosion_pyroclast`, `blastDomeScale`), **2 sculpted 3D Toroidal Wilson Mach Condensation Rings** (`SpellMath.computeExplosionWilsonTorus` + `explosion_dome`), supersonic Mach shells, slimmed outer ground dust surge (`explosion_dust_wave`, 38 quads), Yutapon boulders, and aftermath embers using `glow.explosion`.
- **Progressive Crater Carving & Resource Trade-Offs**: Block breaking (`explosion_magic.explosionBreakBlocks`) defaults to `false` to protect builds. When enabled alongside `mobGriefing`, executes a custom 2-pass parabolic volcanic crater sculptor (`CraterJob`, sliced across **4 ticks** via `SpellMath.computeCraterSliceBounds` + tick `+4` volcanic scorch with auto-flush on `remove(...)`, zero `FallingBlockEntity` debris) up to `explosionRadius` (default `22.0`) and `explosionCraterDepth` (default `6.0`), deals radial damage via `SpellMath.computeExplosionBlastDamage` / `computeExplosionRadialDamage` and `ExplosionDamage`, drains remaining non-Creative player mana to `0` (`explosionDrainMana`), and applies brief post-cast exhaustion debuffs (`explosionExhaustionEnabled`).

---

## 7. Client Rendering & Visual Architecture

### 7.1 Deferred Translucent Queue & Iris Dual-Pass Emissive Bridge

```mermaid
flowchart TD
    FrameStart["NeoForgeClientRenderHooks (RenderFrameEvent.Pre) / ForgeClientRenderHooks (RenderTickEvent.START) -> ZoltraakRenderPass.begin()"] --> WorldCheck{"ShaderCompatibility.useFullDetailPass()"}
    WorldCheck -- "False (Vanilla)" --> VanillaDraws["ZoltraakRenderPass Deferred Queue (GLSL 150 Shaders)"]
    WorldCheck -- "True (Iris / Oculus)" --> IrisCheck{"isWorldGlowActive(true)"}
    IrisCheck -- "SHADERS_ONLY / ALWAYS" --> IrisPhase1["AFTER_WEATHER: ZoltraakRenderPass Phase 1 (RENDERTYPE_EYES_SHADER + LIGHTNING_TRANSPARENCY)"]
    IrisCheck -- "OFF" --> SkipPhase1["Skip Iris Native Bloom Phase"]
    IrisPhase1 --> IrisDeferred["AFTER_ENTITIES: Capture Proj/MV Matrices + GargantuaPostProcessor & ExplosionPostProcessor"]
    SkipPhase1 --> IrisDeferred
    VanillaDraws --> PostStage["AFTER_LEVEL (HIGHEST -> NORMAL): ZoltraakRenderPass.finish() -> GargantuaPostProcessor & ExplosionPostProcessor"]
    IrisDeferred --> Finish["AFTER_LEVEL (HIGHEST): ZoltraakRenderPass.finish()"]
    PostStage --> Finish
```

- **Far-Plane Horizon Clamping & NDC Safety**: Legacy cosmic/beam `.vsh` shaders apply `gl_Position.z = min(gl_Position.z, gl_Position.w * 0.9995);` so geometry at extreme distances avoids OpenGL far-plane Z-clipping, while MC 26.4-Ready shaders such as `spiegel_core_sdf.vsh` keep pure `ProjMat * ModelViewMat * vec4(Position, 1.0)` for 100% OpenGL / Vulkan `[0, 1]` / Reverse-Z compatibility.
- **Iris Dual-Pass Buffer Flush**: [`ZoltraakRenderTypes`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakRenderTypes.java) supplies `IRIS_EMISSIVE_QUAD` and `irisEmissiveTextured(...)` using `DefaultVertexFormat.NEW_ENTITY` + `RENDERTYPE_EYES_SHADER` (`LIGHTNING_TRANSPARENCY` `SRC_ALPHA, ONE`), enabling Complementary/BSL/Solas HDR bloom and reflections without dark square cutout artifacts.
- **Per-Spell Bloom & Emissive Scaling (`0%–200%`)**:
  - **Vanilla / Deferred Pass**: `ZoltraakRenderPass.endBatchWithBloom(...)` wraps draws with `beginBloomColorScale(...)`, keeping `ColorModulator.rgb = max(1.0, scale)` so dimming (`0%–100%`) preserves hue saturation instead of darkening translucent beams, while `100%–200%` drives HDR overbright radiance (`DefenseBarrierRenderer` passes `minAlphaFloor = 0.22F` for `DEFENSE_SURFACE` so shield crystal silhouettes remain visible at `0%`). `GargantuaPostProcessor` scales `DiskShape.w` directly (`max(DiskShape.w, 0.0)` in `gargantua.fsh`).
  - **Iris / Oculus Phase 1**: `ZoltraakRenderPass.renderIrisScaled(...)` multiplies vertex alpha inside `addColorVertex` / `addProxyVertex` across `0%–100%` without modifying packed `Color.rgb` metadata, and executes a second additive emissive pass scaled to `scale - 1.0F` when configured above `100%`.
- **Texture Unit Hygiene**: `GargantuaPostProcessor` saves and restores `GL_TEXTURE0` (`RenderSystem.activeTexture`) across passes so fullscreen post-processing never corrupts subsequent GUI or hand rendering.

### 7.2 Core GLSL 150 Shader Inventory (**32 Programs / 96 Files**)

Registered in [`ZoltraakCinematicShaders`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakCinematicShaders.java) (`assets/zoltraak_cinematic/shaders/core/`):

| # | Shader Program ID | Field Name | Vertex Format | Blending (`ZoltraakRenderTypes`) | Primary Architectural Role |
| :-: | :--- | :--- | :--- | :--- | :--- |
| 1 | `cinematic_singularity_corona` | `corona` | `POSITION_TEX_COLOR` | Additive (`ADD`) | Qual's demonic accretion corona (logarithmic inflow spiral, corona streamers & horizon rim) |
| 2 | `cinematic_photon_beam` | `zoltraak` | `POSITION_TEX_COLOR` | Translucent | Analytic 3D Volumetric Ray-Capsule Human Zoltraak beam (12-tri bounding box, `z >= 0` flush circle clipping, pure-white core, Ice-Cyan `#B7EBF9` crystalline shoulder & Royal Cobalt-Navy halo) |
| 3 | `cinematic_abyssal_beam` | `blackZoltraak` | `POSITION_TEX_COLOR` | Translucent / Additive | 2-Pass Analytic 3D Volumetric Ray-Capsule Corrupted Zoltraak beam (exact 3D Fresnel `#05030A` Void Black core + 2-layer reversed border: inner crackling `#697BC1`/`#8072D1`/`#DDE2FF` sparks + outer luminous `#B7EBF9` Ice-Cyan sheath & `#274F85` Cobalt-Teal aura) |
| 4 | `cinematic_great_abyssal` | `greatBlack` | `POSITION_TEX_COLOR` | Translucent | Large-scale Corrupted Zoltraak abyssal cannon envelope |
| 5 | `cinematic_great_photon` | `greatWhite` | `POSITION_TEX_COLOR` | Translucent | Charged Great Zoltraak blinding photonic inner spear |
| 6 | `cinematic_plasma_plume` | `greatPlume` | `POSITION_TEX_COLOR` | Translucent | Volumetric plasma plume & shock trail sheath |
| 7 | `magic_circle` | `magicCircle` | `POSITION_TEX_COLOR` | Additive (`ADD`) | Ordinary Magic celestial rune ring projection |
| 8 | `black_magic_circle` | `blackMagicCircle` | `POSITION_TEX_COLOR` | Translucent | Corrupted demonic 6-fold rune circle geometry (Void Black hub, Cold Indigo-Periwinkle inner runes `#8072D1`/`#697BC1` & luminous Ice-Cyan outer rim `#B7EBF9`) |
| 9 | `defense_barrier` | `defenseBarrier` | `POSITION_TEX_COLOR` | Translucent | Single-pass analytic hex-apothem SDF prismatic crystal glass lattice with bevel normal tilt, 0-loop radial fractures & 3rd-person Dome rear-wall depth separation |
| 10 | `unsealing_magic_circle` | `unsealingMagicCircle` | `POSITION_TEX_COLOR` | Additive (`ADD`) | Monolith seal fracture circle during Qual unsealing |
| 11 | `unsealing_fire_column` | `unsealingFireColumn` | `POSITION_TEX_COLOR` | Additive (`ADD`) | Vertical demonic flame pillar during Qual unsealing ritual |
| 12 | `cinematic_flare` | `cinematicFlare` | `POSITION_TEX_COLOR` | Additive / Translucent | Anamorphic horizontal/vertical bloom & optical glint flares |
| 13 | `zoltraak_impact` | `zoltraakImpact` | `POSITION_TEX_COLOR` | Additive / Translucent | Shockwave ripple & surface burn flash at beam impact point |
| 14 | `zoltraak_blast_dome` | `zoltraakBlastDome` | `POSITION_TEX_COLOR_NORMAL` | Additive / Translucent | Volumetric impact blast dome with Fresnel energy rim & crater glow (`ZoltraakImpactFx`) |
| 15 | `zoltraak_pyroclast` | `zoltraakPyroclast` | `POSITION_TEX_COLOR_NORMAL` | Translucent | Layered pyroclastic shock clouds and impact soot shells (`ZoltraakImpactFx`) |
| 16 | `barrage_fx` | `barrageFx` | `POSITION_TEX_COLOR` | Additive (`ADD`) | Instant 2-Beat Rapid Barrage muzzle flash, cross glint, aftershock ring & O(1) analytic polar sparks (Unified MADHOUSE palette) |
| 17 | `rapid_zoltraak_bullet` | `rapidBullet` | `POSITION_TEX_COLOR` | Translucent / Additive | Batched world-meter UV + Nyquist rapid barrage lances (Human pure-white/Ice-Cyan/Cobalt & Corrupted 2-Pass Reversed Border) |
| 18 | `gargantua` | `gargantua` | `POSITION_TEX` (Screen Quad) | `GL_RGBA16F` HDR Pass 1 | Local-frame volumetric black hole raymarching, curved space lensing & `GasDisc` / `Haze` emission |
| 19 | `gargantua_bloom_down` | `gargantuaBloomDown` | `POSITION_TEX` (Screen Quad) | `GL_RGBA16F` Pass 2 (Mip `0..5`) | 13-tap energy-preserving Karis downsample + Gaussian cross-filter bloom pyramid |
| 20 | `gargantua_bloom_up` | `gargantuaBloomUp` | `POSITION_TEX` (Screen Quad) | `GL_RGBA16F` Pass 3 (Mip `4..0`) | Fast 9-tap hardware-bilinear tent upsample bloom reconstruction (4× lower bandwidth than 9× bicubic) |
| 21 | `gargantua_composite` | `gargantuaComposite` | `POSITION_TEX` (Screen Quad) | Fullscreen Composite Pass 4 | Analytic background lensing, starfield reveal, anamorphic flare & filmic Power-Reinhard tonemapping |
| 22 | `gargantua_disk_preview` | `gargantuaDiskPreview` | `POSITION_TEX_COLOR` | Additive (`ADD`) | Crosshair equatorial disk & ISCO/blast-radius boundary preview (`GargantuaPreviewRenderer`) |
| 23 | `gargantua_sphere_preview` | `gargantuaSpherePreview` | `POSITION_TEX_COLOR_NORMAL` | Additive (`ADD`) | Kerr frame-dragging latitude/longitude silhouette sphere preview (`GargantuaPreviewRenderer`) |
| 24 | `explosion_vortex_ring` | `explosionVortexRing` | `POSITION_TEX_COLOR` | Additive (`ADD`) | 4-archetype 100%-transparent sky vortex magic circles, cyan mana streams, tapered 3D crossed Heavens Pillar, vacuum needles & radial Gaussian blooms |
| 25 | `explosion_dome` | `explosionDome` | `POSITION_TEX_COLOR_NORMAL` | Translucent / Additive | Sculpted 3D Wilson Mach condensation cloud toroids (`shellLayer <= 0.35`), supersonic Mach pressure shells (`0.60`) & exterior blast corona halo (`1.0`) |
| 26 | `explosion_dust_wave` | `explosionDustWave` | `POSITION_TEX_COLOR` | Translucent | Slimmed outer ground dust shockwave surge & flying dark soot ejecta puffs (`38` quads) |
| 27 | `explosion_pyroclast` | `explosionPyroclast` | `POSITION_TEX_COLOR_NORMAL` | Translucent | Adaptive sphere-traced 3D volumetric anime mushroom cloud with 3-band MADHOUSE cel-shading, magma crevices & undercut cap bounce (`ExplosionMagicRenderer`) |
| 28 | `explosion_post` | `explosionPost` | `POSITION_TEX` | Fullscreen Post-Process (Opaque) | Dynamic terrain firelight, daytime-capable crimson Sky Eclipse, shockwave refraction, CA, god rays & 2-beat Nakamura Sakuga impact frames (`ExplosionPostProcessor`) |
| 29 | `zoltraak_impact_frame` | `zoltraakImpactFrame` | `POSITION_TEX` | Fullscreen Post-Process (Opaque) | Full-screen B&W Sakuga impact frames & screen-space dynamic spell terrain/volumetric lighting fallback (`ZoltraakImpactPostProcessor`) |
| 30 | `mirror_clone` | `mirrorClone` | `NEW_ENTITY` | Translucent (`entityTranslucent`) | Water-mirror Fresnel rim sheen, downward mercury ripple distortion & summon/swap flash on `FrierenEchoEntity` and `MirrorCloneEntity` (`MirrorHumanoidRenderer`, `32B` `std140` uniforms) |
| 31 | `mirror_refraction` | `mirrorRefraction` | `POSITION_TEX_COLOR` | Translucent (`ADD`/Deferred + Iris Phase 1) | Analytic octagonal crystal-water mirror SDF with beveled cyan-silver rim, caustics, radial deflection wave & Voronoi shatter burst (`MirrorRefractionRenderer`, `16B` `std140` uniform) |
| 32 | `spiegel_core_sdf` | `spiegelCoreSdf` | `POSITION_TEX_COLOR` | Translucent (Two-Layer Deferred + Iris Phase 1) | Full Raymarched SDF v3 Spiegel Core (`SpiegelCoreRenderer`, `112B` `<= 128B` `std140` push-constant layout: `SpiegelTime`, `SpiegelState`, `CameraLocal`, `SpiegelParams`, `QuadRight`, `QuadUp`, `SpiegelAux`; Pass A `passMode=0` O(1) 3-depth parallax sunburst aura at `centerZ - 0.08m`, Pass B `passMode=1` tight `1.65m` front raymarch quad at exact octahedron support offset with tangent-space Gothic filigree, Snell IOR `1.544` amethyst refraction + 8-plane Beer-Lambert absorption + suspended inner heart, 3D seal rings, `1..4` clone satellite shards, exposed crimson cracks & 8-octant shatter cleave; NDC/Vulkan-agnostic `.vsh`) |

All core spell, circle, barrier, mirror, impact, and preview shaders support `ColorModulator` uniform scaling for per-spell bloom control and share uniform `"blend": { "dstrgb": "1-srcalpha" }` (while all 6 fullscreen post-process shaders stay opaque) to guarantee MC 1.20.1 Forge `BlendMode` parity; the Gargantua 4-pass pipeline reads scaled `DiskShape.w` (`clamp(DiskShape.w, 0.0, 2.0)`).

### 7.3 Light Bridge API (GPU ABI v2.0), Arcane Light Bridge Soft-Depend & Physical Calibration

- **Pure-Java Dist-Safe API (`api/light/`)**: Defines `ZoltraakLightBridge`, `ZoltraakLightSnapshot`, `ZoltraakPointLight`, `ZoltraakCapsuleLight`, `ZoltraakSpotLight`, `ZoltraakAreaLight` (`DISC`/`RING`/`RECT`), and `ZoltraakLightBufferPacker` (hue-preserving gamma 2.2 linearization, constant-energy world distance fade, and double-precision camera-relative subtraction).
- **Single-Source-of-Truth Collector ([`ZoltraakClientLightCollector`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakClientLightCollector.java))**:
  - `collectWorldLights(..., abiV20, emitter)` streams all active spells with **0 bytes/frame allocation when idle** into a Zero-GC `LightEmitter` callback (automatically downgrading `RING`/`DISC` shapes to `POINT` lights on ABI v1.x shaderpacks) while `collectForImpactPost(...)` drives the built-in Vanilla screen-space fallback without cross-contaminating HDR intensity scales.
  - **Physical `ALB_LUM_CUTOFF = 0.0015` Calibration**: Pure-Java static calibration helpers (`computeExplosionSkyRingIntensity`, `computeExplosionSkySpotIntensity`, `computeExplosionFireballIntensity`, `computeGargantuaCoreIntensity`, `computeGargantuaRingIntensity`, `computeGreatZoltraakBeamIntensity`, `computeGreatZoltraakImpactIntensity`) compensate large `softRadius` / `coreRadius` denominators and sky elevation while clamping strictly inside ALB's `[0..32]` intensity ceiling.
- **Optional Zero-GC Soft-Depend ([`ZoltraakArcaneLightCompat`](src/main/java/com/frierenflight/zoltraakcinematic/client/compat/ZoltraakArcaneLightCompat.java))**: Two-layer isolated `BridgeImpl` hooks `ArcaneLightApi.registerCollector(...)` when `arcanelight_bridge` (`>= 1.1.0`) is loaded (declared `ordering="NONE"` to prevent NeoForge `ModSorter` cycles), providing independent `isNativeTerrainLightingActive()` and `isNativeVolumetricBloomActive()` handoffs so `ZoltraakImpactPostProcessor`, `GargantuaPostProcessor`, and `ExplosionPostProcessor` never double-light terrain when ALB is active.

### 7.4 Gargantua, Explosion & Impact Fullscreen Post-Processors ([`GargantuaPostProcessor`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/GargantuaPostProcessor.java), [`ExplosionPostProcessor`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ExplosionPostProcessor.java), [`ZoltraakImpactPostProcessor`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakImpactPostProcessor.java))

- **4-Pass Full-Res `GL_RGBA16F` Pipeline & Ping-Pong Targets**: Renders volumetric black hole HDR radiance into `hdrFbo` at **100% Native Full-Res** across all quality tiers (`LOW / MEDIUM / HIGH / ULTRA`, zero fractional-upscale Moiré), executes the 6-level downsample pyramid (`downFbos[0..5]`) + 5-level 9-tap hardware-bilinear tent upsample pyramid (`upFbos[0..4]`) from `hdrWidth × hdrHeight`, and composites onto **100% Native Full-Res** `postTarget` alongside `sceneCopy`, `DepthSampler`, and `NoiseSampler` (3D white noise & organic streak channels). Runs seamlessly in both Vanilla (`AFTER_LEVEL`) and Iris/Oculus (`renderDeferredIrisPass()`).
- **Packed Vector Uniform Contract (`gargantua` & `gargantua_composite`)**:
  - `HoleCentre`: `vec4(eyePos.xyz, r_g)`
  - `SpinAxis`: `vec4(spinAxis.xyz, lensingMode)` (`0.0` off, `1.0` lensing, `2.0` lensing + chromatic aberration)
  - `HoleState`: `vec4(opened 0..1, criticality+blast 0..2, wrappedSeconds, swallowedCount)`
  - `DiskShape`: `vec4(worldIlluminationFlag, outerRadiusRg [8..40, default 22.0], raymarchTier [32|72|96|128 -> 56|81|96|116 adaptive geodesic steps] / lensFlares, brightness)`
  - `DiskU`: `vec4(tangentU.xyz, cutsceneWeight)`
  - `InverseProjectionMat`: Reconstructs eye-space rays and world-depth per pixel.
- **Adaptive Schwarzschild Geodesic, Analytic Disk Crossing, Analytic Hypernova & Radiance Fidelity**: Pass 1 (`gargantua.fsh`) integrates exact General-Relativistic null geodesics ($\mathbf{a} = -\frac{3}{2} r_s h^2 \mathbf{x} / r^5$, $r_s = 0.42 \cdot \text{baseScale}$, apparent shadow $b_{\text{crit}} = 1.091 \cdot \text{baseScale}$) via symplectic Velocity Verlet with adaptive step sizes (`56–116` zero-texture steps across `LOW`–`ULTRA`), continuous segment horizon checks (`rSegMin < rHorizon`), and exact analytic `y = 0` plane crossings (`1–2` hits/pixel × `6` `textureLod` = **10×–20× fewer texture reads** than fixed-step volumetric marching with **zero CRT grain, zero banding, and zero top-down cutouts**). Accretion plasma uses seamless 360° **2-Phase Time-Invariant Differential Keplerian Flow** (`~5×` inner/outer speed ratio, bounded phase offsets that never wind at any `gameTime`), warm golden-amber outer wings + detail-preserving inner Doppler ceiling, curved-ray Relativistic Doppler Beaming, a zero-texture edge-on volumetric cushion, hairline GR Photon Ring + airy corona, highlight-preserving Power-Reinhard + Hermite S-curve grading, Act 3 5-tick Vacuum Freeze, and an **Analytic Act 4 Relativistic Hypernova** (feathered dual-hemisphere Rayleigh-Taylor nebula + warped Cherenkov shock arcs, shredded spiral + radial-streamer accretion tsunami, Magnetar remnant core + diffraction spikes, Sakuga Blue-White Impact Snap, and depth-occluded **Helical GRB Polar Jets (`±SpinAxis`)** with Polar Breakout Flares).
- **Sibling Explosion Fullscreen Post-Pass (`ExplosionPostProcessor`)**: Shares the same `AFTER_ENTITIES` / `AFTER_LEVEL` Iris/Oculus bridge (`sceneCopy` + `postTarget` + `DepthSampler`) with a fast no-op early-out when all sub-effects are inactive, rendering dynamic terrain firelight, sweeping ground shockwave illumination, sky eclipse, horizon Mie glow, radial shockwave refraction, chromatic aberration, god rays, and impact frames via `explosion_post`.

### 7.5 Cinematic Camera Choreography, Event Hooks & Client Mixins (`client/cinematic/*` & `mixin/*`)

- **Keyframe Timeline & Camera Rig (`client/cinematic/*`)**: [`CinematicRigController`](src/main/java/com/frierenflight/zoltraakcinematic/client/cinematic/CinematicRigController.java) orchestrates priority-ordered [`CameraTrack`](src/main/java/com/frierenflight/zoltraakcinematic/client/cinematic/CameraTrack.java) phase timelines, [`CameraTransform`](src/main/java/com/frierenflight/zoltraakcinematic/client/cinematic/CameraTransform.java) shortest-arc Euler interpolation, [`CameraRigFrame`](src/main/java/com/frierenflight/zoltraakcinematic/client/cinematic/CameraRigFrame.java) local basis transforms, and [`CameraObstacleSolver`](src/main/java/com/frierenflight/zoltraakcinematic/client/cinematic/CameraObstacleSolver.java) outdoor/cave collision clearance.
- **Prebuilt Choreography**:
  - [`ZoltraakCutscenes`](src/main/java/com/frierenflight/zoltraakcinematic/client/cinematic/ZoltraakCutscenes.java): 4-phase Great Zoltraak track (`105` ticks, priority `15`, synchronized with `computeGreatZoltraakBeamSpeed` arriving by `t = 42` before Phase 3's `t = 48` orbital impact cut), pitch-aware Over-the-Shoulder pullback track for Standard/Corrupted Zoltraak (`chargeTicks + 20` ticks, priority `8`), and continuous sustained Over-the-Shoulder glide for Rapid/Corrupted Barrage (`CameraTrack.sustainedHold`, `6t` in / `7t` out, priority `9`) — both Over-the-Shoulder tracks preserve player FOV and glide directly from 1st-person eye via distance-gated `Camera.detached > 0.45m` without forcing `THIRD_PERSON_BACK` or swallowing Spacebar jumps.
  - [`GargantuaCutscenes`](src/main/java/com/frierenflight/zoltraakcinematic/client/cinematic/GargantuaCutscenes.java): 5-act journey — `playIncantation` Act 0 eased dolly pullback (`priority 10`), followed by `playSingularity` Acts 1–4 spanning `280` ticks (`14.0s`: Caster-Relative Rupture + Dolly-Zoom `0..60t`, 288° Eased Accretion Orbit `60..180t`, High-Altitude Vortex Ascent `180..240t`, Smooth Handoff `240..280t`, `priority 20`).
- **Event-Driven Render & Camera Hooks (Replacing Game-Renderer Mixins)**:
  - [`NeoForgeClientRenderHooks`](src/main/java/com/frierenflight/zoltraakcinematic/client/NeoForgeClientRenderHooks.java) (NeoForge 1.21.1) and [`ForgeClientRenderHooks`](forge/src/main/java/com/frierenflight/zoltraakcinematic/forge/client/ForgeClientRenderHooks.java) (Forge 1.20.1) hook `RenderFrameEvent.Pre` / `TickEvent.RenderTickEvent(START)` (`ZoltraakRenderPass.begin()`), `HIGHEST`-priority `RenderLevelStageEvent(AFTER_LEVEL)` (`ZoltraakRenderPass.finish()` before post-processors), `ViewportEvent.ComputeCameraAngles` (cutscene roll & `GargantuaShake` harmonic trauma; plus Forge cutscene camera takeover), `ViewportEvent.ComputeFov` (`CinematicRigController.blendFov`), and `RenderHandEvent` (viewmodel hand suppression during cutscenes).
- **Minimal Non-Fatal Client Mixins (`defaultRequire = 0`, `require = 0`)**:
  - **NeoForge (`zoltraak_cinematic.mixins.json`, JAVA_21)**: `CameraMixin` (zero-`@Shadow` `@Inject(method = "setup", at = @At("TAIL"), require = 0)` calling `NeoForgeClientRenderHooks.applyCutsceneCamera`) and `PlayerModelPoseMixin` (`zoltraak$gargantuaPose` levitation/incantation arm poses via `GargantuaCasterPose`).
  - **Forge (`zoltraak_cinematic.forge.mixins.json`, JAVA_17)**: `PlayerModelPoseMixin` only (`zoltraak$gargantuaPose`); camera takeover runs entirely in `ForgeClientRenderHooks`.
- **Log-Once Reflection Diagnostics**: `NeoForgeClientRenderHooks` and `ForgeClientRenderHooks` log once to `System.err` (`[ZoltraakCinematic]`) if any reflective `Camera` handle (`detached`, `setPosition`, `setRotation`) fails to resolve or invoke; [`ShaderCompatibility`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ShaderCompatibility.java) likewise logs once when an active Iris/Oculus shader pipeline fails depth-texture extraction (staying silent when Iris is absent or `pipeline == null`).

---

## 8. Networking & Client Controls

### 8.1 Keybindings & Client Events ([`ZoltraakCinematicClientEvents`](src/main/java/com/frierenflight/zoltraakcinematic/client/ZoltraakCinematicClientEvents.java))

| Default Key | Mapping Name | Action |
| :-: | :--- | :--- |
| **`X`** | `KEY_DEFENSE` | Instantly deploys the **360° Geodesic Dome** (`MODE_DOME`) via packet (`DefenseCastPayload`). |
| **`Z`** | `KEY_DEFENSE_SHIELD` | Instantly deploys the **Directional Hex Shield** (`MODE_DIRECTIONAL`) via packet (`DefenseCastPayload`). |
| **`V`** | `KEY_FLIGHT` | Toggles Flight Magic via packet (`FlightTogglePayload`). |
| **`\`** | `KEY_CONFIG` | Opens [`ZoltraakConfigScreen`](src/main/java/com/frierenflight/zoltraakcinematic/client/gui/ZoltraakConfigScreen.java) directly from gameplay (avoids colliding with Iris's default `K` toggle). |
| **`Spacebar`** | Cutscene Skip | Skips active camera director sequences back to manual player control. |

`ZoltraakCinematicClientEvents` also scales spell/boss `SoundInstance` volumes dynamically using `audio.modSoundVolume` (`getModSoundVolume()`).

### 8.2 Dual-Loader Packet Bridge (Protocol `"2"`)

- **NeoForge 1.21.1 (`ModCinematicNetworking`, protocol `"2"`)**: Registers `DefenseCastPayload` (`playToServer`), `FlightTogglePayload` (`playToServer`), and `ServerConfigSyncPayload` (`playToClient`, 25-field `ServerBalanceSnapshot` with isolated `ClientHandler` checking `!mc.isLocalServer()`) via `RegisterPayloadHandlersEvent`.
- **Forge 1.20.1 (`ForgeNetworkHandler`, protocol `"2"`)**: Registers `ForgeDefenseCastPacket`, `ForgeFlightTogglePacket`, and `ForgeServerConfigSyncPacket` (`Optional.of(NetworkDirection.PLAY_TO_CLIENT)` with isolated `ClientHandler`) over `SimpleChannel` (`zoltraak_cinematic:main`).
- **Config Sync Lifecycle**: Sent on player login from shared `FlightController.onPlayerLoggedIn` and broadcast on `ModConfigEvent.Reloading` (filtered to `ZoltraakCinematicConfig.SPEC` and marshaled to the main server thread via `server.execute(...)`); cleared on `ClientPlayerNetworkEvent.LoggingOut` (+ local-server `LoggingIn` guard) while surviving SMP dimension transfers.

---

## 9. Configuration Architecture, Real-Time UI & Sodium / Embeddium Integration

### 9.1 Dual-Tier TOML Model (`133` Total Options — Full Reference in [`CONFIG_GUIDE.md`](CONFIG_GUIDE.md))

- **Server / Common (`zoltraak_cinematic-common.toml` — `ZoltraakCinematicConfig`)**: **11 sections**, **104 keys** (`gargantua` 8, `flight` 10, `beams` 19, `barrage` 7, `barrier` 4, `qual_boss` 9, `items` 5, `explosion_magic` 12, `server_rules` 9, `spiegel` 17, `kings_tomb` 4) with `volatile` immutable dimension-blacklist caches and Shared-JVM-safe remote `ServerBalanceSnapshot` overlay for **31** client-relevant fields. See [`CONFIG_GUIDE.md`](CONFIG_GUIDE.md) and [`ZoltraakCinematicConfig.java`](src/main/java/com/frierenflight/zoltraakcinematic/config/ZoltraakCinematicConfig.java) for player-facing descriptions, presets, ranges, defaults, and Public Event API examples.
- **Client (`zoltraak_cinematic-client.toml` — `ZoltraakCinematicClientConfig`)**: 5 sections, **35 keys** cleanly separated for per-user visual comfort, shader performance, audio, spell glow, and Explosion charging/visual tuning (with pure static normalizers `normalizeViewMode`, `normalizeFirstPersonBeamStyle`, `normalizeHoleQuality`, `holeStepsForQuality`, `normalizeWorldGlow`, and `isWorldGlowActive` covered by unit tests):
  - **`visuals`**: `screenFlash`, `flashStrength` (`0.0`–`1.0`), `cameraShake`, `shakeStrength` (`0.0`–`3.0`), `flightTilt`, `cutsceneCamera`, `barrierView` (`CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL`), `barrierOpacity` (`0.0`–`1.0`, default `0.35`), `circleView` (`CENTER_FADE`, `MINIMAL`, `EDGE_ONLY`, `FULL`), `circleOpacity` (`0.0`–`1.0`, default `0.45`), `firstPersonBeamStyle` (`STAFF_BEAM`, `WORLD_POV`, `OVER_SHOULDER`, default `STAFF_BEAM`).
  - **`shaders`**: `blackHoleQuality` (`LOW`=56, `MEDIUM`=81, `HIGH`=96, `ULTRA`=116 effective adaptive geodesic steps; config codes `32/72/96/128`), `diskSize` (`8.0`–`40.0`, default `22.0`), `lensFlares`, `lightBending`, `colorFringe`, `worldGlow` (`SHADERS_ONLY`, `ALWAYS`, `OFF`).
  - **`audio`**: `modSoundVolume` (`0.0`–`2.0`, default `1.0`).
  - **`glow`**: 7 keys — `zoltraak`, `greatZoltraak`, `barrage`, `barrier`, `gargantua`, `qual`, `explosion` (`0.0`–`2.0` / `0%`–`200%`, default `1.0`).
  - **`explosion`**: 10 keys — `goldSparkCount` (`20`–`320`, default `160`), `fourPointStarCount` (`8`–`160`, default `64`), `parabolaStreamCount` (`8`–`160`, default `64`), `crossRayCount` (`0`–`12`, default `6`), `suctionLineCount` (`0`–`60`, default `28`), `skyFlareStrength` (`0.0`–`2.5`, default `1.35`), `particleScale` (`0.5`–`2.0`, default `1.15`), `skyRingHeight` (`0.5`–`2.5`, default `1.0`), `skyRingScale` (`0.4`–`2.5`, default `1.0`), `blastDomeScale` (`0.6`–`2.0`, default `1.0`).

### 9.2 Real-Time In-Game Studio UI ([`ZoltraakConfigScreen`](src/main/java/com/frierenflight/zoltraakcinematic/client/gui/ZoltraakConfigScreen.java))

- Works across both NeoForge (`IConfigScreenFactory`) and Forge (`ConfigScreenFactory`), and renders directly over a translucent dark gradient backdrop so graphic/shader adjustments take effect immediately as sliders move:
  - **6 Tabs**: `Barrier`, `Camera`, `Shaders`, `Glow` (`tab.bloom`), `Explosion`, `Audio`.
  - **Live Spec Mutation**: Edits active `ModConfigSpec.ConfigValue` instances immediately (e.g., tweaking `diskSize`, `blackHoleQuality`, per-spell glow percentages `0%–200%`, Explosion particle/ring/dome sliders, or `barrierOpacity`/`circleOpacity` while inspecting a live black hole or dome) and commits `ZoltraakCinematicClientConfig.SPEC.save()` on exit (`Done` or `ESC`). Supports one-click `Reset` (`resetDefaults()`).

### 9.3 Official Sodium 0.8+ & Embeddium 0.3.x Integration

- **NeoForge 1.21.1 — [`ZoltraakSodiumConfig`](src/main/java/com/frierenflight/zoltraakcinematic/compat/sodium/ZoltraakSodiumConfig.java)**: Declared exclusively via `META-INF/neoforge.mods.toml`:
  ```toml
  [modproperties.zoltraak_cinematic]
      "sodium:config_api_user" = "com.frierenflight.zoltraakcinematic.compat.sodium.ZoltraakSodiumConfig"
  ```
  *(Avoids annotation-based `@ConfigEntryPointForge` alongside TOML registration to prevent Sodium 0.8.13+ duplicate `modId` `IllegalStateException` collisions, and scales integer slider ranges cleanly within Java `IntegerCache` `-128..127` bounds.)* Uses Cyan theme (`0x33C0FF`) and `textures/gui/logo.png`, exposing the `Zoltraak Visuals` `ExternalPage` launcher (`ZoltraakConfigScreen`) plus 5 native Sodium pages: **Barrier & Camera**, **Shaders & FX**, **Spell Glow**, **Explosion**, and **Audio**.
- **Forge 1.20.1 — [`ZoltraakEmbeddiumConfig`](forge/src/main/java/com/frierenflight/zoltraakcinematic/forge/compat/ZoltraakEmbeddiumConfig.java)**: Registers natively with Embeddium 0.3.x via `OptionGUIConstructionEvent.BUS.addListener(...)`, exposing all 5 matching option pages (`barrier_camera`, `shaders`, `bloom`, `explosion`, `audio`) inside Embeddium's Video Options sidebar alongside Oculus while `ZoltraakSodiumConfig.java` is excluded from Forge staging.

---

## 10. Build, Verification, Testing & Deployment Pipeline

[`build_multiloader.py`](build_multiloader.py) automates full cross-loader compilation, bytecode verification, and unit testing without a Gradle daemon:

1. **NeoForge 1.21.1 Build (`--target neoforge`)**: Compiles `src/main/java` (**179** files) against `libs/` (auto-detecting `arcanelight_bridge-api-*.jar` as compile-only and falling back to `libs_forge/authlib.jar` if absent) using `-source 21 -target 21` `-encoding UTF-8` via relative forward-slash `@sources.args` argfiles (UTF-8 subprocess decoding), stamps single-source-of-truth `MOD_VERSION` into `${mod_version}` inside `META-INF/neoforge.mods.toml`, merges resources/mixins, bundles root `LICENSE` and `NOTICE.txt` into both root and `META-INF/`, packages `zoltraak_cinematic-neoforge-1.21.1-3.2.0.jar`, and optionally deploys via `--deploy` (`--deploy-dir` or `ZOLTRAAK_NEOFORGE_DEPLOY_DIRS`).
2. **Forge 1.20.1 Build (`--target forge`)**: Skips **24** trunk paths (**5** NeoForge-only files + **2** NeoForge `mixin/` files + **17** Forge override paths), adapts **155** shared trunk files (`adapt_common_source_for_forge`, including `ICancellableEvent` → `@Cancelable`, `event.server.*`, Spiegel entity attributes/`dropCustomDeathLoot`, `client.model.*`, `ModConfigEvent`/`ServerLifecycleHooks`, section `19b` camera billboard X-flip, and MC 1.20.1 `BlendMode` cache resets) alongside **26** Forge files (`forge/src/main/java`, **181** staged Java files total), compiles with `-source 17 -target 17` `-encoding UTF-8` via relative forward-slash `@sources.args` against `libs_forge/`, stamps `MOD_VERSION` into `${mod_version}` inside `META-INF/mods.toml`, converts MC 1.21+ data layouts sequentially via `adapt_forge_resource_path(...)` (`recipe` -> `recipes`, `loot_table` -> `loot_tables`, `neoforge/tags` -> `forge/tags`, `tags/{item,block,entity_type}` -> `tags/{items,blocks,entity_types}`) plus MC 1.20.1 `IViewRotMat` core shaders, injects `MixinConfigs: zoltraak_cinematic.forge.mixins.json` into `META-INF/MANIFEST.MF` via `--manifest`, bundles `LICENSE` and `NOTICE.txt`, remaps bytecode to SRG using `tools/remapper/` (`tiny-remapper`, excluded via `.gitignore`), packages `zoltraak_cinematic-forge-1.20.1-3.2.0.jar`, and optionally deploys via `--deploy`.
3. **Multi-Layer Automated Verification & Unit Testing (`--clean`, `--verify`, `--test`, `--unit-test`, `--python-tests`)**:
   - **Layer 1 — JAR, Semantic & ASM Bytecode Link Verification (`--verify` / `--test`)**:
     - **Offline ASM 9.7.1 Bytecode, Mixin, `BufferSource` & Dist-Safety Checker ([`tools/verify/BytecodeLinkVerifier.java`](tools/verify/BytecodeLinkVerifier.java))**: Indexes the mod JAR, JDK runtime, and loader dependency JARs (`libs/` or `libs_forge/`, translating `forge-1.20.1-minecraft-merged.jar` from Mojmap to SRG via `mappings-srg.tiny`), verifying every class, superclass/interface, `MethodInsnNode`, `FieldInsnNode`, `TypeInsnNode`, `LdcInsnNode`, `InvokeDynamicInsnNode` handle, `@Mixin`/`@Inject`/`@Shadow`/refmap target, CFG `MultiBufferSource.getBuffer`/`endBatch` stale-`VertexConsumer` lifecycle across all 29 multi-buffer methods, and dedicated-server dist-leak boundaries across all common classes (`303` classes / `182` server-safe on NeoForge; `306` classes / `185` server-safe on Forge; `0` errors).
     - **Packaging, Legal & Loader Isolation**: Bytecode major versions (`<= 65` Java 21 / `<= 61` Java 17) with zero test/shim class leaks, stamped manifests (`modId`, `MOD_VERSION`, `All Rights Reserved`, zero `${mod_version}`, acyclic `arcanelight_bridge` `ordering="NONE"`), isolated `ZoltraakArcaneLightCompat$BridgeImpl` with `0` bundled API classes and `0` outer/server leaks, `LICENSE`/`NOTICE.txt` in root + `META-INF/`, Forge `MANIFEST.MF` MixinConfigs, ServiceLoader SPI, Mixin configs & Forge refmap Searge entries, zero leaked NeoForge classes/mixins in Forge, Forge `m_` SRG checks, `IViewRotMat` / `getInverseViewRotationMatrix()`, Forge `BlendMode` shader parity & cache resets, `KingsVaultDoorBlock` `RenderShape.INVISIBLE` parity (NF & FG), Sodium/Embeddium APIs, and `libs/` hygiene.
     - **Semantic Data, Shader & Config Invariants**: Valid duplicate-key-free JSON/MCMETA across all entries; `en_us.json`/`th_th.json` key parity, zero blanks, and format-specifier parity (**336** keys); custom `damage_type/*.json` collision guard against Vanilla `message_id`s + localized `death.attack.*` checks; **6** Datapack gameplay tags (`block` & `entity_type`), **3** Minecraft block immunity/tool tags (`wither_immune`, `dragon_immune`, `mineable/pickaxe`), **18** recipes (`6` bound scroll recipes), Curios `data/zoltraak_cinematic/curios/entities/zoltraak_entities.json` (`player` + `charm`) binding check, King's Tomb worldgen bundle & chest loot schema (`type=='minecraft:chest'`, valid pools/entries/mod items, Forge component guard), **2** block loot tables (`spiegel_pedestal`, `tomb_warded_stone`), and `entities/qual_boss.json` & `entities/spiegel_core.json` boss loot table parity across singular (1.21.1) and plural (1.20.1) directories; **13** Public Server Gameplay Events (`api/event/`, verifying `@Cancelable` on Forge / `ICancellableEvent` on NeoForge), **25-field** S2C `ServerBalanceSnapshot` packet presence, and Live-Server QA Harness (`qa/ZoltraakServerSelfTest`, `qa/QaMetrics`, `platform/SelfTestPlayerHandle`); `ModCinematicSounds.java` ↔ `sounds.json` ↔ mono `.ogg` header/subtitle 1:1 parity (**25** events / **19** custom `.ogg` assets); **114** `REQUIRED_ASSETS` (incl. remastered item models/PNGs; legacy `spiegel_core.*` removed) plus PNG alpha hygiene, `spiegel_core_sdf` shader & 3-state `spiegel_pedestal` JAR checks; all **32** GLSL 150 shaders (**96** files: `#version 150`, comment-stripped uniform/sampler declarations, attribute/varying parity, Veil AST ternary guard, 2-arg `atan(y, x)` zero-guard check, `smoothstep` bounds check, `pow`/post-discard derivative/unguarded `normalize` lint, `glslangValidator` compilation of all 64 stages, and sync with `ZoltraakCinematicShaders.java`); 3-way client config UI parity (**35** keys across Vanilla, Sodium, Embeddium); and cross-loader billboard chirality guard (zero raw `poseStack.mulPose(camera.rotation/cameraOrientation)` in shared client trunk).
   - **Layer 2 — Python Build-Adapter & Verifier Mutation Tests (`--python-tests` / `tests/python/test_build_adapter.py`)**: **37** `unittest` cases validating `fix_holder`, `transform_vertex`, `adapt_common_source_for_forge` (including Spiegel entity/attribute/loot adaptations, multi-interface/generic `ICancellableEvent` → `@Cancelable`, `ModConfigEvent`, `ServerLifecycleHooks`), `adapt_forge_resource_path`, `adapt_core_shader_for_forge`, `adapt_recipe_for_forge` (`result.id`/`components` → `result.item`/`nbt` across all 6 bound scroll recipes), `stamp_manifest_version`, relative `@argfile` compilation under `Cp1252`/`MS874`, Forge `BlendMode` cache reset injection, GLSL/lang/PNG/OGG/loot/worldgen/dup-key/RenderShape mutation guards, Spiegel SDF v3/SFX/King's Tomb verifier invariants, `tools/run_server_test.py` world-name path-traversal guard, numeric version sort & multi-line stacktrace analyzer, plus synthetic positive/negative bytecode mutation tests for both `BufferSource` stale-`VertexConsumer` detection and Dedicated-Server dist-leak detection.
   - **Layer 3 — Zero-Dependency Pure-Java Unit Tests (`--unit-test` / `src/test/java/`)**: **117** tests across **12** suites (`FlightMechanicsTest`, `SpellMathAndDamageTest`, `DefenseBarrierGeometryTest`, `CinematicCameraTest`, `BossAndConfigUiTest`, `ExplosionChargeBufferContractTest`, `LightBridgeApiTest`, `SpiegelPhaseATest`, `SpiegelPhaseBTest`, `KingsTombTest`, `SpiegelVisualMathTest`, `ZoltraakChargeMathTest`) executed by [`ZoltraakUnitTestRunner`](src/test/java/com/frierenflight/zoltraakcinematic/test/ZoltraakUnitTestRunner.java) in ~`1.5s` without booting Minecraft.
   - **Layer 4 — Automated Live Dedicated Server QA & Stress Harness (`tools/run_server_test.py` + `qa/ZoltraakServerSelfTest.java`)**: Zero-dependency Python orchestrator deploys the built JAR, boots a headless Dedicated Server (`nogui --world zoltraak_qa_tmp`) directly via `@win_args.txt`/`@unix_args.txt`, drives `/zoltraak selftest` (**14** end-to-end live-world tests including Case 10 Spiegel Curios/ISS/Pedestal/Dual-Path hooks, Case 11 Mirror Refraction/Clone Recast Swap/First-Class Privilege Curios `charm` hooks, Case 12 Spiegel SoundEvents/SDF v3 state getters/3-state Pedestal recharge/live Zoltraak Beam Reflection + bounce cap hooks, Case 13 King's Tomb worldgen, chest loot, anti-cheese vault guards, `7×9` Vault Gate unsealing/relock & Echo-missing/cap self-heal, and Case 14 Convergent Zoltraak Lv.1 Legendary metadata, `InscriptionTableMenu` inscription, RMB-only enforcement, per-player `0.5s` shot cooldown & RMB-reset macro guard, `MirrorCloneProfile` blacklist, point-blank hit, 2-point solid-wall occlusion, 1-HP Human zero-leak vs. Corrupted barrier shatter+overflow, and reflected `100%` Convergent beam scale parity) and `/zoltraak stress <standard|raid>` (200-tick MSPT/heap/cleanup benchmark) via `stdin`, audits boot/runtime/shutdown logs for crashes or dist leaks, cleans up the temporary world, and exits `0`/`1`.

---

## 11. Summary of Mod Systems

| Module / Subsystem | Primary Classes / Assets | Responsibility |
| :--- | :--- | :--- |
| **Bootstrap & Platform SPI** | `ZoltraakCinematicMod`, `ZoltraakCinematicForgeMod`, `Services`, `IPlatformHelper` | Cross-loader initialization, thread-safe `ModConfigEvent` sync hooks, registries, UI factory registration, and packet/entity/claim abstractions |
| **Schools, Spells & Relics** | `ModCinematicSchools`, `ModCinematicSpells` (12), `ConvergentZoltraakSpell`, `CorruptedConvergentZoltraakSpell`, `SpellRuleChecks`, `ModCinematicItems` (23), `ZoltraakCurioItem`, `FirstClassPrivilegeItem`, `ModCinematicAttributes` (4) | Ordinary, Black Hole & Fire spell progression (incl. Lv.1 Legendary Hold-RMB `convergent_zoltraak` & `corrupted_convergent_zoltraak`, `mirror_refraction` & `mirror_clone`), dimension/cap enforcement, staves, grimoires, Curios (with `charm` slot binding `zoltraak_entities.json`), `ChronosDilatationWatchItem`, `SpiegelShardItem` |
| **Combat, Barriers & Bosses** | `ZoltraakCinematicBeamEntity`, `ZoltraakChargeCircleEntity`, `ZoltraakChargeEvents`, `ZoltraakBarrageProjectileEntity`, `DefenseBarrierEntity`, `GeodesicDomeData`, `ZoltraakMode`, `IZoltraakVisualEntity`, `FlightController`, `DefenseBarrierInterceptor`, `FlightEvents`, `DefenseEvents`, `SpiegelEvents`, `ExplosionMagicEntity`, `ExplosionDamage`, `QualBossEntity` + 4 AI goals, `QualSealingStoneBlock`, `QualUnsealHelper`, `SpiegelCoreEntity`, `FrierenEchoEntity`, `FrierenEchoCombatGoal`, `MirrorCloneEntity`, `AbstractMirrorHumanoidEntity`, `MirrorRefractionEntity`, `SpiegelPedestalBlock`, `SpiegelPedestalHelper`, `IronsSpellSnapshotProvider` | Single-spot PvP scaling, Hold-RMB Convergent Zoltraak charging circles with per-player `0.5s` shot cooldown (`LAST_SHOT_GAME_TICKS`), beam piercing (`2–4` block opt-in penetration) & mirror reflection (`maxBounces = 2`), 24-circle homing barrages, shared flight/barrier/melee-parry event logic, Frequency-7 dome (`492` cells / `1,470` edges), 4+4 slice opt-in Explosion volcanic crater detonation, 4-phase Qual boss & unsealing ritual, plus Spiegel Water-Mirror Demon (Dual-Path crystal vulnerability, 3-phase Frieren Echo with Blindspot & Height of Magic, SMP-clamped player Mirror Clones, Mirror Refraction/Clone spells & SMP-resettable pedestal) |
| **Public Gameplay Events API** | `api/event/*` (13 classes: `ZoltraakBeamImpactEvent`, `DefenseBarrierAbsorbEvent`, `DefenseBarrierBreakEvent`, `GargantuaDetonateEvent`, `ExplosionDetonateEvent`, `FlightManaDrainEvent`, `QualUnsealEvent`, `QualPhaseChangeEvent`, `SpiegelAwakenEvent`, `SpiegelCloneSpawnEvent`, `SpiegelCoreShatterEvent`, `MirrorRefractionReflectEvent`, `KingsVaultUnlockEvent`) | Zero-dependency native server events (`NeoForge.EVENT_BUS` / `MinecraftForge.EVENT_BUS`) with JavaBean accessors and `ICancellableEvent` ↔ `@Cancelable` adaptation for Java Addons & KubeJS |
| **Kerr Singularity Engine** | `GargantuaEntity`, `GargantuaDamage`, `GargantuaCommands` | Relativistic entity/projectile/item pull (zero block destruction, zero world-time mutation, configurable vortex cap & lifetime), Act 1 overshoot opening, tidal shear, `applyGroundClearance`, supernova blast |
| **Core GLSL 150, Deferred Pass & Light Bridge** | `ZoltraakCinematicShaders` (**32** shaders / **96** files), `ProceduralMagicCircleEmitter`, `ZoltraakChargeCircleRenderer`, `ZoltraakRenderPass`, `ZoltraakRenderTypes`, `ZoltraakImpactFx`, `ZoltraakImpactPostProcessor`, `ZoltraakClientLightCollector`, `api/light/*`, `ZoltraakArcaneLightCompat`, `ExplosionChargeRenderer`, `ExplosionMagicRenderer`, `ExplosionPostProcessor`, `ShaderCompatibility`, `GargantuaPostProcessor`, `GargantuaPreviewRenderer`, `SpiegelCoreRenderer` (`spiegel_core_sdf`), `MirrorHumanoidRenderer`, `MirrorRefractionRenderer`, `SpiegelPedestalRenderer` | Universal `AFTER_LEVEL` deferred rendering, 6-layer Z-parallax SDF magic circles with firing circuit pulse, Pre-Split `RenderState` `ZoltraakChargeCircleRenderer`, Analytic 3D Volumetric Ray-Capsule & Staff-to-Crosshair 1st-person Zoltraak beams, Great Zoltraak zero-alloc pillar & Adaptive Sphere-Traced 3-band cel-shaded impacts (unified across Standard, Black & Great Zoltraak with ground Mach collars & cel-shaded plumes), Iris Dual-Pass Emissive Bridge, 4-pass full-res `GL_RGBA16F` Gargantua pipeline, Sakuga impact frames, Full Raymarched SDF v3 `spiegel_core_sdf` + `mirror_clone`/`mirror_refraction` GLSL 150 shaders + entity-free immutable Pre-Split `RenderState` Spiegel/Mirror/Pedestal renderers (zero raw OpenGL), optional Zero-GC Arcane Light Bridge ABI v2.0 PBR lighting (`POINT` / `CAPSULE` / `SPOT` / `RING` / `DISC`) & physical radiance calibration |
| **Cinematic Camera, Hooks & Mixins** | `CinematicRigController`, `CameraTrack`, `CameraTransform`, `CameraRigFrame`, `CameraObstacleSolver`, `ZoltraakCutscenes`, `GargantuaCutscenes`, `GargantuaScreenFx`, `GargantuaShake`, `NeoForgeClientRenderHooks`, `ForgeClientRenderHooks`, `CameraMixin` (NF, zero `@Shadow`), `PlayerModelPoseMixin` (NF/FG) | Multi-phase caster-relative eased camera choreography (incl. dynamic Convergent `OVER_SHOULDER` pullback), event-driven render/camera/FOV/hand hooks with log-once reflection diagnostics, harmonic trauma shake, blinding blast flashes & levitation poses |
| **Pure Domain Logic** | `logic/SpellMath`, `logic/ZoltraakChargeMath`, `logic/BarrierGeometry`, `logic/SpiegelEncounterMath`, `logic/SpiegelVisualMath`, `logic/MirrorCloneProfile`, `logic/MirrorSpellMath`, `logic/KingsTombLayout` | Loader-neutral spell/charge/boss/Spiegel/MirrorClone/MirrorSpell/KingsTomb/PvP/dimension/config/cutscene/crater/penetration math, Spiegel SDF support-depth/perspective-quad/5-state telemetry/ABI v2.0 light curves, and 61-cell hex / 360° dome ray-intersection geometry decoupled from Entity/Screen `<clinit>` (100% MC 26.4 portable) |
| **Config, S2C Sync, Studio UI, Pixel-Art HUD & Sodium / Embeddium** | `ZoltraakCinematicConfig` (`104` keys), `ServerBalanceSnapshot` (`31` synced fields), `ServerConfigSyncPayload` / `ForgeServerConfigSyncPacket`, `ZoltraakCinematicClientConfig` (`35` keys), `ZoltraakConfigScreen` (6 tabs), `ZoltraakTooltipRenderer` (5 pixel-art themes), `ZoltraakHudRenderer` (Compact `0.80x` Qual & Unified Spiegel Boss Bars + Flight Status HUD `176×26` + Convergent Crosshair Charge Gauge w/ `0.5s` CD sweep), `ZoltraakSodiumConfig`, `ZoltraakEmbeddiumConfig`, [`CONFIG_GUIDE.md`](CONFIG_GUIDE.md) | Dual-tier TOML configuration (`139` total options), Shared-JVM-safe S2C Config Sync (Protocol `v2`), live 6-tab Studio UI (`\` key), zero-mixin 5-theme `128×256` 16-bit pixel-art custom tooltip frames (`textures/gui/tooltip_frames.png`), zero-mixin compact `0.80x` (`182.4px` Vanilla-aligned) 16-bit Qual Boss Bar (`228×28` atlas), Unified Single Spiegel Encounter Bar (`spiegel_hud.png` `256×128`), Winged Frieren Flight Magic Status HUD (`176×26`), Convergent Crosshair Charge Gauge with `0.5s` shot-cooldown recovery readout, official Sodium 0.8+ (NeoForge) and Embeddium 0.3.x (Forge) Video Options integration, and player/admin/modpack guide |
| **Multi-Loader Build, QA & Test Suite** | `build_multiloader.py` (`123` verified core assets), `tools/verify/BytecodeLinkVerifier.java`, `tools/run_server_test.py`, `tools/pixel_art_kit.py`, `tools/model3d_kit.py`, `tools/generate_qual_assets.py`, `tools/generate_spiegel_assets.py`, `tools/generate_spiegel_sfx.py`, `tools/generate_kings_tomb_assets.py`, `tools/generate_spell_icons.py`, `tools/generate_spell_scrolls.py`, `tools/generate_tooltip_frames.py`, `tools/generate_hud_assets.py`, `tools/generate_focus_items.py`, `client/renderer/ZoltraakScrollModelHandler`, `qa/ZoltraakServerSelfTest`, `qa/QaMetrics`, `platform/SelfTestPlayerHandle`, `tests/python/test_build_adapter.py`, `src/test/java/` (`ZoltraakUnitTestRunner` + 12 suites incl. `KingsTombTest`, `SpiegelVisualMathTest` & `ZoltraakChargeMathTest`) | Standalone NeoForge/Forge compilation, relative `@sources.args` argfiles + UTF-8 subprocess decoding, `${mod_version}` manifest stamping, SRG/recipe/tag/loot-table/event/shader adaptation, ASM 9.7.1 bytecode/Mixin/BufferSource/dist-safety/soft-depend checking, semantic data/config/shader/GLSL/OGG/PNG/Curios-entity/Spiegel-SDF-asset verification, Qual (`94` cubes / `27` bones / `6` clips) GeckoLib 4 model + Full Raymarched SDF v3 (`spiegel_core_sdf`), 3D `java_block` remodels (`frieren_staff`, `qual_sealing_stone`, 3-state `spiegel_pedestal`), 8 synthesized Spiegel/Vault `.ogg` SFX (`25` events / `19` `.ogg`), 32×32 16-bit spell icons (`12`), animated per-spell scrolls (`12`), 5-theme tooltip atlas & 16-bit Boss Bar / Flight HUD atlases, zero-mixin `BakedModelWrapper` scroll resolution, 155 automated unit tests (`38` Python + `117` Pure-Java), plus live Dedicated Server QA (`/zoltraak selftest` 14 cases & `/zoltraak stress`) and headless auto-runner |
