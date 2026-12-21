# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""Unit tests for build_multiloader.py source/resource/shader adaptations and static validators."""

import json
import os
import sys
import tempfile
import unittest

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

    def test_lang_placeholders_and_vanilla_damage_ids(self):
        self.assertEqual(bm.extract_lang_placeholders("Power: %s%% (%1$s / %.0f)"), ['%s', '%1$s', '%.0f'])
        self.assertEqual(bm.extract_lang_placeholders("100%% safe (+20% Cast Speed, 40% to 250%)"), [])
        self.assertIn("explosion", bm.VANILLA_DAMAGE_MESSAGE_IDS)
        self.assertNotIn("zoltraak_cinematic.explosion", bm.VANILLA_DAMAGE_MESSAGE_IDS)
        self.assertNotIn("gargantua", bm.VANILLA_DAMAGE_MESSAGE_IDS)


if __name__ == '__main__':
    unittest.main()
