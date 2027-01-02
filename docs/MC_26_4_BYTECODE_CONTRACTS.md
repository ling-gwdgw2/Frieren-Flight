<!-- Copyright (c) 2026 Aling7788565. All Rights Reserved. -->
# Minecraft 26.4 / NeoForge 26.4 Verified Bytecode Contracts

**Target Runtime:** Minecraft Java Edition `26.4` ("Deep Freeze", Unobfuscated) + NeoForge `26.4.0.34-beta` + JDK 25 (`25.0.5.1-LTS`, classfile major `69`)  
**Audited JARs (`libs_26_4/` & `libs_26_4/optional/`):**
- `minecraft-client-patched-26.4.0.34-beta.jar`
- `neoforge-26.4.0.34-beta-universal.jar`
- `iris-neoforge-1.12.5-mc26.4.1.jar` *(optional compile-only)*
- `net.caffeinemc.sodium-neoforge-0.9.4+mc26.4-mod.jar` *(optional compile-only, extracted inner jarjar)*

> Every signature below was verified directly via JDK 25 `javap -p` / `javap -c` against the synced JARs in `libs_26_4/` and `libs_26_4/optional/`. Do **not** guess API names; consult this reference before writing v4.0 code.

---

## Quick Pitfall Index (Critical 1.21.1 → 26.4 Traps Found via `javap`)

| Area | Verified 26.4 Reality |
| :--- | :--- |
| **`Identifier`** | `net.minecraft.resources.Identifier.fromNamespaceAndPath(ns, path)` / `parse(str)` / `withDefaultNamespace(path)` — `ResourceLocation` is removed. |
| **`FrameGraphSetupEvent`** | Method is spelled **`getFrameGrapBuilder()`** (missing `h` in `26.4.0.34-beta`). |
| **`RenderPass#draw`** | Takes **4 args**: `draw(int vertexCount, int instanceCount, int firstVertex, int firstInstance)` (e.g. `draw(3, 1, 0, 0)` for fullscreen triangle). |
| **`RenderPipeline` package** | Lives in **`com.mojang.blaze3d.pipeline.RenderPipeline`** (not `com.mojang.renderpearl`). |
| **`RenderSetup` / OIT** | No `OitPipelineSet` class; uses `RenderSetup.builder(Function<OitStage, RenderPipeline>)` or `RenderSetup.nonOitBuilder(RenderPipeline)`. |
| **`GuiGraphicsExtractor`** | Uses **`net.minecraft.client.gui.GuiPipeline`** (not `RenderPipeline` directly) and `text(...)` / `centeredText(...)` (not `drawString`). |
| **`SelectItemModelProperty`** | No `RegisterSelectItemModelPropertyEvent`; registered in Client Registry **`ClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE`** (`BuiltInClientRegistries`) via `DeferredRegister.create(ClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE, modId)` or `RegisterEvent`. |
| **`AttachmentType`** | `Builder#serialize(...)` takes **`MapCodec<T>`** (not `Codec<T>`), or use `AttachmentType.serializable(Supplier<T extends ValueIOSerializable>)`. |
| **`BlockEntity` save/load** | `loadAdditional(ValueInput)` / `saveAdditional(ValueOutput)`, and `getUpdateTag(HolderGetter.Provider)` (not `HolderLookup.Provider`). |
| **`StructurePlacement`** | `StructurePlacement` is now an **interface**; `RandomSpreadStructurePlacement` extends **`AbstractSpreadingStructurePlacement`**, which owns `FrequencyReductionMethod` and `ExclusionZone`; registry key `Registries.STRUCTURE_PLACEMENT` stores `MapCodec<? extends StructurePlacement>` directly. |
| **Client Payload Split** | `PayloadRegistrar` provides 2-arg `playToClient(Type, StreamCodec)` paired with client-only `RegisterClientPayloadHandlersEvent#register(Type, IPayloadHandler)` to prevent dedicated-server dist leaks. |
| **`PlayerModel` & Pose** | Moved to `net.minecraft.client.model.player.PlayerModel#setupAnim(AvatarRenderState)`; attach custom data via `RegisterRenderStateModifiersEvent#registerAvatarEntityModifier(...)` + `BaseRenderState#setRenderData(ContextKey<T>, T)`. |

---

## Part I — Renderpearl Core Contracts (`com.mojang.renderpearl`)

### 1. `GpuDevice` & `FrontendGpuDevice`
- `com.mojang.renderpearl.api.device.GpuDevice` (implemented by `com.mojang.renderpearl.frontend.FrontendGpuDevice`)

```java
public interface com.mojang.renderpearl.api.device.GpuDevice {
    GpuSurface createSurface(long windowHandle, BooleanSupplier closed, boolean vsync);
    CommandEncoder createCommandEncoder();
    GpuSampler createSampler(AddressMode addressU, AddressMode addressV,
                             FilterMode minFilter, FilterMode magFilter,
                             int maxAnisotropy, OptionalDouble maxLod);
    GpuTexture createTexture(Supplier<String> label, int usage, GpuFormat format,
                             int width, int height, int depthOrLayers, int mipLevels);
    GpuTexture createTexture(String label, int usage, GpuFormat format,
                             int width, int height, int depthOrLayers, int mipLevels);
    GpuTextureView createTextureView(GpuTexture texture);
    GpuTextureView createTextureView(GpuTexture texture, int baseMipLevel, int mipLevels);
    GpuBuffer createBuffer(Supplier<String> label, int usage, long size);
    GpuBuffer createBuffer(Supplier<String> label, int usage, ByteBuffer initialData);
    List<String> getLastDebugMessages();
    boolean isDebuggingEnabled();
    SpvModule createSpvModule(String name, ByteBuffer spv, ShaderType type, String entryPoint)
        throws ShaderCompileException;
    CompiledRenderPipeline.Pending compilePipeline(CompiledRenderPipeline.CreateInfo createInfo);
    void close();
    GpuQueryPool createTimestampQueryPool(int count);
    DeviceInfo getDeviceInfo();
}
```
- **Per-Mip Bloom Note:** `createTextureView(texture, baseMipLevel, 1)` creates a single-mip `GpuTextureView` over a multi-mip `GpuFormat.RGBA16_FLOAT` texture — replaces 12 separate OpenGL FBOs in `GargantuaPostProcessor`.
- **`DeviceInfo`** (`com.mojang.renderpearl.api.device.DeviceInfo` record): exposes `boolean isZZeroToOne()`, `String backendName()`, `DeviceLimits limits()`, `DeviceFeatures features()`, `HintsAndWorkarounds hintsAndWorkarounds()`.

---

### 2. `CommandEncoder`
- `com.mojang.renderpearl.api.commands.CommandEncoder`

```java
public interface com.mojang.renderpearl.api.commands.CommandEncoder {
    void submit();
    TransientMemory transientMemory();
    // Convenience RenderPass factory defaults:
    default RenderPass createRenderPass(Supplier<String> label, RenderPassLayout layout,
                                        GpuTextureView color, Optional<Vector4fc> clearColor);
    default RenderPass createRenderPass(Supplier<String> label, RenderPassLayout layout,
                                        GpuTextureView color, Optional<Vector4fc> clearColor,
                                        GpuTextureView depth, OptionalDouble clearDepth);
    default RenderPass createRenderPass(Supplier<String> label, RenderPassLayout layout,
                                        GpuTextureView color, Optional<Vector4fc> clearColor,
                                        GpuTextureView depth, OptionalDouble clearDepth,
                                        RenderPass.RenderArea area);
    default RenderPass createRenderPass(Supplier<String> label, RenderPassLayout layout,
                                        GpuTextureView primary, GpuTextureView... attachments);
    RenderPass createRenderPass(RenderPassDescriptor descriptor);

    void clearColorTexture(GpuTexture texture, Vector4fc color);
    void clearColorAndDepthTextures(GpuTexture color, Vector4fc clearColor, GpuTexture depth, double clearDepth);
    void clearDepthTexture(GpuTexture depth, double clearDepth);
    void clearStencilTexture(GpuTexture stencil, byte clearStencil);

    void writeToBuffer(GpuBufferSlice slice, ByteBuffer data);
    void copyToBuffer(GpuBufferSlice src, GpuBufferSlice dst);
    void writeToTexture(GpuTexture dst, ByteBuffer data, int mipLevel, int x, int y, int width, int height, int rowStride);
    void copyBufferToTexture(GpuBufferSlice src, int srcRowLength, int srcImageHeight, int srcOffsetX, int srcOffsetY,
                             GpuTexture dst, int mipLevel, int dstX, int dstY, int width, int height, int depthOrLayer);
    void copyTextureToBuffer(GpuTexture src, GpuBuffer dst, long dstOffset, int mipLevel);
    void copyTextureToBuffer(GpuTexture src, GpuBuffer dst, long dstOffset, int mipLevel, int x, int y, int width, int height);
    void copyTextureToTexture(GpuTexture src, GpuTexture dst, int mipLevel,
                              int srcX, int srcY, int dstX, int dstY, int width, int height);
    GpuFence createFence();
    void writeTimestamp(GpuQueryPool pool, int queryIndex);
}
```

---

### 3. `RenderPass` & `RenderPassDescriptor`
- `com.mojang.renderpearl.api.commands.RenderPass extends com.mojang.renderpearl.util.UncheckedAutoCloseable`

```java
public interface com.mojang.renderpearl.api.commands.RenderPass extends UncheckedAutoCloseable {
    int INDIRECT_DRAW_SIZE;
    int INDIRECT_INDEXED_DRAW_SIZE;

    RenderPassLayout layout();
    RenderPassLayout.Subpass activeSubpass();
    void nextSubpass();
    void pushDebugGroup(Supplier<String> label);
    void popDebugGroup();
    void writeTimestamp(GpuQueryPool pool, int queryIndex);

    void setPipeline(CompiledRenderPipeline pipeline);
    void setUniform(String name, GpuTextureView view);
    void setUniform(String name, GpuTextureView view, GpuSampler sampler);
    void setUniform(String name, GpuBuffer buffer);
    void setUniform(String name, GpuBufferSlice slice);
    void pushConstants(ByteBuffer data);

    void setViewport(int x, int y, int width, int height);
    void enableScissor(int x, int y, int width, int height);
    void disableScissor();

    void setVertexBuffer(int slot, GpuBufferSlice buffer);
    void setIndexBuffer(GpuBuffer buffer, IndexType indexType);

    void drawIndexed(int firstIndex, int indexCount, int baseVertex, int instanceCount, int firstInstance);
    void multiDrawIndexed(IntBuffer counts, int baseVertex, int instanceCount, int firstInstance);
    void multiDrawIndexed(PointerBuffer offsets, IntBuffer counts, IntBuffer baseVertices, int drawCount);
    void drawIndexedIndirect(GpuBufferSlice buffer, int drawCount);
    <T> void drawMultipleIndexed(Collection<RenderPass.Draw<T>> draws, Collection<String> dynamicUniforms, T context);

    // 4-arg non-indexed draw (fullscreen triangle: draw(3, 1, 0, 0)):
    void draw(int vertexCount, int instanceCount, int firstVertex, int firstInstance);
    void multiDraw(IntBuffer firsts, int count, int instanceCount, int firstInstance);
    void multiDraw(IntBuffer firsts, IntBuffer counts, int drawCount);
    void drawIndirect(GpuBufferSlice buffer, int drawCount);
}
```
- **Nested types:**
  - `RenderPass.UniformUploader`: `void setUniform(String, GpuBufferSlice)`, `void pushConstants(ByteBuffer)`
  - `RenderPass.Draw<T>(int firstIndex, int indexCount, int baseVertex, BiConsumer<T, RenderPass.UniformUploader> uniformUploaderConsumer)`
  - `RenderPass.RenderArea(int x, int y, int width, int height)` (+ `(GpuTextureView)` ctor)
- **`RenderPassDescriptor`** (`com.mojang.renderpearl.api.commands.RenderPassDescriptor` record):
  - `static RenderPassDescriptor.Builder builder(RenderPassLayout)` / `builder(Supplier<String>, RenderPassLayout)`
  - `Builder#withAttachment(GpuTextureView)` / `withAttachment(GpuTextureView, Vector4fc)` / `withAttachment(GpuTextureView, float)` / `withAttachmentDontLoad(GpuTextureView)` / `withAttachmentDontStore(GpuTextureView, ...)` / `build()` / `build(RenderPass.RenderArea)`
- **Verified `pushConstants(ByteBuffer)` runtime preconditions (`FrontendRenderPass` & `VulkanRenderPass`):**
  1. `setPipeline(...)` **must** be called before `pushConstants(ByteBuffer)` (otherwise throws `IllegalStateException("Must bind pipeline before pushing constants")`).
  2. `data.remaining() >= boundPipeline.pushConstantSize()` (otherwise throws `IllegalArgumentException("Not enough values for push constant range")`).
  3. On Vulkan (`VulkanRenderPass`), calls `VK12.vkCmdPushConstants(cmdBuf, pipelineLayout, VK_SHADER_STAGE_ALL /* 0x7FFFFFFF */, 0, data)` — single range starting at byte offset `0`, shared by both vertex & fragment stages. Always supply a direct native-order `ByteBuffer` (e.g. from `Std140Builder.onStack(stack, size)`).

---

### 4. `GpuFormat`
- `com.mojang.renderpearl.api.GpuFormat` (enum)

Key formats for Zoltraak v4.0:
- **HDR / Float Color:** `R16_FLOAT`, `RG16_FLOAT`, `RGB16_FLOAT`, **`RGBA16_FLOAT`**, `R32_FLOAT`, `RG32_FLOAT`, `RGB32_FLOAT`, `RGBA32_FLOAT`, `RG11B10_FLOAT`
- **LDR UNORM Color:** `R8_UNORM`, `RG8_UNORM`, `RGB8_UNORM`, **`RGBA8_UNORM`**, `RGBA16_UNORM`, `RGB10A2_UNORM` (plus `*_SNORM`, `*_UINT`, `*_SINT` variants)
- **Depth / Stencil:** `D32_FLOAT`, **`D32_FLOAT_S8_UINT`**, **`D24_UNORM_S8_UINT`**, `D16_UNORM`, `S8_UINT`
- **Methods:** `int blockSize()`, `int byteAlignment()`, `GpuFormat.ComponentType componentType()`, `int componentCount()`, `boolean hasColorAspect()`, `boolean hasDepthAspect()`, `boolean hasStencilAspect()`

---

### 5. `BindGroupLayout` & `UniformType`
- `com.mojang.renderpearl.api.pipeline.BindGroupLayout` (record) & `UniformType` (enum)

```java
public final class com.mojang.renderpearl.api.pipeline.BindGroupLayout extends Record {
    public static BindGroupLayout.Builder builder();
    public static List<BindGroupLayout.UniformDescription> flattenUniforms(List<BindGroupLayout> layouts);
    public static void ensureCompatible(List<BindGroupLayout> layouts);
    public List<BindGroupLayout.UniformDescription> uniforms();
}

public class BindGroupLayout$Builder {
    public BindGroupLayout.Builder withUniform(String name, UniformType type);
    public BindGroupLayout.Builder withUniform(String name, UniformType type, GpuFormat format);
    public BindGroupLayout build();
}

public enum com.mojang.renderpearl.api.pipeline.UniformType {
    COMBINED_IMAGE_SAMPLER,
    UNIFORM_BUFFER,
    TEXEL_BUFFER,
    INPUT_ATTACHMENT
}
```
- Note: `BindGroupLayout.ensureCompatible(...)` rejects duplicate uniform/sampler names across layouts attached to the same `RenderPipeline`.

---

### 6. `RenderPassLayout`
- `com.mojang.renderpearl.api.pipeline.RenderPassLayout`

```java
public class com.mojang.renderpearl.api.pipeline.RenderPassLayout {
    public static final int MAXIMUM_ATTACHMENTS;
    public static final int MAXIMUM_SUBPASSES;
    public static final int MAX_COLOR_ATTACHMENTS;
    public static final int MAX_INPUT_ATTACHMENTS;
    public static final int ATTACHMENT_UNUSED;

    public static RenderPassLayout.Builder builder(String name);
    public static RenderPassLayout simple(String name, GpuFormat colorFormat, int colorCount);
    public static RenderPassLayout simple(String name, GpuFormat colorFormat, int colorCount, GpuFormat depthFormat);
    public static RenderPassLayout simple(String name, GpuFormat first, GpuFormat... rest);

    public String name();
    public List<GpuFormat> attachmentFormats();
    public List<RenderPassLayout.Subpass> subpasses();
    public RenderPassLayout.Subpass subpass(int index);
}
```
- `RenderPassLayout.Builder`: `withAttachment(GpuFormat)`, `withAttachments(GpuFormat, int)`, `withSubpass(String)`, `build()`.
- `RenderPassLayout.Builder.Subpass`: `withInputAttachment(Attachment[, int])`, `withColorAttachment(Attachment[, int])`, `withDepthAttachment(Attachment)`.

---

### 7. `GpuSampler`, `GpuTexture`, `GpuTextureView`, `GpuBuffer`, `GpuBufferSlice`, `TransientMemory`
- **`GpuSampler`** (`com.mojang.renderpearl.api.textures.GpuSampler extends UncheckedAutoCloseable`):
  - `AddressMode` enum: `REPEAT`, `CLAMP_TO_EDGE`
  - `FilterMode` enum: `NEAREST`, `LINEAR`
  - Methods: `getAddressModeU()`, `getAddressModeV()`, `getMinFilter()`, `getMagFilter()`, `getMaxAnisotropy()`, `OptionalDouble getMaxLod()`, `boolean isClosed()`
  - Depth sampling replaces `GL14.GL_TEXTURE_COMPARE_MODE = GL_NONE`: `gpuDevice.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty())`.
- **`GpuTexture`** (`com.mojang.renderpearl.api.textures.GpuTexture extends UncheckedAutoCloseable`):
  - Usage bitflags: `USAGE_COPY_DST`, `USAGE_COPY_SRC`, `USAGE_TEXTURE_BINDING`, `USAGE_RENDER_ATTACHMENT`, `USAGE_CUBEMAP_COMPATIBLE`
  - Methods: `getWidth(int mip)`, `getHeight(int mip)`, `getDepthOrLayers()`, `getMipLevels()`, `GpuFormat getFormat()`, `int usage()`, `String getLabel()`, `boolean isClosed()`
- **`GpuTextureView`** (`com.mojang.renderpearl.api.textures.GpuTextureView extends UncheckedAutoCloseable`):
  - Methods: `GpuTexture texture()`, `int baseMipLevel()`, `int mipLevels()`, `int getWidth(int mip)`, `int getHeight(int mip)`, `boolean isClosed()`
- **`GpuBuffer`** (`com.mojang.renderpearl.api.buffers.GpuBuffer extends UncheckedAutoCloseable`):
  - Usage bitflags: `USAGE_MAP_READ`, `USAGE_MAP_WRITE`, `USAGE_HINT_CLIENT_STORAGE`, `USAGE_COPY_DST`, `USAGE_COPY_SRC`, `USAGE_VERTEX`, `USAGE_INDEX`, `USAGE_UNIFORM`, `USAGE_UNIFORM_TEXEL_BUFFER`, `USAGE_INDIRECT_PARAMETERS`
  - Methods: `long size()`, `int usage()`, `boolean isClosed()`, `GpuBufferSlice slice()`, `GpuBufferSlice slice(long offset, long length)`, `GpuBufferSlice.MappedView map(boolean read, boolean write)`, `GpuBufferSlice.MappedView map(long offset, long length, boolean read, boolean write)`
- **`GpuBufferSlice`** (record `(GpuBuffer buffer, long offset, long length)`) & **`GpuBufferSlice.MappedView`** (record implementing `UncheckedAutoCloseable` with `ByteBuffer data()`, `void close()`).
- **`TransientMemory`** (`com.mojang.renderpearl.api.buffers.TransientMemory`, obtained via `CommandEncoder#transientMemory()`):

```java
public interface com.mojang.renderpearl.api.buffers.TransientMemory {
    default ByteBuffer allocateCpu(long size, long alignment);
    ByteBuffer allocateCpu(long size, long alignment, long minSize, long maxSize);
    default GpuBufferSlice.MappedView allocateStaging(long size, long alignment, int usage);
    GpuBufferSlice.MappedView allocateStaging(long size, long alignment, int usage, long minSize, long maxSize);
    default GpuBufferSlice allocateGpu(long size, long alignment, int usage);
    GpuBufferSlice allocateGpu(long size, long alignment, int usage, long minSize, long maxSize);
    default GpuBufferSlice.MappedView allocateGpuMapped(long size, long alignment, int usage);
    GpuBufferSlice.MappedView allocateGpuMapped(long size, long alignment, int usage, long minSize, long maxSize);
    default GpuBufferSlice uploadStaging(ByteBuffer data, long alignment, int usage);
    default GpuBufferSlice uploadStaging(List<ByteBuffer> data, long alignment, int usage);
    default GpuBufferSlice uploadGpu(ByteBuffer data, long alignment, int usage);
    default GpuBufferSlice uploadGpu(List<ByteBuffer> data, long alignment, int usage);
    List<GpuBufferSlice> multiUploadStaging(List<ByteBuffer> data, long alignment, int usage);
    List<GpuBufferSlice> multiUploadGpu(List<ByteBuffer> data, long alignment, int usage);
}
```

---

## Part II — Blaze3D & MC 26.4 Rendering Contracts

### 8. `RenderPipeline` & `RenderPipelines`
- **`RenderPipeline`** (`com.mojang.blaze3d.pipeline.RenderPipeline`):
  - Factories: `RenderPipeline.builder(RenderPipeline.Snippet...)`, `fromSnippets(Identifier, Snippet...)`, `toBuilder()`
  - Getters: `getLocation()`, `getShaders()`, `getShaderDefines()`, `getBindGroupLayouts()`, `getColorTargetStates()`, `getDepthStencilState()`, `getPolygonMode()`, `isCull()`, `getVertexFormatBindings()`, `getVertexFormatBinding(int)`, `getPrimitiveTopology()`, `wantsDepthTexture()`, **`int pushConstantSize()`**
- **`RenderPipeline.Builder`**:

```java
public class com.mojang.blaze3d.pipeline.RenderPipeline$Builder {
    public Builder withLocation(String / Identifier);
    public Builder withVertexShader(String / Identifier);
    public Builder withFragmentShader(String / Identifier);
    public Builder withShaderDefine(String flag);
    public Builder withShaderDefine(String key, int value);
    public Builder withShaderDefine(String key, float value);
    public Builder withBindGroupLayout(BindGroupLayout layout);
    public Builder withPolygonMode(PolygonMode mode);
    public Builder withCull(boolean cull);
    public Builder withColorTargetState(ColorTargetState state);
    public Builder withColorTargetState(int index, ColorTargetState state);
    public Builder withColorTargetStates(int start, int count, Supplier<ColorTargetState> supplier);
    public Builder withUnusedColorTargetState(int index);
    public Builder withDepthStencilState(DepthStencilState state);
    public Builder withDepthStencilState(Optional<DepthStencilState> state);
    public Builder withVertexBinding(int slot, VertexFormat format);
    public Builder withPrimitiveTopology(PrimitiveTopology topology);
    public Builder withPushConstantSize(int sizeBytes); // MUST be <= 128
    public Builder withSnippet(RenderPipeline.Snippet snippet);
    public RenderPipeline.Snippet buildSnippet();
    public RenderPipeline build();
}
```
- **Supporting immutable records (`com.mojang.renderpearl.api.pipeline`):**
  - `ColorTargetState(BlendFunction)` / `ColorTargetState(Optional<BlendFunction>, int writeMask)` (`ColorTargetState.DEFAULT`, `WRITE_RED/GREEN/BLUE/ALPHA/COLOR/ALL/NONE`)
  - `BlendFunction`: constants `LIGHTNING`, `GLINT`, `OVERLAY`, `TRANSLUCENT`, `TRANSLUCENT_PREMULTIPLIED_ALPHA`, `ADDITIVE`, `ENTITY_OUTLINE_BLIT`, `INVERT`, `MAX`
  - `DepthStencilState(CompareOp depthTest, boolean writeDepth[, float biasScale, float biasConst][, StencilTest])` (`DepthStencilState.DEFAULT`)
- **`RenderPipelines`** (`net.minecraft.client.renderer.pipeline.RenderPipelines`):
  - Snippets: `GLOBALS_SNIPPET`, `MATRICES_FOG_SNIPPET`, `OIT_SNIPPET`, `OIT_DEPTH_BOUNDS_SNIPPET`, `OIT_TRANSMITTANCE_SNIPPET`, `OIT_ACCUMULATE_SNIPPET`, `GLINT_SNIPPET`, `IMPROVED_FOG_SNIPPET`, `CLOUDS_IN_FOG_SNIPPET`, `OUTLINE_SNIPPET`
  - Dynamic pipeline helpers:
    ```java
    public static <P> RenderPipeline dynamicPipeline(P params, Identifier id, Function<P, RenderPipeline> factory);
    public static <P> RenderPipeline dynamicPipeline(P params, String name, Function<P, RenderPipeline> factory);
    public static RenderPipeline finishDynamicPipeline(RenderPipeline.Builder builder, Identifier id,
        boolean translucent, OitStage stage, Consumer<RenderPipeline.Builder> customizer);
    ```
    *(Additional overloads accept separate `Consumer<Builder>` callbacks per OIT stage and an optional suffix string.)*

---

### 9. `RenderSetup`, `OitStage`, & `RenderType`
- **`OitStage`** (`net.minecraft.client.renderer.oit.OitStage` enum): `DEPTH_BOUNDS`, `TRANSMITTANCE`, `ACCUMULATE` — each exposes `RenderPassLayout.Subpass subpass()`.
- **`RenderSetup`** (`net.minecraft.client.renderer.rendertype.RenderSetup`):
  - `static RenderSetupBuilder builder(Function<OitStage, RenderPipeline> pipelineProvider)`
  - `static RenderSetupBuilder nonOitBuilder(RenderPipeline pipeline)`
- **`RenderSetup.RenderSetupBuilder`**:
  - `withTexture(String uniformName, Identifier textureId[, Supplier<GpuSampler> sampler])`
  - `useLightmap()`, `useOverlay()`, `affectsCrumbling()`, `sortOnUpload()`, `withForcedSolidModelPhase()`
  - `setLayeringTransform(LayeringTransform)`, `setTextureTransform(TextureTransform)`
  - `setOutline(RenderSetup.OutlineProperty[, String textureName])` (`OutlineProperty`: `NONE`, `IS_OUTLINE`, `AFFECTS_OUTLINE`)
  - `RenderSetup createRenderSetup()`
- **`RenderType`** (`net.minecraft.client.renderer.rendertype.RenderType`):
  - `public static RenderType create(String name, RenderSetup setup)`

---

### 10. `RenderTarget`, `TextureTarget`, `MappableRingBuffer`, & `Std140Builder`
- **`RenderTarget`** (`com.mojang.blaze3d.pipeline.RenderTarget`):
  - `public RenderTarget(String label, GpuFormat colorFormat, GpuFormat depthFormat)` *(pass `null` for depthFormat if depth is unused)*
  - `void resize(int w, int h)`, `void createBuffers(int w, int h)`, `void destroyBuffers()`
  - `void copyColorFrom(RenderTarget src)`, `void copyDepthFrom(RenderTarget src)`
  - `void blitAndBlendToTexture(GpuTextureView target)`
  - `GpuTexture getColorTexture()`, `GpuTextureView getColorTextureView()`, `GpuTexture getDepthTexture()`, `GpuTextureView getDepthTextureView()`, `boolean hasDepth()`
- **`TextureTarget`** (`com.mojang.blaze3d.pipeline.TextureTarget extends RenderTarget`):
  - `public TextureTarget(String label, int width, int height, GpuFormat colorFormat, GpuFormat depthFormat)`
- **`MappableRingBuffer`** (`net.minecraft.client.renderer.MappableRingBuffer implements AutoCloseable`):
  - `public MappableRingBuffer(Supplier<String> label, int usage, int sizeBytes)` *(triple-buffered ring internally)*
  - `int size()`, `GpuBuffer currentBuffer()`, `void rotate()`, `void close()`
- **`Std140Builder`** (`com.mojang.blaze3d.buffers.Std140Builder`):
  - `static Std140Builder intoBuffer(ByteBuffer)` / `static Std140Builder onStack(MemoryStack, int capacityBytes)`
  - `ByteBuffer get()`, `align(int)`, `putFloat(float)`, `putInt(int)`, `putVec2(...)`, `putIVec2(...)`, `putVec3(...)`, `putIVec3(...)`, `putVec4(...)`, `putIVec4(...)`, `putMat4f(Matrix4fc)`

---

### 11. `GlslCompiler`, `PipelineValidator`, `GlPipelineRecompiler`, & Exact GLSL Rules
- **`GlslCompiler`** (`com.mojang.blaze3d.pipeline.GlslCompiler implements UncheckedAutoCloseable`):
  - `public ByteBuffer compileToSpv(String name, String source, ShaderType type, ShaderDefines defines, ShaderSource includeSource, DeviceInfo deviceInfo) throws ShaderCompileException`
  - **Exact Shaderc options verified from `createBaseShaderOptions(DeviceInfo)` bytecode:**
    - `shaderc_compile_options_set_target_env(opts, shaderc_target_env_vulkan /* 0 */, 0x402000 /* Vulkan 1.2 */)`
    - `shaderc_compile_options_set_auto_bind_uniforms(opts, true)` *(Shaderc auto-assigns bindings; omit explicit `binding = N`)*
    - `shaderc_compile_options_set_preserve_bindings(opts, false)`
    - `shaderc_compile_options_set_generate_debug_info(opts)` + `optimization_level = 0`
  - **Automatic Preprocessor Macros injected by `GlslCompiler`:**
    1. `RENDERPEARL_DEPTH_IS_ZERO_TO_ONE` — defined when `deviceInfo.isZZeroToOne()` is `true` (**Vulkan backend**, depth `[0, 1]`; **not** defined on OpenGL fallback `[-1, 1]`).
    2. `RENDERPEARL_EXPLICIT_DEPTH_INVARIANCE` — defined when `deviceInfo.hintsAndWorkarounds().isExplicitDepthRequired()`.
    3. `RENDERPEARL_INSTANCE_INDEX_INCLUDES_BASE_INSTANCE` — defined when `deviceInfo.features().shaderDrawParameters()`.
- **`PipelineValidator`** (`com.mojang.renderpearl.frontend.shaders.PipelineValidator`):
  - `public static void validateSPIRV(String name, ByteBuffer spv, ShaderType type) throws ShaderCompileException`
  - `public static void validatePipelineCreateInfo(DeviceInfo info, CompiledRenderPipeline.CreateInfo createInfo) throws ShaderCompileException`
  - **Hard validation rules verified from bytecode:**
    - `createInfo.pushConstantsSize() <= 128` (`"Maximum push constant size is 128 bytes"`).
    - Each shader stage may define **at most one** `push_constant` block (`"Shader may define at most one push_constant block"`).
    - SPIRV-Cross reflected `spvc_compiler_get_declared_struct_size` of each shader's push constant block must be `<= createInfo.pushConstantsSize()` (`"Shader push constant size exceeds pipeline declared size"`).
    - Descriptor sets other than `0` are forbidden (`"Descriptor sets other than 0 not supported"`).
    - Every vertex input, vertex→fragment varying, and fragment output must carry explicit `layout(location = N)` (no `component` decoration), with matching base type, vector length, and `flat` interpolation qualifier between vertex outputs and fragment inputs.
    - All color targets in a pipeline must share identical blend functions (`"Blend functions must currently be the same for all color targets"`).
- **`GlPipelineRecompiler`** (`com.mojang.renderpearl.backend.opengl.GlPipelineRecompiler`):
  - Recompiles validated SPIR-V back to OpenGL GLSL via SPIRV-Cross (`UNIFORM_FORMAT_STRING = "_uniform_%02d_%02d"`, `PUSH_CONSTANT_BLOCK_NAME = "_push_constants"`, instance `"_push_constants_instance"`).
- **Verified GLSL Syntax (confirmed against vanilla `screentriangle.vsh`, `oit_common.glsl`, `dynamictransforms.glsl`, and `glslc --target-env=vulkan1.2 -fauto-bind-uniforms`):**

```glsl
#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:globals.glsl>

// Verified Push Constant block syntax (both anonymous and named instance compile cleanly under
// Shaderc Vulkan 1.2 + pass PipelineValidator + recompile to _push_constants on OpenGL):
layout(push_constant) uniform PushConstants {
    vec4 uBeamParams;   // 16-byte aligned; total struct size <= 128 bytes
    vec4 uColorParams;
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 0) out vec2 texCoord;
```
- **Verified Fullscreen Triangle (`assets/minecraft/shaders/core/screentriangle.vsh` & `include/fullscreen_triangle.glsl`):**
  ```glsl
  vec2 position = fullscreen_triangle_position(); // vec2((gl_VertexIndex << 1) & 2, gl_VertexIndex & 2) * 2.0 - 1.0
  #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
  float z = 0.0;
  #else
  float z = -1.0;
  #endif
  gl_Position = vec4(position, z, 1.0);
  texCoord = position * 0.5 + 0.5;
  ```
- **Verified Depth Reconstruction (`assets/minecraft/shaders/include/oit_common.glsl`):**
  ```glsl
  #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
      float clipZ = deviceDepth;
  #else
      float clipZ = deviceDepth * 2.0 - 1.0;
  #endif
  ```

---

## Part III — Entity, BlockEntity, Level, HUD, Item & Input Contracts

### 12. `EntityRenderer`, `BlockEntityRenderer`, `SubmitNodeCollector`, & `BaseRenderState`
- **`EntityRenderer<T extends Entity, S extends EntityRenderState>`** (`net.minecraft.client.renderer.entity.EntityRenderer`):
  - `public abstract S createRenderState()`
  - `public void extractRenderState(T entity, S state, float partialTick)`
  - `public void submit(S state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState)`
  - `public boolean shouldRender(T entity, Frustum frustum, double camX, double camY, double camZ, float partialTick)`
  - `protected AABB getBoundingBoxForCulling(T entity, float partialTick)`
  - `public Vec3 getRenderOffset(S state)`
- **`EntityRenderState extends BaseRenderState`** (`net.minecraft.client.renderer.entity.state.EntityRenderState`):
  - Fields: `entityType`, `x`, `y`, `z`, `ageInTicks`, `boundingBoxWidth`, `boundingBoxHeight`, `eyeHeight`, `distanceToCameraSq`, `isInvisible`, `isDiscrete`, `displayFireAnimation`, `lightCoords`, `outlineColor`, `passengerOffset`, `nameTag`, `scoreText`, `nameTagAttachment`, `leashStates`, `shadowRadius`, `shadowPieces`, `partialTick`.
  - Inherited from **`BaseRenderState`** (`net.neoforged.neoforge.client.renderstate.BaseRenderState`):
    - `<T> T getRenderData(ContextKey<T> key)`
    - `<T> void setRenderData(ContextKey<T> key, T value)`
    - `void overrideModelPartVisibility(String partName, boolean visible)`
- **`BlockEntityRenderer<T extends BlockEntity, S extends BlockEntityRenderState>`** (`net.minecraft.client.renderer.blockentity.BlockEntityRenderer`):
  - `S createRenderState()`
  - `default void extractRenderState(T blockEntity, S state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay breakProgress)`
  - `void submit(S state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState)`
  - `default boolean shouldRenderOffScreen()`, `default int getViewDistance()`, `default boolean shouldRender(T blockEntity, Vec3 cameraPos)`
- **`BlockEntityRenderState`** (`net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState`):
  - Fields: `BlockPos blockPos`, `BlockEntityType<?> blockEntityType`, `int lightCoords`, `CrumblingOverlay breakProgress`
  - `public static void extractBase(BlockEntity, BlockEntityRenderState, CrumblingOverlay)`
- **`SubmitNodeCollector extends OrderedSubmitNodeCollector`** (`net.minecraft.client.renderer.SubmitNodeCollector`):
  - `OrderedSubmitNodeCollector order(int priority)`
  - Key methods inherited from `OrderedSubmitNodeCollector`:
    - `submitCustomGeometry(PoseStack, RenderType, SubmitNodeCollector.CustomGeometryRenderer)` where `CustomGeometryRenderer#render(PoseStack.Pose pose, VertexConsumer consumer)`
    - `submitModel(Model<? super S>, S state, PoseStack, RenderType, int light, int overlay, int tintColor[, UvMapping, int outlineColor])`
    - `submitModelPart(ModelPart, PoseStack, RenderType, int light, int overlay, UvMapping[, int tint[, int outline]])`
    - `submitNameTag(...)`, `submitText(...)`, `submitShadow(...)`, `submitItem(...)`, `submitBlockModel(...)`
- **Renderer Registration (NeoForge 26.4 Client Registries):**
  - `DependentDeferredRegister.createEntityRenderers(modId)` → `registerRenderer(DeferredHolder<EntityType<?>, ...>, EntityRendererProvider<E>)`
  - `DependentDeferredRegister.createBlockEntityRenderers(modId)` → `registerRenderer(DeferredHolder<BlockEntityType<?>, ...>, BlockEntityRendererProvider<B, S>)`

---

### 13. Level Rendering & Pipeline Registration Events (`net.neoforged.neoforge.client.event`)
- **`ExtractLevelRenderStateEvent`** (Game bus):
  - `LevelExtractor getLevelExtractor()`, `LevelRenderState getRenderState()` *(extends `BaseRenderState` — attach custom `ZoltraakLevelRenderState` via `setRenderData(ContextKey, value)`!)*, `OptionsRenderState getOptionsRenderState()`, `ClientLevel getLevel()`, `Camera getCamera()`, `Frustum getFrustum()`, `DeltaTracker getDeltaTracker()`.
- **`FrameGraphSetupEvent`** (Game bus):
  - **`public FrameGraphBuilder getFrameGrapBuilder()`** *(exact verified spelling in `26.4.0.34-beta` — missing `h`!)*
  - `LevelTargetBundle getTargetBundle()` *(fields: `main`, `sky`, `clouds`, `alwaysOnTopDepth`, `depthBounds`, `depthBoundsCulled`, `List<ResourceHandle<RenderTarget>> transmittance`, `accumulate`, `waterMask`, `entityOutline`)*
  - `Frustum getFrustum()`, `CameraRenderState getCameraState()`, `Matrix4fc getModelViewMatrix()`, `ProfilerFiller getProfiler()`.
  - `FrameGraphBuilder#addPass(String name)` → `FramePass` (`reads`, `readsAndWrites`, `createsInternal`, `requires`, `disableCulling`, `executes(Runnable)`).
- **`RenderLevelStageEvent`** (abstract, Game bus):
  - Base getters: `getLevelRenderer()`, `getLevelRenderState()`, `getPoseStack()`, `getModelViewMatrix()`, `getRenderableSections()`, `protected RenderPass getRenderPass()`.
  - **All 9 concrete subclasses:**
    1. `RenderLevelStageEvent$AfterSky` *(no public `getRenderPass()`)*
    2. `RenderLevelStageEvent$AfterOpaqueBlocks` *(public `RenderPass getRenderPass()`)*
    3. `RenderLevelStageEvent$AfterOpaqueFeatures` *(public `RenderPass getRenderPass()`)*
    4. `RenderLevelStageEvent$AfterTranslucentBlocks` *(public `RenderPass getRenderPass()`)*
    5. `RenderLevelStageEvent$AfterTranslucentFeatures` *(public `RenderPass getRenderPass()`)*
    6. `RenderLevelStageEvent$AfterTranslucentParticles` *(public `RenderPass getRenderPass()`)*
    7. `RenderLevelStageEvent$AfterWeather` *(public `RenderPass getRenderPass()`)*
    8. `RenderLevelStageEvent$AfterLevel` *(no public `getRenderPass()` — runs outside world pass, safe for post-processor `CommandEncoder` passes)*
    9. `RenderLevelStageEvent$OitTranslucent` *(public `OitStage getOitStage()` + public `RenderPass getRenderPass()`)*
- **`RegisterRenderPipelinesEvent`** (Mod bus, `implements IModBusEvent`):
  - `void registerStaticPipeline(RenderPipeline pipeline, RenderPassLayout... layouts)`
  - `void registerStaticPipeline(RenderPipeline pipeline, RenderPassLayout.Subpass... subpasses)`
  - `void registerDynamicPipelines(RegisterRenderPipelinesEvent.DynamicPipelineFactory factory)`
    - `DynamicPipelineFactory#createPipelines(DynamicPipelineRegistrar registrar, ShaderManager.PipelineCompilationContext ctx)`
    - `DynamicPipelineRegistrar`: `register(RenderPipeline, RenderPassLayout...)`, `register(RenderPipeline, RenderPassLayout.Subpass...)`, `registerVariant(RenderPipelineVariant, Function<OitStage, RenderPipeline>)`, `registerOit(Function<OitStage, RenderPipeline>)`.

---

### 14. HUD & GUI Extraction (`RegisterHudLayersEvent`, `GuiGraphicsExtractor`, `BlitRenderState`)
- **`RegisterHudLayersEvent`** (Mod bus, `implements IModBusEvent`):
  - `void registerBelowAll(Identifier id, HudLayer layer)`
  - `void registerBelow(Identifier other, Identifier id, HudLayer layer)`
  - `void registerAbove(Identifier other, Identifier id, HudLayer layer)`
  - `void registerAboveAll(Identifier id, HudLayer layer)`
  - `void replaceLayer(Identifier id, HudLayer layer)`
  - `void wrapLayer(Identifier id, UnaryOperator<HudLayer> wrapper)`
  - **`HudLayer`** (`net.neoforged.neoforge.client.gui.HudLayer`): `@FunctionalInterface void render(GuiGraphicsExtractor extractor)`
  - **`VanillaHudLayers`** (`net.neoforged.neoforge.client.gui.VanillaHudLayers`): `Identifier` constants `CAMERA_OVERLAYS`, `CROSSHAIR`, `AFTER_CAMERA_DECORATIONS`, `HOTBAR`, `PLAYER_HEALTH`, `ARMOR_LEVEL`, `FOOD_LEVEL`, `VEHICLE_HEALTH`, `AIR_LEVEL`, `CONTEXTUAL_INFO_BAR_BACKGROUND`, `EXPERIENCE_LEVEL`, `CONTEXTUAL_INFO_BAR`, `SELECTED_ITEM_NAME`, `SPECTATOR_TOOLTIP`, `EFFECTS`, `BOSS_OVERLAY`, `SLEEP_OVERLAY`, `DEMO_OVERLAY`, `SCOREBOARD_SIDEBAR`, `OVERLAY_MESSAGE`, `TITLE`, `CHAT`, `TAB_LIST`, `SUBTITLE_OVERLAY`.
- **`GuiPipeline`** (`net.minecraft.client.gui.GuiPipeline`):
  - Built-in constants: `DEFAULT`, `INVERT`, `TEXT_HIGHLIGHT`, **`TEXTURED`**, `TEXTURED_PREMULTIPLIED_ALPHA`, `OPAQUE_TEXTURED_BACKGROUND`, `NAUSEA_OVERLAY`, `VIGNETTE`, `CROSSHAIR`, `MOJANG_LOGO`, `TEXT`, `TEXT_GRAYSCALE`, `END_PORTAL`.
  - Custom wrapper: `GuiPipeline.of(Supplier<RenderPipeline>)` / `GuiPipeline.of(GuiRenderPipelineVariant)`.
- **`GuiGraphicsExtractor`** (`net.minecraft.client.gui.GuiGraphicsExtractor`):
  - Dimensions & Matrix: `int guiWidth()`, `int guiHeight()`, `Matrix3x2fStack pose()`, `DeltaTracker deltaTracker()`, `float partialTicks()`, `int mouseX()`, `int mouseY()`, `void nextStratum()`, `void blurBeforeThisStratum()`
  - **Scissor:** `void enableScissor(int minX, int minY, int maxX, int maxY)`, `void disableScissor()`, `boolean containsPointInScissor(int x, int y)`, `ScreenRectangle peekScissorStack()`
  - **Primitives:** `fill(int x0, int y0, int x1, int y1, int argb)`, `fill(GuiPipeline, int, int, int, int, int)`, `fillGradient(int, int, int, int, int colorFrom, int colorTo)`, `outline(int x, int y, int w, int h, int argb)`, `horizontalLine(int, int, int, int)`, `verticalLine(int, int, int, int)`
  - **Text:** `text(Font, String/Component/FormattedCharSequence, int x, int y, int argb[, boolean shadow])`, `centeredText(Font, String/Component/FormattedCharSequence, int centerX, int y, int argb)`, `int textWithWordWrap(Font, FormattedText, int x, int y, int maxWidth, int argb[, boolean shadow])`, `textWithBackdrop(Font, Component, int, int, int, int)`
  - **Blit:**
    - `blit(GuiPipeline, Identifier texture, int x, int y, float u, float v, int w, int h, int texW, int texH[, int colorArgb])`
    - `blit(GuiPipeline, Identifier texture, int x, int y, float u, float v, int w, int h, int regionW, int regionH, int texW, int texH[, int colorArgb])`
    - `blit(Identifier texture, int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1)`
    - `blit(GpuTextureView view, GpuSampler sampler, int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1)`
    - `blitSprite(GuiPipeline, Identifier/TextureAtlasSprite, int x, int y, int w, int h[, int colorArgb])`
  - **Items & Custom States:** `item(ItemStack, int x, int y[, int seed])`, `itemDecorations(Font, ItemStack, int x, int y[, String countOverride])`, `submitGuiElementRenderState(GuiElementRenderState)`, `submitPictureInPictureRenderState(PictureInPictureRenderState)`
- **`BlitRenderState`** (`net.minecraft.client.renderer.state.gui.BlitRenderState` record implementing `GuiElementRenderState`):
  - Canonical fields: `(GuiPipeline pipeline, TextureSetup textureSetup, Matrix3x2fc pose, int x0, int y0, int x1, int y1, float u0, float u1, float v0, float v1, int color, ScreenRectangle scissorArea, ScreenRectangle bounds)`
  - Convenience 13-arg ctor computes `bounds` automatically from `(x0, y0, x1, y1, pose, scissorArea)`.
  - **`TextureSetup`** (`net.minecraft.client.gui.render.TextureSetup` record): `singleTexture(GpuTextureView, GpuSampler)`, `singleTextureWithLightmap(GpuTextureView, GpuSampler)`, `doubleTexture(...)`, `noTexture()`.

---

### 15. `SelectItemModelProperty`, `Camera`, `PlayerModel`, & `KeyMapping` (SDL)
- **`SelectItemModelProperty<T>`** (`net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty`):
  ```java
  public interface SelectItemModelProperty<T> {
      T get(ItemStack stack, ClientLevel level, LivingEntity entity, int seed, ItemDisplayContext ctx);
      Codec<T> valueCodec();
      SelectItemModelProperty.Type<? extends SelectItemModelProperty<T>, T> type();
  }
  public record SelectItemModelProperty$Type<P extends SelectItemModelProperty<T>, T>(
      MapCodec<SelectItemModel.UnbakedSwitch<P, T>> switchCodec
  ) {
      public static <P extends SelectItemModelProperty<T>, T> Type<P, T> create(MapCodec<P> propCodec, Codec<T> valueCodec);
  }
  ```
  - **How custom properties are registered in MC 26.4 / NeoForge 26.4:**
    - `SelectItemModelProperties.CODEC` reads directly from `BuiltInClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE.byNameCodec()`.
    - Register custom `SelectItemModelProperty.Type<?, ?>` entries into **`net.minecraft.client.core.registries.ClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE`** using either:
      - `DeferredRegister.create(ClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE, MOD_ID)` (registered on the client mod event bus — `ClientRegistryManager#postRegisterEvents()` fires standard `RegisterEvent` for every client registry), **or**
      - Listening to `RegisterEvent` on the mod bus and calling `event.register(ClientRegistries.SELECT_ITEM_MODEL_PROPERTY_TYPE, helper -> helper.register(id, MY_PROPERTY_TYPE))`.
    - Note: Vanilla already registers `"component"` (`ComponentContents.castType()`), which can match DataComponent values directly if no custom logic is needed; a custom `SelectItemModelProperty` is ideal when selecting on a specific field inside `SpellScrollData` (e.g. `spellId`)!
- **`Camera`** (`net.minecraft.client.Camera`):
  - `Vec3 position()`, `BlockPos blockPosition()`, `float xRot()`, `float yRot()`, `float yaw()`, **`float getRoll()`**, `Quaternionf rotation()`, `Matrix4f getViewRotationMatrix(Matrix4f)`, `Matrix4f getViewRotationProjectionMatrix(Matrix4f)`
  - `protected void setRotation(float yRot, float xRot)`
  - **`protected void setRotation(float yRot, float xRot, float roll)`** *(native camera roll support in 26.4!)*
  - `protected void setPosition(double x, double y, double z)` / `setPosition(Vec3)`, `protected void move(float forwards, float up, float left)`
  - `boolean isDetached()`, `boolean isInitialized()`, `float getFov()`, `Entity entity()`, `void extractRenderState(CameraRenderState, DeltaTracker)`
- **`PlayerModel` & `AvatarRenderState`**:
  - `net.minecraft.client.model.player.PlayerModel extends HumanoidModel<AvatarRenderState>`
  - `public void setupAnim(AvatarRenderState state)`
  - `public void translateToHand(AvatarRenderState state, HumanoidArm arm, PoseStack poseStack)`
  - **`AvatarRenderState`** (`net.minecraft.client.renderer.entity.state.AvatarRenderState extends HumanoidRenderState extends EntityRenderState extends BaseRenderState`):
    - Inject caster pose data without touching live `Player` during `setupAnim` by registering an `AvatarRenderStateModifier` via `RegisterRenderStateModifiersEvent#registerAvatarEntityModifier(AvatarRenderStateModifier)` and storing data on `state.setRenderData(POSE_KEY, poseSnapshot)`.
- **`KeyMapping`, `KeyMapping.Category`, & SDL Input Events**:
  - `net.minecraft.client.KeyMapping`:
    - Constructors: `KeyMapping(String name, int keyCode, KeyMapping.Category category)`, `KeyMapping(String name, InputConstants.Type type, int keyCode, KeyMapping.Category category)`, plus NeoForge `IKeyConflictContext` / `KeyModifier` overloads.
    - Matching: `boolean matches(KeyEvent)`, `boolean matchesMouse(MouseButtonEvent)`, `boolean matches(InputConstants.Key)`, `boolean isDown()`, `boolean consumeClick()`.
  - **`KeyMapping.Category`** (`record KeyMapping$Category(Identifier id)`):
    - `public static KeyMapping.Category register(Identifier id)` (built-ins: `MOVEMENT`, `MISC`, `MULTIPLAYER`, `GAMEPLAY`, `INVENTORY`, `CREATIVE`, `SPECTATOR`, `DEBUG`).
    - Register custom category and mappings in **`RegisterKeyMappingsEvent`** (Mod bus): `event.registerCategory(MY_CATEGORY)` and `event.register(MY_KEY_MAPPING)`.
  - **`KeyEvent`** (`net.minecraft.client.input.KeyEvent` record): `(int key, int keycode, int modifiers, boolean repeat)`.
  - **`MouseButtonEvent`** (`net.minecraft.client.input.MouseButtonEvent` record): `(double x, double y, MouseButtonInfo buttonInfo)` with helpers `button()`, `modifiers()`, `isLeftMouse()`, `isRightMouse()`, `isMiddleMouse()`.
  - **`InputConstants`** (`com.mojang.blaze3d.platform.InputConstants`): SDL-backed `KEY_*` constants & `InputConstants.Type` (`KEYSYM`, `SCANCODE`, `MOUSE`).

---

## Part IV — Persistence, Networking, Worldgen & Optional Mod Contracts

### 16. Persistence (`AttachmentType`, `DataComponentType`, `StreamCodec`, `BlockEntity` ValueIO)
- **`AttachmentType<T>`** (`net.neoforged.neoforge.attachment.AttachmentType`):
  - Registry: `DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID)` (or `NeoForgeRegistries.ATTACHMENT_TYPES`).
  - Factories:
    - `AttachmentType.builder(Supplier<T>)` / `builder(Function<IAttachmentHolder, T>)`
    - `AttachmentType.serializable(Supplier<T extends ValueIOSerializable>)` / `serializable(Function<IAttachmentHolder, T>)`
  - **`AttachmentType.Builder<T>`**:
    - `Builder<T> serialize(MapCodec<T> codec)` *(note: **`MapCodec<T>`**, not `Codec<T>` — convert via `codec.fieldOf("value")` or use `RecordCodecBuilder.mapCodec(...)`!)*
    - `Builder<T> serialize(MapCodec<T> codec, Predicate<? super T> shouldSerialize)`
    - `Builder<T> serialize(IAttachmentSerializer<T> serializer)`
    - `Builder<T> copyOnDeath()`
    - `Builder<T> copyHandler(IAttachmentCopyHandler<T> handler)`
    - `Builder<T> sync(StreamCodec<? super RegistryFriendlyByteBuf, T> codec)`
    - `Builder<T> sync(BiPredicate<IAttachmentHolder, ServerPlayer> filter, StreamCodec<? super RegistryFriendlyByteBuf, T> codec)`
    - `Builder<T> sync(AttachmentSyncHandler<T> handler)`
    - `AttachmentType<T> build()`
- **`DataComponentType<T>`** (`net.minecraft.core.component.DataComponentType`):
  - Registration: `DeferredRegister.DataComponents reg = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);`
  - `DeferredHolder<DataComponentType<?>, DataComponentType<D>> reg.registerComponentType(String name, UnaryOperator<DataComponentType.Builder<D>> builderOp)`
  - **`DataComponentType.Builder<T>`**: `persistent(Codec<T>)`, `networkSynchronized(StreamCodec<? super RegistryFriendlyByteBuf, T>)`, `cacheEncoding()`, `ignoreSwapAnimation()`, `build()`.
- **`StreamCodec<B, V>`** (`net.minecraft.network.codec.StreamCodec`):
  - `StreamCodec.of(StreamEncoder<B, V>, StreamDecoder<B, V>)`
  - `StreamCodec.ofMember(StreamMemberEncoder<B, V>, StreamDecoder<B, V>)`
  - `StreamCodec.unit(V value)`
  - `StreamCodec.composite(...)` *(arities 1 through 14)*
  - `StreamCodec.recursive(UnaryOperator<StreamCodec<B, T>>)`
  - Instance helpers: `map(to, from)`, `apply(CodecOperation)`, `mapStream(...)`, `dispatch(...)`, `cast()`.
- **`BlockEntity` Save / Load & ValueIO** (`net.minecraft.world.level.block.entity.BlockEntity`):
  - Override `protected void loadAdditional(ValueInput input)` and `protected void saveAdditional(ValueOutput output)`.
  - Sync / Tag helpers: `CompoundTag getUpdateTag(HolderGetter.Provider registries)`, `Packet<ClientGamePacketListener> getUpdatePacket()`, `CompoundTag saveWithFullMetadata(HolderGetter.Provider)`, `CompoundTag saveCustomOnly(HolderGetter.Provider)`.
  - **`ValueInput`** (`net.minecraft.world.level.storage.ValueInput`):
    - `<T> Optional<T> read(String key, Codec<T>)`, `<T> Optional<T> read(MapCodec<T>)`
    - `Optional<ValueInput> child(String)`, `ValueInput childOrEmpty(String)`, `childrenList(String)`, `list(String, Codec<T>)`, `listOrEmpty(String, Codec<T>)`
    - Primitives: `getBooleanOr(k, def)`, `getByteOr(k, def)`, `getShortOr(k, def)`, `Optional<Integer> getInt(k)`, `getIntOr(k, def)`, `Optional<Long> getLong(k)`, `getLongOr(k, def)`, `getFloatOr(k, def)`, `getDoubleOr(k, def)`, `Optional<String> getString(k)`, `getStringOr(k, def)`, `Optional<int[]> getIntArray(k)`, `HolderGetter.Provider lookup()`.
  - **`ValueOutput`** (`net.minecraft.world.level.storage.ValueOutput`):
    - `<T> void store(String key, Codec<T>, T value)`, `<T> void storeNullable(String key, Codec<T>, T value)`, `<T> void store(MapCodec<T>, T value)`
    - Primitives: `putBoolean`, `putByte`, `putShort`, `putInt`, `putLong`, `putFloat`, `putDouble`, `putString`, `putIntArray`, `child(String)`, `childrenList(String)`, `list(String, Codec<T>)`, `discard(String)`, `boolean isEmpty()`.
  - **`ValueIOSerializable`** (`net.neoforged.neoforge.common.util.ValueIOSerializable`): `void serialize(ValueOutput)`, `void deserialize(ValueInput)`.

---

### 17. Networking & Worldgen Structure Placement
- **`CustomPacketPayload`** (`net.minecraft.network.protocol.common.custom.CustomPacketPayload`):
  - `CustomPacketPayload.Type<? extends CustomPacketPayload> type()`
  - `record CustomPacketPayload$Type<T extends CustomPacketPayload>(Identifier id)`
  - `static <B extends ByteBuf, T extends CustomPacketPayload> StreamCodec<B, T> codec(StreamMemberEncoder<B, T>, StreamDecoder<B, T>)`
- **`RegisterPayloadHandlersEvent`** (`net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent`, Mod bus):
  - `PayloadRegistrar registrar(String version)`
- **`PayloadRegistrar`** (`net.neoforged.neoforge.network.registration.PayloadRegistrar`):
  - `playToClient(Type<T>, StreamCodec<? super RegistryFriendlyByteBuf, T>)` *(register client handler separately in `RegisterClientPayloadHandlersEvent` — recommended for zero server dist leaks!)*
  - `playToClient(Type<T>, StreamCodec<? super RegistryFriendlyByteBuf, T>, IPayloadHandler<T>)`
  - `playToServer(Type<T>, StreamCodec<? super RegistryFriendlyByteBuf, T>, IPayloadHandler<T>)`
  - `playBidirectional(Type<T>, StreamCodec<? super RegistryFriendlyByteBuf, T>, IPayloadHandler<T>[, IPayloadHandler<T>])`
  - Modifiers: `executesOn(HandlerThread)`, `versioned(String)`, `optional()`.
- **`RegisterClientPayloadHandlersEvent`** (`net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent`, Mod bus, client-only):
  - `<T extends CustomPacketPayload> void register(CustomPacketPayload.Type<T>, IPayloadHandler<T>)`
  - `<T extends CustomPacketPayload> void register(CustomPacketPayload.Type<T>, HandlerThread, IPayloadHandler<T>)`
- **`IPayloadHandler<T>`** & **`IPayloadContext`**:
  - `void handle(T payload, IPayloadContext context)`
  - `IPayloadContext`: `Player player()`, `CompletableFuture<Void> enqueueWork(Runnable)`, `<T> CompletableFuture<T> enqueueWork(Supplier<T>)`, `void reply(CustomPacketPayload)`, `void disconnect(Component)`, `PacketFlow flow()`, `ConnectionProtocol protocol()`.
- **`RandomSpreadStructurePlacement` & `AbstractSpreadingStructurePlacement`** (`net.minecraft.world.level.levelgen.structure.placement`):
  - `StructurePlacement` is now an **interface** with `boolean isStructureChunk(ChunkGeneratorStructureState, int, int)`, `default boolean applyAdditionalChunkRestrictions(int, int, long)`, `default BlockPos getLocatePos(ChunkPos)`, `default Vec3i locateOffset()`, `MapCodec<? extends StructurePlacement> codec()`.
  - `public abstract class AbstractSpreadingStructurePlacement implements StructurePlacement`:
    - Owns nested **`FrequencyReductionMethod`** (enum: `DEFAULT`, `LEGACY_TYPE_1`, `LEGACY_TYPE_2`, `LEGACY_TYPE_3`) and **`ExclusionZone`** (record `(Holder<StructureSet> otherSet, int chunkCount)`).
    - `protected static <S extends AbstractSpreadingStructurePlacement> Products.P5<RecordCodecBuilder.Mu<S>, Vec3i, FrequencyReductionMethod, Float, Integer, Optional<ExclusionZone>> placementCodec(RecordCodecBuilder.Instance<S>)`
    - `protected abstract boolean isPlacementChunk(ChunkGeneratorStructureState, int chunkX, int chunkZ)`
  - `public class RandomSpreadStructurePlacement extends AbstractSpreadingStructurePlacement`:
    - Constructor: `(Vec3i locateOffset, AbstractSpreadingStructurePlacement.FrequencyReductionMethod, float frequency, int salt, Optional<AbstractSpreadingStructurePlacement.ExclusionZone>, int spacing, int separation, RandomSpreadType spreadType)`
    - Simple constructor: `(int spacing, int separation, RandomSpreadType spreadType, int salt)`
    - Methods: `spacing()`, `separation()`, `spreadType()`, `ChunkPos getPotentialStructureChunk(long seed, int chunkX, int chunkZ)`, `protected boolean isPlacementChunk(ChunkGeneratorStructureState, int, int)`, `MapCodec<RandomSpreadStructurePlacement> codec()`.
  - Registry key: **`Registries.STRUCTURE_PLACEMENT`** (`ResourceKey<Registry<MapCodec<? extends StructurePlacement>>>`).

---

### 18. Optional Mod Compile-Only Contracts (`libs_26_4/optional/`)
- **Iris `1.12.5-mc26.4.1`** (`iris-neoforge-1.12.5-mc26.4.1.jar`):
  - **`net.irisshaders.iris.api.v0.IrisApi`**:
    ```java
    public interface IrisApi {
        static IrisApi getInstance();
        int getMinorApiRevision();
        boolean supportsMultiBackend();
        boolean isShaderPackInUse();
        boolean isRenderingShadowPass();
        boolean isReverseZDuringShaders();
        void assignPipeline(RenderPipeline pipeline, IrisProgram program);
        void assignPipelineShadow(RenderPipeline pipeline, IrisShadowProgram program);
        void registerShadowRenderCallback(IrisShadowRenderCallback callback);
        float getSunPathRotation();
        IrisApiConfig getConfig();
    }
    ```
  - **`net.irisshaders.iris.targets.RenderTargets`** *(ported natively to Renderpearl — returns `GpuTextureView` / `GpuTexture`, zero OpenGL `int` IDs!)*:
    ```java
    public class RenderTargets {
        public GpuTextureView getDepthTextureView(int index);
        public GpuTexture getDepthTexture();
        public GpuTexture getDepthTextureNoTranslucents();
        public GpuTexture getDepthTextureNoHand();
        public int getCurrentWidth();
        public int getCurrentHeight();
        public int getRenderTargetCount();
        public net.irisshaders.iris.targets.RenderTarget get(int index);
    }
    ```
- **Sodium `0.9.4-mc26.4`** (`net.caffeinemc.sodium-neoforge-0.9.4+mc26.4-mod.jar`, extracted from `META-INF/jarjar/`):
  - **`net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint`**:
    ```java
    public interface ConfigEntryPoint {
        default void registerConfigEarly(ConfigBuilder builder);
        void registerConfigLate(ConfigBuilder builder);
    }
    ```
  - **`net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder`**:
    - `ModOptionsBuilder registerOwnModOptions()` / `registerModOptions(String modId[, String name, String version])`
    - `ColorThemeBuilder createColorTheme()`, `OptionPageBuilder createOptionPage()`, `ExternalPageBuilder createExternalPage()`, `OptionGroupBuilder createOptionGroup()`
    - Option builders (all take **`net.minecraft.resources.Identifier`**): `createBooleanOption(Identifier)`, `createIntegerOption(Identifier)`, `<E extends Enum<E>> createEnumOption(Identifier, Class<E>)`, `createExternalButtonOption(Identifier)`.
  - **`OptionPageBuilder`**: `setName(Component)`, `addOptionGroup(OptionGroupBuilder)`, `addOption(OptionBuilder)`.
  - **`OptionGroupBuilder`**: `setName(Component)`, `addOption(OptionBuilder)`.
