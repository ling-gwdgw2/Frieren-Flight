# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""Unit tests for build_multiloader.py source/resource/shader adaptations and static validators."""

import json
import os
import subprocess
import sys
import tempfile
import unittest
import zipfile

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
if REPO_ROOT not in sys.path:
    sys.path.insert(0, REPO_ROOT)

import build_multiloader as bm  # noqa: E402


class TestFixHolder(unittest.TestCase):
    def test_simple_and_nested_generics(self):
        src = (
            "public static final DeferredHolder<Item, StaffItem> STAFF;\n"
            "public static final DeferredHolder<EntityType<?>, EntityType<QualBossEntity>> QUAL;\n"
            "public static final DeferredHolder<Attribute, Attribute> ATTR;\n"
        )
        out = bm.fix_holder(src)
        self.assertIn("RegistryObject<StaffItem> STAFF;", out)
        self.assertIn("RegistryObject<EntityType<QualBossEntity>> QUAL;", out)
        self.assertIn("RegistryObject<Attribute> ATTR;", out)
        self.assertNotIn("DeferredHolder<", out)

    def test_leaves_unrelated_code_untouched(self):
        src = "Map<String, List<Integer>> x = new HashMap<>();"
        self.assertEqual(bm.fix_holder(src), src)


class TestTransformVertex(unittest.TestCase):
    def test_single_and_multiline_vertex_chains(self):
        src = (
            "vc.addVertex(mat, x, y, z).setUv(0.0f, 1.0f).setColor(255, 255, 255, 255)"
            ".setLight(light).setNormal(0, 1, 0).setOverlay(0);\n"
            "builder.addVertex(m, 1f, 2f, 3f)\n"
            "    .setUv(u, v)\n"
            "    .setColor(r, g, b, a);\n"
        )
        out = bm.transform_vertex(src)
        self.assertNotIn(".addVertex(", out)
        self.assertNotIn(".setUv(", out)
        self.assertNotIn(".setColor(", out)
        self.assertNotIn(".setLight(", out)
        self.assertNotIn(".setNormal(", out)
        self.assertNotIn(".setOverlay(", out)
        self.assertIn(
            "vc.vertex(mat, x, y, z).uv(0.0f, 1.0f).color(255, 255, 255, 255)"
            ".uv2(light).normal(0, 1, 0).overlayCoords(0).endVertex();",
            out,
        )
        self.assertIn(".color(r, g, b, a).endVertex();", out)


class TestAdaptCommonSourceForForge(unittest.TestCase):
    def test_synched_data_and_resource_location(self):
        src = (
            "protected void defineSynchedData(SynchedEntityData.Builder builder) {\n"
            "    super.defineSynchedData(builder);\n"
            "    builder.define(DATA_FLAG, false);\n"
            "}\n"
            "ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MODID, \"test\");\n"
        )
        out = bm.adapt_common_source_for_forge("TestEntity.java", src)
        self.assertIn("protected void defineSynchedData()", out)
        self.assertIn("super.defineSynchedData();", out)
        self.assertIn("this.entityData.define(DATA_FLAG, false);", out)
        self.assertIn('new ResourceLocation(MODID, "test")', out)

    def test_geckolib_and_config_and_events(self):
        src = (
            "import software.bernie.geckolib.animation.PlayState;\n"
            "import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;\n"
            "import net.neoforged.neoforge.common.ModConfigSpec;\n"
            "import net.neoforged.neoforge.client.event.ClientTickEvent;\n"
            "public static void onClientTick(ClientTickEvent.Post event) {\n"
            "    float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);\n"
            "}\n"
        )
        out = bm.adapt_common_source_for_forge("ClientEvents.java", src)
        self.assertIn("import software.bernie.geckolib.core.object.PlayState;", out)
        self.assertIn("import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;", out)
        self.assertIn("import net.minecraftforge.common.ForgeConfigSpec;", out)
        self.assertIn("if (event.phase != TickEvent.Phase.END) return;", out)
        self.assertIn("event.getPartialTick();", out)

    def test_mob_effect_holder_get_is_idempotent_and_skipped_in_registry(self):
        src = "if (p.hasEffect(ModCinematicMobEffects.FLIGHT) && p.hasEffect(ModCinematicMobEffects.FLIGHT.get())) {}"
        adapted = bm.adapt_common_source_for_forge("FlightController.java", src)
        self.assertEqual(adapted.count("ModCinematicMobEffects.FLIGHT.get()"), 2)
        self.assertNotIn(".get().get()", adapted)

        reg_out = bm.adapt_common_source_for_forge("ModCinematicMobEffects.java", src)
        self.assertEqual(reg_out, src)

    def test_post_processor_camera_matrix_and_billboard_right_flip(self):
        post_src = (
            "Matrix4f viewRot = new Matrix4f().rotation(new Quaternionf(camera.rotation()).conjugate());\n"
            "BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);\n"
            "BufferUploader.drawWithShader(builder.buildOrThrow());\n"
        )
        post_out = bm.adapt_common_source_for_forge("GargantuaPostProcessor.java", post_src)
        self.assertIn("RenderSystem.getInverseViewRotationMatrix()", post_out)
        self.assertNotIn("camera.rotation()", post_out)
        self.assertIn("tesselator.getBuilder();", post_out)
        self.assertIn("builder.end()", post_out)

        impact_post_out = bm.adapt_common_source_for_forge(
            "ZoltraakImpactPostProcessor.java",
            "Matrix4f view = new Matrix4f().rotation(new Quaternionf(camera.rotation()).conjugate());\n",
        )
        self.assertIn("RenderSystem.getInverseViewRotationMatrix()", impact_post_out)
        self.assertNotIn("camera.rotation()", impact_post_out)

        billboard_src = (
            "Vector3f a = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation());\n"
            "Vector3f b = new Vector3f(1.0f, 0.0f, 0.0f).rotate(mc.getEntityRenderDispatcher().cameraOrientation());\n"
            "Vector3f c = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camRot);\n"
            "Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camera.rotation());\n"
        )
        billboard_out = bm.adapt_common_source_for_forge("QualBossRenderer.java", billboard_src)
        self.assertIn("new Vector3f(-1.0F, 0.0F, 0.0F).rotate(camera.rotation())", billboard_out)
        self.assertIn("new Vector3f(-1.0F, 0.0F, 0.0F).rotate(mc.getEntityRenderDispatcher().cameraOrientation())", billboard_out)
        self.assertIn("new Vector3f(-1.0F, 0.0F, 0.0F).rotate(camRot)", billboard_out)
        self.assertIn("new Vector3f(0.0F, 1.0F, 0.0F).rotate(camera.rotation())", billboard_out)

    def test_config_screen_render_background_and_shield_disable(self):
        ui_src = (
            "public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {}\n"
            "public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {\n"
            "    super.render(guiGraphics, mouseX, mouseY, partialTick);\n"
            "}\n"
        )
        ui_out = bm.adapt_common_source_for_forge("ZoltraakConfigScreen.java", ui_src)
        self.assertIn("public void renderBackground(GuiGraphics guiGraphics) {}", ui_out)
        self.assertIn("this.renderBackground(guiGraphics);\n        super.render(guiGraphics, mouseX, mouseY, partialTick);", ui_out)

        beam_out = bm.adapt_common_source_for_forge("ZoltraakCinematicBeamEntity.java", "p.disableShield();")
        self.assertEqual(beam_out, "p.disableShield(true);")

        cmd_out = bm.adapt_common_source_for_forge("GargantuaCommands.java", "if (schoolHolder.isBound()) {}")
        self.assertEqual(cmd_out, "if (schoolHolder.isPresent()) {}")

    def test_forge_blend_mode_cache_reset(self):
        for fname in ("GargantuaPostProcessor.java", "ExplosionPostProcessor.java", "ZoltraakImpactPostProcessor.java"):
            src = "if (prevBlend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();\n            RenderSystem.defaultBlendFunc();"
            out = bm.adapt_common_source_for_forge(fname, src)
            self.assertIn("com.mojang.blaze3d.shaders.BlendMode(", out)
            self.assertIn("if (prevBlend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();\n            RenderSystem.defaultBlendFunc();", out)

        rp_out = bm.adapt_common_source_for_forge("ZoltraakRenderPass.java", "replaying = true;")
        self.assertIn("com.mojang.blaze3d.shaders.BlendMode(", rp_out)
        self.assertIn("replaying = true;", rp_out)


class TestResourceAndShaderAdaptations(unittest.TestCase):
    def test_adapt_core_shader_for_forge_pyroclast_and_dome(self):
        json_in = json.dumps({"uniforms": [{"name": "ModelViewMat", "type": "matrix4x4", "count": 16, "values": [1]}]}).encode('utf-8')
        json_once = bm.adapt_core_shader_for_forge("explosion_pyroclast.json", json_in)
        json_twice = bm.adapt_core_shader_for_forge("explosion_pyroclast.json", json_once)
        parsed = json.loads(json_twice.decode('utf-8'))
        iview_entries = [u for u in parsed["uniforms"] if u["name"] == "IViewRotMat"]
        self.assertEqual(len(iview_entries), 1)

        pyro_vsh = (
            "#version 150\n"
            "uniform mat4 ModelViewMat;\n"
            "void main() { vCamToFragWorld = eyePos.xyz * mat3(ModelViewMat); }\n"
        ).encode('utf-8')
        pyro_out = bm.adapt_core_shader_for_forge("zoltraak_pyroclast.vsh", pyro_vsh).decode('utf-8')
        self.assertIn("uniform mat3 IViewRotMat;", pyro_out)
        self.assertIn("vCamToFragWorld = IViewRotMat * eyePos.xyz;", pyro_out)

        dome_vsh = (
            "#version 150\n"
            "uniform mat4 ModelViewMat;\n"
            "void main() { vEyeNormal = (ModelViewMat * vec4(Normal, 0.0)).xyz; }\n"
        ).encode('utf-8')
        dome_out = bm.adapt_core_shader_for_forge("explosion_dome.vsh", dome_vsh).decode('utf-8')
        self.assertIn("uniform mat3 IViewRotMat;", dome_out)
        self.assertIn("vEyeNormal = (ModelViewMat * vec4(transpose(IViewRotMat) * Normal, 0.0)).xyz;", dome_out)

        other = b"#version 150\nuniform mat4 ModelViewMat;\n"
        self.assertEqual(bm.adapt_core_shader_for_forge("magic_circle.vsh", other), other)

    def test_adapt_core_shader_for_forge_defense_barrier(self):
        self.assertIn("defense_barrier", bm.FORGE_IVIEWROT_SHADERS)
        self.assertEqual(len(bm.FORGE_IVIEWROT_SHADERS), 5)

        json_in = json.dumps({
            "uniforms": [
                {"name": "ModelViewMat", "type": "matrix4x4", "count": 16, "values": [1]},
                {"name": "BarrierOrigin", "type": "float", "count": 4, "values": [0, 0, 0, 2.5]},
            ]
        }).encode('utf-8')
        json_once = bm.adapt_core_shader_for_forge("defense_barrier.json", json_in)
        json_twice = bm.adapt_core_shader_for_forge("defense_barrier.json", json_once)
        parsed = json.loads(json_twice.decode('utf-8'))
        iview_entries = [u for u in parsed["uniforms"] if u["name"] == "IViewRotMat"]
        self.assertEqual(len(iview_entries), 1)
        self.assertEqual(iview_entries[0]["type"], "matrix3x3")
        self.assertEqual(iview_entries[0]["count"], 9)

        # defense_barrier.vsh must remain untouched (IViewRotMat is injected into .fsh only)
        vsh_in = b"#version 150\nuniform mat4 ModelViewMat;\nvoid main() {}\n"
        self.assertEqual(bm.adapt_core_shader_for_forge("defense_barrier.vsh", vsh_in), vsh_in)

        fsh_in = (
            "#version 150\n"
            "uniform vec4 BarrierState;\n"
            "uniform vec4 BarrierOrigin;\n"
            "void main() {\n"
            "    vec3 localPos = worldPos - BarrierOrigin.xyz;\n"
            "}\n"
        ).encode('utf-8')
        fsh_once = bm.adapt_core_shader_for_forge("defense_barrier.fsh", fsh_in)
        fsh_twice = bm.adapt_core_shader_for_forge("defense_barrier.fsh", fsh_once)
        fsh_txt = fsh_twice.decode('utf-8')
        self.assertEqual(fsh_txt.count("uniform mat3 IViewRotMat;"), 1)
        self.assertIn("vec3 localPos = IViewRotMat * (worldPos - BarrierOrigin.xyz);", fsh_txt)
        self.assertNotIn("vec3 localPos = worldPos - BarrierOrigin.xyz;", fsh_txt)

    def test_adapt_recipe_and_manifest_stamping(self):
        r121 = json.dumps({"type": "minecraft:crafting_shaped", "result": {"id": "zoltraak_cinematic:frieren_staff", "count": 1}}).encode('utf-8')
        r120 = json.loads(bm.adapt_recipe_for_forge(r121).decode('utf-8'))
        self.assertEqual(r120["result"]["item"], "zoltraak_cinematic:frieren_staff")
        self.assertNotIn("id", r120["result"])

        with tempfile.TemporaryDirectory() as td:
            src = os.path.join(td, "in.toml")
            dst = os.path.join(td, "out.toml")
            with open(src, 'w', encoding='utf-8') as f:
                f.write('version="${mod_version}"\n')
            bm.stamp_manifest_version(src, dst)
            with open(dst, 'r', encoding='utf-8') as f:
                self.assertEqual(f.read(), f'version="{bm.MOD_VERSION}"\n')

    def test_adapt_forge_resource_path_sequential_rules(self):
        self.assertEqual(
            bm.adapt_forge_resource_path("data/zoltraak_cinematic/recipe"),
            "data/zoltraak_cinematic/recipes",
        )
        self.assertEqual(
            bm.adapt_forge_resource_path("data/zoltraak_cinematic/loot_table/entities"),
            "data/zoltraak_cinematic/loot_tables/entities",
        )
        self.assertEqual(
            bm.adapt_forge_resource_path("data/zoltraak_cinematic/tags/item"),
            "data/zoltraak_cinematic/tags/items",
        )
        self.assertEqual(
            bm.adapt_forge_resource_path("data/zoltraak_cinematic/tags/block"),
            "data/zoltraak_cinematic/tags/blocks",
        )
        self.assertEqual(
            bm.adapt_forge_resource_path("data/zoltraak_cinematic/tags/entity_type"),
            "data/zoltraak_cinematic/tags/entity_types",
        )
        # Sequential replacement: neoforge -> forge AND singular -> plural in the same path
        self.assertEqual(
            bm.adapt_forge_resource_path("data/neoforge/tags/block/mineable"),
            "data/forge/tags/blocks/mineable",
        )
        self.assertEqual(
            bm.adapt_forge_resource_path("data/neoforge/tags/entity_type"),
            "data/forge/tags/entity_types",
        )
        self.assertEqual(
            bm.adapt_forge_resource_path("data/neoforge/tags/damage_type"),
            "data/forge/tags/damage_type",
        )
        self.assertEqual(
            bm.adapt_forge_resource_path("assets/zoltraak_cinematic/shaders/core"),
            "assets/zoltraak_cinematic/shaders/core",
        )

    def test_adapt_cancellable_event_and_config_hooks_for_forge(self):
        src = (
            "package com.frierenflight.zoltraakcinematic.api.event;\n"
            "import net.neoforged.bus.api.Event;\n"
            "import net.neoforged.bus.api.ICancellableEvent;\n"
            "import net.neoforged.fml.event.config.ModConfigEvent;\n"
            "import net.neoforged.neoforge.server.ServerLifecycleHooks;\n"
            "public final class SampleCancellableEvent extends Event implements ICancellableEvent {\n"
            "}\n"
            "public class SubCancellableEvent extends SampleBaseEvent implements ICancellableEvent {\n"
            "}\n"
        )
        out = bm.adapt_common_source_for_forge("SampleCancellableEvent.java", src)
        self.assertIn("import net.minecraftforge.eventbus.api.Event;", out)
        self.assertIn("import net.minecraftforge.eventbus.api.Cancelable;", out)
        self.assertNotIn("ICancellableEvent", out)
        self.assertIn("@Cancelable\npublic final class SampleCancellableEvent extends Event {", out)
        self.assertIn("@Cancelable\npublic class SubCancellableEvent extends SampleBaseEvent {", out)
        self.assertIn("import net.minecraftforge.fml.event.config.ModConfigEvent;", out)
        self.assertIn("import net.minecraftforge.server.ServerLifecycleHooks;", out)

    def test_run_server_test_log_analyzer_and_launch_cmd(self):
        tools_dir = os.path.join(bm.BASE_DIR, "tools")
        if tools_dir not in sys.path:
            sys.path.insert(0, tools_dir)
        import run_server_test as rst

        # 1. Verify happy-path parsing + verdict
        qa = rst.QaLogAnalyzer()
        for line in (
            '[12:00:01] [Server thread/INFO]: Done (4.210s)! For help, type "help"',
            '[12:00:02] [Server thread/INFO]: [ZOLTRAAK-QA] PASS datapack_tags_and_loot (ok)',
            '[12:00:09] [Server thread/INFO]: [ZOLTRAAK-QA] SELFTEST_COMPLETE passed=9 failed=0 total=9 status=PASS',
            '[12:00:19] [Server thread/INFO]: [ZOLTRAAK-QA] STRESS raid: ticks=200 avg_mspt=11.40 p50_mspt=10.20 p95_mspt=18.20 max_mspt=27.90 server_avg_mspt=11.80 heap_delta_mb=+14.2 entities_after_cleanup=0',
            '[12:00:19] [Server thread/INFO]: [ZOLTRAAK-QA] STRESS_COMPLETE preset=raid status=PASS',
        ):
            qa.feed(line)
        ok, reasons = qa.evaluate(require_selftest=True, require_stress=True, max_p95_mspt=45.0)
        self.assertTrue(ok, f"Expected PASS, got reasons={reasons}")
        self.assertEqual(qa.stress_metrics["ticks"], 200)
        self.assertAlmostEqual(qa.stress_metrics["p95_mspt"], 18.20, places=2)

        # 2. Verify failure detection on high p95 MSPT, leaked entities, and fatal errors
        ok_strict, strict_reasons = qa.evaluate(require_selftest=True, require_stress=True, max_p95_mspt=15.0)
        self.assertFalse(ok_strict)
        self.assertTrue(any("p95_mspt" in r for r in strict_reasons))

        qa.feed("[12:00:20] [Server thread/ERROR]: java.lang.NoClassDefFoundError: net/minecraft/client/Minecraft")
        ok_err, err_reasons = qa.evaluate(require_selftest=True, require_stress=True, max_p95_mspt=45.0)
        self.assertFalse(ok_err)
        self.assertTrue(any("fatal/mod ERROR" in r for r in err_reasons))

        # 3. Verify launch command construction + numeric version sort on BOTH NeoForge & Forge directories
        with tempfile.TemporaryDirectory() as td:
            for ver in ("21.1.99", "21.1.266"):
                nf_args = os.path.join(td, "libraries", "net", "neoforged", "neoforge", ver, "win_args.txt")
                os.makedirs(os.path.dirname(nf_args), exist_ok=True)
                with open(nf_args, "w", encoding="utf-8") as f:
                    f.write("-cp dummy\n")
            for ver in ("1.20.1-47.4.9", "1.20.1-47.4.32"):
                fg_args = os.path.join(td, "libraries", "net", "minecraftforge", "forge", ver, "win_args.txt")
                os.makedirs(os.path.dirname(fg_args), exist_ok=True)
                with open(fg_args, "w", encoding="utf-8") as f:
                    f.write("-cp dummy\n")
            with open(os.path.join(td, "user_jvm_args.txt"), "w", encoding="utf-8") as f:
                f.write("-Xmx4G\n")

            nf_cmd = rst.build_launch_command(td, "neoforge", "zoltraak_qa_tmp", java_exe="java", is_windows=True)
            self.assertEqual(nf_cmd[0], "java")
            self.assertIn("@user_jvm_args.txt", nf_cmd)
            self.assertTrue(any("21.1.266" in arg and arg.endswith("win_args.txt") for arg in nf_cmd))
            self.assertEqual(nf_cmd[-3:], ["--world", "zoltraak_qa_tmp", "nogui"])

            fg_cmd = rst.build_launch_command(td, "forge", "zoltraak_qa_tmp", java_exe="java", is_windows=True)
            self.assertTrue(any("47.4.32" in arg and arg.endswith("win_args.txt") for arg in fg_cmd))
            self.assertEqual(fg_cmd[-3:], ["--world", "zoltraak_qa_tmp", "nogui"])

    def test_run_server_test_safety_and_multiline_analyzer(self):
        import importlib.util

        runner_path = os.path.join(bm.BASE_DIR, "tools", "run_server_test.py")
        spec = importlib.util.spec_from_file_location("run_server_test_safety", runner_path)
        rst = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(rst)

        # 1. Path traversal & live-world protection in validate_world_name
        with tempfile.TemporaryDirectory() as td:
            with open(os.path.join(td, "server.properties"), "w", encoding="utf-8") as f:
                f.write("level-name=zoltraak_qa_live\n")
            with open(os.path.join(td, "eula.txt"), "w", encoding="utf-8") as f:
                f.write("eula = true\n")

            self.assertTrue(rst.check_eula_accepted(td))
            safe_path = rst.validate_world_name(td, "zoltraak_qa_tmp")
            self.assertTrue(safe_path.endswith("zoltraak_qa_tmp"))

            for bad_name in ("", ".", "..", "../escape", "world", "mods", "my_world", "zoltraak_qa_live", "zoltraak_qa_a/b"):
                with self.assertRaises(ValueError, msg=f"Expected ValueError for unsafe world_name={bad_name!r}"):
                    rst.validate_world_name(td, bad_name)

        # 2. Multi-line mod stacktrace, non-zero exit code, selftest_fails, INFO benign probe, and --max-p95-mspt > 45.0
        qa = rst.QaLogAnalyzer()
        for line in (
            '[12:00:01] [Server thread/INFO]: Optional probe ClassNotFoundException: com.example.OptionalDep',
            '[12:00:02] [Server thread/INFO]: Done (3.5s)! For help, type "help"',
            '[12:00:09] [Server thread/INFO]: [ZOLTRAAK-QA] SELFTEST_COMPLETE passed=9 failed=0 total=9 status=PASS',
            '[12:00:19] [Server thread/INFO]: [ZOLTRAAK-QA] STRESS raid: ticks=200 avg_mspt=20.00 p50_mspt=18.00 p95_mspt=52.00 max_mspt=70.00 server_avg_mspt=15.00 heap_delta_mb=+10.0 entities_after_cleanup=0',
            '[12:00:19] [Server thread/INFO]: [ZOLTRAAK-QA] STRESS_COMPLETE preset=raid status=FAIL',
        ):
            qa.feed(line)

        # Benign INFO probe must not flag fatal_errors, and custom max_p95_mspt=60.0 must allow p95=52.0
        ok_60, reasons_60 = qa.evaluate(require_selftest=True, require_stress=True, max_p95_mspt=60.0, exit_code=0)
        self.assertTrue(ok_60, f"Expected PASS with max_p95_mspt=60.0, got {reasons_60}")

        # Non-zero exit code must FAIL
        ok_rc, reasons_rc = qa.evaluate(require_selftest=True, require_stress=True, max_p95_mspt=60.0, exit_code=1)
        self.assertFalse(ok_rc)
        self.assertTrue(any("exit code" in r for r in reasons_rc))

        # Multi-line mod stacktrace frame must be caught as fatal
        qa.feed("\tat com.frierenflight.zoltraakcinematic.entity.GargantuaEntity.tick(GargantuaEntity.java:555)")
        ok_st, reasons_st = qa.evaluate(require_selftest=True, require_stress=True, max_p95_mspt=60.0, exit_code=0)
        self.assertFalse(ok_st)
        self.assertTrue(any("stacktrace" in r for r in reasons_st))

        # Multi-interface generic ICancellableEvent adaptation check
        generic_ev = (
            "import net.neoforged.bus.api.Event;\n"
            "import net.neoforged.bus.api.ICancellableEvent;\n"
            "public final class CustomEv<T> extends Event implements Comparable<T>, ICancellableEvent {\n"
            "}\n"
        )
        adapted_generic = bm.adapt_common_source_for_forge("CustomEv.java", generic_ev)
        self.assertIn("@Cancelable", adapted_generic)
        self.assertIn("implements Comparable<T>", adapted_generic)
        self.assertNotIn("ICancellableEvent", adapted_generic)


class TestStaticValidators(unittest.TestCase):
    def test_strip_glsl_comments_preserves_lines(self):
        src = "line1\n/* block\ncomment */\nline4 // trailing\nline5"
        stripped = bm.strip_glsl_comments(src)
        self.assertEqual(len(stripped.splitlines()), len(src.splitlines()))
        self.assertNotIn("block", stripped)
        self.assertNotIn("trailing", stripped)
        self.assertIn("line4", stripped)

    def test_veil_unsafe_ternary_detection(self):
        unsafe = (
            "#version 150\n"
            "float a = x * (cond ? 1.0 : 2.0);\n"
            "float b = (cond ? 1.0 : 2.0) + y;\n"
        )
        issues = bm.find_veil_unsafe_ternaries(unsafe)
        self.assertEqual([ln for ln, _ in issues], [2, 3])

        safe = (
            "#version 150\n"
            "// x * (cond ? 1.0 : 2.0) inside comment is ignored\n"
            "float factor = cond ? 1.0 : 2.0;\n"
            "float a = x * factor;\n"
        )
        self.assertEqual(bm.find_veil_unsafe_ternaries(safe), [])

    def test_unguarded_atan2_detection(self):
        bad = (
            "#version 150\n"
            "void main() {\n"
            "    float ang = atan(p.y, p.x);\n"
            "}\n"
        )
        self.assertEqual(len(bm.find_unguarded_atan2_calls(bad)), 1)

        good = (
            "#version 150\n"
            "void main() {\n"
            "    float ang = 0.0;\n"
            "    if (dot(p, p) > 1.0e-8) {\n"
            "        ang = atan(p.y, p.x);\n"
            "    }\n"
            "    float oneArg = atan(y / x);\n"
            "}\n"
        )
        self.assertEqual(bm.find_unguarded_atan2_calls(good), [])

    def test_inverted_smoothstep_detection(self):
        bad = (
            "#version 150\n"
            "void main() {\n"
            "    float barrierRadius = max(BarrierOrigin.w, max(ImpactPos.w, 1.0));\n"
            "    float blastRadius = mix(0.32, 0.68, pow(clamp(progress, 0.0, 1.0), 0.35));\n"
            "    float lobe = smoothstep(0.12, 0.82, f);\n"
            "    float edgeRadius = blastRadius * (0.38 + 0.76 * lobe);\n"
            "    float hitAge = max(BarrierState.y, 0.0);\n"
            "    float waveFrontR = hitAge * 0.24;\n"
            "    float swallowed = clamp(HoleState.w, 0.0, 10.0);\n"
            "    float massScale = 1.0 + min(swallowed * 0.014, 0.22);\n"
            "    float boundRadius = max(7.5, 6.2 * discScale + 1.5);\n"
            "    float a = smoothstep(1.0, 0.85, x);\n"
            "    float b = smoothstep(0.12, -0.10, sdf);\n"
            "    float c = smoothstep(0.5, 0.5, x);\n"
            "    float d = smoothstep(2.6 * baseScale, 0.95 * baseScale, r);\n"
            "    float e = smoothstep(smokeRadius, smokeRadius - 0.36, r);\n"
            "    float g = smoothstep(waveFrontR + 0.12, max(waveFrontR - 0.85, 0.0), impactDist);\n"
            "    float h = smoothstep(barrierRadius * 1.15, 0.15, impactDist);\n"
            "    float k = smoothstep(edgeRadius + 0.06, 0.02, shapedR);\n"
            "    float m = smoothstep(boundRadius * 1.15, 0.35 * massScale, impactR);\n"
            "    float two = smoothstep(0.16, 0.02, s) * smoothstep(0.88, 0.25, r);\n"
            "}\n"
        )
        issues = bm.find_inverted_smoothstep_calls(bad)
        self.assertEqual([ln for ln, _ in issues], [12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 21])

        good = (
            "#version 150\n"
            "void main() {\n"
            "    // smoothstep(1.0, 0.0, x) in comment must be ignored\n"
            "    float a = 1.0 - smoothstep(0.85, 1.0, x);\n"
            "    float b = 1.0 - smoothstep(-0.10, 0.12, sdf);\n"
            "    float c = smoothstep(-pxW, pxW, d);\n"
            "    float d = smoothstep(max(0.0, w - aa * 0.45), w + aa, abs(dist));\n"
            "    float e = smoothstep(0.88 - stressMask * 0.92, 0.96 - stressMask * 0.82, v);\n"
            "    float f = smoothstep(erodeCut * 0.62, erodeCut + 0.30, n);\n"
            "    float g = smoothstep(0.86 - min(fwR * 0.5, 0.08), 0.98, r);\n"
            "    float h = smoothstep(decayPinch * 0.44, 1.0, facing);\n"
            "    float k = smoothstep(-0.25 * boundRadius, 0.35 * boundRadius, along);\n"
            "}\n"
        )
        self.assertEqual(bm.find_inverted_smoothstep_calls(good), [])

    def test_lang_placeholders_and_vanilla_damage_ids(self):
        self.assertEqual(bm.extract_lang_placeholders("Power: %s%% (%1$s / %.0f)"), ['%s', '%1$s', '%.0f'])
        self.assertEqual(bm.extract_lang_placeholders("100%% safe (+20% Cast Speed, 40% to 250%)"), [])
        self.assertIn("explosion", bm.VANILLA_DAMAGE_MESSAGE_IDS)
        self.assertNotIn("zoltraak_cinematic.explosion", bm.VANILLA_DAMAGE_MESSAGE_IDS)
        self.assertNotIn("gargantua", bm.VANILLA_DAMAGE_MESSAGE_IDS)


class TestBufferSourceBytecodeVerifier(unittest.TestCase):
    """Positive and negative mutation tests for BytecodeLinkVerifier's ASM stale-VertexConsumer detector."""

    STUBS = {
        "net/minecraft/client/renderer/RenderType.java": (
            "package net.minecraft.client.renderer;\n"
            "public class RenderType {}\n"
        ),
        "com/mojang/blaze3d/vertex/VertexConsumer.java": (
            "package com.mojang.blaze3d.vertex;\n"
            "public interface VertexConsumer { VertexConsumer addVertex(float x, float y, float z); }\n"
        ),
        "net/minecraft/client/renderer/MultiBufferSource.java": (
            "package net.minecraft.client.renderer;\n"
            "import com.mojang.blaze3d.vertex.VertexConsumer;\n"
            "public interface MultiBufferSource {\n"
            "    VertexConsumer getBuffer(RenderType type);\n"
            "    class BufferSource implements MultiBufferSource {\n"
            "        public VertexConsumer getBuffer(RenderType type) { return null; }\n"
            "        public void endBatch(RenderType type) {}\n"
            "        public void endBatch() {}\n"
            "    }\n"
            "}\n"
        ),
        "com/frierenflight/zoltraakcinematic/client/renderer/ZoltraakRenderPass.java": (
            "package com.frierenflight.zoltraakcinematic.client.renderer;\n"
            "import net.minecraft.client.renderer.MultiBufferSource;\n"
            "import net.minecraft.client.renderer.RenderType;\n"
            "public final class ZoltraakRenderPass {\n"
            "    public static void endBatchWithBloom(MultiBufferSource b, RenderType t, float s) {}\n"
            "}\n"
        ),
    }

    def _run_verifier_on_synthetic(self, renderer_methods_java):
        out_dir, asm_cp, err = bm._ensure_bytecode_verifier_compiled()
        self.assertIsNone(err, f"Failed to compile BytecodeLinkVerifier: {err}")

        with tempfile.TemporaryDirectory() as td:
            src_dir = os.path.join(td, "src")
            cls_dir = os.path.join(td, "cls")
            os.makedirs(cls_dir, exist_ok=True)
            java_files = []
            for rel, content in self.STUBS.items():
                fp = os.path.join(src_dir, rel)
                os.makedirs(os.path.dirname(fp), exist_ok=True)
                with open(fp, "w", encoding="utf-8") as f:
                    f.write(content)
                java_files.append(fp)

            synth_path = os.path.join(src_dir, "com", "test", "SyntheticRenderer.java")
            os.makedirs(os.path.dirname(synth_path), exist_ok=True)
            with open(synth_path, "w", encoding="utf-8") as f:
                f.write(
                    "package com.test;\n"
                    "import com.frierenflight.zoltraakcinematic.client.renderer.ZoltraakRenderPass;\n"
                    "import com.mojang.blaze3d.vertex.VertexConsumer;\n"
                    "import net.minecraft.client.renderer.MultiBufferSource;\n"
                    "import net.minecraft.client.renderer.RenderType;\n"
                    "public final class SyntheticRenderer {\n"
                    "    private static void emitPair(VertexConsumer a, VertexConsumer b) {\n"
                    "        b.addVertex(0f, 0f, 0f); a.addVertex(1f, 0f, 0f);\n"
                    "    }\n"
                    + renderer_methods_java
                    + "}\n"
                )
            java_files.append(synth_path)

            cmp_res = subprocess.run(
                [bm.javac_path, "-g", "-source", "17", "-target", "17", "-d", cls_dir] + java_files,
                capture_output=True,
                text=True,
            )
            self.assertEqual(cmp_res.returncode, 0, f"Synthetic javac failed:\n{cmp_res.stderr}")

            jar_path = os.path.join(td, "synthetic.jar")
            with zipfile.ZipFile(jar_path, "w") as zf:
                zf.write(
                    os.path.join(cls_dir, "com", "test", "SyntheticRenderer.class"),
                    "com/test/SyntheticRenderer.class",
                )

            return subprocess.run(
                [
                    bm.java_path, "-cp", f"{out_dir}{os.pathsep}{asm_cp}",
                    "BytecodeLinkVerifier", "--buffer-lifecycle-only", "--mod-jar", jar_path,
                ],
                capture_output=True,
                text=True,
            )

    def test_detects_interleaved_getbuffer_crash1_pattern(self):
        res = self._run_verifier_on_synthetic(
            "    public static void buggyInterleaved(MultiBufferSource.BufferSource buffers, RenderType vortex, RenderType light) {\n"
            "        VertexConsumer vortexVc = buffers.getBuffer(vortex);\n"
            "        vortexVc.addVertex(0f, 0f, 0f);\n"
            "        VertexConsumer starVc = buffers.getBuffer(light);\n"
            "        for (int i = 0; i < 4; i++) {\n"
            "            emitPair(starVc, vortexVc);\n"
            "        }\n"
            "        buffers.endBatch(vortex);\n"
            "        buffers.endBatch(light);\n"
            "    }\n"
        )
        self.assertNotEqual(res.returncode, 0, f"Expected failure on interleaved getBuffer bug:\n{res.stdout}")
        self.assertIn("stale VertexConsumer", res.stdout)
        self.assertIn("buggyInterleaved", res.stdout)

    def test_detects_use_after_endbatch_and_loop_carried_endbatch(self):
        res_direct = self._run_verifier_on_synthetic(
            "    public static void buggyAfterEndBatch(MultiBufferSource.BufferSource buffers, RenderType t) {\n"
            "        VertexConsumer vc = buffers.getBuffer(t);\n"
            "        vc.addVertex(0f, 0f, 0f);\n"
            "        ZoltraakRenderPass.endBatchWithBloom(buffers, t, 1.0f);\n"
            "        vc.addVertex(1f, 0f, 0f);\n"
            "    }\n"
        )
        self.assertNotEqual(res_direct.returncode, 0, f"Expected failure on use-after-endBatch:\n{res_direct.stdout}")
        self.assertIn("buggyAfterEndBatch", res_direct.stdout)

        res_loop = self._run_verifier_on_synthetic(
            "    public static void buggyLoopEndBatch(MultiBufferSource.BufferSource buffers, RenderType t) {\n"
            "        VertexConsumer vc = buffers.getBuffer(t);\n"
            "        for (int i = 0; i < 3; i++) {\n"
            "            vc.addVertex(i, 0f, 0f);\n"
            "            ZoltraakRenderPass.endBatchWithBloom(buffers, t, 1.0f);\n"
            "        }\n"
            "    }\n"
        )
        self.assertNotEqual(res_loop.returncode, 0, f"Expected failure on loop-carried endBatch:\n{res_loop.stdout}")
        self.assertIn("buggyLoopEndBatch", res_loop.stdout)

    def test_allows_separated_passes_slot_reuse_and_exclusive_ternary(self):
        res = self._run_verifier_on_synthetic(
            "    public static void safeSeparated(MultiBufferSource.BufferSource buffers, RenderType vortex, RenderType light) {\n"
            "        {\n"
            "            VertexConsumer vortexVc = buffers.getBuffer(vortex);\n"
            "            vortexVc.addVertex(0f, 0f, 0f);\n"
            "            ZoltraakRenderPass.endBatchWithBloom(buffers, vortex, 1.0f);\n"
            "        }\n"
            "        {\n"
            "            String reusedSlot = \"safe\";\n"
            "            if (reusedSlot.length() == 0) return;\n"
            "        }\n"
            "        VertexConsumer starVc = buffers.getBuffer(light);\n"
            "        starVc.addVertex(1f, 0f, 0f);\n"
            "        ZoltraakRenderPass.endBatchWithBloom(buffers, light, 1.0f);\n"
            "    }\n"
            "    public static void safeExclusiveTernary(MultiBufferSource.BufferSource buffers, boolean iris, RenderType tIris, RenderType tNormal) {\n"
            "        VertexConsumer activeIrisVc = iris ? buffers.getBuffer(tIris) : null;\n"
            "        for (int i = 0; i < 3; i++) {\n"
            "            VertexConsumer cur = iris ? activeIrisVc : buffers.getBuffer(tNormal);\n"
            "            if (cur != null) cur.addVertex(i, 0f, 0f);\n"
            "        }\n"
            "        if (iris) buffers.endBatch(tIris); else buffers.endBatch(tNormal);\n"
            "    }\n"
        )
        self.assertEqual(res.returncode, 0, f"Expected zero false positives on safe renderers:\n{res.stdout}\n{res.stderr}")


class TestDedicatedServerDistLeakVerifier(unittest.TestCase):
    """Positive and negative mutation tests for BytecodeLinkVerifier's dedicated-server dist-leak check (Crash #2)."""

    STUBS = {
        "net/minecraft/client/gui/screens/Screen.java": (
            "package net.minecraft.client.gui.screens;\n"
            "public class Screen {}\n"
        ),
        "net/minecraft/client/Minecraft.java": (
            "package net.minecraft.client;\n"
            "public final class Minecraft { public static Minecraft getInstance() { return null; } }\n"
        ),
        "com/mojang/blaze3d/vertex/PoseStack.java": (
            "package com.mojang.blaze3d.vertex;\n"
            "public class PoseStack {}\n"
        ),
        "net/neoforged/neoforge/client/gui/IConfigScreenFactory.java": (
            "package net.neoforged.neoforge.client.gui;\n"
            "import net.minecraft.client.gui.screens.Screen;\n"
            "@FunctionalInterface\n"
            "public interface IConfigScreenFactory { Screen createScreen(Object container, Screen parent); }\n"
        ),
        "com/frierenflight/zoltraakcinematic/client/gui/FakeConfigScreen.java": (
            "package com.frierenflight.zoltraakcinematic.client.gui;\n"
            "import net.minecraft.client.gui.screens.Screen;\n"
            "public class FakeConfigScreen extends Screen { public FakeConfigScreen(Screen parent) {} }\n"
        ),
        "com/test/FakeContainer.java": (
            "package com.test;\n"
            "import java.util.function.Supplier;\n"
            "public class FakeContainer {\n"
            "    public <T> void registerExtensionPoint(Class<T> cls, T ext) {}\n"
            "    public <T> void registerLazy(Class<T> cls, Supplier<T> sup) {}\n"
            "}\n"
        ),
    }

    def _run_dist_verifier(self, extra_sources, jar_class_prefixes=("com/frierenflight/", "com/test/"), mixin_json=None):
        out_dir, asm_cp, err = bm._ensure_bytecode_verifier_compiled()
        self.assertIsNone(err, f"Failed to compile BytecodeLinkVerifier: {err}")

        with tempfile.TemporaryDirectory() as td:
            src_dir = os.path.join(td, "src")
            cls_dir = os.path.join(td, "cls")
            os.makedirs(cls_dir, exist_ok=True)
            java_files = []
            all_sources = dict(self.STUBS)
            all_sources.update(extra_sources)
            for rel, content in all_sources.items():
                fp = os.path.join(src_dir, rel)
                os.makedirs(os.path.dirname(fp), exist_ok=True)
                with open(fp, "w", encoding="utf-8") as f:
                    f.write(content)
                java_files.append(fp)

            cmp_res = subprocess.run(
                [bm.javac_path, "-g", "-source", "17", "-target", "17", "-d", cls_dir] + java_files,
                capture_output=True,
                text=True,
            )
            self.assertEqual(cmp_res.returncode, 0, f"Synthetic javac failed:\n{cmp_res.stderr}")

            jar_path = os.path.join(td, "dist_test.jar")
            with zipfile.ZipFile(jar_path, "w") as zf:
                for root, _, files in os.walk(cls_dir):
                    for fname in files:
                        if not fname.endswith(".class"):
                            continue
                        full = os.path.join(root, fname)
                        rel = os.path.relpath(full, cls_dir).replace(os.sep, "/")
                        if any(rel.startswith(p) for p in jar_class_prefixes):
                            zf.write(full, rel)
                if mixin_json is not None:
                    zf.writestr("test.mixins.json", json.dumps(mixin_json))

            cmd = [
                bm.java_path, "-cp", f"{out_dir}{os.pathsep}{asm_cp}",
                "BytecodeLinkVerifier", "--dist-leak-only", "--mod-jar", jar_path,
            ]
            if mixin_json is not None:
                cmd.extend(["--mixin-config", "test.mixins.json"])
            return subprocess.run(cmd, capture_output=True, text=True)

    def test_detects_crash2_lambda_screen_leak_on_mod_class(self):
        # Exact Crash #2 (v2.0.0) reproduction: lambda directly in @Mod constructor puts Screen into synthetic method desc
        res = self._run_dist_verifier({
            "com/test/LeakyModEntrypoint.java": (
                "package com.test;\n"
                "import com.frierenflight.zoltraakcinematic.client.gui.FakeConfigScreen;\n"
                "import net.neoforged.neoforge.client.gui.IConfigScreenFactory;\n"
                "public class LeakyModEntrypoint {\n"
                "    public LeakyModEntrypoint(FakeContainer container, boolean isClient) {\n"
                "        if (isClient) {\n"
                "            container.registerExtensionPoint(IConfigScreenFactory.class,\n"
                "                    (c, parentScreen) -> new FakeConfigScreen(parentScreen));\n"
                "        }\n"
                "    }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(res.returncode, 0, f"Expected dist-leak failure on v2.0.0 lambda Screen leak:\n{res.stdout}")
        self.assertIn("net/minecraft/client/gui/screens/Screen", res.stdout)
        self.assertIn("LeakyModEntrypoint", res.stdout)

    def test_detects_direct_client_api_and_clinit_bridge_leaks(self):
        res_direct = self._run_dist_verifier({
            "com/test/LeakyCommonEntity.java": (
                "package com.test;\n"
                "import com.mojang.blaze3d.vertex.PoseStack;\n"
                "import net.minecraft.client.Minecraft;\n"
                "public class LeakyCommonEntity {\n"
                "    public void tick(boolean clientSide) {\n"
                "        if (clientSide) {\n"
                "            Minecraft mc = Minecraft.getInstance();\n"
                "            PoseStack ps = new PoseStack();\n"
                "            if (mc == null || ps == null) return;\n"
                "        }\n"
                "    }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(res_direct.returncode, 0, f"Expected failure on direct Minecraft/PoseStack leak:\n{res_direct.stdout}")
        self.assertIn("net/minecraft/client/Minecraft", res_direct.stdout)
        self.assertIn("com/mojang/blaze3d/vertex/PoseStack", res_direct.stdout)

        res_clinit = self._run_dist_verifier({
            "com/test/LeakyStaticInit.java": (
                "package com.test;\n"
                "public class LeakyStaticInit {\n"
                "    static { ClientHandler.touch(); }\n"
                "    private static final class ClientHandler {\n"
                "        private static void touch() { net.minecraft.client.Minecraft.getInstance(); }\n"
                "    }\n"
                "}\n"
            ),
        })
        self.assertNotEqual(res_clinit.returncode, 0, f"Expected failure when <clinit> touches ClientHandler:\n{res_clinit.stdout}")
        self.assertIn("static initializer invokes client bridge", res_clinit.stdout)

    def test_allows_client_packages_and_lazy_client_bridges(self):
        res = self._run_dist_verifier({
            "com/test/SafeModEntrypoint.java": (
                "package com.test;\n"
                "public class SafeModEntrypoint {\n"
                "    public SafeModEntrypoint(FakeContainer container, boolean isClient) {\n"
                "        if (isClient) {\n"
                "            ClientSetup.register(container);\n"
                "        }\n"
                "    }\n"
                "    private static final class ClientSetup {\n"
                "        private static void register(FakeContainer container) {\n"
                "            container.registerExtensionPoint(\n"
                "                    net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,\n"
                "                    (c, parentScreen) -> new com.frierenflight.zoltraakcinematic.client.gui.FakeConfigScreen(parentScreen));\n"
                "        }\n"
                "    }\n"
                "}\n"
            ),
            "com/test/SafeCommonEntity.java": (
                "package com.test;\n"
                "public class SafeCommonEntity {\n"
                "    public void tick(boolean isClient) {\n"
                "        if (isClient) ClientHandler.onClientTick(this);\n"
                "    }\n"
                "    private static final class ClientHandler {\n"
                "        private static void onClientTick(SafeCommonEntity e) {\n"
                "            net.minecraft.client.Minecraft.getInstance();\n"
                "        }\n"
                "    }\n"
                "}\n"
            ),
        })
        self.assertEqual(res.returncode, 0, f"Expected zero false positives on guarded ClientSetup/ClientHandler:\n{res.stdout}\n{res.stderr}")

    def test_mixin_client_vs_common_dist_boundary(self):
        client_only_cfg = {
            "package": "com.test.mixin",
            "client": ["SafeClientMixin"],
            "mixins": [],
        }
        res_ok = self._run_dist_verifier(
            {
                "com/test/mixin/SafeClientMixin.java": (
                    "package com.test.mixin;\n"
                    "public class SafeClientMixin {\n"
                    "    void hook() { net.minecraft.client.Minecraft.getInstance(); }\n"
                    "}\n"
                ),
            },
            mixin_json=client_only_cfg,
        )
        self.assertEqual(res_ok.returncode, 0, f"Client-only mixin must be exempt:\n{res_ok.stdout}")

        common_mixin_cfg = {
            "package": "com.test.mixin",
            "client": [],
            "mixins": ["LeakyCommonMixin"],
        }
        res_bad = self._run_dist_verifier(
            {
                "com/test/mixin/LeakyCommonMixin.java": (
                    "package com.test.mixin;\n"
                    "public class LeakyCommonMixin {\n"
                    "    void hook() { net.minecraft.client.Minecraft.getInstance(); }\n"
                    "}\n"
                ),
            },
            mixin_json=common_mixin_cfg,
        )
        self.assertNotEqual(res_bad.returncode, 0, f"Common mixin referencing Minecraft must fail:\n{res_bad.stdout}")
        self.assertIn("LeakyCommonMixin", res_bad.stdout)


class TestProgressionRecipesAndFocusTags(unittest.TestCase):
    def test_all_recipes_adapt_cleanly_and_drop_legacy_bottlenecks(self):
        recipe_dir = os.path.join(bm.BASE_DIR, 'src', 'main', 'resources', 'data', bm.MOD_ID, 'recipe')
        actual = sorted(f[:-5] for f in os.listdir(recipe_dir) if f.endswith('.json'))
        self.assertEqual(actual, sorted(bm.EXPECTED_RECIPES))
        self.assertEqual(len(actual), 20)

        forbidden_ingredients = {
            'irons_spellbooks:silver_ring',
            'irons_spellbooks:frosted_helve',
            'minecraft:dragon_egg',
        }
        for name in actual:
            rpath = os.path.join(recipe_dir, f'{name}.json')
            with open(rpath, 'rb') as rf:
                raw = rf.read()
            neo_data = json.loads(raw.decode('utf-8'))
            self.assertIn('id', neo_data.get('result', {}), f"{name}: missing result.id")
            for k, entry in neo_data.get('key', {}).items():
                item_id = entry.get('item', '')
                self.assertNotIn(item_id, forbidden_ingredients, f"{name}: key {k} uses forbidden ingredient {item_id}")
            forge_data = json.loads(bm.adapt_recipe_for_forge(raw).decode('utf-8'))
            self.assertIn('item', forge_data.get('result', {}), f"{name}: Forge adaptation missing result.item")
            self.assertNotIn('id', forge_data.get('result', {}), f"{name}: Forge adaptation left result.id")

    def test_focus_tags_match_across_neoforge_and_forge(self):
        pairs = [
            ('ordinary_magic_focus.json', 'zoltraak_cinematic:arcane_mana_crystal', 'minecraft:nether_star'),
            ('black_hole_focus.json', 'zoltraak_cinematic:singularity_shard', 'minecraft:dragon_egg'),
        ]
        for fname, expected_item, legacy_item in pairs:
            neo_path = os.path.join(bm.BASE_DIR, 'src', 'main', 'resources', 'data', bm.MOD_ID, 'tags', 'item', fname)
            fg_path = os.path.join(bm.BASE_DIR, 'forge', 'src', 'main', 'resources', 'data', bm.MOD_ID, 'tags', 'items', fname)
            for label, path in (('neoforge', neo_path), ('forge', fg_path)):
                with open(path, 'r', encoding='utf-8') as f:
                    vals = set(json.load(f).get('values', []))
                self.assertIn(expected_item, vals, f"{label} {fname} missing {expected_item}")
                self.assertNotIn(legacy_item, vals, f"{label} {fname} still contains legacy {legacy_item}")

    def test_on_datapack_sync_event_adapts_for_forge(self):
        adapted = bm.adapt_common_source_for_forge(
            'ZoltraakServerSelfTest.java',
            'import net.neoforged.neoforge.event.OnDatapackSyncEvent;',
        )
        self.assertEqual(adapted, 'import net.minecraftforge.event.OnDatapackSyncEvent;')
        self.assertNotIn('neoforged', adapted)

    def test_scroll_recipes_output_inscribable_iss_scroll_and_adapt_components_to_nbt(self):
        expected = {
            'convergent_zoltraak_scroll': 'zoltraak_cinematic:convergent_zoltraak',
            'corrupted_convergent_zoltraak_scroll': 'zoltraak_cinematic:corrupted_convergent_zoltraak',
            'explosion_scroll': 'zoltraak_cinematic:explosion',
            'gargantua_scroll': 'zoltraak_cinematic:gargantua',
            'corrupted_zoltraak_scroll': 'zoltraak_cinematic:corrupted_zoltraak',
            'corrupted_barrage_scroll': 'zoltraak_cinematic:corrupted_barrage',
            'mirror_refraction_scroll': 'zoltraak_cinematic:mirror_refraction',
            'mirror_clone_scroll': 'zoltraak_cinematic:mirror_clone',
        }
        recipe_root = os.path.join(bm.BASE_DIR, 'src', 'main', 'resources', 'data', bm.MOD_ID, 'recipe')
        for rname, spell_id in expected.items():
            with open(os.path.join(recipe_root, f'{rname}.json'), 'rb') as rf:
                raw = rf.read()
            neo_res = json.loads(raw.decode('utf-8'))['result']
            self.assertEqual(neo_res.get('id'), 'irons_spellbooks:scroll', rname)
            neo_sc = neo_res.get('components', {}).get('irons_spellbooks:spell_container', {})
            self.assertEqual(neo_sc.get('maxSpells'), 1, rname)
            self.assertFalse(neo_sc.get('spellWheel'), rname)
            self.assertFalse(neo_sc.get('mustEquip'), rname)
            self.assertNotIn('improved', neo_sc, rname)
            self.assertEqual(neo_sc.get('data'), [{'id': spell_id, 'index': 0, 'level': 1, 'locked': True}], rname)

            fg_res = json.loads(bm.adapt_recipe_for_forge(raw).decode('utf-8'))['result']
            self.assertEqual(fg_res.get('item'), 'irons_spellbooks:scroll', rname)
            self.assertNotIn('id', fg_res, rname)
            self.assertNotIn('components', fg_res, rname)
            self.assertEqual(fg_res.get('nbt'), neo_res.get('components'), rname)

    def test_hud_and_tooltip_renderers_adapt_cleanly_for_forge_and_atlases_pass_alpha(self):
        hud_path = os.path.join(
            bm.BASE_DIR, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic',
            'client', 'gui', 'ZoltraakHudRenderer.java',
        )
        with open(hud_path, 'r', encoding='utf-8') as f:
            hud_adapted = bm.adapt_common_source_for_forge('ZoltraakHudRenderer.java', f.read())
        self.assertNotIn('net.neoforged', hud_adapted)
        self.assertIn('import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;', hud_adapted)
        self.assertIn('import net.minecraftforge.client.event.RenderGuiEvent;', hud_adapted)
        self.assertIn('ModCinematicMobEffects.FLIGHT.get()', hud_adapted)
        self.assertIn('getAttributeValue(AttributeRegistry.MAX_MANA.get())', hud_adapted)

        tt_path = os.path.join(
            bm.BASE_DIR, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic',
            'client', 'gui', 'ZoltraakTooltipRenderer.java',
        )
        with open(tt_path, 'r', encoding='utf-8') as f:
            tt_adapted = bm.adapt_common_source_for_forge('ZoltraakTooltipRenderer.java', f.read())
        self.assertNotIn('net.neoforged', tt_adapted)
        self.assertIn('import net.minecraftforge.client.event.RenderTooltipEvent;', tt_adapted)

        from PIL import Image
        specs = [
            (os.path.join('textures', 'gui', 'zoltraak_hud.png'), (256, 256), None),
            (os.path.join('textures', 'gui', 'spiegel_hud.png'), (256, 128), None),
            (os.path.join('textures', 'gui', 'tooltip_frames.png'), (128, 256), None),
            (os.path.join('textures', 'mob_effect', 'flight.png'), (32, 32), 24),
        ]
        tex_root = os.path.join(bm.BASE_DIR, 'src', 'main', 'resources', 'assets', bm.MOD_ID)
        for rel, expected_size, max_colors in specs:
            full = os.path.join(tex_root, rel)
            with Image.open(full) as im:
                rgba = im.convert('RGBA')
                self.assertEqual(rgba.size, expected_size, f"{rel} size mismatch")
                colors = set()
                semi_alpha = 0
                for r, g, b, a in rgba.getdata():
                    if a == 0:
                        continue
                    if a < 255:
                        semi_alpha += 1
                    colors.add((r, g, b))
                self.assertEqual(semi_alpha, 0, f"{rel} must use strict binary alpha")
                if max_colors is not None:
                    self.assertLessEqual(len(colors), max_colors, f"{rel} exceeded color budget")

    def test_spiegel_phase_a_forge_adaptation_and_loot_path(self):
        # 1. Verify Spiegel entity classes adapt attributes, SynchedEntityData, and dropCustomDeathLoot
        sample_entity = (
            'public class MirrorCloneEntity {\n'
            '    protected void defineSynchedData(SynchedEntityData.Builder builder) {\n'
            '        super.defineSynchedData(builder);\n'
            '        builder.define(DATA_SLIM, false);\n'
            '    }\n'
            '    void x() {\n'
            '        .add(AttributeRegistry.MAX_MANA, 2000.0);\n'
            '        .add(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER, 1.0);\n'
            '        this.getAttribute(AttributeRegistry.SPELL_POWER);\n'
            '        this.getAttribute(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER);\n'
            '    }\n'
            '}\n'
        )
        adapted = bm.adapt_common_source_for_forge('MirrorCloneEntity.java', sample_entity)
        self.assertIn('protected void defineSynchedData()', adapted)
        self.assertIn('this.entityData.define(DATA_SLIM, false);', adapted)
        self.assertIn('AttributeRegistry.MAX_MANA.get(), 2000.0', adapted)
        self.assertIn('ModCinematicAttributes.ZOLTRAAK_SPELL_POWER.get(), 1.0', adapted)
        self.assertIn('getAttribute(AttributeRegistry.SPELL_POWER.get())', adapted)
        self.assertIn('getAttribute(ModCinematicAttributes.ZOLTRAAK_SPELL_POWER.get())', adapted)

        core_sample = (
            'protected void dropCustomDeathLoot(net.minecraft.server.level.ServerLevel serverLevel, DamageSource damageSource, boolean recentlyHit) {\n'
            '    super.dropCustomDeathLoot(serverLevel, damageSource, recentlyHit);\n'
            '}\n'
        )
        core_adapted = bm.adapt_common_source_for_forge('SpiegelCoreEntity.java', core_sample)
        self.assertIn('protected void dropCustomDeathLoot(DamageSource damageSource, int looting, boolean recentlyHit)', core_adapted)
        self.assertIn('super.dropCustomDeathLoot(damageSource, looting, recentlyHit);', core_adapted)

        # 2. Verify Spiegel loot table & recipe paths convert cleanly for Forge 1.20.1
        self.assertEqual(
            bm.adapt_forge_resource_path('data/zoltraak_cinematic/loot_table/entities/spiegel_core.json'),
            'data/zoltraak_cinematic/loot_tables/entities/spiegel_core.json',
        )
        self.assertEqual(
            bm.adapt_forge_resource_path('data/zoltraak_cinematic/recipe/spiegel_pedestal.json'),
            'data/zoltraak_cinematic/recipes/spiegel_pedestal.json',
        )

        # 3. Verify Phase B First-Class Privilege is registered in Curios charm slot on both loaders
        for rel_charm in (
            os.path.join('src', 'main', 'resources', 'data', 'curios', 'tags', 'item', 'charm.json'),
            os.path.join('forge', 'src', 'main', 'resources', 'data', 'curios', 'tags', 'items', 'charm.json'),
        ):
            with open(os.path.join(bm.BASE_DIR, rel_charm), 'r', encoding='utf-8') as cf:
                vals = set(json.load(cf).get('values', []))
            self.assertIn('zoltraak_cinematic:first_class_privilege', vals, f"Missing charm tag in {rel_charm}")

    def test_spiegel_phase_c_shaders_geckolib_3d_pedestal_and_sfx(self):
        res_root = os.path.join(bm.BASE_DIR, 'src', 'main', 'resources', 'assets', bm.MOD_ID)

        # 1. Core Shaders: 32 total including mirror_clone, mirror_refraction & spiegel_core_sdf
        self.assertEqual(len(bm.CORE_SHADER_NAMES), 32)
        self.assertIn('mirror_clone', bm.CORE_SHADER_NAMES)
        self.assertIn('mirror_refraction', bm.CORE_SHADER_NAMES)
        self.assertIn('spiegel_core_sdf', bm.CORE_SHADER_NAMES)

        # 2. Full Raymarched SDF spiegel_core_sdf shader files exist; orphaned legacy GeckoLib core assets removed
        from PIL import Image
        for ext in ('.json', '.vsh', '.fsh'):
            sdf_path = os.path.join(res_root, 'shaders', 'core', f'spiegel_core_sdf{ext}')
            self.assertTrue(os.path.isfile(sdf_path), f"Missing {sdf_path}")
        for legacy_rel in (
            os.path.join('animations', 'entity', 'spiegel_core.animation.json'),
            os.path.join('textures', 'entity', 'spiegel_core.png'),
            os.path.join('textures', 'entity', 'spiegel_core_glowmask.png'),
            os.path.join('geo', 'entity', 'spiegel_core.geo.json'),
        ):
            self.assertFalse(os.path.isfile(os.path.join(res_root, legacy_rel)), f"Legacy file should stay deleted: {legacy_rel}")

        # 3. 3-state bespoke 3D spiegel_pedestal blockstate + valid 64x64 frieren_echo skin
        with open(os.path.join(res_root, 'blockstates', 'spiegel_pedestal.json'), 'r', encoding='utf-8') as f:
            variants = json.load(f).get('variants', {})
        self.assertEqual(variants['state=0']['model'], 'zoltraak_cinematic:block/spiegel_pedestal')
        self.assertEqual(variants['state=1']['model'], 'zoltraak_cinematic:block/spiegel_pedestal_active')
        self.assertEqual(variants['state=2']['model'], 'zoltraak_cinematic:block/spiegel_pedestal_dormant')
        with Image.open(os.path.join(res_root, 'textures', 'entity', 'frieren_echo.png')) as skin:
            self.assertEqual(skin.size, (64, 64))

        # 4. 6 custom Spiegel .ogg SFX files exist with valid OggS header
        for sfx in (
            'spiegel_awaken',
            'spiegel_shield_deflect',
            'spiegel_blindspot_chime',
            'spiegel_core_shatter',
            'mirror_refraction_cast',
            'mirror_clone_swap',
        ):
            ogg_path = os.path.join(res_root, 'sounds', f'{sfx}.ogg')
            self.assertTrue(os.path.isfile(ogg_path), f"Missing {ogg_path}")
            with open(ogg_path, 'rb') as sf:
                self.assertEqual(sf.read(4), b'OggS', f"Invalid OggS header in {sfx}.ogg")

    def test_spiegel_phase_d_verifier_invariants(self):
        # 1. Core verifier lists stay strictly aligned with v3.2.0 Spiegel + King's Tomb + Convergent Zoltraak scope
        self.assertEqual(len(bm.CORE_SHADER_NAMES), 32)
        self.assertEqual(len(bm.EXPECTED_RECIPES), 20)
        self.assertEqual(len(bm.BOUND_SCROLL_RECIPES), 8)
        self.assertEqual(len(bm.REQUIRED_ASSETS), 123)
        for req_model in (
            'assets/zoltraak_cinematic/models/item/spiegel_shard.json',
            'assets/zoltraak_cinematic/models/item/first_class_privilege.json',
            'assets/zoltraak_cinematic/models/item/spiegel_spawn_egg.json',
            'assets/zoltraak_cinematic/models/item/kings_tomb_locator.json',
            'assets/zoltraak_cinematic/models/item/kings_vault_door.json',
            'assets/zoltraak_cinematic/textures/entity/kings_vault_door_gate.png',
            'assets/zoltraak_cinematic/models/item/tomb_warded_stone.json',
            'assets/zoltraak_cinematic/models/item/corruption_core.json',
            'assets/zoltraak_cinematic/models/item/horn_of_corruption.json',
            'assets/zoltraak_cinematic/textures/item/corruption_core.png',
            'assets/zoltraak_cinematic/textures/item/horn_of_corruption.png',
            'assets/zoltraak_cinematic/textures/item/chronos_dilatation_watch_clean.png',
        ):
            self.assertIn(req_model, bm.REQUIRED_ASSETS)
        for removed in (
            'assets/zoltraak_cinematic/animations/entity/spiegel_core.animation.json',
            'assets/zoltraak_cinematic/textures/entity/spiegel_core.png',
            'assets/zoltraak_cinematic/textures/entity/spiegel_core_glowmask.png',
        ):
            self.assertNotIn(removed, bm.REQUIRED_ASSETS)

        # 2. Curios player -> charm entity slot binding present for both loaders
        ce_path = os.path.join(
            bm.BASE_DIR, 'src', 'main', 'resources', 'data', bm.MOD_ID,
            'curios', 'entities', 'zoltraak_entities.json',
        )
        self.assertTrue(os.path.isfile(ce_path), f"Missing {ce_path}")
        with open(ce_path, 'r', encoding='utf-8') as f:
            ce = json.load(f)
        self.assertIn('player', ce.get('entities', []))
        self.assertIn('charm', ce.get('slots', []))

        # 3. King's Tomb SFX .ogg files & worldgen JSONs exist
        res_root = os.path.join(bm.BASE_DIR, 'src', 'main', 'resources', 'assets', bm.MOD_ID)
        for sfx in ('kings_vault_locked', 'kings_vault_unseal'):
            ogg_path = os.path.join(res_root, 'sounds', f'{sfx}.ogg')
            self.assertTrue(os.path.isfile(ogg_path), f"Missing {ogg_path}")
            with open(ogg_path, 'rb') as sf:
                self.assertEqual(sf.read(4), b'OggS', f"Invalid OggS header in {sfx}.ogg")
        data_root = os.path.join(bm.BASE_DIR, 'src', 'main', 'resources', 'data', bm.MOD_ID)
        for rel in (
            'worldgen/structure/ruins_of_the_kings_tomb.json',
            'worldgen/structure_set/ruins_of_the_kings_tomb.json',
            'tags/worldgen/structure/kings_tomb.json',
            'loot_table/chests/kings_tomb_antechamber.json',
            'loot_table/chests/kings_tomb_treasury.json',
        ):
            self.assertTrue(os.path.isfile(os.path.join(data_root, rel)), f"Missing {rel}")

    def test_phase4_verifier_mutation_guards_and_relative_argfile(self):
        # 1. Relative @argfile succeeds with Thai + spaces path even under Cp1252 and MS874 JVM encodings
        for enc_flags in (
            ['-J-Dsun.jnu.encoding=Cp1252', '-J-Dfile.encoding=Cp1252'],
            ['-J-Dsun.jnu.encoding=MS874', '-J-Dfile.encoding=MS874'],
        ):
            with tempfile.TemporaryDirectory(prefix='zt test ') as td:
                sub = os.path.join(td, 'ทดสอบ_unicode', 'src')
                os.makedirs(sub, exist_ok=True)
                jf = os.path.join(sub, 'Sample.java')
                with open(jf, 'w', encoding='utf-8') as f:
                    f.write('public class Sample {}\n')
                af = os.path.join(td, 'sources.args')
                out_d = os.path.join(td, 'out')
                os.makedirs(out_d, exist_ok=True)
                bm._write_relative_argfile(af, [jf], sub)
                res = subprocess.run(
                    [bm.javac_path, '-encoding', 'UTF-8'] + enc_flags + ['-d', out_d, f'@{af}'],
                    cwd=sub,
                    capture_output=True,
                    text=True,
                    encoding='utf-8',
                    errors='replace',
                )
                self.assertEqual(res.returncode, 0, f"Relative @argfile failed under {enc_flags}: {res.stderr}")

        # 2. Forge path adaptation covers minecraft block tags & block loot tables
        self.assertEqual(
            bm.adapt_forge_resource_path('data/minecraft/tags/block/wither_immune.json'),
            'data/minecraft/tags/blocks/wither_immune.json',
        )
        self.assertEqual(
            bm.adapt_forge_resource_path('data/minecraft/tags/block/mineable/pickaxe.json'),
            'data/minecraft/tags/blocks/mineable/pickaxe.json',
        )
        self.assertEqual(
            bm.adapt_forge_resource_path('data/zoltraak_cinematic/loot_table/blocks/spiegel_pedestal.json'),
            'data/zoltraak_cinematic/loot_tables/blocks/spiegel_pedestal.json',
        )

        # 3. Chest loot table negative mutation tests (unknown mod item, wrong type, Forge set_components)
        bad_loot = {
            'type': 'minecraft:entity',
            'pools': [{'entries': [
                {'type': 'minecraft:item', 'name': 'zoltraak_cinematic:nonexistent_relic',
                 'functions': [{'function': 'minecraft:set_components'}]},
            ]}],
        }
        loot_errs = bm.validate_chest_loot_table(bad_loot, 'forge', allowed_mod_items={'spiegel_shard'})
        self.assertTrue(any('minecraft:chest' in e for e in loot_errs))
        self.assertTrue(any('nonexistent_relic' in e for e in loot_errs))
        self.assertTrue(any('set_components' in e for e in loot_errs))

        # 4. Worldgen negative mutation tests (min > max, negative salt, wrong tag target)
        wg_errs = bm.validate_worldgen_bundle(
            {'type': 'zoltraak_cinematic:wrong'},
            {'structures': [], 'placement': {'type': 'unique_ring', 'salt': -5, 'min_distance_blocks': 1800, 'max_distance_blocks': 1500}},
            {'values': []},
        )
        self.assertGreaterEqual(len(wg_errs), 5, f"Expected multiple worldgen errors, got {wg_errs}")

        # 5. Audio negative mutation tests (missing OggS header & stereo channel rejection)
        ok_hdr, _ = bm.inspect_ogg_bytes(b'NOT_OGG_DATA')
        self.assertFalse(ok_hdr)
        fake_stereo = b'OggS' + b'\x00' * 16 + b'\x01vorbis' + b'\x00\x00\x00\x00' + bytes([2]) + (44100).to_bytes(4, 'little')
        ok_st, msg_st = bm.inspect_ogg_bytes(fake_stereo)
        self.assertFalse(ok_st)
        self.assertIn('mono', msg_st)

        # 6. Duplicate JSON key detection & PNG alpha hygiene rejection
        with self.assertRaises(ValueError):
            bm.parse_json_no_dupes('{"a": 1, "a": 2}')

        import io
        from PIL import Image
        buf = io.BytesIO()
        im = Image.new('RGBA', (2, 2), (0, 0, 0, 0))
        im.putpixel((0, 0), (10, 20, 30, 0))
        im.putpixel((1, 1), (255, 255, 255, 128))
        im.save(buf, format='PNG')
        png_errs = bm.validate_png_alpha_hygiene(buf.getvalue(), check_binary_alpha=True)
        self.assertTrue(any('semi_alpha=1' in e for e in png_errs))
        self.assertTrue(any('dirty_transparent_rgb=1' in e for e in png_errs))

        # 7. GLSL lint negative mutation tests (pow(neg/0), dFdx after discard, unguarded normalize sum)
        bad_pow = 'float a = pow(clamp(1.0 - facing, 0.0, 1.0), 2.1);\nfloat b = exp(-pow((r - w) / 0.1, 2.0));\n'
        self.assertEqual([ln for ln, _ in bm.find_glsl_unsafe_pow_calls(bad_pow)], [1, 2])
        bad_df = 'void main() { if (m <= 0.0) { discard; } vec3 dx = dFdx(pos); }\n'
        self.assertEqual(len(bm.find_glsl_derivatives_after_discard(bad_df)), 1)
        bad_norm = 'void main() { vec3 h = normalize(keyDir + viewDir); }\n'
        self.assertEqual(len(bm.find_glsl_unguarded_normalize_sum(bad_norm)), 1)

        # 8. KingsVaultDoorBlock RenderShape invariant negative test
        with tempfile.TemporaryDirectory() as td:
            nf_p = os.path.join(td, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'block', 'KingsVaultDoorBlock.java')
            fg_p = os.path.join(td, 'forge', 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', 'block', 'KingsVaultDoorBlock.java')
            os.makedirs(os.path.dirname(nf_p), exist_ok=True)
            os.makedirs(os.path.dirname(fg_p), exist_ok=True)
            with open(nf_p, 'w', encoding='utf-8') as f:
                f.write('public class KingsVaultDoorBlock {}')
            with open(fg_p, 'w', encoding='utf-8') as f:
                f.write('public class KingsVaultDoorBlock { public RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; } }')
            rep = bm._Reporter()
            bm._verify_kings_vault_door_render_shape(rep, base_dir=td)
            self.assertFalse(rep.all_passed)

    def test_convergent_zoltraak_assets_and_forge_adaptation(self):
        for rel in (
            'assets/zoltraak_cinematic/textures/gui/spell_icons/convergent_zoltraak.png',
            'assets/zoltraak_cinematic/textures/gui/spell_icons/corrupted_convergent_zoltraak.png',
            'assets/zoltraak_cinematic/models/item/scroll_convergent_zoltraak.json',
            'assets/zoltraak_cinematic/models/item/scroll_corrupted_convergent_zoltraak.json',
            'assets/zoltraak_cinematic/textures/item/scroll_convergent_zoltraak.png',
            'assets/zoltraak_cinematic/textures/item/scroll_convergent_zoltraak.png.mcmeta',
            'assets/zoltraak_cinematic/textures/item/scroll_corrupted_convergent_zoltraak.png',
            'assets/zoltraak_cinematic/textures/item/scroll_corrupted_convergent_zoltraak.png.mcmeta',
        ):
            self.assertIn(rel, bm.REQUIRED_ASSETS)
            full = os.path.join(bm.BASE_DIR, 'src', 'main', 'resources', *rel.split('/'))
            self.assertTrue(os.path.isfile(full), f"Missing asset {rel}")

        for fname, rel_java in (
            ('ZoltraakChargeEvents.java', os.path.join('event', 'ZoltraakChargeEvents.java')),
            ('ZoltraakChargeCircleEntity.java', os.path.join('entity', 'ZoltraakChargeCircleEntity.java')),
            ('ZoltraakCinematicClientEvents.java', os.path.join('client', 'ZoltraakCinematicClientEvents.java')),
        ):
            fpath = os.path.join(bm.BASE_DIR, 'src', 'main', 'java', 'com', 'frierenflight', 'zoltraakcinematic', rel_java)
            with open(fpath, 'r', encoding='utf-8') as f:
                adapted = bm.adapt_common_source_for_forge(fname, f.read())
            self.assertNotIn('net.neoforged', adapted, f"Forge adaptation left net.neoforged in {fname}")


if __name__ == '__main__':
    unittest.main()
