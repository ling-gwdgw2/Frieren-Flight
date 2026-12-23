# Changelog — Zoltraak: Cinematic Edition

All notable changes, hotfixes, and compatibility updates for **Zoltraak: Cinematic Edition** (`zoltraak_cinematic`, supporting **NeoForge 1.21.1** and **Forge 1.20.1**) are documented in this file.

---

## [2.0.3] — 2026-12-23 (Procedural SDF Magic Circles, Wide Barrage, Custom Audio Suite, Stability & Verification Overhaul)

This major update introduces **100% Procedural 6-Layer SDF Magic Circles**, reworks **Zoltraak: Rapid Barrage / Corrupted Barrage** into a wide anime 3-arc 24-circle sequential formation with 4-beat FRICKE VFX, replaces vanilla spell audio across **Zoltraak**, **Gargantua**, and **Explosion Magic** with a **12-file custom Mono 44.1 kHz `.ogg` audio suite**, fixes a critical **Explosion Magic** client crash on NeoForge 1.21.1 (`IllegalStateException: Not building!`), removes disruptive target knockback across major combat spells, resolves **93 audited bugs** (`43` gameplay/boss/camera/loader + `50` shader/VFX/barrage rendering bugs), adds a complete English **[`CONFIG_GUIDE.md`](CONFIG_GUIDE.md)** covering all 96 options, and expands automated **ASM Bytecode / `BufferSource` / Dedicated-Server Dist-Safety** verification to **58 unit tests**.

### Added & Upgraded — Procedural SDF Magic Circles & Shader Animation Overhaul
- **100% Procedural 6-Layer Z-Parallax SDF Magic Circles** ([`ProceduralMagicCircleEmitter`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ProceduralMagicCircleEmitter.java), [`magic_circle.fsh`](src/main/resources/assets/zoltraak_cinematic/shaders/core/magic_circle.fsh), [`black_magic_circle.fsh`](src/main/resources/assets/zoltraak_cinematic/shaders/core/black_magic_circle.fsh)):
  - Replaced flat textured quads with multi-layer procedural GLSL 150 SDF assembly featuring staggered depth parallax (`40%` Z-compression in First-Person, `100%` in Third-Person / Cinematic Camera), closed gothic ogive 6-pointed star frames, 12-archetype Frieren ancient calligraphy (`celestialRuneGlyph`), outer pocket runes, non-overlapping outer chevrons/brackets, and deepened Royal-Violet / Electric-Magenta contrast for Qual's abyssal circle (`zoltraak_magic_circle.png` retained as reference/fallback).
- **Tier 1–3 Shader & VFX Animation Polish & 50-Bug Shader/VFX Audit Fixes**:
  - Upgraded pacing, volumetric bloom, refraction, barrier resonance, and continuity across all **28** GLSL 150 shaders (`84` files) and renderers (`GargantuaPostProcessor`, `GargantuaRenderer`, `ExplosionPostProcessor`, `ExplosionMagicRenderer`, `ExplosionChargeRenderer`, `DefenseBarrierRenderer`, `GreatZoltraakRenderer`, `ZoltraakRenderer`, `BlackZoltraakRenderer`, `QualBossRenderer`, `QualSealingStoneRenderer`, `ZoltraakRenderPass`, `ZoltraakCutscenes`, `CinematicRigController`, `CameraObstacleSolver`).
  - Resolved all **50** audited shader/VFX bugs including `smoothstep` monotonicity bounds (now automatically enforced by `build_multiloader.py`), uniform/varying parity, blend/scissor/depth restoration, Iris Dual-Pass Emissive Bridge sync, and Forge 1.20.1 `IViewRotMat` parity.

### Changed & Upgraded — Wide Anime 24-Circle Sequential Rapid Barrage
- **Wide 3-Arc Formation & Sequential Rapid-Fire** ([`SpellMath`](src/main/java/com/frierenflight/zoltraakcinematic/logic/SpellMath.java), [`FernBarrageSpell`](src/main/java/com/frierenflight/zoltraakcinematic/spell/FernBarrageSpell.java), [`CorruptedBarrageSpell`](src/main/java/com/frierenflight/zoltraakcinematic/spell/CorruptedBarrageSpell.java), [`ZoltraakBarrageArrayRenderer`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakBarrageArrayRenderer.java), [`ZoltraakBarrageProjectileEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/ZoltraakBarrageProjectileEntity.java), [`RapidZoltraakRenderer`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/RapidZoltraakRenderer.java)):
  - Expanded the **24-circle** array into an anime-accurate `14.1m`-wide 3-arc halo (`0.46–0.70m` scale/depth variation, guaranteed non-overlapping `>= 0.57m` rim clearance) with cascading 16-tick bloom, pitch-aware 3D halo basis, wall clearance (`resolveClearCirclePos`), frozen synced `spawnOrigin`, Qual Boss `1.15x` scaling, and sequential `1–2` bolts/tick rapid fire.
  - Added **4-Beat FRICKE VFX Choreography** (`barrage_fx.fsh`, `rapid_zoltraak_bullet.fsh`): client-predicted 3-tick pre-fire telegraph + precursor targeting laser, dual muzzle & razor aftershock ring + sparks, 3D Z-recoil kickback, and plasma bead breakup on impact.
  - Fixed **8** Barrage rendering bugs: far-to-near `BLACK_CIRCLE` painter's sort, Iris Phase 1 12-sample/11-tick sync, client-side `hitPos` + `clientImpactAge` fade decay, and shadow-pass / frustum guards.

### Added & Changed — Complete Custom Audio Suite (`12` `.ogg` Files) & Vanilla Sound Purge
- **Purged Vanilla Minecraft Sounds from Zoltraak, Gargantua & Explosion Magic** ([`sounds.json`](src/main/resources/assets/zoltraak_cinematic/sounds.json), [`NOTICE.txt`](NOTICE.txt), [`ExplosionMagicEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/ExplosionMagicEntity.java), [`ZoltraakCinematicBeamEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/ZoltraakCinematicBeamEntity.java), [`GargantuaSpell`](src/main/java/com/frierenflight/zoltraakcinematic/spell/GargantuaSpell.java), [`QualCataclysmicGoal`](src/main/java/com/frierenflight/zoltraakcinematic/entity/boss/ai/QualCataclysmicGoal.java), [`QualBossEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/boss/QualBossEntity.java)):
  - Removed all remaining vanilla `SoundEvents` layers from **Zoltraak** (all 4 spells & beam entity) and **Explosion Magic** (`FIRECHARGE_USE`, `BEACON_POWER_SELECT`, `WARDEN_SONIC_CHARGE`, plus `sounds.json` vanilla `block.beacon.activate` and `item.trident.thunder` aliases), and fixed Gargantua cast-finish overlap, Qual Phase 4 40-tick rumble loop / duplicate charge, and Qual barrier-deflect audio.
  - Bundled **12** mastered Mono 44.1 kHz Ogg Vorbis assets under `assets/zoltraak_cinematic/sounds/`:
    - **Original Synthesized Anime DSP (5)**: `zoltraak_charge.ogg`, `zoltraak_great_fire.ogg`, `astral_singularity_collapse.ogg`, `explosion_launch.ogg` (crimson sky-beam ascent + apex golden flash lock), and `explosion_pillar.ogg` (orbital flame-pillar drop + atmospheric air-suction vacuum pocket into detonation).
    - **Royalty-Free Pixabay SFX (7, credited in `NOTICE.txt`)**: `zoltraak_fire.ogg` & `zoltraak_fire_2.ogg` (randomized dual fire variants), `zoltraak_impact.ogg`, `explosion_charge.ogg` (timed to climax across the 110-tick chant), `explosion_detonate.ogg`, `singularity_charge.ogg`, and `singularity_active.ogg` (seamless 40-tick loop).

### Fixed — Critical Crash & Rendering Pipeline Stability
- **Fixed Explosion Magic charging crash (`IllegalStateException: Not building!`) on NeoForge 1.21.1 & silent star-halo corruption on Forge 1.20.1** ([`ExplosionChargeRenderer`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ExplosionChargeRenderer.java)):
  - Strictly separated Pass 1j (`EXPLOSION_VORTEX_RING` Mode 5 star halos & parabolic spark dots) and Pass 2 (`LIGHT` 4-point cross-star triangle meshes) so `EXPLOSION_VORTEX_RING` is flushed with `batchBloom` scaling **before** opening `LIGHT`.
  - Prevents vanilla MC 1.21.1 `MultiBufferSource.BufferSource` (both Iris deferred `ZoltraakRenderPass.BUFFERS` and non-Iris `mc.renderBuffers().bufferSource()` without batching mods like ImmediatelyFast) from closing `vortexVc` mid-pass, and eliminates silent `QUADS + UV` writes into `TRIANGLES + POSITION_COLOR` on Forge 1.20.1.
- **Hardened Dedicated Server Isolation**:
  - Isolated `QualBossEntity` client magic-data fallback inside `QualBossEntity$ClientHandler` guarded by `level().isClientSide && Services.PLATFORM.isClient()`, achieving 100% zero client-class references across all server-loadable classes on both loaders.
- **Fixed Shaders, Post-Processing, Camera & UI Visual Bugs**:
  - Fixed NeoForge 1.21.1 cutscene camera order (eliminated double `GargantuaShake`, preserved Zoltraak/Explosion shake during cutscenes, removed 1-frame roll lag, and fixed F5 mirrored front-view roll inversion).
  - Eliminated `normalize(vec3(0.0))` `NaN`-poison black-screen blooms in `gargantua_composite.fsh`, `explosion_post.fsh`, and `gargantua.fsh`, and added zero-length guards to all 2-argument `atan(y, x)` calls across 9 core shaders.
  - Fixed `GargantuaPostProcessor` scissor artifacts (Act 3 vignette box pop, lensing UV out-of-bounds reads, clipped 6-mip bloom edges, and `along <= 0.0` disc slice near `boundRadius`), `ExplosionPostProcessor` respecting `worldGlow = SHADERS_ONLY`, and `GlStateManager` / `GL_SCISSOR_BOX` state restoration.
  - Fixed `PlayerModelPoseMixin` outer arm sleeves (`leftSleeve`/`rightSleeve`) detaching during Gargantua casts on both loaders, Gargantua cast cutscene Space-skip & cancel handling, `QualBossRenderer` teleport shockwave color encoding & Forge 1.20.1 billboard chirality, `ZoltraakBarrageArrayRenderer` FPS-tied `introTicks`/shadow-pass/corrupted muzzle color, `GreatZoltraakRenderer` back-view spin & corrupted circle shader, `QualSealingStoneRenderer` divide-by-zero NaN guard, `ShaderCompatibility` reflection fallback, `GargantuaPreviewRenderer` Iris frame sync, `LevelEvent.Unload` client state cleanup, duplicate Sodium/Embeddium Explosion slider labels, and compact-viewport `ZoltraakConfigScreen` footer clamping.

### Fixed — Gameplay, Combat, Multiplayer, Boss AI & Cross-Loader Parity
- **Fixed Vanilla Explosion Death Message Hijack**: Changed [`damage_type/explosion.json`](src/main/resources/data/zoltraak_cinematic/damage_type/explosion.json) `message_id` from `"explosion"` to `"zoltraak_cinematic.explosion"` so Creeper, TNT, End Crystal, and bed explosions retain their vanilla Minecraft death messages.
- **Fixed Zoltraak, Barriers & Flight Combat Exploits / Consistency**:
  - Fixed distant enemy barriers reducing or zeroing Zoltraak piercing damage against mobs standing *in front* of the barrier, preserved full Ender Dragon headshots (`EnderDragonPart`), guarded distant tunnel carving with `level.isLoaded(bp)`, and extended `ZoltraakMode.LARGE` entity lifetime to `126` ticks to match its fade-out curve.
  - Blocked free unlimited Scroll casts via `X`/`V` hotkeys (`DefenseCastPayload` / `FlightTogglePayload`), aligned `X`-cast Dome HP to the intended `0.75x` scaling, prevented free double-tap barrier HP/duration resets, added Spectator/dead checks, and upgraded Forge 1.20.1 `FlightEvents`/`DefenseEvents` from `LivingHurtEvent` to `LivingAttackEvent` (preventing false hurt flashes/knockback/i-frames).
  - Fixed `FlightMagicSpell` allowing toggle-off when mana `< 25` or spellbook is unequipped, stopped Scroll/Command mana refund farming, removed the relog mid-air fall-damage immunity exploit, respected `autoFlyInAir = false`, avoided conflicts with Elytra/mounts/ladders, and aligned tooltip minimum flight drain.
  - Fixed `DefenseBarrierEntity` and `ZoltraakBarrageProjectileEntity` saving owner/target **UUIDs** instead of volatile runtime entity IDs to NBT, and resolved tick-order races on Corrupted Barrage `2x` barrier shred & Wither bleed.
- **Fixed Gargantua & Qual Boss AI**:
  - Fixed `GargantuaEntity.tearSurfaceBlocks()` failing to lift ground blocks outdoors and pulling mountain surface blocks when cast underground in caves; added `protectAllies`, `isFriendlyFireBetween`, and PvP (`canHarmPlayer`) checks to vortex pull & blast; clamped blast damage to true spherical radius; fixed late-join client visual age sync; ensured surface block reconstruction triggers on chunk unload (`EntityLeaveLevelEvent`) and server stop (`ServerStoppingEvent`).
  - Locked `QualCombatGoal` and `QualAntiBarrierGoal` during Phase 4 Cataclysmic Gargantua charging, fixed Shadow Blink / aerial ceiling clearance for Qual's `2.8`-block height, fixed `FernBarrageSpell` auto-targeting PvP/mob priority, persisted Phase 4 cooldown across world reloads, and fixed `QualSealingStoneBlockEntity` `setChanged()` persistence & `VoxelShape` height bounds.

### Changed — Spell Knockback Removal
- **Removed target knockback impulses from offensive spells** ([`ExplosionMagicEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/ExplosionMagicEntity.java), [`GargantuaEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/GargantuaEntity.java), [`ZoltraakCinematicBeamEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/ZoltraakCinematicBeamEntity.java), [`ZoltraakBarrageProjectileEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/ZoltraakBarrageProjectileEntity.java), [`ZoltraakDamage`](src/main/java/com/frierenflight/zoltraakcinematic/ZoltraakDamage.java)):
  - Removed knockback launches on **Explosion Magic** detonation, **Gargantua** Supernova blast *(inward gravitational pull remains intact)*, **Zoltraak / Great Zoltraak** direct piercing & impact splash hits, and **Zoltraak Barrage / Corrupted Barrage** rapid hits *(item-use stagger, shield break, and debuffs remain intact)*, while suppressing vanilla hurt knockback via `DamageSources.ignoreNextKnockback(...)` and removing the unused `beams.beamKnockback` config key.

### Added — Documentation & Automated Multi-Layer Verification
- **New English Configuration Handbook ([`CONFIG_GUIDE.md`](CONFIG_GUIDE.md))**: Comprehensive player & server-admin guide documenting all **96** configuration options (`34` Client + `62` Common/Server), 5 ready-to-use presets, and FAQ; synced [`README.md`](README.md) and [`ARCHITECTURE.md`](ARCHITECTURE.md).
- **Offline ASM Bytecode Verifier & 58 Automated Unit Tests**:
  - Added [`tools/verify/BytecodeLinkVerifier.java`](tools/verify/BytecodeLinkVerifier.java) verifying every class/method/field link, SRG mapping, Mixin/refmap target, CFG `MultiBufferSource.getBuffer`/`endBatch` stale-`VertexConsumer` lifecycle, and Dedicated-Server dist-leak boundaries across both NeoForge 1.21.1 and Forge 1.20.1 JARs.
  - Added **23** Python unit & mutation tests ([`tests/python/test_build_adapter.py`](tests/python/test_build_adapter.py)) and **35** zero-dependency Pure-Java unit tests (`src/test/java/`), including strict MC 1.21.1 `BufferSource` contract tests (`ExplosionChargeBufferContractTest`) and wide 24-circle barrage geometry tests (`SpellMathAndDamageTest`).

### สรุปการอัปเดตเวอร์ชัน 2.0.3 (ภาษาไทย)
- **วงเวท Procedural SDF 100% (6 เลเยอร์แยกความลึก Z-Parallax)**: แทนที่วงเวทแบบรูปภาพนิ่งด้วย Procedural GLSL 150 SDF แท้ใน `magic_circle.fsh` และ `black_magic_circle.fsh` พร้อม [`ProceduralMagicCircleEmitter`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ProceduralMagicCircleEmitter.java) ประกอบร่างทีละชั้น (บีบระยะ Z เหลือ 40% ในมุมมองบุคคลที่ 1), ดาว 6 แฉกกรอบโค้งโกธิกปิดสมบูรณ์, อักขระโบราณสไตล์ Frieren 12 รูปแบบ, โทนม่วงเข้ม-มาเจนต้าของควาล (เก็บ `zoltraak_magic_circle.png` ไว้เป็นไฟล์อ้างอิง/สำรอง)
- **ยกระดับแอนิเมชัน Shader ครบทั้ง 3 Tier & แก้บั๊ก Shader/VFX 50 รายการ**: ขัดเกลาความลื่นไหลของจังหวะแอนิเมชัน แสง Bloom การหักเห บาเรีย และกล้องคัตซีนครบทั้ง 28 เชเดอร์ พร้อมแก้บั๊กเรนเดอร์และ GLSL 50 รายการ (รวม `smoothstep` bounds, Iris Dual-Pass sync และ Forge `IViewRotMat`)
- **รีเวิร์ก Zoltraak: Rapid Barrage & Corrupted Barrage แบบอนิเมะ**: กางวงเวท 24 วงเป็นแนวโค้งกว้าง 3 ชั้น (`14.1m`, ขนาดและระยะลึกหลากหลายไม่ซ้อนทับกัน) ทยอยกางและยิงรัวต่อเนื่องทีละ 1–2 นัด/tick พร้อมเอฟเฟกต์ FRICKE 4 จังหวะ (เลเซอร์เล็งล่วงหน้า, แฟลช/วงแหวนปากกระบอก, แรงถีบ 3 มิติ และสะเก็ดพลาสมาตอนกระทบเป้า) และแก้บั๊กการแสดงผล Barrage ครบ 8 รายการ
- **ชุดเสียง Custom ครบ 12 ไฟล์ `.ogg` & ถอดเสียง Vanilla ออกจากเวทหลัก**: ถอดเสียง Vanilla Minecraft ออกจากสกิล **Zoltraak** (ครบทั้ง 4 คาถา), **Gargantua** และ **Explosion Magic** (`FIRECHARGE_USE`, `BEACON_POWER_SELECT`, `WARDEN_SONIC_CHARGE`, `block.beacon.activate`, `item.trident.thunder`) ทั้งหมด แทนที่ด้วยไฟล์เสียง Mono 44.1 kHz `.ogg` ทั้ง 12 ไฟล์ (เสียงสังเคราะห์อนิเมะ 5 ไฟล์รวม `explosion_launch.ogg` / `explosion_pillar.ogg` ใหม่ + เสียง Pixabay ลิขสิทธิ์ฟรี 7 ไฟล์) และแก้เสียงซ้อนทับใน Gargantua / บอส Qual
- **แก้แครชวิกฤตตอนชาร์จเวท Explosion (`IllegalStateException: Not building!`)** บน NeoForge 1.21.1 (ทั้งตอนเปิด/ปิด Iris เมื่อไม่มีมอด batching อย่าง ImmediatelyFast) และแก้ halo ดาว 4 แฉกเพี้ยนเงียบๆ บน Forge 1.20.1 โดยแยก Pass ของ `EXPLOSION_VORTEX_RING` กับ `LIGHT` และ flush จบทีละ Pass อย่างสมบูรณ์
- **แก้บั๊กใหญ่ 43 รายการทั่วทั้งมอด** ครอบคลุม:
  - **การต่อสู้ & เวทมนตร์:** แก้บาเรียระยะไกลลดดาเมจมอนหน้าบาเรีย, คืนดาเมจยิงหัว Ender Dragon, กันข้อความตาย Creeper/TNT ถูกทับเป็น Explosion Magic, ปิดช่องโหว่กดคีย์ลัด `X`/`V` เสกเวทฟรีจาก Scroll / รีเซ็ต HP โล่ฟรี / ปั๊มมานาจาก Flight / relog กันดาเมจตก, ปรับ Forge 1.20.1 `FlightEvents`/`DefenseEvents` ใช้ `LivingAttackEvent`, เซฟ UUID แทน entity ID ใน NBT, แก้ Gargantua ดูดบล็อกพื้นผิวกลางแจ้ง/ในถ้ำ + เคารพกฎ PvP/protectAllies + คืนบล็อกตอน unload ชังก์และปิดเซิร์ฟเวอร์, และแก้ AI บอส Qual Phase 4 / Shadow Blink / การล็อกเป้า Barrage
  - **กราฟิก, Shader, กล้อง & UI:** แก้ลำดับกล้อง Cutscene/แรงสั่น/F5 บน NeoForge 1.21.1, กัน `NaN` จอดำใน GLSL shaders (`normalize(0)` & `atan2`), แก้ขอบมืด/bloom โดนตัดใน `GargantuaPostProcessor`, ซิงก์แขนเสื้อชั้นนอกตอนร่าย Gargantua, แก้สีคลื่นวาร์ปและทิศวงเวท Qual บน Forge 1.20.1, แก้ป้ายชื่อ slider ซ้ำใน Sodium/Embeddium และปุ่มล้นจอบนหน้าจอเล็ก
- **ถอดเอฟเฟกต์ Knockback ออกจากเวทโจมตีหลัก**: ถอดแรงผลักเป้าหมายออกจาก **Explosion Magic** (ตอนระเบิด), **Gargantua** (ตอนระเบิด Supernova — คงแรงดูดเข้าศูนย์กลางไว้), **Zoltraak / Great Zoltraak** (ทั้งยิงทะลุตัวและแรงระเบิดปลายทาง) และ **Zoltraak Barrage / Corrupted Barrage** (ยังคง stagger/ปิดโล่และดีบัฟไว้) พร้อมปิด knockback ของ vanilla hurt ผ่าน `DamageSources.ignoreNextKnockback(...)` และถอด config `beams.beamKnockback` ที่ไม่ใช้งานแล้วออก
- **เพิ่มคู่มือการตั้งค่า [`CONFIG_GUIDE.md`](CONFIG_GUIDE.md)** อธิบายครบทั้ง 96 ตัวเลือกพร้อมพรีเซ็ตสำเร็จรูป และเพิ่มระบบตรวจ ASM Bytecode (`BufferSource` lifecycle + Dedicated-Server dist-leak check) พร้อมชุดทดสอบอัตโนมัติรวม **58 เทสต์** (`23` Python + `35` Pure-Java)

---

## [2.0.2] — 2026-11-24 (Audio Overhaul & Sky Vortex Ring Continuity Patch)

This patch introduces newly synthesized anime-style **Zoltraak Beam** and **Explosion** sound effects, switches general charge/boss sound events to clean vanilla Minecraft audio, removes the post-blast ear-ringing sound, and fixes **Explosion Magic** 8-tier sky vortex ring reveal/handoff continuity across vanilla and Iris/Oculus shaderpacks.

### Added & Changed — Hybrid Custom Anime DSP + Vanilla Audio
- **New Synthesized Zoltraak Beam & Detonation Audio (`5` Mono 44.1 kHz `.ogg` files)**:
  - Added [`zoltraak_fire.ogg`](src/main/resources/assets/zoltraak_cinematic/sounds/zoltraak_fire.ogg), [`zoltraak_great_fire.ogg`](src/main/resources/assets/zoltraak_cinematic/sounds/zoltraak_great_fire.ogg), and [`zoltraak_impact.ogg`](src/main/resources/assets/zoltraak_cinematic/sounds/zoltraak_impact.ogg) using cascaded all-pass phase dispersion (`30`–`56` stages), dual-operator FM plasma cores, and damped-comb waveguides synced to `ZoltraakMode.SINGLE` and `ZoltraakMode.LARGE` (`4.0s` sustained hyper-beam).
  - Added [`explosion_detonate.ogg`](src/main/resources/assets/zoltraak_cinematic/sounds/explosion_detonate.ogg) (`4.80s` signature Explosion detonation) and updated [`astral_singularity_collapse.ogg`](src/main/resources/assets/zoltraak_cinematic/sounds/astral_singularity_collapse.ogg) (`3.40s` singularity collapse blast).
- **Dedicated Explosion Sound Events (`ModCinematicSounds` — `18` total events)**:
  - Registered `explosion_charge`, `explosion_launch`, `explosion_pillar`, and `explosion_detonate` in [`ModCinematicSounds`](src/main/java/com/frierenflight/zoltraakcinematic/registry/ModCinematicSounds.java), wired to [`ExplosionSpell`](src/main/java/com/frierenflight/zoltraakcinematic/spell/ExplosionSpell.java) and [`ExplosionMagicEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/ExplosionMagicEntity.java).
- **Switched Non-Beam/Non-Detonation Events to Vanilla Minecraft**:
  - Updated [`sounds.json`](src/main/resources/assets/zoltraak_cinematic/sounds.json) (`"type": "event"`) so `zoltraak_charge`, `explosion_charge`, `explosion_launch`, `explosion_pillar`, `singularity_charge`, `singularity_active`, and all `qual_*` boss events play vanilla Minecraft sound events while preserving EN/TH subtitles, attenuation distances, and the `Mod Sound Volume` slider.
  - Removed 14 unused `.ogg` files and eliminated redundant vanilla sound doubling in [`ZoltraakCinematicBeamEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/ZoltraakCinematicBeamEntity.java).
- **Removed Post-Blast Ear Ringing (`tinnitus` / `earRinging`)**:
  - Deleted `astral_singularity_tinnitus.ogg` and removed `ModCinematicSounds.TINNITUS`, `tinnitus` subtitles, and `earRinging` / `earRingingVolume` config options from [`ZoltraakCinematicClientConfig`](src/main/java/com/frierenflight/zoltraakcinematic/config/ZoltraakCinematicClientConfig.java), [`ZoltraakConfigScreen`](src/main/java/com/frierenflight/zoltraakcinematic/client/gui/ZoltraakConfigScreen.java), [`ZoltraakSodiumConfig`](src/main/java/com/frierenflight/zoltraakcinematic/compat/sodium/ZoltraakSodiumConfig.java), [`ZoltraakEmbeddiumConfig`](forge/src/main/java/com/frierenflight/zoltraakcinematic/forge/compat/ZoltraakEmbeddiumConfig.java), [`GargantuaScreenFx`](src/main/java/com/frierenflight/zoltraakcinematic/client/cinematic/GargantuaScreenFx.java), [`GargantuaEntity`](src/main/java/com/frierenflight/zoltraakcinematic/entity/GargantuaEntity.java), [`ZoltraakCinematicClientEvents`](src/main/java/com/frierenflight/zoltraakcinematic/client/ZoltraakCinematicClientEvents.java), `en_us.json`, and `th_th.json`.

### Fixed — Explosion Magic 8-Tier Sky Vortex Ring Timing & Shaderpack Continuity
- **Fixed premature outer/inner ring rims under Iris/Oculus shaders**:
  - Synced `ExplosionChargeRenderer.emitIrisChargeProxy` ([`ExplosionChargeRenderer`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ExplosionChargeRenderer.java)) to the exact per-tier `appearStart` / `ringReveal` stagger of `emitSkyVortexColumn` and `cRing1`/`cRing2`, plus per-ring soft crimson bloom.
- **Eliminated charge-to-release scale bounce, rotation jump, and 1–2 tick blink-out**:
  - Held the 8 sky rings steady at `1.00x` through cast release until apex beam lock (`t = 7`) before smoothly converging (`1.00x → 0.72x` over `t = 7..29`) in [`ExplosionMagicRenderer`](src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ExplosionMagicRenderer.java).
  - Unified `SKY_COLUMN_SEED = 0.42F` and continuous `worldTime * 0.055` rotation across both renderers, added `ExplosionMagicRenderer.hasActiveEntityNear(...)` handoff guard + config radius fallback, matched post-release Iris double-rim bloom (`0.82` / `0.285`), fixed caster overhead ring cancel pop, and added sub-tick `partial` cast progress interpolation.

### สรุปการอัปเดตเวอร์ชัน 2.0.2 (ภาษาไทย)
- **ระบบเสียงสังเคราะห์อนิเมะ + เสียง Vanilla แบบผสม**:
  - สร้างไฟล์เสียงสังเคราะห์ใหม่สำหรับลำแสง Zoltraak (`zoltraak_fire.ogg`, `zoltraak_great_fire.ogg`, `zoltraak_impact.ogg`), เสียงระเบิด Explosion (`explosion_detonate.ogg`) และปรับปรุงเสียงยุบตัวหลุมดำ (`astral_singularity_collapse.ogg`)
  - เปลี่ยนเสียงชาร์จ ปล่อยเวท และเสียงบอสควาลไปใช้เสียงดั้งเดิมของ Minecraft (Vanilla) โดยยังคงซับไตเติลไทย/อังกฤษและตัวปรับระดับเสียงครบถ้วน พร้อมลบไฟล์ `.ogg` ที่ไม่ใช้ออก 14 ไฟล์
  - ถอดเสียงวิ้งในหู (`tinnitus` / `earRinging`) ออกจากตัวม็อดและเมนูตั้งค่าทั้งหมด
- **แก้จังหวะวงเวทบนฟ้าทั้ง 8 ชั้นของเวท Explosion ให้ลื่นไหลสมบูรณ์**:
  - แก้ปัญหาขอบวงเวทโผล่ขึ้นมาก่อนเวลาเมื่อเปิด Shaderpack (Iris/Oculus) โดยซิงก์ `emitIrisChargeProxy` ให้ทยอยเปิดทีละชั้นตรงกับวงเวทจริง
  - แก้อาการวงเวทหดแล้วดีดขยายกลับตอนปล่อยเวท, อาการมุมหมุนกระโดด (`SKY_COLUMN_SEED`), อาการกระพริบหาย 1–2 เฟรมช่วงรอซิงก์ Entity และเพิ่มการคำนวณความคืบหน้าระหว่างเฟรม (`partial`) ให้กางตัวนุ่มนวลเต็มเฟรมเรต

---

## [2.0.1] — 2026-11-21 (Compatibility & Stability Patch)

This patch focuses on **large-modpack compatibility**, eliminating startup Mixin crashes with rendering/camera mods, resolving **Veil** GLSL shader recompiler failures, protecting Iron's Spells dungeon focus loot tables, and clarifying Survival spell progression.

### Fixed — Mod Compatibility & Mixin Overhaul (NeoForge 1.21.1 & Forge 1.20.1)
- **Eliminated `GameRendererMixin` on both loaders** and **eliminated `CameraMixin` on Forge 1.20.1**:
  - Replaced all render-pass, screen-shake, FOV, hand-hiding, and Forge cutscene-camera mixins with official loader client event hooks ([`NeoForgeClientRenderHooks`](src/main/java/com/frierenflight/zoltraakcinematic/client/NeoForgeClientRenderHooks.java) and [`ForgeClientRenderHooks`](forge/src/main/java/com/frierenflight/zoltraakcinematic/forge/client/ForgeClientRenderHooks.java)):
    - `RenderFrameEvent.Pre` (NeoForge) / `TickEvent.RenderTickEvent` `Phase.START` (Forge) → `ZoltraakRenderPass.begin()`
    - `RenderLevelStageEvent` (`Stage.AFTER_LEVEL`, `EventPriority.HIGHEST`) → `ZoltraakRenderPass.finish()`
    - `ViewportEvent.ComputeCameraAngles` (`EventPriority.HIGHEST`) → Cutscene camera roll & `GargantuaShake` harmonic screen shake (plus Forge cutscene camera orbit override)
    - `ViewportEvent.ComputeFov` (`EventPriority.NORMAL`) → Cutscene FOV blending
    - `RenderHandEvent` (`EventPriority.HIGHEST`) → Hand suppression during cutscenes
  - Resolves `"Mixin config zoltraak_cinematic.forge.mixins.json couldn't be applied"` startup crashes in Forge 1.20.1 modpacks using rendering/camera mods (**OptiFine**, **Vivecraft**, **FirstPersonModel**, **Immersive Portals**, **Rubidium**, **Physics Mod**, etc.).
- **Fixed `Bosses'Rise` (`block_factorys_bosses`) startup crash on NeoForge 1.21.1**:
  - Removed all 6 `@Shadow` fields and methods (`detached`, `position`, `xRot`, `yRot`, `setPosition`, `setRotation`) from NeoForge [`CameraMixin`](src/main/java/com/frierenflight/zoltraakcinematic/mixin/CameraMixin.java), which previously conflicted with `Bosses'Rise`'s `@Shadow public abstract void setPosition(Vec3)`. Cutscene camera takeover now uses public getters + cached reflection.
- **Made all remaining Mixins non-fatal**:
  - Updated [`zoltraak_cinematic.mixins.json`](src/main/resources/zoltraak_cinematic.mixins.json) and [`zoltraak_cinematic.forge.mixins.json`](forge/src/main/resources/zoltraak_cinematic.forge.mixins.json) to `"required": false` and `"defaultRequire": 0`, with `require = 0` on remaining `@Inject` hooks (`PlayerModelPoseMixin`, NeoForge `CameraMixin`).
- **Fixed NeoForge 1.21.1 Mixin class leakage & Dedicated Server isolation**:
  - Prevented NeoForge `com/frierenflight/zoltraakcinematic/mixin/*` classes from being staged into the Forge 1.20.1 JAR.
  - Isolated client event registration inside `ClientSetup` in both [`ZoltraakCinematicMod`](src/main/java/com/frierenflight/zoltraakcinematic/ZoltraakCinematicMod.java) and [`ZoltraakCinematicForgeMod`](forge/src/main/java/com/frierenflight/zoltraakcinematic/forge/ZoltraakCinematicForgeMod.java).

### Fixed — Veil GLSL Shader Recompiler Compatibility (NeoForge 1.21.1 & Forge 1.20.1)
- **Resolved Veil 4.3.2 shader recompilation failures** (`gargantua`, `gargantua_composite`, `zoltraak_blast_dome`) and **prevented silent operator-precedence corruption** across 6 additional shaders (`black_magic_circle`, `magic_circle`, `explosion_dome`, `explosion_post`, `gargantua_disk_preview`, `gargantua_sphere_preview`):
  - Hoisted all parenthesized ternary sub-expressions nested inside arithmetic/comparison expressions into standalone local variables (`float x = cond ? a : b;`), working around Veil's GLSL AST printer stripping outer parentheses.
  - **Zero visual or FPS impact** when Veil is not installed (bit-for-bit identical math and GPU instructions); verified with **0 Veil shader errors** in a 206-mod NeoForge 1.21.1 modpack alongside Veil 4.3.2, Iris, Sodium, Bosses'Rise 2.1.2, and Epic Fight.

### Fixed — Loot Balance & Survival Documentation
- **Protected Iron's Spells dungeon focus loot tables**:
  - Added [`data/irons_spellbooks/tags/item/lootable_focus.json`](src/main/resources/data/irons_spellbooks/tags/item/lootable_focus.json) (NeoForge 1.21.1) and [`data/irons_spellbooks/tags/items/lootable_focus.json`](forge/src/main/resources/data/irons_spellbooks/tags/items/lootable_focus.json) (Forge 1.20.1) to exclude `#zoltraak_cinematic:ordinary_magic_focus` (`minecraft:nether_star`) and `#zoltraak_cinematic:black_hole_focus` (`minecraft:dragon_egg`) from random dungeon focus chests while keeping Scroll Forge crafting intact.
- **Added Survival Progression Guide**:
  - Documented Scroll Forge recipes, Focus items, Inscription Table usage, Arcane Anvil upgrades, and Qual boss relic progression in [`README.md`](README.md) (English & Thai).
- **Expanded Automated Build Verification (`build_multiloader.py`)**:
  - Added automated checks for Veil GLSL ternary safety across all 28 shaders (84 files), `lootable_focus.json` dungeon loot exclusion, and zero NeoForge mixin leaks in Forge 1.20.1.

### สรุปการอัปเดตเวอร์ชัน 2.0.1 (ภาษาไทย)
- **แก้ปัญหาแครชกับ Modpack ใหญ่ (ทั้ง Forge 1.20.1 และ NeoForge 1.21.1)**: ลบ `GameRendererMixin` ออกทั้ง 2 เวอร์ชัน, ลบ `CameraMixin` ฝั่ง Forge 1.20.1 และลบ `@Shadow` ทั้งหมดออกจาก `CameraMixin` ฝั่ง NeoForge 1.21.1 ย้ายไปใช้ Official Forge/NeoForge Events แทน — แก้แครช `"Mixin config couldn't be applied"` (OptiFine / Vivecraft / FirstPersonModel ฯลฯ) และแก้แครชชนกับ **Bosses'Rise** 100%
- **รองรับม็อด Veil 100%**: แก้โครงสร้าง ternary ใน GLSL shaders ทั้ง 9 ไฟล์ให้ผ่านตัว recompile ของ Veil โดยไม่มี error (ทดสอบผ่านแล้วใน Modpack 206 ม็อดร่วมกับ Veil 4.3.2, Iris, Sodium, Bosses'Rise และ Epic Fight) และไม่กระทบภาพ/FPS เมื่อไม่ได้ลง Veil
- **ป้องกันสมดุลกล่องดันเจี้ยน**: กัน `minecraft:nether_star` และ `minecraft:dragon_egg` ออกจาก `lootable_focus` ของ Iron's Spells เพื่อไม่ให้กล่องดันเจี้ยนสุ่มดรอปของบอส (Scroll Forge ยังคราฟต์ได้ปกติ)
- **เพิ่มคู่มือ Survival** ใน `README.md` อธิบายวิธีคราฟต์สโครลและบันทึกเวทลงสมุดเวทครบทุกสาย

---

## [2.0.0] — 2026-11-20 (Major Standalone Multi-Loader Release)

- Full standalone procedural Blaze3D/JOML rendering engine and **28 original GLSL 150 core shaders (84 files)** with zero external particle-engine dependencies.
- Added **Explosion Magic** (`explosion`) with stylized multi-ring sky charge, volcanic dome, pyroclast plumes, shockwave refraction post-processing, and boss range-cap compatibility.
- Added **Forge 1.20.1** full support with MC 1.20.1 `IViewRotMat` shader adaptation, `RenderSystem.getInverseViewRotationMatrix()` camera matrix fix, Oculus compatibility, and native **Embeddium 0.3.x** Video Settings integration (`ZoltraakEmbeddiumConfig`).
- Rebalanced all items, grimoires, Curios relics, and spells; improved dedicated server safety and CurseForge manifest declarations.
