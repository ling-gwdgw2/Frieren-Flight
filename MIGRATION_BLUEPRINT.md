# การวิเคราะห์สถาปัตยกรรม (ฉบับอัปเดต v3.2.0 → v4.0): การย้ายโปรเจกต์ Zoltraak: Cinematic Edition สู่ Minecraft 26.4 (Vulkan / Renderpearl)

> [!TIP]
> **MIGRATION COMPLETE — `4.0.0-beta.1` SHIPPED (Phases 0–5 Completed, 2 มกราคม 2027)**  
> การย้ายสถาปัตยกรรม `zoltraak_cinematic` สู่ **Minecraft 26.4 ("Deep Freeze") / NeoForge 26.4 / Vulkan 1.2+ (Renderpearl) / JDK 25 / Standalone Arcane Core (Zero Required Third-Party Dependencies)** ดำเนินการครบทุก Phase (0–5) เรียบร้อยแล้ว! ดูเอกสารฉบับสมบูรณ์ของ v4.0 ได้ที่ [`README.md`](README.md), [`ARCHITECTURE.md`](ARCHITECTURE.md), [`CONFIG_GUIDE.md`](CONFIG_GUIDE.md), [`CHANGELOG.md`](CHANGELOG.md) และ [`docs/VULKAN_CLIENT_QA_GUIDE.md`](docs/VULKAN_CLIENT_QA_GUIDE.md)

### Phase 0–5 Migration Completion Tracker

| Phase | Scope / Deliverable | Status | Verified Output |
| :---: | :--- | :---: | :--- |
| **Phase 0** | Bootstrap `libs_26_4/` (`tools_v4/sync_libs_26_4.py`), OW2 ASM `9.11`, optional Iris `1.12.5` & Sodium `0.9.4`, full `javap` audit | ✅ **DONE** | [`docs/MC_26_4_BYTECODE_CONTRACTS.md`](docs/MC_26_4_BYTECODE_CONTRACTS.md) locked |
| **Phase 1** | Clean-room 6-Gate `build_v4.py`, OW2 ASM `9.11` `BytecodeLinkVerifierV4`, Pure-Java Domain Core + Built-in Qual Bedrock Geo/Keyframe Engine (`logic/geo/*`) | ✅ **DONE** | Zero-dep Java 25 Pure-Java core + `logic/geo/*` (8 classes, 27 bones / 94 cubes / 6 clips) |
| **Phase 2** | Standalone Arcane Core (`arcane/**`: 12 spells, 5 cast modes, 3 schools, 10 attributes, 4 Relic Slots), 24 items, 11 entities, 5 blocks, King's Tomb (`AbstractSpreadingStructurePlacement`), 13 Public Events, 14-case Server SelfTest | ✅ **DONE** | Zero ISS / Zero GeckoLib / Zero Curios hard-dep; 6 Protocol-v4 payloads (`0` dist leaks) |
| **Phase 3** | Port all 32 Core Shaders (`64` `.vsh`/`.fsh`, `0` `.json`) → 43 Renderpearl Pipelines + Dual-Macro SPIR-V (`128/128`), Zero-GL 6-Mip `RGBA16_FLOAT` HDR Gargantua / Explosion / Impact Post-Processors, `IShaderPackBridge` (Vanilla + Iris `1.12.5`) | ✅ **DONE** | `128/128` `glslc` SPIR-V passes, `0` raw OpenGL, Reverse-Z + `RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` |
| **Phase 4** | Port `11` EntityRenderers (incl. Built-in Qual Keyframe & `MirrorHumanoidRenderState`) + `3` BERs, `24` Client Item Defs + `12` data-driven animated scrolls, `ArcaneGrimoireScreen`, HUD/Config/5-Theme Tooltips (`GuiGraphicsExtractor`), SDL Keybinds, `2` non-fatal Mixins, Sodium `0.9.4` | ✅ **DONE** | `246` sources → `420` major-69 classes, `0` ASM/GL/GLFW/dist leaks, `145/145` Pure-Java tests |
| **Phase 5** | Stamp `4.0.0-beta.1`, harden Gate 5 & Python test suite, live headless Dedicated Server 26.4 QA (`tools_v4/run_server_test_v4.py`, 0 third-party mods), full v4.0 Doc Suite & Vulkan Client QA Runbook | ✅ **DONE** | `19/19` build gates PASS (`145` Pure-Java + `41` Python = `186` tests); Live Server `14/14` selftest + Standard (`p95=5.27ms`, `avg=2.07ms`) & Raid (`p95=18.34ms`, `avg=6.94ms`) stress PASS (`entities_after_cleanup=0`, `0` errors/warnings); full v4.0 docs & [`docs/VULKAN_CLIENT_QA_GUIDE.md`](docs/VULKAN_CLIENT_QA_GUIDE.md) |

---

**สถานะเอกสาร:** Architectural Discovery & Migration Blueprint — **Rev 2 (Historical Blueprint — Executed & Completed in `4.0.0-beta.1`)**  
**ฐานข้อมูลปัจจุบัน (LTS):** `zoltraak_cinematic` **v3.2.0** — NeoForge 1.21.1 (JDK 21 / OpenGL / Blaze3D) + Forge 1.20.1 (JDK 17 / SRG)  
**เป้าหมายการอัปเดต (v4.0):** Minecraft Java Edition **26.4 ("Deep Freeze")** — **Vulkan 1.2+ (Default) / OpenGL Fallback via Renderpearl**, **JDK 25**, **Unobfuscated**, **NeoForge `26.4.0.34-beta+`**, **Zero Required Third-Party Dependencies**  
**วันที่อัปเดต:** 2 มกราคม 2027

---

## 1. บทสรุปผู้บริหารและส่วนต่างจากฉบับก่อน (Executive Summary & v3.1.0 → v3.2.0 Delta)

การย้าย `zoltraak_cinematic` จาก **v3.2.0 (MC 1.21.1 / 1.20.1) → v4.0 (MC 26.4)** คือการเปลี่ยนผ่านสถาปัตยกรรมระดับ **Major Generation** ข้ามการเปลี่ยนแปลงแกนกลางของ Minecraft หลายรอบพร้อมกัน (1.21.4 → 26.1 → 26.2 → 26.3 → 26.4) ทั้งระบบกราฟิก (OpenGL → **Renderpearl / Vulkan**), รูปแบบ Shader (`GLSL 150 + .json` → **Shaderc / SPIR-V / `std140` UBO & Push Constants / `RenderPipeline`**), ระบบ Client Rendering (`extractRenderState` + `SubmitNodeCollector` + `RenderSetup` + `GuiGraphicsExtractor`), Client Item Definitions (`assets/<ns>/items/*.json`), Worldgen Structure Placement (`AbstractSpreadingStructurePlacement`), Input (**SDL**), และ Runtime (**Java 25 + Unobfuscated + `Identifier`**)

### สรุปส่วนต่างโค้ดเบสจริง: ฉบับเดิม (v3.1.0 Pre-Spiegel) vs ปัจจุบัน (v3.2.0)

| มิติของโปรเจกต์ | Blueprint เดิม (v3.1.0) | ฐานโค้ดจริงปัจจุบัน (**v3.2.0**) | นัยสำคัญต่อการย้ายสู่ v4.0 |
| :--- | :---: | :---: | :--- |
| **Java Main Source Files** | 134 ไฟล์ | **186 ไฟล์** (+52 ไฟล์) | เพิ่มบอส **Spiegel (Phases A–D)**, **Ruins of the King's Tomb**, **Convergent Zoltraak** |
| **Core GLSL Shaders** | 29 โปรแกรม (87 ไฟล์) | **32 โปรแกรม (96 ไฟล์)** | เพิ่ม `mirror_clone`, `mirror_refraction`, `spiegel_core_sdf` (ทั้งหมด `<= 128B` push-constant budget) |
| **Direct OpenGL (`GL11..30` / `GlStateManager`)** | 4 ไฟล์ | **4 ไฟล์เดิมเป๊ะ** (`269` บรรทัด / `521` tokens) | **0 บรรทัดใหม่!** งานใหม่ทั้งหมดใน v3.1.0–v3.2.0 ปลอด Raw OpenGL 100% |
| **Spells / Items / Entities / Blocks** | 8 / 16 / 6 / 1 | **12 / 23 / 11 / 5 (+3 BERs, 1 Dungeon)** | Standalone Arcane Core ต้องรองรับ 12 คาถา (รวม **Recast Swap** และ **Hold-RMB Convergent**) + 3 Spellcaster Mobs |
| **Pre-Split `RenderState` Renderers** | 0 คลาส | **6 จาก 17 คลาสพร้อมแล้ว** | `SpiegelCore`, `SpiegelPedestal`, `MirrorHumanoid`, `MirrorRefraction`, `KingsVaultDoor`, `ZoltraakChargeCircle` ย้ายเร็วขึ้นมาก |
| **Pure-Java Logic & Automated Tests** | 84 Pure-Java tests | **152 Tests** (`114` Pure-Java ใน 12 suites + `38` Python) | รวม `KingsTombLayout`, `SpiegelVisualMath`, `SpiegelEncounterMath`, `MirrorCloneProfile`, `MirrorSpellMath`, `ZoltraakChargeMath` |
| **Iron's Spells Coupling (`io.redspace.*`)** | 185 จุด / 44 ไฟล์ | **269 จุด / 56 ไฟล์** | เพิ่ม `AbstractSpellCastingMob` 3 บอส/มอน + `PlayerRecasts` + `IronsSpellSnapshotProvider` (มี SPI แยกชั้นแล้ว) |
| **GeckoLib Coupling** | 12 จุด / 3 ไฟล์ | **19 จุด / 4 ไฟล์** (`QualBoss*` + stub บน `SpiegelCoreEntity`) | `spiegel_core.geo.json` ถูกลบแล้ว (ใช้ SDF v3) — เหลือแค่ **`qual_boss.geo.json`** ตัวเดียวสำหรับ Built-in Keyframe Engine! |
| **`ResourceLocation` Coupling** | 168 จุด / 41 ไฟล์ | **256 จุด / 53 ไฟล์** | Mechanical refactor → `net.minecraft.resources.Identifier` |
| **Localization / Audio / Data** | 280 lang / 11 `.ogg` | **347 EN/TH keys**, **25 sounds (`19 .ogg`)**, **20 recipes**, **6 loot**, **2 worldgen** | ใช้ซ้ำได้เกือบ 100% (เพิ่ม `assets/.../items/*.json` สำหรับ 23 ไอเทม / 12 animated scrolls) |

> [!IMPORTANT]
> **5 ข่าวดีระดับ Game-Changer จากการตรวจโค้ด v3.2.0 + ตรวจ `javap` Bytecode จริงของ MC 26.4 / Iris 1.12.5 / Sodium 0.9.4:**
> 1. **Raw OpenGL ไม่รั่วไหลเพิ่มแม้แต่บรรทัดเดียว:** โค้ดใหม่ทั้ง 52 ไฟล์ใน v3.1.0–v3.2.0 (Spiegel SDF v3, King's Tomb, Convergent Zoltraak) ใช้ Pure Java + Pre-Split `RenderState` ปลอด OpenGL 100% — Raw LWJGL ยังจำกัดอยู่ใน **4 ไฟล์เดิมเท่านั้น**
> 2. **Renderpearl มี Macro มาตรฐาน `#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` ในตัว:** ยืนยันจาก `assets/minecraft/shaders/include/oit_common.glsl` ใน JAR จริง — Renderpearl เปิด macro นี้บน Vulkan (`Z ∈ [0, 1]` แบบ Standard Depth ไม่ใช่ Reverse-Z) และปิดบน OpenGL (`Z ∈ [-1, 1]`) ทำให้แก้ Vulkan NDC ใน Pyroclast & Post-Process Shaders ได้สะอาด 100% ทั้ง 2 Backend!
> 3. **Renderpearl รองรับ Push Constants ระดับ First-Class ทั้ง Vulkan และ OpenGL Fallback:** ยืนยันจาก `RenderPipeline.Builder#withPushConstantSize(int)`, `RenderPass#pushConstants(ByteBuffer)` และ `GlPipelineRecompiler.PUSH_CONSTANT_BLOCK_NAME` — Tier-2 Shaders ทั้ง **9 ตัว** (`16B`–`112B`) เข้าเกณฑ์ `<= 128B` ทุกตัว!
> 4. **Iris `1.12.5-mc26.4.1` พอร์ตขึ้น Vulkan / Renderpearl เสร็จแล้วและคืน `GpuTextureView` โดยตรง!** ยืนยันจาก `javap` บน `net.irisshaders.iris.targets.RenderTargets` (`getDepthTextureView(int)`, `getDepthTexture()`, `getDepthTextureNoTranslucents()`) — ทำให้ `IShaderPackBridge` รองรับทั้ง **Vanilla Vulkan** และ **Iris Vulkan** ได้ตั้งแต่วันแรก!
> 5. **Umbrella Workspace & Toolchain 26.4 พร้อม 100% บนเครื่องแล้ว:** โฟลเดอร์ `Zoltraak Cinematic Edition 1.20.1-1.21.1` และ `Zoltraak Cinematic Edition 26.4 Vulkan` ถูกแยกเรียบร้อย พร้อม JDK 25 (`25.0.5.1-LTS`), Vulkan SDK `1.4.370.0` (`glslc`), MC 26.4 + NeoForge `26.4.0.34-beta`, OW2 ASM `9.11`, Sodium `0.9.4`, และ Iris `1.12.5`

> [!CAUTION]
> **4 ตัวบล็อก/กับดักระดับวิกฤตที่ต้องจัดการอย่างเป็นระบบใน v4.0:**
> 1. **Standalone Arcane Core (Zero Iron's Spells) ขอบเขตกว้างขึ้นเป็น 12 คาถา + 3 Spellcaster Mobs:** นอกจาก Mana/Cooldown/Cast State Machine แล้ว ต้องครอบคลุม **Recast Swap** (`mirror_clone`), **Hold-RMB / Click-LMB Convergent State**, **`ArcaneSpellcasterMob`** (แทน ISS `AbstractSpellCastingMob` สำหรับ `QualBoss`, `FrierenEcho`, `MirrorClone`), และ **`StandaloneSpellSnapshotProvider`** (ให้ `MirrorClone` ก๊อปปี้คาถาผู้เล่นได้โดยไร้ ISS)
> 2. **Vulkan NDC Clip-Space & Depth Hazards ใน 11 จาก 32 Shaders:** พบจุดที่พัง 100% บน Vulkan ได้แก่ `gl_Position.z = -0.96 * gl_Position.w` ใน 2 Pyroclast shaders, สูตร `d * 2.0 - 1.0` ใน 4 Post-Process shaders, และ Depth-Bias Offsets (`0.0002..0.0008`) ใน 5 World shaders — ทั้งหมดต้องครอบด้วย `#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE`
> 3. **Worldgen API Shift (`Ruins of the King's Tomb`):** ตรวจพบจาก `javap` ว่า `RandomSpreadStructurePlacement` ใน MC 26.4 เปลี่ยน superclass เป็น **`AbstractSpreadingStructurePlacement`** (ย้าย `FrequencyReductionMethod` และ `ExclusionZone` ออกมาจาก `StructurePlacement`) กระทบ `UniqueRingPlacement` โดยตรง
> 4. **NeoForge 26.4 Beta Signature Pitfalls:** พบชื่อเมธอดจริงที่ไม่ตรงกับเอกสารคาดเดาหลายจุด (เช่น `FrameGraphSetupEvent#getFrameGrapBuilder()` สะกดขาดตัว `h`, `RenderPipeline` อยู่ใน `com.mojang.blaze3d.pipeline` ไม่ใช่ `renderpearl`, ไม่มีคลาส `OitPipelineSet`, `PlayerModel` ย้ายไป `model.player` และรับ `AvatarRenderState`) — **ต้องยึดกฎ `javap` Bytecode-First 100%**

---

## 2. แผนที่การเปลี่ยนแปลงของแพลตฟอร์มและผลตรวจสอบ `javap` จริง (MC 1.21.1 → MC 26.4)

### 2.1 สรุปการเปลี่ยนแปลงข้ามรุ่นที่กระทบ `zoltraak_cinematic`

| ช่วงเวอร์ชัน | การเปลี่ยนแปลงระดับแกนกลาง (Engine / Loader) | ผลกระทบตรงต่อ `zoltraak_cinematic` v3.2.0 |
| :--- | :--- | :--- |
| **1.21.4 → 1.21.11** | • ลบ `BakedModel` / `ItemOverrides` → **Client Item Definitions** (`assets/<ns>/items/*.json`) & `ItemModel` / `SelectItemModelProperty`<br>• แยก `EntityRenderer` / `BlockEntityRenderer` → `createRenderState` / `extractRenderState` + `submit(SubmitNodeCollector)`<br>• ยกเลิก `ShaderInstance` + `shaders/core/*.json` → `RenderPipeline` + `std140` UBO<br>• เปลี่ยน `GuiGraphics` สู่ระบบ State Submission | • สร้าง Client Item Definitions 23 ไอเทม (+12 animated scrolls แทน [ZoltraakScrollModelHandler.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakScrollModelHandler.java))<br>• แปลง 11 Legacy Renderers (อีก 6 คลาสใหม่ใน v3.2.0 แยก `RenderState` ไว้แล้ว!) + [PlayerModelPoseMixin.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/mixin/PlayerModelPoseMixin.java)<br>• ย้ายทั้ง 32 Shaders และ GUI/HUD/Tooltip ทั้ง 4 คลาส |
| **26.1** | • **ลบ Obfuscation ถาวร (Unobfuscated)** & **Java 25** (Bytecode major `69`)<br>• `ResourceLocation` → **`net.minecraft.resources.Identifier`**<br>• `GuiGraphicsExtractor` + `ExtractLevelRenderStateEvent` | • ลบ `tiny-remapper` / SRG / Mixin refmap ถาวร<br>• ใช้ OW2 ASM **`9.11`** ใน `BytecodeLinkVerifierV4`<br>• รีแฟกเตอร์ `ResourceLocation` **256 จุด / 53 ไฟล์** |
| **26.2** | • **Vulkan Backend** คู่กับ OpenGL<br>• `GpuFormat` (`RGBA16_FLOAT`, `D32_FLOAT_S8_UINT`), **`BindGroupLayout`**, **`Std140Builder`**, **`MappableRingBuffer`** | • แทนที่ `GL_RGBA16F` FBO ด้วย `GpuDevice#createTexture(..., GpuFormat.RGBA16_FLOAT, ...)`<br>• แทน `safeGetUniform()` ด้วย `BindGroupLayout` + `MappableRingBuffer` / Push Constants |
| **26.3** | • แยก **`com.mojang.renderpearl`** (176 คลาส: `api.*`, `frontend.*`, `backend.*`)<br>• **`GlslCompiler` (Shaderc → SPIR-V)** + **`PipelineValidator`** + **`GlPipelineRecompiler`** (SPIRV-Cross สำหรับ OpenGL fallback): `#moj_import` → `#include`, บังคับ `layout(location = N)`<br>• **GLFW → SDL** (`InputConstants` + `KeyMapping.Category`)<br>• `RenderTarget` รับ `GpuFormat colorFormat, depthFormat` + `copyColorFrom` / `copyDepthFrom` | • กำจัด Raw LWJGL OpenGL ทั้งหมด (`269` บรรทัดใน 4 ไฟล์)<br>• แปลง 64 ไฟล์ `.vsh`/`.fsh` ให้ผ่าน Shaderc SPIR-V และเพิ่ม `#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE`<br>• ปรับ `KeyMapping` (`X`, `V`, `\`, `Spacebar` skip) สู่ `KeyMapping.Category` |
| **26.4 ("Deep Freeze")** | • **Vulkan 1.2+ เป็น Graphics API ค่าเริ่มต้น** (macOS ผ่าน MoltenVK)<br>• **`RenderPipelines#dynamicPipeline`** & `RenderSetup.builder(Function<OitStage, RenderPipeline>)` / `nonOitBuilder`<br>• `RenderPassLayout`, `UniformType.INPUT_ATTACHMENT`, `RenderLevelStageEvent$OitTranslucent`<br>• `RandomSpreadStructurePlacement extends AbstractSpreadingStructurePlacement` | • รีแฟกเตอร์ [ZoltraakRenderTypes.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakRenderTypes.java) สู่ `RenderSetup` + `OitStage`<br>• อัปเดต [UniqueRingPlacement.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/worldgen/UniqueRingPlacement.java) ให้ตรง `AbstractSpreadingStructurePlacement` |

### 2.2 สัญญา API จริงที่ยืนยันแล้วด้วย `javap` (Verified Phase 0 Ground Truth — `26.4.0.34-beta`)

> [!NOTE]
> รายการด้านล่างผ่านการรัน JDK 25 `javap` ตรวจสอบจาก `minecraft-client-patched-26.4.0.34-beta.jar`, `neoforge-26.4.0.34-beta-universal.jar`, `iris-neoforge-1.12.5-mc26.4.1.jar`, และ `sodium-neoforge-0.9.4-mc26.4.jar` บนเครื่องจริงเรียบร้อยแล้ว — **แก้ไขชื่อคลาส/เมธอดที่คลาดเคลื่อนใน Blueprint ฉบับเดิมทั้งหมด**

| สัญญา / ระบบย่อย | พาธคลาสและ Signature จริงที่ตรวจสอบจาก Bytecode | จุดที่แก้ต่างจาก Blueprint ฉบับเดิม |
| :--- | :--- | :--- |
| **RenderPipeline** | `com.mojang.blaze3d.pipeline.RenderPipeline` + `Builder#withPushConstantSize(int)`, `withBindGroupLayout(...)`, `withColorTargetState(...)`, `withDepthStencilState(...)`, `withVertexBinding(int, VertexFormat)` | อยู่ใน `com.mojang.blaze3d.pipeline` (ไม่ใช่ `renderpearl.api.pipeline`) และรองรับ Push Constants ในตัว |
| **RenderPipelines** | `net.minecraft.client.renderer.pipeline.RenderPipelines` (`dynamicPipeline`, `finishDynamicPipeline`, `OIT_SNIPPET`, `MATRICES_FOG_SNIPPET`, `GLOBALS_SNIPPET`) | ย้ายมาอยู่ในแพ็กเกจย่อย `.pipeline` |
| **RenderSetup & OIT** | `net.minecraft.client.renderer.rendertype.RenderSetup`: `builder(Function<OitStage, RenderPipeline>)` และ `nonOitBuilder(RenderPipeline)` | **ไม่มีคลาส `OitPipelineSet`**; ใช้ `Function<OitStage, RenderPipeline>` แทน |
| **RenderPass & CommandEncoder** | `com.mojang.renderpearl.api.commands.RenderPass`: `setPipeline(CompiledRenderPipeline)`, `setUniform(String, GpuTextureView, GpuSampler)`, `setUniform(String, GpuBufferSlice)`, `pushConstants(ByteBuffer)`, **`draw(int vertexCount, int instanceCount, int firstVertex, int firstInstance)`** | `draw(...)` รับ **4 พารามิเตอร์** (ไม่ใช่ `draw(0, 3)`), มี `pushConstants(ByteBuffer)` และ `CommandEncoder#transientMemory()` |
| **GpuDevice & GpuFormat** | `com.mojang.renderpearl.api.device.GpuDevice` (`createTexture`, `createTextureView(tex, baseMip, mipCount)`, `createSampler`, `createBuffer`); `GpuFormat.RGBA16_FLOAT`, `RGBA8_UNORM`, `D32_FLOAT_S8_UINT`, `D24_UNORM_S8_UINT` | ยืนยัน `createTextureView(tex, baseMip, mipCount)` สร้าง per-mip view สำหรับ Bloom Chain 6 Mip บน Texture เดียวได้! |
| **RenderTarget & RingBuffer** | `com.mojang.blaze3d.pipeline.RenderTarget(String, GpuFormat color, GpuFormat depth)` (`copyColorFrom`, `copyDepthFrom`); `net.minecraft.client.renderer.MappableRingBuffer` (`currentBuffer`, `rotate`, `close`); `com.mojang.blaze3d.buffers.Std140Builder` | ยืนยันตรงทั้งหมด |
| **Client Events (NeoForge 26.4)** | `RegisterRenderPipelinesEvent` (`registerStaticPipeline`, `registerDynamicPipelines`), `ExtractLevelRenderStateEvent`, `FrameGraphSetupEvent` (**`getFrameGrapBuilder()`**), `RenderLevelStageEvent` (`AfterSky`, `AfterOpaqueBlocks`, `AfterOpaqueFeatures`, `AfterTranslucentBlocks`, `AfterTranslucentFeatures`, `AfterTranslucentParticles`, `AfterWeather`, `AfterLevel`, **`OitTranslucent`**), `SubmitCustomGeometryEvent`, `RegisterHudLayersEvent`, `RenderHudEvent`, `CustomizeHudOverlayEvent`, `RenderTooltipEvent`, `ViewportEvent`, `WindowResizeEvent` | ระวัง typo จริงใน beta: `FrameGraphSetupEvent#getFrameGrapBuilder()` (ไม่มีตัว `h`) |
| **Camera & PlayerModel** | `net.minecraft.client.Camera`: `setPosition(Vec3)`, `setRotation(float, float)`, **`setRotation(float, float, float)`** (มี Roll ในตัว!), `isDetached()`; `net.minecraft.client.model.player.PlayerModel#setupAnim(AvatarRenderState)` | `PlayerModel` ย้ายเข้า `.model.player` และรับ `AvatarRenderState` |
| **Entity / BlockEntity Renderers** | `EntityRenderer<T, S extends EntityRenderState>`: `createRenderState()`, `extractRenderState(T, S, float)`, `submit(...)`; `BlockEntityRenderer<T, S extends BlockEntityRenderState>`: `createRenderState()`, `extractRenderState(T, S, float, Vec3, CrumblingOverlay)`, `submit(S, PoseStack, SubmitNodeCollector, CameraRenderState)` | ยืนยันสัญญา `BlockEntityRenderer` 26.4 ตรงตามรูปแบบ Pre-Split ที่เราเตรียมไว้ใน v3.2.0 |
| **GUI / HUD & SDL Keys** | `net.minecraft.client.gui.GuiGraphicsExtractor`, `net.minecraft.client.renderer.state.gui.BlitRenderState`, `KeyMapping(String, InputConstants.Type, int, KeyMapping.Category)`, `matches(KeyEvent)` / `matchesMouse(MouseButtonEvent)` | ใช้ `KeyEvent` / `MouseButtonEvent` และ `KeyMapping.Category` |
| **Worldgen Placement** | `RandomSpreadStructurePlacement extends AbstractSpreadingStructurePlacement` (ใช้ `AbstractSpreadingStructurePlacement$FrequencyReductionMethod` และ `$ExclusionZone`) | เปลี่ยน Superclass จาก `StructurePlacement` → `AbstractSpreadingStructurePlacement` |
| **Iris `1.12.5-mc26.4.1`** | `net.irisshaders.iris.targets.RenderTargets`: `GpuTextureView getDepthTextureView(int)`, `GpuTexture getDepthTexture()`, `getDepthTextureNoTranslucents()`, `getDepthTextureNoHand()`; พร้อม `MixinVulkanBackend` / `VulkanRenderPipeline` เต็มระบบ | **Iris 26.4 อยู่บน Renderpearl / Vulkan แล้ว!** ไม่ใช่ OpenGL int ID อีกต่อไป |
| **Sodium `0.9.4-mc26.4`** | Jar-in-Jar (`META-INF/jarjar/net.caffeinemc.sodium-neoforge-0.9.4+mc26.4-mod.jar`) มี `net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint` + `ConfigBuilder` / `OptionPageBuilder` ครบชุด | คงรูปแบบ Config API เดิมได้แทบทั้งหมด (ต้อง extract jarjar ตอนใส่ `libs_26_4/` compile-only) |

---

## 3. แผนที่ผลกระทบต่อโค้ดเบสจริง v3.2.0 (Codebase Impact Heatmap — 186 Java Files + 32 Shaders)

จากการสแกนโค้ดจริงทั้งหมดใน `Zoltraak Cinematic Edition 1.20.1-1.21.1` (**186** main Java files, **21** test files, **32** shaders / **96** shader files, **39** item models, **347** lang keys):

| Subsystem / Package | จำนวนไฟล์ / จุดอ้างอิงจริง | ระดับผลกระทบ | % โค้ดที่ใช้ซ้ำได้ | แนวทางการย้ายสู่ v4.0 (MC 26.4) |
| :--- | :--- | :---: | :---: | :--- |
| **Pure-Java Domain & Math** (`logic/*` 8 คลาส, `api/light/*` 7 คลาส, `GeodesicDomeData`, `QaMetrics`, `ServerBalanceSnapshot`) | 18 ไฟล์ + **114 Unit Tests (12 suites)** | 🟢 **ต่ำมาก** | **95–100%** | ยกไปคอมไพล์บน JDK 25 ได้ทันที! (`SpellMath`, `ZoltraakChargeMath`, `BarrierGeometry`, `SpiegelEncounterMath`, `SpiegelVisualMath`, `MirrorCloneProfile`, `MirrorSpellMath`, `KingsTombLayout`) |
| **Public Gameplay Events API** (`api/event/*`) | 13 ไฟล์ | 🟢 **ต่ำ** | **95%** | เป็น Native NeoForge Event อยู่แล้ว; ปรับเฉพาะ `Identifier` (ถ้ามี) และให้เชื่อมกับ Standalone Arcane Core |
| **Cinematic Camera Rig Math** (`client/cinematic/*` 7 จาก 9 คลาส) | 7 ไฟล์ | 🟢 **ต่ำ** | **90–95%** | คณิตศาสตร์ Keyframe/Spline/Obstacle ใช้ได้เดิม; ปรับเฉพาะ `GargantuaCasterPose` (`AvatarRenderState`) และ `GargantuaScreenFx` (`GuiGraphicsExtractor`) |
| **Assets, Audio, Lang, Data, Models** | `19 .ogg` / `25` sounds, `347` EN/TH keys, PNG atlases, `qual_boss.{geo,animation}.json`, `20` recipes, `6` loot, `2` worldgen | 🟢 **ต่ำ** | **90–100%** | ใช้ต่อได้เกือบหมด; เพิ่ม `assets/zoltraak_cinematic/items/*.json` (23 ไอเทม + 12 scroll variants) และเปลี่ยน recipe ที่เคยออก `irons_spellbooks:scroll` → `zoltraak_cinematic:spell_scroll` |
| **Worldgen & King's Tomb Blocks** (`worldgen/*` 3, `block/*` 11, `KingsTombProtectionEvents`, `KingsTombLocatorItem`) | 16 ไฟล์ | 🟡 **ปานกลาง** | **80–90%** | `KingsTombLayout` (Pure Java) ใช้ได้ 100%; อัปเดต `UniqueRingPlacement` (`AbstractSpreadingStructurePlacement`), `Identifier`, และ `BlockEntity` Codec/ValueInput API ของ 26.4 |
| **Entities, AI, Damage, Config, Events, Commands, Networking, QA** | ~42 ไฟล์ (`ResourceLocation`: 256 hits / 53 files) | 🟡 **ปานกลาง** | **70–85%** | เปลี่ยน `ResourceLocation` → `Identifier`, DataComponents/CustomPacketPayload 26.4, เปลี่ยน `QualBoss` / `FrierenEcho` / `MirrorClone` จาก ISS `AbstractSpellCastingMob` → `ArcaneSpellcasterMob`, ลบ 7 บรรทัด GeckoLib stub ใน `SpiegelCoreEntity` |
| **Pre-Split `RenderState` Renderers (ชุดใหม่ v3.1–3.2)** (`SpiegelCore`, `SpiegelPedestal`, `MirrorHumanoid`, `MirrorRefraction`, `KingsVaultDoor`, `ZoltraakChargeCircle`) | 6 ไฟล์ | 🟡 **ปานกลาง** | **75–85%** | โครงสร้าง `record ...RenderState` ถูกแยกไว้แล้ว! เปลี่ยนมาสืบทอด `EntityRenderState` / `BlockEntityRenderState` และส่งผ่าน `SubmitNodeCollector` + `RenderSetup` |
| **Legacy Entity/BER Renderers & Mixins** (`Zoltraak`, `Black`, `Great`, `Rapid`, `PhotonBeam`, `Barrage`, `Barrier`, `Explosion`, `Gargantua`, `QualBoss`, `QualSealingStone`, `CameraMixin`, `PlayerModelPoseMixin`, `NeoForgeClientRenderHooks`) | 11 Renderers + 3 Hooks/Mixins (`VertexConsumer/Tesselator`: 255 hits / 22 files) | 🟠 **สูง** | **55–70%** | แยก `extractRenderState` + `submit(SubmitNodeCollector)`; เขียน Built-in Keyframe Engine (`logic/geo/*`) แทน GeckoLib สำหรับ `QualBoss`; ย้าย `PlayerModelPoseMixin` สู่ `AvatarRenderState` |
| **GUI, HUD, Tooltip, Scroll Models, Sodium, SDL Input** (`ZoltraakConfigScreen`, `ZoltraakHudRenderer`, `ZoltraakTooltipRenderer`, `ZoltraakScrollModelHandler`, `ZoltraakSodiumConfig`, `ZoltraakCinematicClientEvents`) | 6 ไฟล์ (`GuiGraphics`: 19 refs / 4 files, `BakedModel`: 14 refs / 1 file) | 🟠 **สูง** | **45–65%** | ย้ายสู่ `GuiGraphicsExtractor` / `BlitRenderState`, แทน `ZoltraakScrollModelHandler` (`BakedModelWrapper`) ด้วย Data-Driven `SelectItemModelProperty` ทั้ง 12 คาถา, อัปเดต `KeyMapping.Category` (SDL) และ Sodium 0.9.4 jarjar |
| **32 Core Shaders & RenderTypes** (`ZoltraakCinematicShaders`, `ZoltraakRenderTypes`, 96 shader files) | 2 Java + 96 shader files (`ShaderInstance`: 67 hits / 9 files) | 🔴 **วิกฤต (Rewrite Plumbing)** | **80% GLSL math / 10% Java plumbing** | ลบ 32 `.json` → ประกาศผ่าน `RenderPipeline` + `BindGroupLayout` + `RenderSetup`; แปลง 64 `.vsh`/`.fsh` สู่ Shaderc `layout(location)` + `std140` / Push Constants + แก้ 11 Vulkan NDC hazards |
| **Post-Processors, Deferred Pass & Shaderpack Bridge** (`GargantuaPostProcessor`, `ExplosionPostProcessor`, `ZoltraakImpactPostProcessor`, `ZoltraakRenderPass`, `ShaderCompatibility`) | **5 ไฟล์** (**269 GL lines / 521 tokens** ใน 4 ไฟล์, `RenderSystem`: 230 hits / 18 files) | 🔴 **วิกฤต (Full Rewrite)** | **35–45% (orchestration logic)** | **Zero Raw OpenGL!** เขียนใหม่ทั้งหมดบน `com.mojang.renderpearl` (`GpuDevice`, `CommandEncoder`, `RenderPass`, `GpuFormat.RGBA16_FLOAT`, `MappableRingBuffer`, `IShaderPackBridge` รองรับทั้ง Vanilla + Iris 1.12.5) |
| **Standalone Arcane Core (แทน Iron's Spells)** (`spell/*` 13, `item/*` 18, `registry/*`, `network/*`, `compat/*`, `event/*`, `qa/*`) | **56 ไฟล์ (269 ISS hits)** | 🔴 **Core Architecture Build** | **65–75% gameplay math** | สร้างชั้น `arcane/` ในตัว (Option B) รองรับครบ **12 คาถา**, 3 Spellcaster Mobs, 5 Curio Relics (Curios Soft-Hook), Inscription/Grimoire UI, และ `IArcaneBackend` SPI |

---

## 4. เจาะลึกสถาปัตยกรรม #1: ระบบกราฟิก Renderpearl & Vulkan Pipeline

### 4.1 สถาปัตยกรรมเดิม (v3.2.0 OpenGL) เทียบกับเป้าหมายใหม่ (v4.0 Renderpearl / Vulkan)

```mermaid
flowchart TB
    subgraph Legacy_v3_2 ["สถาปัตยกรรม v3.2.0 (MC 1.21.1 OpenGL / Blaze3D)"]
        L_Ent["17 Entity/BER Renderers (6 Pre-Split + 11 Legacy)"] --> L_Defer["ZoltraakRenderPass.defer() เก็บ Entity สด"]
        L_Defer --> L_Iris{"Iris Active? (Reflection GL int)"}
        L_Iris -- "ใช่" --> L_P1["AFTER_WEATHER: RENDERTYPE_EYES Proxy + GL Save/Restore"]
        L_Iris -- "ไม่ใช่" --> L_P2["AFTER_LEVEL: Replay + ShaderInstance.safeGetUniform()"]
        L_P1 --> L_P2
        L_P2 --> L_Post["Gargantua / Explosion / Impact PostProcessors"]
        L_Post --> L_GL["Raw LWJGL GL11..30 (269 lines: 12x GL_RGBA16F FBO + glBlitFramebuffer + GL_TEXTURE_COMPARE_MODE)"]
    end

    subgraph Target_v4_0 ["สถาปัตยกรรมเป้าหมาย v4.0 (MC 26.4 Renderpearl — Vulkan Default + OpenGL Safe)"]
        T_Extract["ExtractLevelRenderStateEvent + Entity/BER.extractRenderState()"] --> T_State["Immutable ZoltraakLevelRenderState (Zero Live Entity Refs)"]
        T_State --> T_World["World Pass: SubmitNodeCollector + RenderSetup (OitStage / nonOitBuilder) + Dynamic RenderPipeline"]
        T_State --> T_PC["Tier-2 Push Constants (<= 128B: 9 Shaders) & Tier-3 MappableRingBuffer + Std140Builder (6 Shaders)"]
        T_World --> T_FG["FrameGraphSetupEvent (getFrameGrapBuilder) / RenderLevelStageEvent.AfterLevel"]
        T_PC --> T_FG
        T_FG --> T_HDR["GpuDevice.createTexture(RGBA16_FLOAT, mipLevels=6) + per-mip GpuTextureView Bloom Chain"]
        T_HDR --> T_Copy["RenderTarget.copyColorFrom() / CommandEncoder.copyTextureToTexture()"]
        T_Copy --> T_Bridge["IShaderPackBridge -> GpuTextureView (VanillaRenderpearlBridge + IrisRenderpearlBridge 1.12.5)"]
    end
```

### 4.2 การกำจัด Raw OpenGL 269 บรรทัด (521 tokens) ใน 4 ไฟล์หลัก

ทุกคำสั่ง `GL11..30` / `GlStateManager` ใน 4 ไฟล์ ([GargantuaPostProcessor.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/GargantuaPostProcessor.java): `118` บรรทัด, [ExplosionPostProcessor.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ExplosionPostProcessor.java): `62` บรรทัด, [ZoltraakImpactPostProcessor.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakImpactPostProcessor.java): `60` บรรทัด, [ZoltraakRenderPass.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakRenderPass.java): `29` บรรทัด) จะถูกแทนที่ 1-ต่อ-1 ด้วย Renderpearl API ที่ตรวจสอบแล้ว:

| กลไก OpenGL เดิม (v3.2.0) | การแทนที่บน Renderpearl 26.4 (Verified Bytecode Signatures) |
| :--- | :--- |
| `GL30.glGenFramebuffers` + `12× GL_RGBA16F` FBOs สำหรับ HDR + 6-Mip Bloom Chain ใน `GargantuaPostProcessor` | ใช้ `GpuDevice#createTexture("zoltraak:gargantua_bloom", usage, GpuFormat.RGBA16_FLOAT, w, h, 1, 6)` **พร้อม `createTextureView(tex, mip, 1)` สำหรับแต่ละ Mip Level** (ลดจาก 12 FBO เหลือ 2 Textures: `hdrTex` + `bloomChainTex` แยก `down`/`up` mip views พร้อม fallback `RGBA8_UNORM`) |
| `GL30.glBlitFramebuffer` (`sceneCopy`, `postTarget` ใน Gargantua / Explosion / Impact) | ใช้ `RenderTarget#copyColorFrom(mainTarget)` หรือ `CommandEncoder#copyTextureToTexture(src, dst, ...)` — Vulkan จัดการ Image Layout Barrier อัตโนมัติ |
| `GL14.GL_TEXTURE_COMPARE_MODE = GL_NONE` hack บน Depth Texture | **ลบออกทั้งหมด!** สร้าง `GpuSampler` ด้วย `GpuDevice#createSampler(CLAMP_TO_EDGE, CLAMP_TO_EDGE, NEAREST, NEAREST, 1, OptionalDouble.empty())` แล้วส่งผ่าน `RenderPass#setUniform("DepthSampler", depthView, depthSampler)` |
| `GL30.glGenerateMipmap` บน `noise_tile.png` | สร้าง `GpuTexture` พร้อม mip levels + `GpuSampler(REPEAT, REPEAT, LINEAR, LINEAR, ...)` หรือ upload mip chain ตอนโหลด resource |
| `GL11.glGetInteger` / `glIsEnabled` / `glScissor` / `glClearColor` (~400 บรรทัด Save/Restore) | **ลบออกทั้งหมด!** Blend/Depth/Cull/ColorMask ถูก immutable-bake อยู่ใน `RenderPipeline`, LoadOp/Clear อยู่ใน `CommandEncoder#createRenderPass(RenderPassDescriptor)` — ไม่มีการรั่วไหลของ GL state |
| `BufferUploader.drawWithShader(...)` + Fullscreen Quad 4 Vertices | ใช้ `#include <minecraft:fullscreen_triangle.glsl>` (สร้างจาก `gl_VertexIndex` โดยไม่ต้องมี Vertex Buffer!) + `RenderPass#setPipeline(compiled)` + **`RenderPass#draw(3, 1, 0, 0)`** |
| Per-frame Uniform Upload (`safeGetUniform().set(...)`) | • **Tier-2 (`<= 128B`):** `RenderPass#pushConstants(ByteBuffer)` (คู่กับ `RenderPipeline.Builder#withPushConstantSize(bytes)`)<br>• **Tier-3 (`144B`–`352B`):** `MappableRingBuffer` + `Std140Builder` หรือ `CommandEncoder#transientMemory()` → `RenderPass#setUniform("BlockName", gpuBufferSlice)` |

### 4.3 การออกแบบ `ZoltraakRenderPass` และ `IShaderPackBridge` โฉมใหม่ (รองรับ Iris 1.12.5 Vulkan!)

1. **Extraction / Submission Split เต็มรูปแบบ (`ExtractLevelRenderStateEvent`):**
   - เลิกเก็บ `Entity` สดในคิว `ZoltraakRenderPass.DRAWS` — เปลี่ยนเป็น Immutable Record `ZoltraakLevelRenderState` ที่เติมข้อมูลระหว่าง `ExtractLevelRenderStateEvent` (รวม Beams, Convergent Charge Circles, Barrage Arrays, Barriers, Gargantua, Explosion, Spiegel Core SDF v3, Mirror Refractions, และ Light Collector snapshots)
2. **ใช้ `RenderSetup` + `OitStage` และ `RenderLevelStageEvent` อย่างตรงจุด:**
   - เอฟเฟกต์โลกโปร่งแสง (Beams, Circles, Barriers, Pyroclast, Mirror Refraction, Spiegel Core SDF) ผูกผ่าน `RenderSetup.builder(oitStage -> ...)` เพื่อเข้ากับ **OIT Pipeline (`RenderLevelStageEvent$OitTranslucent`)** ของ MC 26.4 หรือ `RenderLevelStageEvent$AfterLevel` สำหรับเอฟเฟกต์ที่ต้องการทับเมฆ/น้ำแบบแม่นยำ
   - Post-Process ทั้ง 3 ตัว (`GargantuaPostProcessor`, `ExplosionPostProcessor`, `ZoltraakImpactPostProcessor`) ทำงานใน `FrameGraphSetupEvent` (`getFrameGrapBuilder()`) หรือ `RenderLevelStageEvent$AfterLevel` ผ่าน `CommandEncoder`
3. **`IShaderPackBridge` (แทน [ShaderCompatibility.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ShaderCompatibility.java)) — รองรับ Iris `1.12.5` บน Vulkan ทันที:**
   - คืนค่าเป็น **`com.mojang.renderpearl.api.textures.GpuTextureView`** (แทน OpenGL `int` เดิม) พร้อม 2 Implementation ตั้งแต่วันแรก:
     - **`VanillaRenderpearlBridge`:** คืน `mainRenderTarget.getDepthTextureView()` (ใช้ได้ 100% ทั้ง Vulkan และ OpenGL fallback)
     - **`IrisRenderpearlBridge` (Soft-Depend `iris 1.12.5+`):** เชื่อมต่อ `IrisApi.getInstance().isShaderPackInUse()` และอ่าน `RenderTargets#getDepthTextureView(0)` / `getDepthTextureNoTranslucents()` เป็น `GpuTextureView` แท้ๆ (ตรวจสอบจาก bytecode ของ `iris-neoforge-1.12.5-mc26.4.1.jar` แล้ว!)
     - คง `ZoltraakArcaneLightCompat` ผ่าน Pure-Java `api/light/` ABI v2.0 สำหรับแสงไดนามิก PBR เหมือนเดิม

---

## 5. เจาะลึกสถาปัตยกรรม #2: แผนย้าย 32 Core Shaders (96 ไฟล์) สู่ Shaderc / SPIR-V / Vulkan

จากการสแกน `.json` / `.vsh` / `.fsh` ทั้ง **32 โปรแกรม (96 ไฟล์)** ใน v3.2.0 และตรวจสอบ `GlslCompiler` + `GlPipelineRecompiler` + `PipelineValidator` ใน MC 26.4:

> [!TIP]
> **สถาปัตยกรรม Shader Compiler จริงของ MC 26.4 (Verified via `javap`):**  
> `GlslCompiler` ใช้ **Shaderc คอมไพล์ GLSL → SPIR-V เสมอ** (ผ่าน `PipelineValidator.validateSPIRV` + `validatePipelineCreateInfo`) สำหรับ **ทั้ง Vulkan และ OpenGL Fallback** (ฝั่ง OpenGL ใช้ `GlPipelineRecompiler` แปลง SPIR-V กลับเป็น GLSL ผ่าน SPIRV-Cross รวมถึง `PUSH_CONSTANT_BLOCK_NAME`) — ดังนั้นหากทุก Shader ผ่าน Offline `glslc` SPIR-V Validation ใน `build_v4.py` ก็การันตีความถูกต้องได้ทั้ง 2 Backend!

### 5.1 การจำแนก 32 Shaders ออกเป็น 3 กลุ่ม (อัปเดตเพิ่ม 3 Shaders ใหม่จาก v3.1.0–v3.2.0)

| กลุ่ม | จำนวน | รายชื่อ Shaders ทั้งหมด | ขนาด Custom Uniform & กลยุทธ์บน Renderpearl 26.4 |
| :--- | :---: | :--- | :--- |
| **Tier 1: Standard-Uniform World Shaders** | **17** | `barrage_fx`, `black_magic_circle`, `cinematic_flare`, `cinematic_singularity_corona`, `explosion_dome`, `explosion_dust_wave`, `explosion_pyroclast`, `explosion_vortex_ring`, `gargantua_disk_preview`, `gargantua_sphere_preview`, `magic_circle`, `rapid_zoltraak_bullet`, `unsealing_fire_column`, `unsealing_magic_circle`, `zoltraak_blast_dome`, `zoltraak_impact`, `zoltraak_pyroclast` | **0B Custom Uniforms** — ใช้ Vanilla Includes (`#include <minecraft:dynamictransforms.glsl>`, `<minecraft:projection.glsl>`, `<minecraft:globals.glsl>`) + Vanilla `BindGroupLayout` (`Sampler0` เฉพาะ 5 ตัวที่ใช้) |
| **Tier 2: Per-Entity Custom-Uniform World Shaders** | **9** *(+3 ใหม่!)* | • เดิม (6): `cinematic_photon_beam` (`48B`), `cinematic_abyssal_beam` (`48B`), `cinematic_great_photon` (`16B`), `cinematic_great_abyssal` (`16B`), `cinematic_plasma_plume` (`16B`), `defense_barrier` (`80B`)<br>• **ใหม่ใน v3.1–3.2 (3):** **`mirror_clone`** (`32B` + `Sampler0/1/2`), **`mirror_refraction`** (`16B`), **`spiegel_core_sdf`** (`112B` — 7× `vec4`) | **ทุกตัวอยู่ระหว่าง `16B`–`112B` (`<= 128B` Vulkan Minimum Push Constant Budget!)**<br>ใช้ **`RenderPipeline.Builder#withPushConstantSize(N)` + `RenderPass#pushConstants(ByteBuffer)`** (หรือ `TransientMemory` / `MappableRingBuffer` UBO slice กรณี submit ผ่าน `SubmitNodeCollector` ที่ไม่ expose `RenderPass` ตรงๆ); หมายเหตุ: `mirror_clone` ใช้ `Sampler0` (skin) + `Sampler1` (overlay) + `Sampler2` (lightmap) แบบ Entity Pipeline |
| **Tier 3: Fullscreen Post-Process Shaders** | **6** | `gargantua` (`144B`: Depth + Noise), `gargantua_bloom_down` (`16B`: Source), `gargantua_bloom_up` (`16B`: High + Low), `gargantua_composite` (`144B`: Scene + Depth + Hdr + Bloom), `explosion_post` (`144B`: Scene + Depth), `zoltraak_impact_frame` (`352B` / 19 uniforms: Scene + Depth) | ใช้ **`#include <minecraft:fullscreen_triangle.glsl>`** (`RenderPass#draw(3, 1, 0, 0)` ไม่มี Vertex Buffer) + **`MappableRingBuffer` (Triple-Buffered) + `Std140Builder`** ผูกผ่าน Custom `BindGroupLayout` (`UNIFORM_BUFFER` + `COMBINED_IMAGE_SAMPLER`) |

### 5.2 กฎบังคับในการแปลง 64 ไฟล์ `.vsh`/`.fsh` (และลบ 32 `.json`)

```glsl
// รูปแบบหัวไฟล์มาตรฐานที่ยืนยันแล้วจาก MC 26.4 Vanilla Shaders
#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;
```

1. **ลบ `shaders/core/*.json` ทั้ง 32 ไฟล์:** ย้ายคำนิยามไปประกาศใน `ZoltraakRenderPipelines.java` ผ่าน `RegisterRenderPipelinesEvent` (`registerStaticPipeline` / `registerDynamicPipelines`)
2. **บังคับ `layout(location = N)` ครบ 100%:** ทุก vertex `in`, ทุก inter-stage `out`/`in` (เลข location ระหว่าง `.vsh` ↔ `.fsh` ต้องตรงกัน 1:1 ตามที่ `PipelineValidator` ตรวจ), และ `layout(location = 0) out vec4 fragColor;`
3. **ห่อ Uniform ทั้งหมดใน `layout(std140) uniform ... { ... };`** หรือ Push Constant block (ทุก Custom Uniform ในโปรเจกต์เป็น `vec4` / `mat4` 16-byte aligned อยู่แล้ว 100%!) และห้ามมีชื่อ Sampler/UBO ซ้ำข้าม `BindGroupLayout` ใน Pipeline เดียวกัน
4. **คง Driver Safety Rules:** ห้าม nested parenthesized ternaries ใน arithmetic/comparison และครอบฐาน `pow(max(x, 1.0e-4), p)` ครบทุกจุด (NVIDIA / AMD RADV / Intel / MoltenVK)

### 5.3 บัญชีจุดอันตราย Vulkan NDC ทั้ง 11 Shaders และวิธีแก้ด้วย Macro ทางการของ Renderpearl

จากการสแกนครบทั้ง 32 Shaders พบ **11 Shaders** ที่ต้องปรับพิกัด Depth/Clip-Space (อีก 21 Shaders รวม `spiegel_core_sdf`, `mirror_clone`, `mirror_refraction` ปลอดภัยจาก NDC hack อยู่แล้ว!):

| ประเภทอันตราย | Shaders ที่พบ (11 ไฟล์) | โค้ดเดิมใน v3.2.0 (พังบน Vulkan `[0, 1]`) | วิธีแก้ทางการด้วย `RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` (Dual-Backend 100%) |
| :--- | :--- | :--- | :--- |
| **1. Negative Clip-Z Near-Plane Clip (พัง 100%)** | `explosion_pyroclast.vsh`, `zoltraak_pyroclast.vsh` (2 ไฟล์) | `gl_Position.z = -0.96 * gl_Position.w;` *(ค่า `< 0` ถูก Vulkan Hardware Clip หายทั้งก้อน!)* | ```glsl
#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    gl_Position.z = 0.02 * gl_Position.w;
#else
    gl_Position.z = -0.96 * gl_Position.w;
#endif
``` |
| **2. OpenGL NDC Depth Reconstruction (พัง 100%)** | `gargantua.fsh`, `gargantua_composite.fsh`, `explosion_post.fsh`, `zoltraak_impact_frame.fsh` (4 ไฟล์) | `vec4 sClip = vec4(sampleUv * 2.0 - 1.0, d * 2.0 - 1.0, 1.0);` *(ระยะทาง/Occlusion/Firelight เพี้ยนหมดบน Vulkan!)* | ```glsl
#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    float clipZ = d;
#else
    float clipZ = d * 2.0 - 1.0;
#endif
vec4 sClip = vec4(sampleUv * 2.0 - 1.0, clipZ, 1.0);
``` |
| **3. Depth-Bias Offset แรงขึ้น 2×** | `cinematic_flare.vsh` (`0.0008`), `zoltraak_impact.vsh` (`0.0004`), `explosion_vortex_ring.vsh` (`0.00025`), `explosion_dome.vsh` (`0.0002`), `zoltraak_blast_dome.vsh` (`0.0002`) (5 ไฟล์) | `gl_Position.z -= BIAS * gl_Position.w;` *(ช่วง `[0,1]` แคบกว่า `[-1,1]` ครึ่งหนึ่ง ทำให้ bias แรงเป็น 2 เท่า)* | ลดค่า `BIAS * 0.5` ภายใต้ `#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` (เช่น `0.0001` แทน `0.0002`) |
| **4. Fullscreen UV Y-Orientation** | Post-Process ทั้ง 6 ตัว | Quad 4 vertices + `vUv` | ใช้รูปแบบเดียวกับ `assets/minecraft/shaders/post/rotscale.vsh` (`uv = vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2); pos = vec4(uv * 2.0 - 1.0, 0.0, 1.0);`) — Renderpearl จัดการ Vulkan viewport Y-flip ระดับ backend ให้อัตโนมัติ (ยังต้องเทสต์ภาพ 1:1 บนทั้ง 2 backend ใน Phase 5) |

---

## 6. เจาะลึกสถาปัตยกรรม #3: Client Modernization & Worldgen (อัปเดตครอบคลุม v3.2.0)

### 6.1 Entity & BlockEntity Renderers (17 คลาส: 6 พร้อมแล้ว + 11 ต้องแยก State)

| สถานะใน v3.2.0 | รายชื่อคลาส | งานที่ต้องทำบน MC 26.4 |
| :--- | :--- | :--- |
| ✅ **Pre-Split `RenderState` พร้อมแล้ว (6 คลาส)** | `SpiegelCoreRenderer` (SDF v3), `SpiegelPedestalRenderer` (BER), `MirrorHumanoidRenderer` (`FrierenEcho` + `MirrorClone`), `MirrorRefractionRenderer`, `KingsVaultDoorRenderer` (BER), `ZoltraakChargeCircleRenderer` | เปลี่ยน internal `record ...RenderState` มาสืบทอด `EntityRenderState` / `BlockEntityRenderState` และเปลี่ยนการวาดเข้า `submit(state, poseStack, SubmitNodeCollector, cameraState)` |
| 🟠 **ต้องแยก `RenderState` ใหม่ (11 คลาส)** | `ZoltraakRenderer`, `BlackZoltraakRenderer`, `GreatZoltraakRenderer`, `RapidZoltraakRenderer`, `ZoltraakPhotonBeamRenderer`, `ZoltraakBarrageProjectileRenderer`, `DefenseBarrierRenderer`, `ExplosionMagicRenderer`, `GargantuaRenderer`, `QualBossRenderer` (Built-in Keyframe แทน GeckoLib!), `QualSealingStoneRenderer` (BER) | สร้างคลาส `...RenderState` สำหรับแต่ละกลุ่ม (แชร์ `ZoltraakBeamRenderState` ร่วมกันได้ในกลุ่มลำแสง!), ย้ายการอ่านค่า Entity/BlockEntity ไป `extractRenderState(...)`, และส่งเรขาคณิตผ่าน `SubmitNodeCollector` |

### 6.2 Client Systems, GUI, Item Models, SDL และ Worldgen ใหม่ใน v3.2.0

| ระบบย่อย | ไฟล์ที่ได้รับผลกระทบใน v3.2.0 | รายละเอียดการรีแฟกเตอร์สู่ MC 26.4 |
| :--- | :--- | :--- |
| **Client Mixins & Camera Hooks** | [PlayerModelPoseMixin.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/mixin/PlayerModelPoseMixin.java), [CameraMixin.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/mixin/CameraMixin.java), [NeoForgeClientRenderHooks.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/NeoForgeClientRenderHooks.java) | • **`PlayerModel`** ย้ายไป `net.minecraft.client.model.player.PlayerModel` และ `setupAnim` รับ **`AvatarRenderState`** — ต้องแนบสถานะ `GargantuaCasterPose` ตั้งแต่ขั้นตอน extract ผ่าน `ContextKey` / `RenderState` attachment<br>• **`Camera`** ใน 26.4 มี `setRotation(float, float, float)` (รองรับ Roll โดยตรง!) ลดความจำเป็นในการทำ reflection hack ใน `NeoForgeClientRenderHooks` |
| **Item Models & 12 Animated Scrolls** | `39` ไฟล์ใน `models/item/` (23 ไอเทม), [ZoltraakScrollModelHandler.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakScrollModelHandler.java) | • สร้าง **Client Item Definitions** `assets/zoltraak_cinematic/items/<item>.json` ครบทั้ง **23 ไอเทม**<br>• ลบ `ZoltraakScrollModelHandler` (`BakedModelWrapper`) ถาวร! ใช้ **`SelectItemModelProperty`** (`minecraft:select`) ผูกเข้า `SpellScrollData` component ของ `zoltraak_cinematic:spell_scroll` เพื่อเลือกโมเดลแอนิเมชัน 12-frame ทั้ง **12 คาถา** แบบ Data-Driven 100% |
| **GUI / HUD / Tooltip / Sodium** | [ZoltraakHudRenderer.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/gui/ZoltraakHudRenderer.java) *(รวม Qual Bar, **Unified `0.80x` Spiegel Boss Bar**, Flight HUD, **Convergent Crosshair Charge Gauge** + Mana/Cast HUD ใหม่)*, [ZoltraakTooltipRenderer.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/gui/ZoltraakTooltipRenderer.java) *(5 ธีมรวม `SPIEGEL`)*, [ZoltraakConfigScreen.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/gui/ZoltraakConfigScreen.java), `GargantuaScreenFx`, [ZoltraakSodiumConfig.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/compat/sodium/ZoltraakSodiumConfig.java) | • ย้าย `GuiGraphics` → **`GuiGraphicsExtractor`** + `RenderPipelines.GUI_TEXTURED` / `BlitRenderState`, ลงทะเบียน HUD ผ่าน `RegisterHudLayersEvent` / `CustomizeHudOverlayEvent`<br>• ลบ `RenderSystem.setShaderColor` / `enableBlend` ใน HUD & Tooltip ทั้งหมด (ใช้ ARGB tint parameter บน `blit`)<br>• `ZoltraakSodiumConfig` อัปเดตเข้ากับ **Sodium `0.9.4`** (`ConfigEntryPoint` ยังอยู่ครบใน jar-in-jar!) |
| **SDL Input System (26.3+)** | [ZoltraakCinematicClientEvents.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/client/ZoltraakCinematicClientEvents.java) *(รวม Hold-RMB / Click-LMB interception ของ Convergent Zoltraak + `X`/`V`/`\` + `Spacebar` skip)* | • **0 จุดอ้างอิง `GLFW`** อยู่แล้ว! ปรับ `KeyMapping` ไปใช้ `KeyMapping.Category` (`Identifier`) และตรวจอีเวนต์เมาส์/คีย์บอร์ดผ่าน `KeyEvent` / `MouseButtonEvent` ใหม่ของ 26.4 |
| **Worldgen & King's Tomb (ใหม่ใน v3.2.0!)** | [KingsTombLayout.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/logic/KingsTombLayout.java), [KingsTombStructure.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/worldgen/KingsTombStructure.java), [KingsTombStructurePiece.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/worldgen/KingsTombStructurePiece.java), [UniqueRingPlacement.java](../Zoltraak%20Cinematic%20Edition%201.20.1-1.21.1/src/main/java/com/frierenflight/zoltraakcinematic/worldgen/UniqueRingPlacement.java), `KingsVaultDoor*`, `TombWardedStoneBlock`, `KingsTombLocatorItem` | • `KingsTombLayout` (117-block vertical stack, orientation-aware, piece-local chunk culling, 9 unit tests) เป็น **Pure Java 100%** ยกไปใช้ได้ทันที!<br>• `UniqueRingPlacement`: เปลี่ยน import `FrequencyReductionMethod` / `ExclusionZone` จาก `StructurePlacement` → **`AbstractSpreadingStructurePlacement`**<br>• อัปเดต `BlockEntity` serialization (`ValueInput` / `ValueOutput` 26.x แทน `CompoundTag` เดิม) สำหรับ `QualSealingStone`, `SpiegelPedestal`, และ `KingsVaultDoor` |
| **`ResourceLocation` → `Identifier`** | 53 ไฟล์ (**256 จุด**) | • Mechanical refactor ผ่านสคริปต์ + verification gate ใน `BytecodeLinkVerifierV4` |

---

## 7. เจาะลึกสถาปัตยกรรม #4: สถานะ Third-Party Mods บน MC 26.4 และมติ Zero Required Dependencies

| Dependency | การพึ่งพาใน v3.2.0 | สถานะจริงบน MC 26.4 (ตรวจสอบบนเครื่อง) | ยุทธศาสตร์ใน v4.0 |
| :--- | :--- | :--- | :--- |
| **Iron's Spells 'n Spellbooks** | **269 จุด / 56 ไฟล์** *(Hard Dep)* | ยังอยู่หลักที่ 1.20.1 & 1.21.1; ไม่มี release 26.4 | 🔴 **แทนที่ด้วย Option B — Standalone Arcane Core (ครบ 12 คาถา)** + `IArcaneBackend` SPI เผื่อเชื่อม ISS ในอนาคต |
| **Iris Shaders** | 52 จุด / 19 ไฟล์ *(Soft Reflection)* | ✅ **มี `iris-neoforge-1.12.5-mc26.4.1.jar` บน Vulkan/Renderpearl แล้ว!** | 🟢 **Soft-Depend ระดับ Native** ผ่าน `IShaderPackBridge` (`RenderTargets#getDepthTextureView(0)`) — ไม่ใช้ OpenGL int ID อีกต่อไป |
| **GeckoLib** | 19 จุด / 4 ไฟล์ (`QualBoss*` 3 + `SpiegelCoreEntity` 1 stub) | ไม่จำเป็นต้องรอ! | 🟢 **ลบออก 100%!** ลบ 7 บรรทัด stub ใน `SpiegelCoreEntity` + เขียน **Built-in Pure-Java Keyframe Engine (`logic/geo/*`)** อ่าน `qual_boss.geo.json` + `qual_boss.animation.json` ตรงๆ |
| **Curios API** | 2 จุดใน `NeoForgePlatformHelper` + `ZoltraakCurioItem` + JSON tags | แยกหลัง `Services.PLATFORM` ดีมากอยู่แล้ว | 🟢 **Soft-Depend via `IRelicSlotProvider`:** ถ้ามี Curios 26.4 ใช้ช่อง Ring/Necklace/Charm ตามปกติ; **ถ้าไม่มี Curios** รีลิกทั้ง 5 ชิ้นทำงานได้ทันทีผ่านช่อง Relic ในตัว / Offhand / Hotbar |
| **Sodium** | 8 จุด / 2 ไฟล์ (`ZoltraakSodiumConfig`, `ZoltraakConfigScreen`) | ✅ **มี `sodium-neoforge-0.9.4-mc26.4.jar` แล้ว (`ConfigEntryPoint` ครบ)** | 🟢 **Soft-Depend Compile-Only** แยก jarjar วางใน `libs_26_4/optional/` เพื่อคอมไพล์ `ZoltraakSodiumConfig` ได้ตรงๆ |
| **Arcane Light Bridge** | 75 จุด / 7 ไฟล์ *(Soft-Depend แยกชั้นสมบูรณ์)* | รอ ALB พอร์ตสู่ 26.4 | 🟢 **คง ABI v2.0 ไว้ 100%:** `api/light/` เป็น Pure Java และ `ZoltraakArcaneLightCompat` ถูก isolate สมบูรณ์ ไม่แครชเมื่อไม่มี ALB |

---

## 8. สถาปัตยกรรม Option B (ฉบับขยาย v3.2.0): Standalone "Zoltraak Arcane Core" (12 Spells, Zero ISS)

> [!IMPORTANT]
> **เป้าหมาย v4.0:** `zoltraak_cinematic` v4.0 ต้อง **บูตและเล่นได้ครบ 100% ทุกคอนเทนต์ (12 คาถา, 2 บอส Qual & Spiegel, ดันเจี้ยน Ruins of the King's Tomb, 23 ไอเทม, 5 รีลิก, 32 Shaders Vulkan) บน Pure NeoForge 26.4 แม้โฟลเดอร์ `mods/` จะว่างเปล่าไม่มีม็อดอื่นเลย!**

```mermaid
flowchart TB
    subgraph Arcane_Core ["Zoltraak Arcane Core (Standalone v4.0 — Pure NeoForge 26.4)"]
        SPI["IArcaneBackend SPI (Default: StandaloneArcaneBackend | Future Optional: IssBridgeBackend)"]
        Mana["ArcanePlayerData (NeoForge AttachmentType, copyOnDeath: Mana, Cooldowns, ActiveCast, RecastMap, RelicSlots, SelectedSlot)"]
        Schools["ArcaneSchoolRegistry (ordinary_magic, black_hole, crimson_fire) + 10 Vanilla Attributes (6 Core + 4 Mod School)"]
        Spells["ArcaneSpellRegistry (12 Spells: INSTANT / CONTINUOUS / LONG / RECAST / HOLD_RMB_CONVERGENT)"]
        Mobs["ArcaneSpellcasterMob Base (แทน ISS AbstractSpellCastingMob สำหรับ QualBoss, FrierenEcho, MirrorClone)"]
        Snap["StandaloneSpellSnapshotProvider (Implements ISpellSnapshotProvider ให้ MirrorClone ก๊อปคาถาผู้เล่นได้ไร้ ISS)"]
        Items["DataComponent Items: SpellContainerData (Grimoires, FrierenStaff), SpellScrollData (12 Animated Scrolls), IRelicSlotProvider (5 Relics)"]
        CastFlow["ServerCastManager (Charge / Channel / Recast / Hold-RMB Convergent / Interrupt / Cooldown / S2C Sync)"]
        UI["Client Arcane UX: Radial Spell Wheel, Integrated Mana/Cast/Recast Bar, Arcane Inscription Screen, Data-Driven Scrolls"]
        SPI --> Mana
        SPI --> Schools
        SPI --> Spells
        SPI --> CastFlow
        SPI --> Mobs
        SPI --> Snap
        Spells --> Items
        CastFlow --> UI
    end

    subgraph Shared_Pure ["Shared Pure-Java Domain (95-100% Reuse จาก v3.2.0 — 114+ Unit Tests)"]
        Logic["logic/* (8 คลาส: SpellMath, ZoltraakChargeMath, BarrierGeometry, SpiegelEncounterMath, SpiegelVisualMath, MirrorCloneProfile, MirrorSpellMath, KingsTombLayout)"]
        Geo["logic/geo/* (ใหม่! Built-in Bedrock 1.12.0 Geo + 1.8.0 Keyframe Engine สำหรับ QualBoss)"]
        Events["api/event/* (13 Native NeoForge 26.4 Gameplay Events)"]
        Light["api/light/* (GPU ABI v2.0 Light Bridge)"]
        Cinema["client/cinematic/* (Camera Rig Math & Cutscenes)"]
    end

    Arcane_Core --> Shared_Pure
```

### 8.1 การแปลงครบ 12 คาถา, 56 ไฟล์ ISS, 3 Spellcaster Mobs และ 5 Relics (1-to-1 Mapping)

| องค์ประกอบเดิมใน v3.2.0 (ISS / GeckoLib / Curios) | สถาปัตยกรรมใหม่ใน v4.0 Standalone |
| :--- | :--- |
| **`MagicData` + `PlayerRecasts`** *(Mana, Cooldowns, CastState, Recast Swap ของ `mirror_clone`)* | **`AttachmentType<ArcanePlayerData>`** (Codec persistence + `copyOnDeath` + Delta S2C Sync `ArcaneStateSyncPayload`) รวม **`ActiveRecastMap`** ในตัวสำหรับ `mirror_clone` Cast 1 (Summon) → Cast 2 (Swap + 4.0s Blindspot Stealth) โดยไม่ต้องพึ่ง `PlayerRecasts` ของ ISS! |
| **12 Registered Spells (`AbstractSpell`)** | **`ArcaneSpell`** ลงทะเบียนผ่าน `DeferredRegister` ครบทั้ง **12 คาถา** รองรับครบ 5 Cast Modes:<br>• `INSTANT`: `zoltraak`, `corrupted_zoltraak`, `defense`, `flight`, `mirror_refraction`<br>• `CONTINUOUS`: `zoltraak_barrage`, `corrupted_barrage`<br>• `LONG`: `gargantua`, `explosion`<br>• `RECAST`: `mirror_clone` (2-stage summon + swap)<br>• `HOLD_RMB_CONVERGENT`: `convergent_zoltraak`, `corrupted_convergent_zoltraak` (ต่อยอด `ZoltraakChargeEvents` + `ZoltraakChargeMath` ได้สะอาดกว่าเดิมเพราะไม่มี conflict กับปุ่ม `R` ของ ISS!) |
| **3 Spellcaster Mobs (`AbstractSpellCastingMob` ใน ISS)** *(จุดสำคัญที่เพิ่มใน v3.1–3.2!)* | สร้าง **`ArcaneSpellcasterMob extends PathfinderMob`** ในแพ็กเกจ `arcane/entity/` จัดการ Cast Animation State, Active Cast Timer, Spell Cooldowns, และ Casting Pose ให้ **`QualBossEntity`**, **`FrierenEchoEntity`**, และ **`MirrorCloneEntity`** โดยไม่ต้อง import คลาสใดจาก ISS |
| **`IronsSpellSnapshotProvider`** *(Mirror Clone ก๊อปคาถาผู้เล่น)* | สลับ Implementation หลัง Interface **`ISpellSnapshotProvider`** ที่มีอยู่แล้วใน v3.2.0 ไปเป็น **`StandaloneSpellSnapshotProvider`** (อ่านคาถาจาก `Grimoire`/`Staff` `SpellContainerData` ของผู้เล่น แล้วกรองผ่าน Pure-Java `MirrorCloneProfile` เดิม 100%) |
| **Attributes (`AttributeRegistry` ของ ISS + `ModCinematicAttributes`)** | ลงทะเบียน Core Arcane Attributes (`max_mana`, `mana_regen`, `spell_power`, `cast_time_reduction`, `cooldown_reduction`, `spell_resist`) คู่กับ School Attributes เดิม 4 ตัว (`zoltraak_*`, `black_hole_*`) + `crimson_fire_*` บน `EntityType.PLAYER` และ `ArcaneSpellcasterMob` |
| **Grimoires, Staff & 12 Spell Scrolls** (`OrdinaryGrimoire`, `ElderSageGrimoire`, `FrierenStaff`, `BoundSpellScrollItem`, `20` Recipes) | • `OrdinaryGrimoireItem` / `ElderSageGrimoireItem` / `FrierenStaffItem` เก็บคาถาด้วย **`DataComponentType<SpellContainerData>`** + หน้าจอ **Arcane Grimoire / Inscription Screen** ในตัว (ลากใส่/ถอด Scroll ได้ทันทีไม่ต้องมี ISS Inscription Table!)<br>• รวม Scroll ทั้งหมดเป็น **`zoltraak_cinematic:spell_scroll`** (`DataComponentType<SpellScrollData>` เก็บ `Identifier spellId, int level, boolean locked`) + **`SelectItemModelProperty`** เลือกแอนิเมชัน 32×32 ทั้ง 12 คาถาแบบ Data-Driven 100%; ปรับ 8 bound scroll recipes ให้ออก `zoltraak_cinematic:spell_scroll` |
| **`ZoltraakDamage` (`DamageSources.applyDamage` / `getResist`)** | ใช้ Vanilla 26.4 `DamageSource` + Custom `DamageType` (`zoltraak`, `corrupted_zoltraak`, `gargantua`, `explosion`, `mirror_magic`) + `ArcaneDamageResolver` (คง PvP scaling, EnderDragonPart headshot, i-frame bypass, และ `runWithOrigin` เดิม 100%) |
| **5 Curio Relics** (`MirrorLotusRing`, `ManaConcealmentPendant`, `CorruptionCore`, `ChronosDilatationWatch`, **`FirstClassPrivilege`**) | **`IRelicSlotProvider`** แบบ 2 ชั้นหลัง `ZoltraakCurioItem` & `Services.PLATFORM.hasEquippedCurio`: หากลง Curios 26.4 → ใส่ช่อง Ring/Necklace/Charm ตามปกติ; **หากไม่ลง Curios** → ใส่ในช่อง Relic ภายใน `ArcanePlayerData` (เปิดผ่านปุ่มใน Grimoire/HUD หรือพกใน Offhand/Hotbar) ทำงานได้ครบทั้ง 5 ชิ้น! |
| **Qual Boss Animation (Zero GeckoLib!)** | **Built-in Pure-Java Keyframe Engine (`logic/geo/*`):** อ่าน `qual_boss.geo.json` (`1.12.0`: 27 bones hierarchy, 94 cubes, `256×256` box UV) + `qual_boss.animation.json` (`1.8.0`: 6 clips, position/rotation keyframes) ใน Pure Java (เทสต์ด้วย Unit Test ได้ 100%) → ส่งเข้า `QualBossRenderState` + `SubmitNodeCollector` พร้อม 3D Head Tracking และ Emissive Glowmask Pass (`qual_boss_glowmask.png`) — พร้อมลบ 7 บรรทัด GeckoLib stub ออกจาก `SpiegelCoreEntity`! |

---

## 9. สถาปัตยกรรม Build & Verification Suite ใหม่ยกชุดสำหรับ v4.0 (`build_v4.py`)

ชุด Build ใหม่สำหรับ `Zoltraak Cinematic Edition 26.4 Vulkan` ถูกออกแบบ Clean-Room โดยไร้โค้ดมรดก 1.20.1 / SRG / `tiny-remapper` / Mixin refmap และยก **Vulkan / SPIR-V / JDK 25** เป็น Hard Gate ทุกขั้นตอน:

```mermaid
flowchart LR
    Src["src/main/java (JDK 25 Unobfuscated)"] --> Javac["1. javac --release 25 (@sources.args, libs_26_4/)"]
    Shd["shaders/core/*.{vsh,fsh} (32 programs / 64 files)"] --> SpirV["2. Offline SPIR-V Hard Gate (glslc --target-env=vulkan1.2)"]
    Res["Assets & Data (23 items/*.json, 347 lang, 19 .ogg, 20 recipes, worldgen)"] --> ResVal["3. MC 26.4 Asset, ItemModel & Parity Gate"]
    Javac --> Jar["4. Package JAR + Manifest + LICENSE/NOTICE"]
    Shd --> Jar
    Res --> Jar
    SpirV --> Jar
    ResVal --> Jar
    Jar --> AsmV4["5. BytecodeLinkVerifierV4 (OW2 ASM 9.11, major 69)"]
    AsmV4 --> Unit["6. Pure-Java Tests (114+ tests) + Python Tests"]
    Unit --> LiveQA["7. Dedicated Server 26.4 Live QA (14+ Cases, run_server_test_v4.py)"]
```

### 6 Hard Gates หลักใน `build_v4.py` & `BytecodeLinkVerifierV4.java`

1. **JDK 25 Unobfuscated Compilation Gate:** คอมไพล์ตรงด้วย `JAVA25_HOME/bin/javac --release 25` (ใช้ `@sources.args` relative argfile ปลอดภัยบน Windows `WinError 206` และ `encoding='utf-8', errors='replace'`); ยืนยัน 0 SRG / 0 refmap / 0 Forge 1.20.1 classes
2. **Offline SPIR-V Compilation & Vulkan Semantics Hard Gate (`glslc` จาก Vulkan SDK `1.4.370.0`):**
   - Pre-resolve `#include <minecraft:...>` จาก `libs_26_4/minecraft-client-patched-*.jar` แล้วคอมไพล์ทั้ง **64 ไฟล์ (`.vsh`/`.fsh`)** สู่ **Vulkan 1.2 SPIR-V** ด้วย `glslc` — **คอมไพล์ 2 รอบ**: รอบที่ 1 เปิด `-DRENDERPEARL_DEPTH_IS_ZERO_TO_ONE` (Vulkan) และรอบที่ 2 ปิด macro (OpenGL fallback)!
   - ตรวจ Static Vulkan Rules: ห้าม `#version 150`, ห้าม `#moj_import`, ห้าม standalone non-opaque `uniform`, บังคับ `layout(location = N)` ตรงกัน 1:1 ระหว่าง `.vsh` `out` ↔ `.fsh` `in`, **Vulkan NDC Guard** (สั่ง FAIL หากพบ `gl_Position.z = -0.96` หรือ `d * 2.0 - 1.0` ที่ไม่ได้ครอบด้วย `#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE`), และ Ternary / `pow()` Driver Safety Guard
3. **Shader ↔ `ZoltraakRenderPipelines` Sync Gate:** ตรวจว่าทุกโปรแกรมทั้ง 32 ตัวถูกประกาศ `RenderPipeline` ครบ, ไม่มีชื่อ Sampler/UBO ซ้ำใน `BindGroupLayout`, และขนาด Push Constant ของ Tier-2 ทั้ง 9 ตัว `<= 128 bytes`
4. **`BytecodeLinkVerifierV4.java` (OW2 ASM `9.11`, Java 25 `Opcodes.V25`):**
   - Full Unobfuscated Link Verification กับ JDK 25 + `libs_26_4/` (ไม่พลาด typo แบบ `getFrameGrapBuilder()`!)
   - **Zero Legacy & Zero-GL Hard Guard:** สั่ง FAIL ทันทีหากพบ bytecode อ้างอิง `org/lwjgl/opengl/*`, `com/mojang/blaze3d/platform/GlStateManager`, `net/minecraft/client/renderer/ShaderInstance`, `net/minecraft/resources/ResourceLocation`, `io/redspace/ironsspellbooks/*` (นอก optional bridge), หรือ `software/bernie/geckolib/*`
   - **Renderpearl Resource Lifecycle Check:** ตรวจคลาสที่จัดสรร `GpuTexture`, `GpuTextureView`, `GpuBuffer`, `MappableRingBuffer`, `RenderPass` ให้มี `close()` / `try-with-resources` / `release()` (ป้องกัน VRAM leak บน Vulkan)
   - **Dedicated-Server Dist-Leak Check:** ตรวจทุกคลาสฝั่ง Common/Server ไม่ให้แตะ `net/minecraft/client/*` หรือ `com/mojang/renderpearl/*`
5. **MC 26.4 Asset, Client Item Definition & Worldgen Gate:** ตรวจ 1:1 ว่าทั้ง **23 Registered Items** มี `assets/zoltraak_cinematic/items/<name>.json`, `spell_scroll.json` ครอบคลุมทั้ง **12 คาถา**, `en_us.json` ↔ `th_th.json` (`347+` keys) parity 100%, `sounds.json` ↔ `19+ .ogg`, `20` recipes, `6` loot tables, `2` worldgen JSONs, และ `qual_boss.{geo,animation}.json`
6. **Pure-Java Unit Tests & Dedicated Server 26.4 Live QA:** รัน `114+` Pure-Java unit tests เดิม + ชุดทดสอบใหม่ (`ArcaneCoreTest`, `QualGeoKeyframeTest`, `VulkanShaderContractTest`) และ Dedicated Server 26.4 headless ทดสอบครบ **14+ Live QA Cases** (รวม Spiegel, King's Tomb, Convergent Zoltraak, Standalone Arcane Core, และ 200-tick MSPT stress test)

---

## 10. มติการตัดสินใจเชิงสถาปัตยกรรมที่ล็อกแล้ว (Locked v4.0 Charter)

| Decision Gate | มติที่ล็อกแล้ว (Approved) | สถานะปัจจุบัน |
| :--- | :--- | :---: |
| **1. Iron's Spells Strategy** | **Option B — Standalone Arcane Core (12 Spells, 3 Spellcaster Mobs, 5 Relics)** + `IArcaneBackend` SPI | 🔒 ล็อกแล้ว |
| **1b. Qual Boss Animation** | **Built-in Pure-Java Keyframe Engine (`logic/geo/*`, Zero GeckoLib)** + ลบ stub จาก `SpiegelCoreEntity` | 🔒 ล็อกแล้ว |
| **2. Repo / Folder Strategy** | **Umbrella Container** (`Zoltraak Cinematic Edition 1.20.1-1.21.1\` + `Zoltraak Cinematic Edition 26.4 Vulkan\`) | ✅ **ดำเนินการเสร็จแล้ว!** |
| **3. Build & Verify Pipeline** | **Clean-Room `build_v4.py`** + `BytecodeLinkVerifierV4` (OW2 ASM `9.11`, JDK 25) + Dual-Macro `glslc` SPIR-V Gate + Zero-GL Guard | 🔒 ล็อกแล้ว |
| **4. Environment & JARs** | Temurin JDK 25 (`25.0.5.1-LTS`), Vulkan SDK (`1.4.370.0`), MC 26.4 + NeoForge `26.4.0.34-beta`, ASM `9.11`, Sodium `0.9.4`, Iris `1.12.5` | ✅ **พร้อมครบและตรวจสอบแล้ว!** |

---

## 11. แผนการย้ายแบบแบ่งระยะ (Phased Migration Roadmap — Synced to v3.2.0)

```mermaid
flowchart LR
    P0["Phase 0: libs_26_4 & Full javap Spec (1 วัน)"] --> P1["Phase 1: build_v4.py + Pure Core & 114 Tests (2-3 วัน)"]
    P1 --> P2["Phase 2: Standalone Arcane Core 12 Spells & Worldgen (5-7 วัน)"]
    P2 --> P3["Phase 3: Renderpearl Core & 32 Shaders -> SPIR-V (7-10 วัน)"]
    P3 --> P4["Phase 4: 17 Renderers, Qual Geo, GUI, Items & SDL (5-7 วัน)"]
    P4 --> P5["Phase 5: Vulkan + OpenGL + Iris 1.12.5 + Server QA (4-5 วัน)"]
```

1. **Phase 0 — Bootstrap `libs_26_4/` & Finalize Remaining `javap` Contracts (1 วัน):**
   - คัดลอก JAR จาก `F:\CurseForge\Install\libraries\` ลง `Zoltraak Cinematic Edition 26.4 Vulkan\libs_26_4\` (+ `tools_v4/asm/` จาก OW2 ASM `9.11` และ `libs_26_4/optional/` จาก Sodium `0.9.4` inner jarjar + Iris `1.12.5`)
   - ปิดงาน `javap` ในส่วนที่เหลือ (DataComponents / `AttachmentType` / `ValueInput`/`ValueOutput` / `CustomPacketPayload` / `SelectItemModelProperty` / `GlslCompiler` push-constant GLSL syntax) เพื่อบันทึกเป็นเอกสารอ้างอิงสั้นก่อนเริ่มโค้ด
2. **Phase 1 — Clean-Room Build Pipeline (`build_v4.py`) & Pure-Java Domain Core (2–3 วัน):**
   - สร้าง `build_v4.py`, `BytecodeLinkVerifierV4.java` (OW2 ASM `9.11`), และ Dual-Macro `glslc` SPIR-V Hard Gate
   - ย้าย Pure-Java Core ทั้งหมดจาก v3.2.0 (`logic/*` 8 คลาส, `api/light/*` 7 คลาส, `GeodesicDomeData`, `QaMetrics`, `ServerBalanceSnapshot`) + เขียน **`logic/geo/*`** (Built-in Bedrock Geo/Keyframe Engine สำหรับ `qual_boss`) และรัน **114+ Pure-Java Unit Tests** ผ่าน 100% บน JDK 25!
3. **Phase 2 — Standalone Arcane Core (12 Spells), Entities, Blocks & King's Tomb Worldgen (5–7 วัน):**
   - สร้าง `arcane/` (`IArcaneBackend`, `StandaloneArcaneBackend`, `ArcanePlayerData`, `ArcaneSpell`, `ArcaneSchool`, `ServerCastManager` รองรับ 5 Cast Modes รวมถึง Recast Swap & Hold-RMB Convergent, `ArcaneSpellcasterMob`, `StandaloneSpellSnapshotProvider`, `IRelicSlotProvider`)
   - พอร์ต 12 คาถา, 23 ไอเทม, 11 เอนทิตี (ลบ GeckoLib stub ใน `SpiegelCoreEntity`), 5 บล็อก / 3 BlockEntities, 13 Public Events, 20 Recipes, และ **Ruins of the King's Tomb** (`UniqueRingPlacement` บน `AbstractSpreadingStructurePlacement`) พร้อมรัน Dedicated Server 26.4 บูตผ่านและทดสอบ Server Logic ก่อนทำ Client Graphics!
4. **Phase 3 — Renderpearl Graphics Core & 32 Core Shaders → SPIR-V (7–10 วัน — งานหลักด้านกราฟิก):**
   - แปลงทั้ง **32 Shaders** (ลบ 32 `.json` → `ZoltraakRenderPipelines` + `BindGroupLayout` + `RenderSetup`; แปลง 64 `.vsh`/`.fsh` สู่ Shaderc + แก้ 11 Vulkan NDC hazards ด้วย `RENDERPEARL_DEPTH_IS_ZERO_TO_ONE`) จนผ่าน Dual-Macro `glslc` SPIR-V Gate 100%
   - เขียนใหม่ 4 ไฟล์ที่มี Raw OpenGL (`GargantuaPostProcessor`, `ExplosionPostProcessor`, `ZoltraakImpactPostProcessor`, `ZoltraakRenderPass`) บน Renderpearl + `IShaderPackBridge` (`VanillaRenderpearlBridge` + `IrisRenderpearlBridge` 1.12.5)
5. **Phase 4 — Client Modernization (17 Renderers, Qual Keyframe, GUI/HUD, 23 Client Items, SDL) (5–7 วัน):**
   - ย้าย 6 Pre-Split `RenderState` Renderers และแยก State ให้ 11 Legacy Renderers (รวม `QualBossRenderer` บน Built-in Keyframe Engine)
   - ย้าย `PlayerModelPoseMixin` (`AvatarRenderState`), `CameraMixin` (`Camera#setRotation(yaw, pitch, roll)`), และ `NeoForgeClientRenderHooks`
   - สร้าง 23 Client Item Definitions (`assets/zoltraak_cinematic/items/*.json`) + `SelectItemModelProperty` สำหรับ 12 Animated Scrolls
   - ย้าย `ZoltraakConfigScreen`, `ZoltraakHudRenderer` (Qual + Unified Spiegel + Convergent Crosshair + Standalone Mana/Cast/Recast HUD), `ZoltraakTooltipRenderer` (5 ธีม), `ArcaneGrimoireScreen` สู่ `GuiGraphicsExtractor` + SDL `KeyMapping.Category` + Sodium `0.9.4`
6. **Phase 5 — Multi-Backend & Live QA Verification (4–5 วัน):**
   - ทดสอบเปิดเกมจริงพร้อม **Khronos Vulkan Validation Layers** (`vkconfig`): ยืนยัน 0 validation errors/warnings, 0 VRAM leaks เมื่อ resize หน้าจอ / สลับมิติ / รีโหลด ResourcePack
   - เปรียบเทียบภาพ 1:1 ระหว่าง **`Prefer Vulkan`**, **`Prefer OpenGL`**, และ **`Iris 1.12.5 (Vulkan Shaderpack)`** (ตรวจ Pyroclast จากภายในเมฆ, Depth occlusion ของ Gargantua & Explosion firelight, Spiegel SDF v3 ทั้ง 5 สถานะ, Convergent Charge Circle, และ 360° Geodesic Dome)
   - รัน Dedicated Server 26.4 Live QA (`14+` Cases + 200-tick MSPT stress test) และ `BytecodeLinkVerifierV4` (ยืนยัน 0 OpenGL leaks + 0 server dist leaks + 0 required third-party deps)

---

## 12. เช็กลิสต์พร้อมลงมือ Phase 0 ในโฟลเดอร์ `Zoltraak Cinematic Edition 26.4 Vulkan`

สภาพแวดล้อมบนเครื่องผ่านการตรวจสอบครบทุกชิ้นแล้ว — งานแรกทันทีที่เริ่ม Phase 0 คือ:

1. **Populate `libs_26_4/` จาก `F:\CurseForge\Install\libraries\`:**
   - `minecraft-client-patched-26.4.0.34-beta.jar` + `neoforge-26.4.0.34-beta-universal.jar` + dependency runtime ตาม manifest ของ `26.4.0.34-beta` (`joml`, `datafixerupper`, `brigadier`, `guava`, `netty`, `lwjgl-vulkan/sdl/shaderc`, `sponge-mixin`, `loader`, `bus`, `annotations`)
   - `tools_v4/asm/`: `asm-9.11.jar`, `asm-tree-9.11.jar`, `asm-analysis-9.11.jar`
   - `libs_26_4/optional/` (Compile-Only Soft-Depend): `iris-neoforge-1.12.5-mc26.4.1.jar` และ inner jarjar ของ `sodium-neoforge-0.9.4-mc26.4.jar` (`net.caffeinemc.sodium-neoforge-0.9.4+mc26.4-mod.jar`)
2. **ปิดรายการ `javap` Audit ชุดที่ 2 (6 สัญญาที่เหลือ):**
   - Push Constant GLSL declaration syntax ที่ `GlslCompiler` / `PipelineValidator` คาดหวัง
   - `AttachmentType` & `DataComponentType` registration / `StreamCodec` signatures บน NeoForge 26.4
   - `BlockEntity` serialization (`ValueInput` / `ValueOutput`) บน MC 26.4
   - `SelectItemModelProperty` & `RegisterSelectItemModelPropertyEvent` (หรือ codec registration บน NeoForge 26.4)
   - `RegisterHudLayersEvent` & `GuiGraphicsExtractor` blit/text/scissor methods
   - `CustomPacketPayload` / `RegisterPayloadHandlersEvent` บน NeoForge 26.4
