# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""Comprehensive Python unit & real mutation test suite for Zoltraak: Cinematic Edition v4.0
(build_v4.py, BytecodeLinkVerifierV4.java, Dual-Macro SPIR-V Gate, and packaging invariants).
"""

import json
import os
import sys
import tempfile
import unittest
import zipfile

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
if REPO_ROOT not in sys.path:
    sys.path.insert(0, REPO_ROOT)

import build_v4 as bv4  # noqa: E402


class TestBytecodeLinkVerifierV4Mutations(unittest.TestCase):
    """Real JDK 25 bytecode mutation tests exercising every hard guard in BytecodeLinkVerifierV4."""

    COMMON_STUBS = {
        "org/lwjgl/opengl/GL11.java": (
            "package org.lwjgl.opengl;\n"
            "public final class GL11 { public static void glEnable(int cap) {} }\n"
        ),
        "com/mojang/blaze3d/platform/GlStateManager.java": (
            "package com.mojang.blaze3d.platform;\n"
            "public final class GlStateManager { public static void _enableBlend() {} }\n"
        ),
        "net/minecraft/client/renderer/ShaderInstance.java": (
            "package net.minecraft.client.renderer;\n"
            "public class ShaderInstance { public void apply() {} }\n"
        ),
        "net/minecraft/resources/ResourceLocation.java": (
            "package net.minecraft.resources;\n"
            "public final class ResourceLocation {\n"
            "    public static ResourceLocation fromNamespaceAndPath(String ns, String p) { return null; }\n"
            "}\n"
        ),
        "net/minecraft/resources/Identifier.java": (
            "package net.minecraft.resources;\n"
            "public final class Identifier {\n"
            "    public static Identifier fromNamespaceAndPath(String ns, String p) { return null; }\n"
            "}\n"
        ),
        "software/bernie/geckolib/animatable/GeoEntity.java": (
            "package software.bernie.geckolib.animatable;\n"
            "public interface GeoEntity { void triggerAnim(String c, String a); }\n"
        ),
        "io/redspace/ironsspellbooks/api/spells/AbstractSpell.java": (
            "package io.redspace.ironsspellbooks.api.spells;\n"
            "public abstract class AbstractSpell { public String getSpellId() { return \"\"; } }\n"
        ),
        "net/minecraftforge/common/MinecraftForge.java": (
            "package net.minecraftforge.common;\n"
            "public final class MinecraftForge { public static final Object EVENT_BUS = new Object(); }\n"
        ),
        "net/minecraft/client/Minecraft.java": (
            "package net.minecraft.client;\n"
            "public final class Minecraft { public static Minecraft getInstance() { return null; } }\n"
        ),
        "com/mojang/renderpearl/util/UncheckedAutoCloseable.java": (
            "package com.mojang.renderpearl.util;\n"
            "public interface UncheckedAutoCloseable extends AutoCloseable {\n"
            "    @Override void close();\n"
            "    static void safeClose(UncheckedAutoCloseable c) { if (c != null) c.close(); }\n"
            "}\n"
        ),
        "com/mojang/renderpearl/api/textures/GpuTexture.java": (
            "package com.mojang.renderpearl.api.textures;\n"
            "import com.mojang.renderpearl.util.UncheckedAutoCloseable;\n"
            "public interface GpuTexture extends UncheckedAutoCloseable { int getWidth(int mip); }\n"
        ),
        "com/mojang/renderpearl/api/textures/GpuTextureView.java": (
            "package com.mojang.renderpearl.api.textures;\n"
            "import com.mojang.renderpearl.util.UncheckedAutoCloseable;\n"
            "public interface GpuTextureView extends UncheckedAutoCloseable { GpuTexture texture(); }\n"
        ),
        "com/mojang/renderpearl/api/buffers/GpuBuffer.java": (
            "package com.mojang.renderpearl.api.buffers;\n"
            "import com.mojang.renderpearl.util.UncheckedAutoCloseable;\n"
            "public interface GpuBuffer extends UncheckedAutoCloseable { long size(); }\n"
        ),
        "com/mojang/renderpearl/api/commands/RenderPass.java": (
            "package com.mojang.renderpearl.api.commands;\n"
            "import com.mojang.renderpearl.util.UncheckedAutoCloseable;\n"
            "public interface RenderPass extends UncheckedAutoCloseable { void draw(int vc, int ic, int fv, int fi); }\n"
        ),
        "com/mojang/renderpearl/api/device/GpuDevice.java": (
            "package com.mojang.renderpearl.api.device;\n"
            "import com.mojang.renderpearl.api.textures.GpuTexture;\n"
            "import com.mojang.renderpearl.api.textures.GpuTextureView;\n"
            "import com.mojang.renderpearl.api.buffers.GpuBuffer;\n"
            "public interface GpuDevice {\n"
            "    GpuTexture createTexture(String label, int usage, int w, int h);\n"
            "    GpuTextureView createTextureView(GpuTexture tex, int baseMip, int mipCount);\n"
            "    GpuBuffer createBuffer(String label, int usage, long size);\n"
            "}\n"
        ),
        "com/mojang/renderpearl/api/commands/CommandEncoder.java": (
            "package com.mojang.renderpearl.api.commands;\n"
            "public interface CommandEncoder { RenderPass createRenderPass(String label); }\n"
        ),
        "net/minecraft/client/renderer/MappableRingBuffer.java": (
            "package net.minecraft.client.renderer;\n"
            "public class MappableRingBuffer implements AutoCloseable {\n"
            "    public MappableRingBuffer(String label, int usage, int size) {}\n"
            "    @Override public void close() {}\n"
            "}\n"
        ),
        "com/frierenflight/zoltraakcinematic/client/ClientHelper.java": (
            "package com.frierenflight.zoltraakcinematic.client;\n"
            "public final class ClientHelper { public static void ping() {} }\n"
        ),
    }

    def _compile_and_verify(self, mod_sources, extra_stubs=None, runtime_stubs_override=None, optional_stubs=None):
        """Compile synthetic Java 25 sources against stubs and invoke BytecodeLinkVerifierV4."""
        out_dir, asm_cp, err = bv4.ensure_bytecode_verifier_compiled()
        self.assertIsNone(err, f"Failed to compile BytecodeLinkVerifierV4: {err}")

        with tempfile.TemporaryDirectory(prefix="zoltraak_mut_") as td:
            stub_src_dir = os.path.join(td, "stub_src")
            stub_cls_dir = os.path.join(td, "stub_cls")
            mod_src_dir = os.path.join(td, "mod_src")
            mod_cls_dir = os.path.join(td, "mod_cls")
            for d in (stub_src_dir, stub_cls_dir, mod_src_dir, mod_cls_dir):
                os.makedirs(d, exist_ok=True)

            all_stubs = dict(self.COMMON_STUBS)
            if extra_stubs:
                all_stubs.update(extra_stubs)

            stub_files = []
            for rel, code in all_stubs.items():
                fp = os.path.join(stub_src_dir, *rel.split("/"))
                os.makedirs(os.path.dirname(fp), exist_ok=True)
                with open(fp, "w", encoding="utf-8") as f:
                    f.write(code)
                stub_files.append(fp)

            cmp_stubs = bv4.run_cmd([
                bv4.javac_path, "-encoding", "UTF-8", "--release", "25", "-proc:none",
                "-d", stub_cls_dir,
            ] + stub_files)
            self.assertEqual(cmp_stubs.returncode, 0, f"Stub javac failed:\n{cmp_stubs.stderr}")

            stubs_jar = os.path.join(td, "stubs.jar")
            self._zip_dir(stub_cls_dir, stubs_jar)

            mod_files = []
            for rel, code in mod_sources.items():
                fp = os.path.join(mod_src_dir, *rel.split("/"))
                os.makedirs(os.path.dirname(fp), exist_ok=True)
                with open(fp, "w", encoding="utf-8") as f:
                    f.write(code)
                mod_files.append(fp)

            cmp_mod = bv4.run_cmd([
                bv4.javac_path, "-encoding", "UTF-8", "--release", "25", "-g", "-proc:none",
                "-cp", stubs_jar, "-d", mod_cls_dir,
            ] + mod_files)
            self.assertEqual(cmp_mod.returncode, 0, f"Mod javac failed:\n{cmp_mod.stderr}")

            mod_jar = os.path.join(td, "mod.jar")
            self._zip_dir(mod_cls_dir, mod_jar)

            runtime_jar = stubs_jar
            if runtime_stubs_override is not None:
                if runtime_stubs_override:
                    rt_src = os.path.join(td, "rt_src")
                    rt_cls = os.path.join(td, "rt_cls")
                    os.makedirs(rt_src, exist_ok=True)
                    os.makedirs(rt_cls, exist_ok=True)
                    rt_files = []
                    for rel, code in runtime_stubs_override.items():
                        fp = os.path.join(rt_src, *rel.split("/"))
                        os.makedirs(os.path.dirname(fp), exist_ok=True)
                        with open(fp, "w", encoding="utf-8") as f:
                            f.write(code)
                        rt_files.append(fp)
                    cmp_rt = bv4.run_cmd([
                        bv4.javac_path, "-encoding", "UTF-8", "--release", "25", "-proc:none",
                        "-d", rt_cls,
                    ] + rt_files)
                    self.assertEqual(cmp_rt.returncode, 0, f"Runtime stub javac failed:\n{cmp_rt.stderr}")
                    runtime_jar = os.path.join(td, "runtime_stubs.jar")
                    self._zip_dir(rt_cls, runtime_jar)
                else:
                    runtime_jar = None

            opt_dir = None
            if optional_stubs:
                opt_src = os.path.join(td, "opt_src")
                opt_cls = os.path.join(td, "opt_cls")
                opt_dir = os.path.join(td, "opt_libs")
                for d in (opt_src, opt_cls, opt_dir):
                    os.makedirs(d, exist_ok=True)
                opt_files = []
                for rel, code in optional_stubs.items():
                    fp = os.path.join(opt_src, *rel.split("/"))
                    os.makedirs(os.path.dirname(fp), exist_ok=True)
                    with open(fp, "w", encoding="utf-8") as f:
                        f.write(code)
                    opt_files.append(fp)
                cmp_opt = bv4.run_cmd([
                    bv4.javac_path, "-encoding", "UTF-8", "--release", "25", "-proc:none",
                    "-d", opt_cls,
                ] + opt_files)
                self.assertEqual(cmp_opt.returncode, 0, f"Optional stub javac failed:\n{cmp_opt.stderr}")
                self._zip_dir(opt_cls, os.path.join(opt_dir, "optional_dep.jar"))

            return bv4.run_bytecode_verifier(
                mod_jar,
                optional_libs_dir=opt_dir,
                extra_jars=[runtime_jar] if runtime_jar else [],
            )

    @staticmethod
    def _zip_dir(src_dir, jar_path):
        with zipfile.ZipFile(jar_path, "w") as zf:
            for r, _, files in os.walk(src_dir):
                for fname in files:
                    full = os.path.join(r, fname)
                    rel = os.path.relpath(full, src_dir).replace(os.sep, "/")
                    zf.write(full, rel)

    def test_passes_clean_java25_classes_and_iss_allowlist(self):
        rc, out, err = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/logic/CleanMath.java": (
                "package com.frierenflight.zoltraakcinematic.logic;\n"
                "import net.minecraft.resources.Identifier;\n"
                "public final class CleanMath {\n"
                "    public record Vec2(float x, float y) {}\n"
                "    public static Identifier id(String p) { return Identifier.fromNamespaceAndPath(\"zoltraak_cinematic\", p); }\n"
                "    public static float len(Vec2 v) { return (float) Math.hypot(v.x(), v.y()); }\n"
                "}\n"
            ),
            "com/frierenflight/zoltraakcinematic/client/renderer/SafeRenderpearlPass.java": (
                "package com.frierenflight.zoltraakcinematic.client.renderer;\n"
                "import com.mojang.renderpearl.api.commands.CommandEncoder;\n"
                "import com.mojang.renderpearl.api.commands.RenderPass;\n"
                "import com.mojang.renderpearl.api.device.GpuDevice;\n"
                "import com.mojang.renderpearl.api.textures.GpuTexture;\n"
                "import net.minecraft.client.renderer.MappableRingBuffer;\n"
                "public final class SafeRenderpearlPass {\n"
                "    public void render(GpuDevice dev, CommandEncoder enc) {\n"
                "        GpuTexture tex = dev.createTexture(\"hdr\", 1, 64, 64);\n"
                "        try (RenderPass pass = enc.createRenderPass(\"post\");\n"
                "             MappableRingBuffer ring = new MappableRingBuffer(\"ubo\", 1, 144)) {\n"
                "            pass.draw(3, 1, 0, 0);\n"
                "        } finally {\n"
                "            tex.close();\n"
                "        }\n"
                "    }\n"
                "}\n"
            ),
            "com/frierenflight/zoltraakcinematic/client/renderer/SafeAutoCloseableHolder.java": (
                "package com.frierenflight.zoltraakcinematic.client.renderer;\n"
                "import com.mojang.renderpearl.api.device.GpuDevice;\n"
                "import com.mojang.renderpearl.api.textures.GpuTexture;\n"
                "public final class SafeAutoCloseableHolder implements AutoCloseable {\n"
                "    private GpuTexture tex;\n"
                "    public void init(GpuDevice dev) { this.tex = dev.createTexture(\"holder\", 1, 32, 32); }\n"
                "    @Override public void close() { if (tex != null) tex.close(); }\n"
                "}\n"
            ),
            "com/frierenflight/zoltraakcinematic/compat/iss/AllowedIssBridge.java": (
                "package com.frierenflight.zoltraakcinematic.compat.iss;\n"
                "import io.redspace.ironsspellbooks.api.spells.AbstractSpell;\n"
                "public final class AllowedIssBridge {\n"
                "    public static String spellId(AbstractSpell s) { return s.getSpellId(); }\n"
                "}\n"
            ),
        })
        self.assertEqual(rc, 0, f"Expected clean Java 25 classes to PASS:\n{out}\n{err}")
        self.assertIn("OK: Verified 5 classes", out)
        self.assertIn("max major 69 <= 69", out)

    def test_fails_on_raw_lwjgl_opengl_gl11_leak(self):
        rc, out, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/client/LeakyGl11.java": (
                "package com.frierenflight.zoltraakcinematic.client;\n"
                "import org.lwjgl.opengl.GL11;\n"
                "public final class LeakyGl11 { public static void draw() { GL11.glEnable(0); } }\n"
            ),
        })
        self.assertNotEqual(rc, 0, f"Expected FAIL on org.lwjgl.opengl.GL11 leak:\n{out}")
        self.assertIn("Zero-GL guard", out)
        self.assertIn("org/lwjgl/opengl/GL11", out)

    def test_fails_on_glstatemanager_leak(self):
        rc, out, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/client/LeakyGlState.java": (
                "package com.frierenflight.zoltraakcinematic.client;\n"
                "import com.mojang.blaze3d.platform.GlStateManager;\n"
                "public final class LeakyGlState { public static void draw() { GlStateManager._enableBlend(); } }\n"
            ),
        })
        self.assertNotEqual(rc, 0, f"Expected FAIL on GlStateManager leak:\n{out}")
        self.assertIn("GlStateManager", out)

    def test_fails_on_resourcelocation_leak(self):
        rc, out, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/logic/LeakyResourceLoc.java": (
                "package com.frierenflight.zoltraakcinematic.logic;\n"
                "import net.minecraft.resources.ResourceLocation;\n"
                "public final class LeakyResourceLoc {\n"
                "    public static Object id() { return ResourceLocation.fromNamespaceAndPath(\"a\", \"b\"); }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(rc, 0, f"Expected FAIL on ResourceLocation leak:\n{out}")
        self.assertIn("ResourceLocation", out)

    def test_fails_on_shaderinstance_leak(self):
        rc, out, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/client/LeakyShaderInst.java": (
                "package com.frierenflight.zoltraakcinematic.client;\n"
                "import net.minecraft.client.renderer.ShaderInstance;\n"
                "public final class LeakyShaderInst { public static void bind(ShaderInstance s) { s.apply(); } }\n"
            ),
        })
        self.assertNotEqual(rc, 0, f"Expected FAIL on ShaderInstance leak:\n{out}")
        self.assertIn("ShaderInstance", out)

    def test_fails_on_geckolib_leak(self):
        rc, out, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/entity/LeakyGeckoBoss.java": (
                "package com.frierenflight.zoltraakcinematic.entity;\n"
                "import software.bernie.geckolib.animatable.GeoEntity;\n"
                "public final class LeakyGeckoBoss implements GeoEntity {\n"
                "    @Override public void triggerAnim(String c, String a) {}\n"
                "}\n"
            ),
        })
        self.assertNotEqual(rc, 0, f"Expected FAIL on GeckoLib leak:\n{out}")
        self.assertIn("GeckoLib", out)

    def test_fails_on_irons_spellbooks_leak_outside_allowlist(self):
        rc, out, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/spell/LeakyIssSpell.java": (
                "package com.frierenflight.zoltraakcinematic.spell;\n"
                "import io.redspace.ironsspellbooks.api.spells.AbstractSpell;\n"
                "public final class LeakyIssSpell extends AbstractSpell {}\n"
            ),
        })
        self.assertNotEqual(rc, 0, f"Expected FAIL on Iron's Spells leak outside compat/iss/:\n{out}")
        self.assertIn("Iron's Spells", out)

    def test_fails_on_dedicated_server_dist_leak(self):
        rc, out, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/logic/LeakyServerToClient.java": (
                "package com.frierenflight.zoltraakcinematic.logic;\n"
                "import net.minecraft.client.Minecraft;\n"
                "import com.frierenflight.zoltraakcinematic.client.ClientHelper;\n"
                "public final class LeakyServerToClient {\n"
                "    public static void tick() { Minecraft.getInstance(); ClientHelper.ping(); }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(rc, 0, f"Expected FAIL on server->client dist leak:\n{out}")
        self.assertIn("dedicated-server dist leak", out)
        self.assertIn("net/minecraft/client/Minecraft", out)
        self.assertIn("com/frierenflight/zoltraakcinematic/client/ClientHelper", out)

    def test_fails_on_server_referencing_renderpearl(self):
        rc, out, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/logic/LeakyServerRenderpearl.java": (
                "package com.frierenflight.zoltraakcinematic.logic;\n"
                "import com.mojang.renderpearl.api.textures.GpuTexture;\n"
                "public final class LeakyServerRenderpearl {\n"
                "    public static int width(GpuTexture t) { return t.getWidth(0); }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(rc, 0, f"Expected FAIL on server referencing com/mojang/renderpearl/*:\n{out}")
        self.assertIn("dedicated-server dist leak", out)
        self.assertIn("com/mojang/renderpearl/api/textures/GpuTexture", out)

    def test_fails_on_renderpearl_gputexture_and_renderpass_leak_without_close(self):
        rc_tex, out_tex, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/client/renderer/LeakyTextureAlloc.java": (
                "package com.frierenflight.zoltraakcinematic.client.renderer;\n"
                "import com.mojang.renderpearl.api.device.GpuDevice;\n"
                "import com.mojang.renderpearl.api.textures.GpuTexture;\n"
                "public final class LeakyTextureAlloc {\n"
                "    public static GpuTexture alloc(GpuDevice dev) {\n"
                "        return dev.createTexture(\"leak_hdr\", 1, 128, 128);\n"
                "    }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(rc_tex, 0, f"Expected FAIL on GpuTexture leak without close():\n{out_tex}")
        self.assertIn("Renderpearl resource lifecycle leak", out_tex)
        self.assertIn("GpuTexture", out_tex)

        rc_pass, out_pass, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/client/renderer/LeakyRenderPassAlloc.java": (
                "package com.frierenflight.zoltraakcinematic.client.renderer;\n"
                "import com.mojang.renderpearl.api.commands.CommandEncoder;\n"
                "import com.mojang.renderpearl.api.commands.RenderPass;\n"
                "public final class LeakyRenderPassAlloc {\n"
                "    public static void draw(CommandEncoder enc) {\n"
                "        RenderPass p = enc.createRenderPass(\"leak_pass\");\n"
                "        p.draw(3, 1, 0, 0);\n"
                "    }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(rc_pass, 0, f"Expected FAIL on RenderPass leak without close():\n{out_pass}")
        self.assertIn("RenderPass", out_pass)

    def test_fails_on_broken_method_link(self):
        rc, out, _ = self._compile_and_verify(
            mod_sources={
                "com/frierenflight/zoltraakcinematic/logic/CallerOfMissingMethod.java": (
                    "package com.frierenflight.zoltraakcinematic.logic;\n"
                    "import net.minecraft.world.FakeTarget;\n"
                    "public final class CallerOfMissingMethod {\n"
                    "    public static int call() { return FakeTarget.vanishedMethod(42); }\n"
                    "}\n"
                ),
            },
            extra_stubs={
                "net/minecraft/world/FakeTarget.java": (
                    "package net.minecraft.world;\n"
                    "public final class FakeTarget { public static int vanishedMethod(int x) { return x; } }\n"
                ),
            },
            runtime_stubs_override={
                "net/minecraft/world/FakeTarget.java": (
                    "package net.minecraft.world;\n"
                    "public final class FakeTarget { public static int renamedMethod(int x) { return x; } }\n"
                ),
            },
        )
        self.assertNotEqual(rc, 0, f"Expected FAIL on broken method link:\n{out}")
        self.assertIn("unresolved method", out)
        self.assertIn("net/minecraft/world/FakeTarget.vanishedMethod(I)I", out)

    def test_fails_on_srg_reference_and_forge_1201_package(self):
        rc_srg, out_srg, _ = self._compile_and_verify(
            mod_sources={
                "com/frierenflight/zoltraakcinematic/logic/LeakySrgCaller.java": (
                    "package com.frierenflight.zoltraakcinematic.logic;\n"
                    "public final class LeakySrgCaller {\n"
                    "    public static int m_6299_() { return 1; }\n"
                    "}\n"
                ),
            }
        )
        self.assertNotEqual(rc_srg, 0, f"Expected FAIL on SRG method m_6299_:\n{out_srg}")
        self.assertIn("forbidden SRG", out_srg)

        rc_fg, out_fg, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/logic/LeakyForgePkg.java": (
                "package com.frierenflight.zoltraakcinematic.logic;\n"
                "import net.minecraftforge.common.MinecraftForge;\n"
                "public final class LeakyForgePkg {\n"
                "    public static Object bus() { return MinecraftForge.EVENT_BUS; }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(rc_fg, 0, f"Expected FAIL on Forge 1.20.1 package:\n{out_fg}")
        self.assertIn("Forge 1.20.1", out_fg)

    def test_fails_on_mappable_ring_buffer_leak_and_clinit_client_bridge_and_flags_optional_refs(self):
        rc_ring, out_ring, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/client/renderer/LeakyRing.java": (
                "package com.frierenflight.zoltraakcinematic.client.renderer;\n"
                "import net.minecraft.client.renderer.MappableRingBuffer;\n"
                "public final class LeakyRing {\n"
                "    public static MappableRingBuffer make() { return new MappableRingBuffer(\"leak\", 1, 144); }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(rc_ring, 0, f"Expected FAIL on MappableRingBuffer leak without close():\n{out_ring}")
        self.assertIn("MappableRingBuffer", out_ring)

        rc_clinit, out_clinit, _ = self._compile_and_verify({
            "com/frierenflight/zoltraakcinematic/logic/LeakyClinitBridge.java": (
                "package com.frierenflight.zoltraakcinematic.logic;\n"
                "public final class LeakyClinitBridge {\n"
                "    static { ClientHandler.init(); }\n"
                "    private static final class ClientHandler {\n"
                "        static void init() { net.minecraft.client.Minecraft.getInstance(); }\n"
                "    }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(rc_clinit, 0, f"Expected FAIL when <clinit> touches ClientHandler:\n{out_clinit}")
        self.assertIn("static initializer invokes client bridge", out_clinit)

        # Verify optional compile-only dependency reference resolves cleanly AND is flagged in summary output
        rc_opt, out_opt, err_opt = self._compile_and_verify(
            mod_sources={
                "com/frierenflight/zoltraakcinematic/compat/iris/IrisOptBridge.java": (
                    "package com.frierenflight.zoltraakcinematic.compat.iris;\n"
                    "import net.irisshaders.iris.api.v0.IrisApi;\n"
                    "public final class IrisOptBridge {\n"
                    "    public static boolean active() { return IrisApi.isActive(); }\n"
                    "}\n"
                ),
            },
            extra_stubs={
                "net/irisshaders/iris/api/v0/IrisApi.java": (
                    "package net.irisshaders.iris.api.v0;\n"
                    "public final class IrisApi { public static boolean isActive() { return false; } }\n"
                ),
            },
            runtime_stubs_override={},
            optional_stubs={
                "net/irisshaders/iris/api/v0/IrisApi.java": (
                    "package net.irisshaders.iris.api.v0;\n"
                    "public final class IrisApi { public static boolean isActive() { return false; } }\n"
                ),
            },
        )
        self.assertEqual(rc_opt, 0, f"Expected optional compat class to PASS:\n{out_opt}\n{err_opt}")
        self.assertIn("optional compile-only ref(s)", out_opt)
        self.assertIn("optional/optional_dep.jar", out_opt)


class TestSpirvDualMacroShaderGateMutations(unittest.TestCase):
    """Real glslc --target-env=vulkan1.2 Dual-Macro SPIR-V & static Vulkan GLSL mutation tests."""

    VALID_VSH = (
        "#version 330\n"
        "#extension GL_ARB_separate_shader_objects : require\n"
        "#include <minecraft:projection.glsl>\n"
        "\n"
        "layout(location = 0) in vec3 Position;\n"
        "layout(location = 1) in vec2 UV0;\n"
        "\n"
        "layout(location = 0) out vec2 vUv;\n"
        "\n"
        "void main() {\n"
        "    vUv = UV0;\n"
        "    gl_Position = ProjMat * vec4(Position, 1.0);\n"
        "#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE\n"
        "    gl_Position.z = 0.02 * gl_Position.w;\n"
        "#else\n"
        "    gl_Position.z = -0.96 * gl_Position.w;\n"
        "#endif\n"
        "}\n"
    )

    VALID_FSH = (
        "#version 330\n"
        "#extension GL_ARB_separate_shader_objects : require\n"
        "#include <minecraft:projection.glsl>\n"
        "\n"
        "uniform sampler2D DepthSampler;\n"
        "\n"
        "layout(std140) uniform EffectParams {\n"
        "    vec4 Intensity;\n"
        "};\n"
        "\n"
        "layout(location = 0) in vec2 vUv;\n"
        "layout(location = 0) out vec4 fragColor;\n"
        "\n"
        "void main() {\n"
        "    float d = texture(DepthSampler, vUv).r;\n"
        "#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE\n"
        "    float clipZ = d;\n"
        "#else\n"
        "    float clipZ = d * 2.0 - 1.0;\n"
        "#endif\n"
        "    vec4 sClip = vec4(vUv * 2.0 - 1.0, clipZ, 1.0);\n"
        "    float glow = pow(max(1.0 - clamp(vUv.x, 0.0, 1.0), 1.0e-4), 2.0);\n"
        "    fragColor = vec4(sClip.xy * 0.5 + 0.5, glow * Intensity.x, 1.0);\n"
        "}\n"
    )

    def _run_shader_dir_test(self, vsh_src, fsh_src, stem="test_effect", extra_files=None):
        with tempfile.TemporaryDirectory(prefix="zoltraak_shd_test_") as td:
            shd_dir = os.path.join(td, "shaders", "core")
            os.makedirs(shd_dir, exist_ok=True)
            with open(os.path.join(shd_dir, f"{stem}.vsh"), "w", encoding="utf-8", newline="\n") as vf:
                vf.write(vsh_src)
            with open(os.path.join(shd_dir, f"{stem}.fsh"), "w", encoding="utf-8", newline="\n") as ff:
                ff.write(fsh_src)
            for fname, content in (extra_files or {}).items():
                with open(os.path.join(shd_dir, fname), "w", encoding="utf-8", newline="\n") as ef:
                    ef.write(content)
            return bv4.verify_shader_directory(shd_dir, libs_dir=os.path.join(REPO_ROOT, "libs_26_4"))

    def test_passes_valid_mc264_glsl330_with_projection_include_in_both_macro_modes(self):
        ok, errors, stats = self._run_shader_dir_test(self.VALID_VSH, self.VALID_FSH)
        self.assertTrue(ok, f"Expected valid MC 26.4 GLSL 330 shader to PASS both SPIR-V macro passes:\n{errors}")
        self.assertEqual(stats["shaders"], 1)
        self.assertEqual(stats["spirv_passes"], 4)  # 2 stages x 2 macro modes
        self.assertGreater(stats["includes_extracted"], 0, "Expected MC 26.4 shader includes extracted from libs_26_4/")

    def test_fails_on_unguarded_negative_clip_z(self):
        bad_vsh = self.VALID_VSH.replace(
            "#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE\n"
            "    gl_Position.z = 0.02 * gl_Position.w;\n"
            "#else\n"
            "    gl_Position.z = -0.96 * gl_Position.w;\n"
            "#endif",
            "    gl_Position.z = -0.96 * gl_Position.w;",
        )
        ok, errors, _ = self._run_shader_dir_test(bad_vsh, self.VALID_FSH)
        self.assertFalse(ok, "Expected FAIL on unguarded gl_Position.z = -0.96 * gl_Position.w")
        self.assertTrue(any("negative clip-space Z" in e for e in errors), f"Unexpected errors: {errors}")

    def test_fails_on_unguarded_depth_ndc_reconstruction(self):
        bad_fsh = self.VALID_FSH.replace(
            "#ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE\n"
            "    float clipZ = d;\n"
            "#else\n"
            "    float clipZ = d * 2.0 - 1.0;\n"
            "#endif",
            "    float clipZ = d * 2.0 - 1.0;",
        )
        ok, errors, _ = self._run_shader_dir_test(self.VALID_VSH, bad_fsh)
        self.assertFalse(ok, "Expected FAIL on unguarded d * 2.0 - 1.0")
        self.assertTrue(any("depth-to-NDC" in e for e in errors), f"Unexpected errors: {errors}")

    def test_fails_on_legacy_version_150(self):
        bad_vsh = self.VALID_VSH.replace("#version 330", "#version 150")
        ok, errors, _ = self._run_shader_dir_test(bad_vsh, self.VALID_FSH)
        self.assertFalse(ok, "Expected FAIL on #version 150")
        self.assertTrue(any("#version 150" in e for e in errors), f"Unexpected errors: {errors}")

    def test_fails_on_legacy_moj_import(self):
        bad_vsh = self.VALID_VSH.replace("#include <minecraft:projection.glsl>", "#moj_import <projection.glsl>")
        ok, errors, _ = self._run_shader_dir_test(bad_vsh, self.VALID_FSH)
        self.assertFalse(ok, "Expected FAIL on #moj_import")
        self.assertTrue(any("#moj_import" in e for e in errors), f"Unexpected errors: {errors}")

    def test_fails_on_missing_and_mismatched_layout_location(self):
        missing_loc_vsh = self.VALID_VSH.replace("layout(location = 0) out vec2 vUv;", "out vec2 vUv;")
        ok1, errs1, _ = self._run_shader_dir_test(missing_loc_vsh, self.VALID_FSH)
        self.assertFalse(ok1, "Expected FAIL on missing layout(location)")
        self.assertTrue(any("layout(location" in e or "location" in e for e in errs1), f"Unexpected errors: {errs1}")

        mismatch_fsh = self.VALID_FSH.replace("layout(location = 0) in vec2 vUv;", "layout(location = 2) in vec2 vUv;")
        ok2, errs2, _ = self._run_shader_dir_test(self.VALID_VSH, mismatch_fsh)
        self.assertFalse(ok2, "Expected FAIL on mismatched .vsh out(0) vs .fsh in(2)")
        self.assertTrue(any("no matching" in e for e in errs2), f"Unexpected errors: {errs2}")

    def test_fails_on_nested_parenthesized_ternary(self):
        bad_fsh = self.VALID_FSH.replace(
            "float glow = pow(max(1.0 - clamp(vUv.x, 0.0, 1.0), 1.0e-4), 2.0);",
            "float glow = 0.5 * (vUv.x > 0.5 ? 1.0 : 0.2);",
        )
        ok, errors, _ = self._run_shader_dir_test(self.VALID_VSH, bad_fsh)
        self.assertFalse(ok, "Expected FAIL on nested parenthesized ternary")
        self.assertTrue(any("parenthesized ternary" in e for e in errors), f"Unexpected errors: {errors}")

    def test_fails_on_standalone_non_opaque_uniform_and_unsafe_pow_and_legacy_json(self):
        bad_uniform_fsh = self.VALID_FSH.replace(
            "layout(std140) uniform EffectParams {\n    vec4 Intensity;\n};",
            "uniform vec4 Intensity;",
        )
        ok_u, errs_u, _ = self._run_shader_dir_test(self.VALID_VSH, bad_uniform_fsh)
        self.assertFalse(ok_u, "Expected FAIL on standalone non-opaque uniform")
        self.assertTrue(any("standalone non-opaque uniform" in e for e in errs_u), f"Unexpected errors: {errs_u}")

        bad_pow_fsh = self.VALID_FSH.replace(
            "float glow = pow(max(1.0 - clamp(vUv.x, 0.0, 1.0), 1.0e-4), 2.0);",
            "float glow = pow(1.0 - vUv.x, 2.0);",
        )
        ok_p, errs_p, _ = self._run_shader_dir_test(self.VALID_VSH, bad_pow_fsh)
        self.assertFalse(ok_p, "Expected FAIL on unsafe pow(1.0 - x, 2.0)")
        self.assertTrue(any("unsafe pow()" in e for e in errs_p), f"Unexpected errors: {errs_p}")

        ok_j, errs_j, _ = self._run_shader_dir_test(
            self.VALID_VSH, self.VALID_FSH, extra_files={"test_effect.json": "{}"}
        )
        self.assertFalse(ok_j, "Expected FAIL on legacy shaders/core/*.json")
        self.assertTrue(any(".json" in e for e in errs_j), f"Unexpected errors: {errs_j}")

    def test_push_constant_block_passes_and_flat_qualifier_mismatch_fails(self):
        pc_fsh = self.VALID_FSH.replace(
            "layout(std140) uniform EffectParams {\n    vec4 Intensity;\n};",
            "layout(push_constant) uniform PushConstants {\n    vec4 Intensity;\n};",
        )
        ok_pc, errs_pc, stats_pc = self._run_shader_dir_test(self.VALID_VSH, pc_fsh)
        self.assertTrue(ok_pc, f"Expected layout(push_constant) block to PASS dual-macro SPIR-V:\n{errs_pc}")
        self.assertEqual(stats_pc["spirv_passes"], 4)

        flat_vsh = self.VALID_VSH.replace("layout(location = 0) out vec2 vUv;", "layout(location = 0) flat out vec2 vUv;")
        ok_flat, errs_flat, _ = self._run_shader_dir_test(flat_vsh, self.VALID_FSH)
        self.assertFalse(ok_flat, "Expected FAIL on .vsh flat out vs .fsh smooth in mismatch")
        self.assertTrue(any("flat qualifier mismatch" in e for e in errs_flat), f"Unexpected errors: {errs_flat}")


class TestArgfileAndPackagingInvariants(unittest.TestCase):
    """Pure-Java argfile Unicode/Windows safety and MC 26.4 packaging metadata invariants."""

    def test_relative_argfile_with_unicode_and_spaces_under_cp1252_and_ms874(self):
        for enc_flags in (
            ["-J-Dsun.jnu.encoding=Cp1252", "-J-Dfile.encoding=Cp1252"],
            ["-J-Dsun.jnu.encoding=MS874", "-J-Dfile.encoding=MS874"],
        ):
            with tempfile.TemporaryDirectory(prefix="zt v4 test ") as td:
                sub = os.path.join(td, "ทดสอบ_26_4", "src")
                os.makedirs(sub, exist_ok=True)
                jf = os.path.join(sub, "PureV4Sample.java")
                with open(jf, "w", encoding="utf-8") as f:
                    f.write("public final class PureV4Sample { public static int v() { return 25; } }\n")
                af = os.path.join(td, "sources.args")
                out_d = os.path.join(td, "out")
                os.makedirs(out_d, exist_ok=True)
                bv4.write_relative_argfile(af, [jf], sub)
                res = bv4.run_cmd(
                    [bv4.javac_path, "-encoding", "UTF-8", "--release", "25"]
                    + enc_flags
                    + ["-d", out_d, f"@{af}"],
                    cwd=sub,
                )
                self.assertEqual(res.returncode, 0, f"Relative @argfile failed under {enc_flags}: {res.stderr}")
                cls_fp = os.path.join(out_d, "PureV4Sample.class")
                with open(cls_fp, "rb") as cf:
                    major = int.from_bytes(cf.read(8)[6:8], "big")
                self.assertEqual(major, bv4.EXPECTED_JAVA_MAJOR)

    def test_neoforge_mods_toml_passes_real_file_and_rejects_third_party_required_deps(self):
        toml_path = os.path.join(REPO_ROOT, "src", "main", "resources", "META-INF", "neoforge.mods.toml")
        with open(toml_path, "r", encoding="utf-8") as f:
            raw_toml = f.read()

        # Source template must use ${mod_version} and fail validation if left unstamped
        self.assertIn('version="${mod_version}"', raw_toml)
        raw_errs = bv4.validate_neoforge_mods_toml(raw_toml)
        self.assertTrue(any("unstamped" in e for e in raw_errs), f"Expected unstamped placeholder error: {raw_errs}")

        # Stamping via stamp_manifest_version must produce a valid 4.0.0-beta.1 manifest with 0 required third-party deps
        with tempfile.TemporaryDirectory(prefix="zoltraak_toml_") as td:
            stamped_path = os.path.join(td, "neoforge.mods.toml")
            bv4.stamp_manifest_version(toml_path, stamped_path)
            with open(stamped_path, "r", encoding="utf-8") as sf:
                stamped_toml = sf.read()
        self.assertNotIn("${mod_version}", stamped_toml)
        self.assertIn(f'version="{bv4.MOD_VERSION}"', stamped_toml)
        self.assertEqual(bv4.MOD_VERSION, "4.0.0-beta.1")
        self.assertEqual(bv4.validate_neoforge_mods_toml(stamped_toml), [])

        for bad_dep in ("irons_spellbooks", "geckolib"):
            bad_toml = stamped_toml + (
                "\n[[dependencies.zoltraak_cinematic]]\n"
                f'modId="{bad_dep}"\n'
                'type="required"\n'
                'versionRange="[1.0,)"\n'
                'ordering="AFTER"\n'
                'side="BOTH"\n'
            )
            errs = bv4.validate_neoforge_mods_toml(bad_toml)
            self.assertTrue(any(bad_dep in e for e in errs), f"Expected required third-party rejection for {bad_dep}: {errs}")

    def test_pack_mcmeta_matches_real_mc264_version_json_and_rejects_mismatch(self):
        pack_path = os.path.join(REPO_ROOT, "src", "main", "resources", "pack.mcmeta")
        with open(pack_path, "r", encoding="utf-8") as f:
            pack_data = bv4.parse_json_no_dupes(f.read())
        version_json = bv4.read_mc_version_json(os.path.join(REPO_ROOT, "libs_26_4"))
        self.assertIsNotNone(version_json, "Expected version.json inside libs_26_4/minecraft-client-patched-*.jar")
        self.assertEqual(bv4.validate_pack_mcmeta(pack_data, version_json), [])

        # Legacy 1.21.1 pack_format=34 without min_format/max_format must fail
        legacy_errs = bv4.validate_pack_mcmeta({"pack": {"description": "old", "pack_format": 34}}, version_json)
        self.assertTrue(legacy_errs, "Expected legacy pack.mcmeta to fail MC 26.4 validation")

    def test_json_dupes_ogg_vorbis_and_client_item_def_validators(self):
        with self.assertRaises(ValueError):
            bv4.parse_json_no_dupes('{"k": 1, "k": 2}')

        ok_hdr, _ = bv4.inspect_ogg_bytes(b"NOT_OGG")
        self.assertFalse(ok_hdr)
        fake_stereo = b"OggS" + b"\x00" * 16 + b"\x01vorbis" + b"\x00\x00\x00\x00" + bytes([2]) + (44100).to_bytes(4, "little")
        ok_st, msg_st = bv4.inspect_ogg_bytes(fake_stereo)
        self.assertFalse(ok_st)
        self.assertIn("mono", msg_st)

        valid_item = {
            "model": {
                "type": "minecraft:select",
                "property": "zoltraak_cinematic:spell_id",
                "cases": [{"when": "zoltraak_cinematic:zoltraak", "model": {"type": "minecraft:model", "model": "zoltraak_cinematic:item/scroll_zoltraak"}}],
                "fallback": {"type": "minecraft:model", "model": "zoltraak_cinematic:item/scroll_ordinary_magic"},
            }
        }
        self.assertEqual(bv4.validate_client_item_definition("items/spell_scroll.json", valid_item), [])
        bad_item = {"model": {"type": "minecraft:select", "property": "x", "cases": []}}
        self.assertTrue(bv4.validate_client_item_definition("items/bad.json", bad_item))


class TestPhase5CompletenessInvariants(unittest.TestCase):
    """Phase 5 release completeness invariants across shaders, items, spells, recipes, data, lang, mixins & docs."""

    RES_ROOT = os.path.join(REPO_ROOT, "src", "main", "resources")

    def _collect_resource_paths(self):
        out = set()
        for r, _, files in os.walk(self.RES_ROOT):
            for fname in files:
                rel = os.path.relpath(os.path.join(r, fname), self.RES_ROOT).replace(os.sep, "/")
                out.add(rel)
        return out

    def test_core_shader_bundle_locks_exact_32_stems_and_rejects_missing_extra_or_json(self):
        self.assertEqual(len(bv4.CORE_SHADER_NAMES), 32)
        res_names = self._collect_resource_paths()
        self.assertEqual(bv4.validate_core_shader_bundle(res_names), [])

        # Missing fragment shader must fail
        missing_fsh = set(res_names) - {f"assets/{bv4.MOD_ID}/shaders/core/gargantua.fsh"}
        errs_miss = bv4.validate_core_shader_bundle(missing_fsh)
        self.assertTrue(any("missing .fsh" in e for e in errs_miss), f"Expected missing .fsh failure: {errs_miss}")

        # Extra unexpected shader must fail
        extra_vsh = set(res_names) | {f"assets/{bv4.MOD_ID}/shaders/core/mystery_shader.vsh"}
        errs_extra = bv4.validate_core_shader_bundle(extra_vsh)
        self.assertTrue(any("unexpected .vsh" in e for e in errs_extra), f"Expected unexpected .vsh failure: {errs_extra}")

        # Legacy core shader .json must fail
        with_json = set(res_names) | {f"assets/{bv4.MOD_ID}/shaders/core/gargantua.json"}
        errs_json = bv4.validate_core_shader_bundle(with_json)
        self.assertTrue(any(".json" in e for e in errs_json), f"Expected legacy .json rejection: {errs_json}")

    def test_client_item_definitions_lock_24_items_and_12_spells_in_spell_scroll(self):
        self.assertEqual(len(bv4.EXPECTED_CLIENT_ITEM_DEFS), 24)
        self.assertEqual(len(bv4.EXPECTED_SPELLS), 12)
        res_names = self._collect_resource_paths()
        items_dir = os.path.join(self.RES_ROOT, "assets", bv4.MOD_ID, "items")
        item_defs_map = {}
        for fname in sorted(os.listdir(items_dir)):
            if fname.endswith(".json"):
                with open(os.path.join(items_dir, fname), "r", encoding="utf-8") as f:
                    item_defs_map[fname[:-5]] = bv4.parse_json_no_dupes(f.read())

        mod_items_java = os.path.join(
            REPO_ROOT, "src", "main", "java", "com", "frierenflight", "zoltraakcinematic",
            "registry", "ModCinematicItems.java",
        )
        with open(mod_items_java, "r", encoding="utf-8") as mf:
            mod_items_src = mf.read()

        self.assertEqual(
            bv4.validate_client_item_definitions_bundle(
                item_defs_map, jar_names=res_names, mod_items_java_src=mod_items_src
            ),
            [],
        )

        # Dropping an item definition must fail
        dropped = dict(item_defs_map)
        dropped.pop("frieren_staff")
        errs_drop = bv4.validate_client_item_definitions_bundle(dropped, jar_names=res_names)
        self.assertTrue(any("missing items/*.json" in e for e in errs_drop), errs_drop)

        # Dropping a spell case from spell_scroll.json must fail
        mut_scroll = json.loads(json.dumps(item_defs_map))
        mut_scroll["spell_scroll"]["model"]["cases"].pop()
        errs_spell = bv4.validate_client_item_definitions_bundle(mut_scroll, jar_names=res_names)
        self.assertTrue(any("missing spell case" in e for e in errs_spell), errs_spell)

        # Referencing a missing item model in spell_scroll.json must fail
        mut_model = json.loads(json.dumps(item_defs_map))
        mut_model["spell_scroll"]["model"]["cases"][0]["model"]["model"] = f"{bv4.MOD_ID}:item/nonexistent_scroll"
        errs_model = bv4.validate_client_item_definitions_bundle(mut_model, jar_names=res_names)
        self.assertTrue(any("missing model" in e for e in errs_model), errs_model)

    def test_recipes_lock_20_recipes_8_bound_scrolls_and_zero_legacy_data_refs(self):
        self.assertEqual(len(bv4.EXPECTED_RECIPES), 20)
        self.assertEqual(len(bv4.EXPECTED_SCROLL_RECIPES), 8)
        recipe_dir = os.path.join(self.RES_ROOT, "data", bv4.MOD_ID, "recipe")
        recipe_map = {}
        for fname in sorted(os.listdir(recipe_dir)):
            if fname.endswith(".json"):
                with open(os.path.join(recipe_dir, fname), "r", encoding="utf-8") as f:
                    recipe_map[fname[:-5]] = bv4.parse_json_no_dupes(f.read())

        data_root = os.path.join(self.RES_ROOT, "data")
        data_texts = {}
        for r, _, files in os.walk(data_root):
            for fname in sorted(files):
                if fname.endswith(".json"):
                    full = os.path.join(r, fname)
                    rel = os.path.relpath(full, self.RES_ROOT).replace(os.sep, "/")
                    with open(full, "r", encoding="utf-8") as df:
                        data_texts[rel] = df.read()

        self.assertEqual(bv4.validate_recipes_and_data_cleanliness(recipe_map, data_texts), [])

        # Unlocking a bound scroll recipe must fail
        mut_unlock = json.loads(json.dumps(recipe_map))
        mut_unlock["gargantua_scroll"]["result"]["components"][f"{bv4.MOD_ID}:spell_scroll"]["locked"] = False
        errs_unlock = bv4.validate_recipes_and_data_cleanliness(mut_unlock, data_texts)
        self.assertTrue(any("locked" in e for e in errs_unlock), errs_unlock)

        # Zero-level bound scroll recipe must fail
        mut_lvl = json.loads(json.dumps(recipe_map))
        mut_lvl["explosion_scroll"]["result"]["components"][f"{bv4.MOD_ID}:spell_scroll"]["level"] = 0
        errs_lvl = bv4.validate_recipes_and_data_cleanliness(mut_lvl, data_texts)
        self.assertTrue(any("level" in e for e in errs_lvl), errs_lvl)

        # Legacy irons_spellbooks: or geckolib reference in any data JSON must fail
        bad_iss = dict(data_texts)
        bad_iss["data/zoltraak_cinematic/loot_table/chests/fake.json"] = '{"name": "irons_spellbooks:arcane_essence"}'
        errs_iss = bv4.validate_recipes_and_data_cleanliness(recipe_map, bad_iss)
        self.assertTrue(any("irons_spellbooks" in e for e in errs_iss), errs_iss)

        bad_gecko = dict(data_texts)
        bad_gecko["data/zoltraak_cinematic/tags/item/fake.json"] = '{"values": ["geckolib:dummy"]}'
        errs_gecko = bv4.validate_recipes_and_data_cleanliness(recipe_map, bad_gecko)
        self.assertTrue(any("geckolib" in e for e in errs_gecko), errs_gecko)

    def test_world_data_sets_lock_6_loot_tables_5_damage_types_2_worldgen_jsons(self):
        self.assertEqual(len(bv4.EXPECTED_LOOT_TABLES), 6)
        self.assertEqual(len(bv4.EXPECTED_DAMAGE_TYPES), 5)
        self.assertEqual(len(bv4.EXPECTED_WORLDGEN_JSONS), 2)
        res_names = self._collect_resource_paths()
        self.assertEqual(bv4.validate_world_data_sets(res_names), [])

        for drop_entry, expected_label in (
            (f"data/{bv4.MOD_ID}/loot_table/entities/qual_boss.json", "loot_table"),
            (f"data/{bv4.MOD_ID}/damage_type/gargantua.json", "damage_type"),
            (f"data/{bv4.MOD_ID}/worldgen/structure/ruins_of_the_kings_tomb.json", "worldgen"),
        ):
            errs = bv4.validate_world_data_sets(set(res_names) - {drop_entry})
            self.assertTrue(any(expected_label in e for e in errs), f"Expected missing {expected_label}: {errs}")

    def test_lang_parity_enforces_min_398_keys_and_catches_malformed_placeholders(self):
        en_path = os.path.join(self.RES_ROOT, "assets", bv4.MOD_ID, "lang", "en_us.json")
        th_path = os.path.join(self.RES_ROOT, "assets", bv4.MOD_ID, "lang", "th_th.json")
        with open(en_path, "r", encoding="utf-8") as ef:
            en_d = bv4.parse_json_no_dupes(ef.read())
        with open(th_path, "r", encoding="utf-8") as tf:
            th_d = bv4.parse_json_no_dupes(tf.read())

        self.assertGreaterEqual(len(en_d), 398)
        self.assertEqual(bv4.validate_lang_parity(en_d, th_d), [])

        # Unit checks on malformed numbered placeholders
        self.assertEqual(bv4.find_malformed_lang_placeholders("Cast %1$s for %2$.1f mana (100%% ready)"), [])
        self.assertEqual(bv4.find_malformed_lang_placeholders("Deal %1 damage to %2"), ["%1", "%2"])
        self.assertEqual(bv4.find_malformed_lang_placeholders("Broken %1$ token"), ["%1$"])

        # Mutation: malformed %1 missing $s in Thai translation must fail
        mut_th = dict(th_d)
        first_key = next(iter(mut_th))
        mut_th[first_key] = "สร้างความเสียหาย %1 หน่วย"
        errs_mal = bv4.validate_lang_parity(en_d, mut_th)
        self.assertTrue(any("malformed" in e for e in errs_mal), errs_mal)

        # Mutation: below minimum key count must fail
        errs_min = bv4.validate_lang_parity({"a": "1"}, {"a": "1"})
        self.assertTrue(any("minimum" in e for e in errs_min), errs_min)

    def test_mixins_logo_and_root_docs_validators(self):
        res_names = self._collect_resource_paths()
        with open(os.path.join(self.RES_ROOT, "logo.png"), "rb") as lf:
            logo_bytes = lf.read()
        with open(os.path.join(self.RES_ROOT, f"{bv4.MOD_ID}.mixins.json"), "r", encoding="utf-8") as mf:
            mixins_data = bv4.parse_json_no_dupes(mf.read())

        self.assertEqual(bv4.validate_mixins_and_logo(res_names, mixins_data, logo_bytes), [])

        bad_logo_errs = bv4.validate_mixins_and_logo(res_names, mixins_data, b"NOT_PNG")
        self.assertTrue(any("PNG" in e for e in bad_logo_errs), bad_logo_errs)

        bad_mixin = dict(mixins_data, compatibilityLevel="JAVA_17")
        bad_mixin_errs = bv4.validate_mixins_and_logo(res_names, bad_mixin, logo_bytes)
        self.assertTrue(any("JAVA_25" in e for e in bad_mixin_errs), bad_mixin_errs)

        with tempfile.TemporaryDirectory(prefix="zoltraak_docs_") as td:
            for doc in bv4.EXPECTED_ROOT_DOCS:
                with open(os.path.join(td, doc), "w", encoding="utf-8") as df:
                    df.write(f"# {doc}\n")
            self.assertEqual(bv4.validate_root_docs_exist(td), [])

            os.remove(os.path.join(td, "README.md"))
            errs_doc = bv4.validate_root_docs_exist(td)
            self.assertTrue(any("README.md" in e for e in errs_doc), errs_doc)

    def test_clean_build_preserves_dedicated_server_directory(self):
        with tempfile.TemporaryDirectory(prefix="zoltraak_clean_") as td:
            v4_cls = os.path.join(td, "build", "v4", "classes")
            srv_dir = os.path.join(td, "build", "server_26_4")
            os.makedirs(v4_cls, exist_ok=True)
            os.makedirs(srv_dir, exist_ok=True)
            with open(os.path.join(v4_cls, "Dummy.class"), "wb") as f:
                f.write(b"\xca\xfe\xba\xbe")
            srv_props = os.path.join(srv_dir, "server.properties")
            with open(srv_props, "w", encoding="utf-8") as f:
                f.write("online-mode=false\n")

            bv4.clean_build(td)
            self.assertFalse(os.path.exists(os.path.join(td, "build", "v4")))
            self.assertTrue(os.path.isfile(srv_props), "clean_build() must preserve build/server_26_4/")


class TestDeployAndLiveServerQaDelegation(unittest.TestCase):
    """Tests for --deploy JAR replacement hygiene/SHA-256 verification and --live-server-qa CLI delegation."""

    def test_deploy_jar_replaces_only_stale_mod_jars_preserves_other_mods_and_checks_sha256(self):
        with tempfile.TemporaryDirectory(prefix="zoltraak_deploy_") as td:
            built_jar = os.path.join(td, bv4.JAR_NAME)
            payload = b"PK\x03\x04zoltraak-v4-beta1-payload" * 128
            with open(built_jar, "wb") as f:
                f.write(payload)
            expected_sha = bv4.sha256_file(built_jar)

            mods_dir = os.path.join(td, "mods")
            os.makedirs(mods_dir, exist_ok=True)
            stale_jars = (
                "zoltraak_cinematic-neoforge-26.4-4.0.0-alpha.1.jar",
                "zoltraak_cinematic-neoforge-1.21.1-3.2.0.jar",
            )
            for sj in stale_jars:
                with open(os.path.join(mods_dir, sj), "wb") as f:
                    f.write(b"stale")

            unrelated = {
                "sodium-neoforge-0.9.4+mc26.4.jar": b"sodium-bytes",
                "iris-neoforge-1.12.5+mc26.4.jar": b"iris-bytes",
                "jei-26.4.0.jar": b"jei-bytes",
            }
            for uj, content in unrelated.items():
                with open(os.path.join(mods_dir, uj), "wb") as f:
                    f.write(content)

            ok, deployed = bv4.deploy_jar(built_jar, deploy_dirs=[mods_dir])
            self.assertTrue(ok)
            self.assertEqual(len(deployed), 1)
            info = deployed[0]
            self.assertEqual(info["size"], len(payload))
            self.assertEqual(info["sha256"], expected_sha)
            self.assertEqual(set(info["removed"]), set(stale_jars))

            # Stale zoltraak JARs removed, new beta.1 JAR copied with matching SHA-256
            for sj in stale_jars:
                self.assertFalse(os.path.exists(os.path.join(mods_dir, sj)))
            dest_jar = os.path.join(mods_dir, bv4.JAR_NAME)
            self.assertTrue(os.path.isfile(dest_jar))
            self.assertEqual(bv4.sha256_file(dest_jar), expected_sha)

            # Unrelated mods completely untouched
            for uj, content in unrelated.items():
                upath = os.path.join(mods_dir, uj)
                self.assertTrue(os.path.isfile(upath))
                with open(upath, "rb") as f:
                    self.assertEqual(f.read(), content)

            # Default deploy dir fallback when env var is unset
            prev_env = os.environ.pop("ZOLTRAAK_V4_DEPLOY_DIRS", None)
            try:
                self.assertEqual(bv4.resolve_deploy_dirs([]), [bv4.DEFAULT_DEPLOY_DIR])
            finally:
                if prev_env is not None:
                    os.environ["ZOLTRAAK_V4_DEPLOY_DIRS"] = prev_env

            # Non-existent target directory must fail cleanly
            ok_missing, dep_missing = bv4.deploy_jar(built_jar, deploy_dirs=[os.path.join(td, "does_not_exist")])
            self.assertFalse(ok_missing)
            self.assertEqual(dep_missing, [])

    def test_live_server_qa_delegates_to_run_server_test_v4(self):
        with tempfile.TemporaryDirectory(prefix="zoltraak_qa_delegate_") as td:
            tools_dir = os.path.join(td, "tools_v4")
            os.makedirs(tools_dir, exist_ok=True)
            capture_file = os.path.join(td, "captured_argv.json")
            fake_script = os.path.join(tools_dir, "run_server_test_v4.py")
            with open(fake_script, "w", encoding="utf-8") as sf:
                sf.write(
                    "import json, sys\n"
                    f"with open({capture_file!r}, 'w', encoding='utf-8') as f:\n"
                    "    json.dump(sys.argv[1:], f)\n"
                    "sys.exit(0)\n"
                )
            fake_jar = os.path.join(td, bv4.JAR_NAME)
            with open(fake_jar, "wb") as jf:
                jf.write(b"fakejar")

            ok = bv4.run_live_server_qa(
                base_dir=td,
                jar_file=fake_jar,
                server_dir="build/server_26_4",
                stress_preset="standard",
                bootstrap_server=True,
                skip_stress=True,
            )
            self.assertTrue(ok)
            with open(capture_file, "r", encoding="utf-8") as cf:
                argv = json.load(cf)
            self.assertIn("--server-dir", argv)
            self.assertIn("build/server_26_4", argv)
            self.assertIn("--bootstrap-server", argv)
            self.assertIn("--jar", argv)
            self.assertIn(os.path.abspath(fake_jar), argv)
            self.assertIn("--stress-preset", argv)
            self.assertIn("standard", argv)
            self.assertIn("--skip-stress", argv)


class TestRunServerTestV4Helpers(unittest.TestCase):
    """Unit tests for tools_v4/run_server_test_v4.py pure safety, version-sorting & log-audit helpers."""

    @classmethod
    def setUpClass(cls):
        tools_dir = os.path.join(REPO_ROOT, "tools_v4")
        if tools_dir not in sys.path:
            sys.path.insert(0, tools_dir)
        import run_server_test_v4 as qa_mod  # noqa: E402
        cls.qa = qa_mod

    @staticmethod
    def _build_clean_log(selftest_count=14, p95_mspt=11.35, leftovers=0, selftest_status="PASS", stress_status="PASS"):
        lines = [
            "[12:00:01] [main/INFO] [neoforge]: ModLauncher running NeoForge 26.4.0.34-beta",
            '[12:00:06] [Server thread/INFO] [minecraft/DedicatedServer]: Done (4.321s)! For help, type "help"',
        ]
        for i in range(1, selftest_count + 1):
            lines.append(f"[12:00:07] [Server thread/INFO]: [ZOLTRAAK-QA] PASS case_{i:02d} (ok)")
        failed = 0 if selftest_status == "PASS" else 1
        passed = selftest_count - failed
        lines.append(
            f"[12:00:08] [Server thread/INFO]: [ZOLTRAAK-QA] SELFTEST_COMPLETE "
            f"passed={passed} failed={failed} total={selftest_count} status={selftest_status}"
        )
        lines.append(
            f"[12:00:18] [Server thread/INFO]: [ZOLTRAAK-QA] STRESS standard: ticks=200 "
            f"avg_mspt=6.42 p50_mspt=5.90 p95_mspt={p95_mspt:.2f} max_mspt=18.20 "
            f"server_avg_mspt=7.10 heap_delta_mb=+12.5 entities_after_cleanup={leftovers}"
        )
        lines.append(
            f"[12:00:18] [Server thread/INFO]: [ZOLTRAAK-QA] STRESS_COMPLETE preset=standard status={stress_status}"
        )
        return lines

    def test_validate_world_name_allows_safe_qa_world_and_rejects_traversal_reserved_and_live_world(self):
        with tempfile.TemporaryDirectory(prefix="zoltraak_srv_") as td:
            with open(os.path.join(td, "server.properties"), "w", encoding="utf-8") as f:
                f.write("level-name=zoltraak_qa_live\n")

            ok_path = self.qa.validate_world_name(td, "zoltraak_qa_tmp")
            self.assertEqual(os.path.basename(ok_path), "zoltraak_qa_tmp")
            self.assertEqual(os.path.dirname(ok_path), os.path.realpath(td))

            for bad_name in (
                "",
                "world",
                "world_nether",
                "mods",
                "logs",
                "my_custom_world",
                "../zoltraak_qa_escape",
                "zoltraak_qa_../escape",
                "zoltraak_qa_sub/dir",
                "zoltraak_qa_sub\\dir",
                "zoltraak_qa_drive:bad",
                "zoltraak_qa_has space",
                "zoltraak_qa_live",  # matches server.properties level-name
            ):
                with self.assertRaises(ValueError, msg=f"Expected ValueError for world_name={bad_name!r}"):
                    self.qa.validate_world_name(td, bad_name)

    def test_find_neoforge_args_file_sorts_versions_numerically_for_win_and_unix(self):
        with tempfile.TemporaryDirectory(prefix="zoltraak_nf_args_") as td:
            self.assertIsNone(self.qa.find_neoforge_args_file(td, is_windows=True))
            for ver in ("26.4.0.9-beta", "26.4.0.34-beta", "26.4.0.100-beta"):
                vdir = os.path.join(td, "libraries", "net", "neoforged", "neoforge", ver)
                os.makedirs(vdir, exist_ok=True)
                for fn in ("win_args.txt", "unix_args.txt"):
                    with open(os.path.join(vdir, fn), "w", encoding="utf-8") as f:
                        f.write("-cp dummy\n")

            win_best = self.qa.find_neoforge_args_file(td, is_windows=True)
            unix_best = self.qa.find_neoforge_args_file(td, is_windows=False)
            self.assertIsNotNone(win_best)
            self.assertIsNotNone(unix_best)
            self.assertIn("26.4.0.100-beta", win_best)
            self.assertTrue(win_best.endswith("win_args.txt"))
            self.assertIn("26.4.0.100-beta", unix_best)
            self.assertTrue(unix_best.endswith("unix_args.txt"))

    def test_analyze_server_log_passes_clean_14_of_14_selftest_and_stress_metrics(self):
        lines = self._build_clean_log()
        res = self.qa.analyze_server_log(lines)
        self.assertTrue(res["passed"], f"Expected clean 14/14 log to PASS: {res['reasons']}")
        self.assertEqual(res["reasons"], [])
        self.assertTrue(res["server_ready"])
        self.assertEqual(res["boot_time"], "4.321s")
        self.assertEqual(len(res["selftest_passes"]), 14)
        self.assertEqual(res["selftest_complete"], {"passed": 14, "failed": 0, "total": 14, "status": "PASS"})
        self.assertEqual(res["stress_complete"], {"preset": "standard", "status": "PASS"})
        self.assertEqual(res["stress_metrics"]["ticks"], 200)
        self.assertAlmostEqual(res["stress_metrics"]["p95_mspt"], 11.35)
        self.assertEqual(res["stress_metrics"]["entities_after_cleanup"], 0)
        self.assertEqual(res["fatal_errors"], [])
        self.assertEqual(res["mod_warnings"], [])

    def test_analyze_server_log_detects_fatal_errors_datapack_failures_and_mod_stackframes(self):
        base = self._build_clean_log()

        fatal_samples = (
            "[Server thread/ERROR]: org.spongepowered.asm.mixin.transformer.throwables.MixinApplyError: boom",
            "[Server thread/ERROR]: Failed to load datapack zoltraak_cinematic",
            "[Server thread/ERROR]: Couldn't parse data file zoltraak_cinematic:recipe/frieren_staff",
            "    at com.frierenflight.zoltraakcinematic.spell.ZoltraakSpell.cast(ZoltraakSpell.java:42)",
            "[Server thread/ERROR] [zoltraak_cinematic]: Unhandled spell failure",
            "[Server thread/ERROR]: java.lang.NoClassDefFoundError: com/missing/Api",
        )
        for sample in fatal_samples:
            res = self.qa.analyze_server_log(base + [sample])
            self.assertFalse(res["passed"], f"Expected FAIL on log line: {sample}")
            self.assertTrue(res["fatal_errors"], f"Expected fatal_errors populated for: {sample}")

        # Benign INFO probe mentioning ClassNotFoundException must NOT trigger a false positive
        benign = base + ["[main/INFO]: Optional probe caught ClassNotFoundException for iris"]
        res_benign = self.qa.analyze_server_log(benign)
        self.assertTrue(res_benign["passed"], f"Unexpected failure on benign INFO probe: {res_benign['reasons']}")

        # Unhandled mod WARN fails by default, passes only when fail_on_mod_warnings=False
        warn_lines = base + ["[Server thread/WARN] [zoltraak_cinematic]: Unexpected config fallback"]
        res_warn_strict = self.qa.analyze_server_log(warn_lines, fail_on_mod_warnings=True)
        self.assertFalse(res_warn_strict["passed"])
        self.assertEqual(len(res_warn_strict["mod_warnings"]), 1)
        res_warn_relaxed = self.qa.analyze_server_log(warn_lines, fail_on_mod_warnings=False)
        self.assertTrue(res_warn_relaxed["passed"])

    def test_analyze_server_log_catches_selftest_failures_partial_count_stress_mspt_and_entity_leaks(self):
        # 1. Recorded selftest FAIL
        fail_log = self._build_clean_log(selftest_status="FAIL")
        fail_log.insert(4, "[12:00:07] [Server thread/INFO]: [ZOLTRAAK-QA] FAIL case_03: spell mismatch")
        res_fail = self.qa.analyze_server_log(fail_log)
        self.assertFalse(res_fail["passed"])
        self.assertEqual(len(res_fail["selftest_fails"]), 1)

        # 2. Partial selftest total (12/12 instead of expected 14/14)
        res_partial = self.qa.analyze_server_log(self._build_clean_log(selftest_count=12))
        self.assertFalse(res_partial["passed"])
        self.assertTrue(any("14/14" in r for r in res_partial["reasons"]))

        # 3. Stress p95 MSPT threshold exceeded
        res_slow = self.qa.analyze_server_log(self._build_clean_log(p95_mspt=44.20), max_p95_mspt=35.0)
        self.assertFalse(res_slow["passed"])
        self.assertTrue(any("p95_mspt" in r for r in res_slow["reasons"]))

        # 4. Leaked entities after stress cleanup
        res_leak = self.qa.analyze_server_log(self._build_clean_log(leftovers=2))
        self.assertFalse(res_leak["passed"])
        self.assertTrue(any("leaked 2" in r for r in res_leak["reasons"]))

        # 5. Non-zero server exit code
        res_rc = self.qa.analyze_server_log(self._build_clean_log(), exit_code=1)
        self.assertFalse(res_rc["passed"])
        self.assertTrue(any("exit code 1" in r for r in res_rc["reasons"]))

    def test_build_launch_command_and_ensure_server_config(self):
        with tempfile.TemporaryDirectory(prefix="zoltraak_srv_cfg_") as td:
            self.qa.ensure_server_config(td)
            self.assertTrue(self.qa.check_eula_accepted(td))
            self.assertEqual(self.qa.read_configured_level_name(td), "world")

            args_dir = os.path.join(td, "libraries", "net", "neoforged", "neoforge", "26.4.0.34-beta")
            os.makedirs(args_dir, exist_ok=True)
            with open(os.path.join(args_dir, "win_args.txt"), "w", encoding="utf-8") as f:
                f.write("-cp neoforge.jar\n")

            cmd = self.qa.build_launch_command(td, "zoltraak_qa_tmp", java_exe="java25", is_windows=True)
            self.assertEqual(cmd[0], "java25")
            self.assertTrue(any(arg.startswith("@") and arg.endswith("win_args.txt") for arg in cmd))
            self.assertEqual(cmd[-3:], ["--world", "zoltraak_qa_tmp", "nogui"])


if __name__ == "__main__":
    unittest.main()
