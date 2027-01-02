# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""Clean-room zero-pip build & verification orchestrator for
Zoltraak: Cinematic Edition v4.0 (MC 26.4 / JDK 25 / NeoForge 26.4 / Vulkan Renderpearl).

Implements all 6 Hard Gates:
  1. JDK 25 Unobfuscated Compilation Gate (--release 25, major 69)
  2. Offline Dual-Macro SPIR-V Hard Gate (glslc --target-env=vulkan1.2, with & without
     -DRENDERPEARL_DEPTH_IS_ZERO_TO_ONE, plus static Vulkan GLSL safety rules)
  3. Shader <-> RenderPipeline Sync Gate
  4. BytecodeLinkVerifierV4 Gate (OW2 ASM 9.11, Zero-GL / Zero-Legacy / Dist-Leak / Renderpearl lifecycle)
  5. MC 26.4 Asset, Client Item Definition (items/*.json), Lang Parity, Sound, Data & Legal Bundle Gate
  6. Pure-Java Unit Tests (zero Minecraft/NeoForge JARs) + Python Unit/Mutation Tests
"""

import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import unittest
import zipfile

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
MOD_ID = "zoltraak_cinematic"
MOD_VERSION = "4.0.0-beta.1"
MC_VERSION = "26.4"
JAR_NAME = f"{MOD_ID}-neoforge-{MC_VERSION}-{MOD_VERSION}.jar"
EXPECTED_JAVA_MAJOR = 69  # Java 25

DEFAULT_JDK25_HOME = r"C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot"
DEFAULT_GLSLC_PATH = r"C:\VulkanSDK\1.4.370.0\Bin\glslc.exe"
DEFAULT_DEPLOY_DIR = r"F:\CurseForge\Instances\26.4\mods"

# Phase 5 locked completeness invariants (zero bootstrap fallbacks)
CORE_SHADER_NAMES = (
    "barrage_fx",
    "black_magic_circle",
    "cinematic_abyssal_beam",
    "cinematic_flare",
    "cinematic_great_abyssal",
    "cinematic_great_photon",
    "cinematic_photon_beam",
    "cinematic_plasma_plume",
    "cinematic_singularity_corona",
    "defense_barrier",
    "explosion_dome",
    "explosion_dust_wave",
    "explosion_post",
    "explosion_pyroclast",
    "explosion_vortex_ring",
    "gargantua",
    "gargantua_bloom_down",
    "gargantua_bloom_up",
    "gargantua_composite",
    "gargantua_disk_preview",
    "gargantua_sphere_preview",
    "magic_circle",
    "mirror_clone",
    "mirror_refraction",
    "rapid_zoltraak_bullet",
    "spiegel_core_sdf",
    "unsealing_fire_column",
    "unsealing_magic_circle",
    "zoltraak_blast_dome",
    "zoltraak_impact",
    "zoltraak_impact_frame",
    "zoltraak_pyroclast",
)

EXPECTED_CLIENT_ITEM_DEFS = (
    "arcane_mana_crystal",
    "chronos_dilatation_watch",
    "corrupted_barrage_scroll",
    "corrupted_zoltraak_scroll",
    "corruption_core",
    "elder_sage_grimoire",
    "explosion_scroll",
    "first_class_privilege",
    "frieren_staff",
    "gargantua_scroll",
    "horn_of_corruption",
    "kings_tomb_locator",
    "kings_vault_door",
    "mana_concealment_pendant",
    "mirror_lotus_ring",
    "ordinary_grimoire",
    "qual_sealing_stone",
    "qual_spawn_egg",
    "singularity_shard",
    "spell_scroll",
    "spiegel_pedestal",
    "spiegel_shard",
    "spiegel_spawn_egg",
    "tomb_warded_stone",
)

EXPECTED_SPELLS = (
    f"{MOD_ID}:zoltraak",
    f"{MOD_ID}:corrupted_zoltraak",
    f"{MOD_ID}:convergent_zoltraak",
    f"{MOD_ID}:corrupted_convergent_zoltraak",
    f"{MOD_ID}:zoltraak_barrage",
    f"{MOD_ID}:corrupted_barrage",
    f"{MOD_ID}:defense",
    f"{MOD_ID}:flight",
    f"{MOD_ID}:gargantua",
    f"{MOD_ID}:explosion",
    f"{MOD_ID}:mirror_refraction",
    f"{MOD_ID}:mirror_clone",
)

EXPECTED_RECIPES = (
    "arcane_mana_crystal",
    "chronos_dilatation_watch",
    "convergent_zoltraak_scroll",
    "corrupted_barrage_scroll",
    "corrupted_convergent_zoltraak_scroll",
    "corrupted_zoltraak_scroll",
    "elder_sage_grimoire",
    "explosion_scroll",
    "first_class_privilege",
    "frieren_staff",
    "gargantua_scroll",
    "kings_tomb_locator",
    "mana_concealment_pendant",
    "mirror_clone_scroll",
    "mirror_lotus_ring",
    "mirror_refraction_scroll",
    "ordinary_grimoire",
    "qual_sealing_stone",
    "singularity_shard",
    "spiegel_pedestal",
)

EXPECTED_SCROLL_RECIPES = {
    "convergent_zoltraak_scroll": f"{MOD_ID}:convergent_zoltraak",
    "corrupted_barrage_scroll": f"{MOD_ID}:corrupted_barrage",
    "corrupted_convergent_zoltraak_scroll": f"{MOD_ID}:corrupted_convergent_zoltraak",
    "corrupted_zoltraak_scroll": f"{MOD_ID}:corrupted_zoltraak",
    "explosion_scroll": f"{MOD_ID}:explosion",
    "gargantua_scroll": f"{MOD_ID}:gargantua",
    "mirror_clone_scroll": f"{MOD_ID}:mirror_clone",
    "mirror_refraction_scroll": f"{MOD_ID}:mirror_refraction",
}

EXPECTED_LOOT_TABLES = (
    "blocks/spiegel_pedestal",
    "blocks/tomb_warded_stone",
    "chests/kings_tomb_antechamber",
    "chests/kings_tomb_treasury",
    "entities/qual_boss",
    "entities/spiegel_core",
)

EXPECTED_DAMAGE_TYPES = (
    "corrupted_zoltraak",
    "explosion",
    "gargantua",
    "mirror_magic",
    "zoltraak",
)

EXPECTED_WORLDGEN_JSONS = (
    "structure/ruins_of_the_kings_tomb",
    "structure_set/ruins_of_the_kings_tomb",
)

EXPECTED_OGG_COUNT = 19
EXPECTED_SOUND_EVENT_COUNT = 25
MIN_LANG_KEYS = 398
EXPECTED_ROOT_DOCS = (
    "README.md",
    "ARCHITECTURE.md",
    "CONFIG_GUIDE.md",
    "CHANGELOG.md",
    "NOTICE.txt",
    "LICENSE",
)
FORBIDDEN_DATA_TOKENS = ("irons_spellbooks:", "irons_spellbooks", "geckolib")

OPAQUE_GLSL_TYPE_RE = re.compile(
    r"^(?:[iu]?sampler\w*|[iu]?image\w*|[iu]?texture\w*|subpassInput\w*|atomic_uint)$"
)

# Depth variable / expression detector for OpenGL NDC `d * 2.0 - 1.0` hazards (excludes UV * 2.0 - 1.0)
_DEPTH_IDENT_RE = re.compile(
    r"^(?:d|z|d0|d1|dep|depth\w*|\w*depth\w*|clipz|ndcz|zndc|zbuf|fragz|rawz|scenez)$",
    re.IGNORECASE,
)
_UV_IDENT_RE = re.compile(
    r"(?:uv|texcoord|coord|screenpos|fragcoord|quadpos|pos\.xy)",
    re.IGNORECASE,
)


# ==============================================================================
# Toolchain Discovery & Subprocess Helpers (Windows-Safe)
# ==============================================================================
def resolve_jdk25_home(override=None):
    """Locate a JDK 25 installation directory from CLI override, JAVA25_HOME, default Windows path, or JAVA_HOME."""
    ext = ".exe" if os.name == "nt" else ""
    candidates = [
        override,
        os.environ.get("JAVA25_HOME"),
        DEFAULT_JDK25_HOME if os.name == "nt" else None,
        os.environ.get("JAVA_HOME"),
    ]
    for cand in candidates:
        if cand and os.path.isfile(os.path.join(cand, "bin", f"javac{ext}")):
            return os.path.abspath(cand)
    return None


def resolve_jdk_tool(name, jdk25_home=None):
    """Resolve javac / java / jar / javap under the detected JDK 25 home, falling back to PATH."""
    ext = ".exe" if os.name == "nt" else ""
    home = jdk25_home if jdk25_home is not None else resolve_jdk25_home()
    if home:
        candidate = os.path.join(home, "bin", f"{name}{ext}")
        if os.path.isfile(candidate):
            return candidate
    return shutil.which(name) or name


def resolve_glslc(override=None):
    """Locate Vulkan SDK glslc executable from CLI override, VULKAN_SDK, default Windows path, or PATH."""
    if override and os.path.isfile(override):
        return os.path.abspath(override)
    vulkan_sdk = os.environ.get("VULKAN_SDK")
    if vulkan_sdk:
        for sub in (("Bin", "glslc.exe"), ("bin", "glslc"), ("bin", "glslc.exe")):
            cand = os.path.join(vulkan_sdk, *sub)
            if os.path.isfile(cand):
                return os.path.abspath(cand)
    if os.name == "nt" and os.path.isfile(DEFAULT_GLSLC_PATH):
        return DEFAULT_GLSLC_PATH
    found = shutil.which("glslc")
    return found


jdk25_home = resolve_jdk25_home()
javac_path = resolve_jdk_tool("javac", jdk25_home)
java_path = resolve_jdk_tool("java", jdk25_home)
jar_path = resolve_jdk_tool("jar", jdk25_home)
javap_path = resolve_jdk_tool("javap", jdk25_home)
glslc_path = resolve_glslc()


def configure_toolchain(jdk25_override=None, glslc_override=None):
    """Update module-level JDK 25 and glslc tool paths (used by CLI overrides)."""
    global jdk25_home, javac_path, java_path, jar_path, javap_path, glslc_path
    if jdk25_override is not None:
        jdk25_home = resolve_jdk25_home(jdk25_override)
        javac_path = resolve_jdk_tool("javac", jdk25_home)
        java_path = resolve_jdk_tool("java", jdk25_home)
        jar_path = resolve_jdk_tool("jar", jdk25_home)
        javap_path = resolve_jdk_tool("javap", jdk25_home)
    if glslc_override is not None:
        glslc_path = resolve_glslc(glslc_override) or glslc_override


def run_cmd(cmd, cwd=None, input_text=None):
    """Execute a subprocess safely on Windows with UTF-8 decoding and error replacement."""
    return subprocess.run(
        cmd,
        cwd=cwd,
        input=input_text,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
    )


def write_relative_argfile(argfile, file_paths, base_dir):
    """Write a javac @argfile using forward-slash paths relative to base_dir (safe under Cp1252/MS874/spaces)."""
    os.makedirs(os.path.dirname(os.path.abspath(argfile)), exist_ok=True)
    with open(argfile, "w", encoding="utf-8", newline="\n") as af:
        for p in file_paths:
            rel = os.path.relpath(p, base_dir).replace("\\", "/")
            af.write('"' + rel + '"\n')


class Reporter:
    """Structured pass/fail verification reporter."""

    def __init__(self):
        self.all_passed = True
        self.passed_count = 0
        self.failed_count = 0

    def check(self, condition, pass_msg, fail_msg):
        if condition:
            self.passed_count += 1
            print(f"  [PASS] {pass_msg}")
        else:
            self.failed_count += 1
            self.all_passed = False
            print(f"  [FAIL] {fail_msg}")


# ==============================================================================
# Clean & Classpath Helpers
# ==============================================================================
def clean_build(base_dir=None):
    """Remove temporary build/v4 staging & compiled class directories while preserving build/server_26_4/."""
    root = base_dir or BASE_DIR
    v4_dir = os.path.join(root, "build", "v4")
    build_dir = os.path.join(root, "build")
    if os.path.exists(v4_dir):
        shutil.rmtree(v4_dir)
        print(f"[Clean] Removed build staging directory: {v4_dir}")
        if os.path.isdir(build_dir) and not os.listdir(build_dir):
            os.rmdir(build_dir)
    else:
        print("[Clean] build/v4/ directory is already clean.")


def collect_compile_classpath_entries(base_dir=None):
    """Return ordered compile classpath entries from libs_26_4/ and libs_26_4/optional/."""
    root = base_dir or BASE_DIR
    libs_dir = os.path.join(root, "libs_26_4")
    if not os.path.isdir(libs_dir):
        return []

    jars = sorted(
        (os.path.join(libs_dir, f) for f in os.listdir(libs_dir) if f.lower().endswith(".jar")),
        key=lambda p: (
            0 if os.path.basename(p).lower().startswith("minecraft-client-patched-") else
            1 if (os.path.basename(p).lower().startswith("neoforge-") and os.path.basename(p).lower().endswith("-universal.jar")) else
            2,
            os.path.basename(p).lower(),
        ),
    )

    entries = []
    # Put MC patched jar and NeoForge universal explicitly first, then wildcard for remaining libs
    for p in jars:
        b = os.path.basename(p).lower()
        if b.startswith("minecraft-client-patched-") or (b.startswith("neoforge-") and b.endswith("-universal.jar")):
            entries.append(p)
    if jars:
        entries.append(os.path.join(libs_dir, "*"))

    opt_dir = os.path.join(libs_dir, "optional")
    if os.path.isdir(opt_dir):
        opt_jars = [f for f in os.listdir(opt_dir) if f.lower().endswith(".jar")]
        if opt_jars:
            entries.append(os.path.join(opt_dir, "*"))

    return entries


def find_mc_patched_jar(libs_dir=None):
    """Locate libs_26_4/minecraft-client-patched-*.jar if present."""
    search_dir = libs_dir or os.path.join(BASE_DIR, "libs_26_4")
    if not os.path.isdir(search_dir):
        return None
    matches = sorted(
        f for f in os.listdir(search_dir)
        if f.lower().startswith("minecraft-client-patched-") and f.lower().endswith(".jar")
    )
    return os.path.join(search_dir, matches[-1]) if matches else None


def read_mc_version_json(libs_dir=None):
    """Read version.json from minecraft-client-patched-*.jar (returns dict or None)."""
    mc_jar = find_mc_patched_jar(libs_dir)
    if not mc_jar:
        return None
    try:
        with zipfile.ZipFile(mc_jar, "r") as zf:
            if "version.json" in zf.namelist():
                return json.loads(zf.read("version.json").decode("utf-8"))
    except Exception:
        return None
    return None


# ==============================================================================
# Gate 1: JDK 25 Unobfuscated Compilation
# ==============================================================================
def compile_main(base_dir=None):
    """Gate 1: Compile src/main/java with JDK 25 (--release 25) against libs_26_4/ + optional/."""
    root = base_dir or BASE_DIR
    src_dir = os.path.join(root, "src", "main", "java")
    bin_dir = os.path.join(root, "build", "v4", "classes")

    print("\n==================================================")
    print("  GATE 1: JDK 25 Unobfuscated Compilation (--release 25)")
    print("==================================================")

    if os.path.exists(bin_dir):
        shutil.rmtree(bin_dir)
    os.makedirs(bin_dir, exist_ok=True)

    java_files = []
    if os.path.isdir(src_dir):
        for r, _, files in os.walk(src_dir):
            for fname in sorted(files):
                if fname.endswith(".java"):
                    java_files.append(os.path.join(r, fname))

    if not java_files:
        print("  [FAIL] No Java source files found under src/main/java/")
        return False

    cp_entries = collect_compile_classpath_entries(root)
    argfile = os.path.join(root, "build", "v4", "sources.args")
    argfile_rel = os.path.relpath(argfile, root)
    bin_dir_rel = os.path.relpath(bin_dir, root)
    write_relative_argfile(argfile, java_files, root)

    cmd = [javac_path, "-encoding", "UTF-8", "--release", "25", "-proc:none"]
    if cp_entries:
        cp_rel = os.pathsep.join(os.path.relpath(p, root) for p in cp_entries)
        cmd.extend(["-cp", cp_rel])
    cmd.extend(["-d", bin_dir_rel, f"@{argfile_rel}"])

    print(f"  [Compile] Compiling {len(java_files)} Java 25 source file(s) using {javac_path}...")
    try:
        res = run_cmd(cmd, cwd=root)
    finally:
        if os.path.exists(argfile):
            os.remove(argfile)

    if res.returncode != 0:
        print("  [FAIL] JDK 25 compilation failed!")
        if res.stderr:
            print(res.stderr.rstrip())
        if res.stdout:
            print(res.stdout.rstrip())
        return False

    # Verify compiled bytecode major versions
    class_count = 0
    bad_majors = []
    for r, _, files in os.walk(bin_dir):
        for fname in files:
            if not fname.endswith(".class"):
                continue
            class_count += 1
            fp = os.path.join(r, fname)
            with open(fp, "rb") as cf:
                hdr = cf.read(8)
            major = int.from_bytes(hdr[6:8], "big")
            if major > EXPECTED_JAVA_MAJOR:
                bad_majors.append((fname, major))

    if bad_majors:
        print(f"  [FAIL] Compiled class(es) exceeded Java 25 major {EXPECTED_JAVA_MAJOR}: {bad_majors[:5]}")
        return False

    print(f"  [PASS] Compiled {len(java_files)} source file(s) -> {class_count} .class file(s) (bytecode major <= {EXPECTED_JAVA_MAJOR})")
    return True


# ==============================================================================
# Gate 2: Offline Dual-Macro SPIR-V & Static Vulkan GLSL Hard Gate
# ==============================================================================
def strip_glsl_comments(src):
    """Strip /* ... */ and // ... comments from GLSL source while preserving exact line numbers."""
    def _preserve_newlines(match):
        return "\n" * match.group(0).count("\n")

    no_block = re.sub(r"/\*.*?\*/", _preserve_newlines, src, flags=re.DOTALL)
    return re.sub(r"//[^\n]*", "", no_block)


def rewrite_minecraft_includes(src):
    """Rewrite Mojang 26.4 `#include <ns:path>` / `#include \"ns:path\"` into glslc-friendly `#include \"ns/path\"`."""
    return re.sub(
        r'(?m)^(\s*#\s*include\s*)[<"]\s*([A-Za-z0-9_.-]+):([^>"]+)\s*[>"]',
        r'\1"\2/\3"',
        src,
    )


def extract_minecraft_shader_includes(libs_dir, dest_dir, mod_include_dir=None):
    """Extract assets/minecraft/shaders/include/*.glsl from minecraft-client-patched-*.jar into dest_dir/minecraft/."""
    extracted = 0
    mc_jar = find_mc_patched_jar(libs_dir)
    if mc_jar and os.path.isfile(mc_jar):
        prefix = "assets/minecraft/shaders/include/"
        with zipfile.ZipFile(mc_jar, "r") as zf:
            for entry in zf.namelist():
                if not entry.startswith(prefix) or entry.endswith("/"):
                    continue
                rel = entry[len(prefix):]
                out_path = os.path.join(dest_dir, "minecraft", *rel.split("/"))
                os.makedirs(os.path.dirname(out_path), exist_ok=True)
                raw_text = zf.read(entry).decode("utf-8", errors="replace")
                with open(out_path, "w", encoding="utf-8", newline="\n") as wf:
                    wf.write(rewrite_minecraft_includes(raw_text))
                extracted += 1

    if mod_include_dir and os.path.isdir(mod_include_dir):
        for r, _, files in os.walk(mod_include_dir):
            for fname in files:
                if not fname.endswith(".glsl"):
                    continue
                src_fp = os.path.join(r, fname)
                rel = os.path.relpath(src_fp, mod_include_dir).replace("\\", "/")
                out_path = os.path.join(dest_dir, MOD_ID, *rel.split("/"))
                os.makedirs(os.path.dirname(out_path), exist_ok=True)
                with open(src_fp, "r", encoding="utf-8") as rf:
                    raw_text = rf.read()
                with open(out_path, "w", encoding="utf-8", newline="\n") as wf:
                    wf.write(rewrite_minecraft_includes(raw_text))
                extracted += 1

    return extracted


def find_glsl_version_issues(src):
    """Reject #version 150 or versions < 330 (MC 26.4 Shaderc requires #version 330+)."""
    clean = strip_glsl_comments(src)
    issues = []
    found_version = False
    for lineno, line in enumerate(clean.splitlines(), 1):
        m = re.match(r"^\s*#\s*version\s+(\d+)", line)
        if m:
            found_version = True
            ver = int(m.group(1))
            if ver < 330:
                issues.append((lineno, f"legacy #version {ver} forbidden (must be >= 330 for MC 26.4 Shaderc/SPIR-V)"))
    if not found_version:
        issues.append((1, "missing #version 330+ directive"))
    return issues


def find_glsl_moj_import(src):
    """Reject legacy #moj_import directives (must use #include <namespace:path>)."""
    issues = []
    for lineno, line in enumerate(strip_glsl_comments(src).splitlines(), 1):
        if re.match(r"^\s*#\s*moj_import\b", line):
            issues.append((lineno, f"legacy #moj_import forbidden (use #include): {line.strip()}"))
    return issues


def find_glsl_standalone_non_opaque_uniforms(src):
    """Reject standalone non-opaque uniform declarations (Vulkan requires std140 UBO or push_constant blocks)."""
    clean = strip_glsl_comments(src)
    issues = []
    brace_depth = 0
    for lineno, line in enumerate(clean.splitlines(), 1):
        stripped = line.strip()
        if brace_depth == 0 and not stripped.startswith("#"):
            m = re.match(
                r"^(?:layout\s*\([^)]*\)\s*)?uniform\s+([A-Za-z_]\w*)\s+([A-Za-z_]\w*)(?:\s*\[[^\]]*\])?\s*(?:=[^;]*)?;",
                stripped,
            )
            if m:
                glsl_type, uname = m.group(1), m.group(2)
                if not OPAQUE_GLSL_TYPE_RE.match(glsl_type):
                    issues.append((
                        lineno,
                        f"standalone non-opaque uniform '{glsl_type} {uname}' forbidden in Vulkan SPIR-V (wrap in layout(std140) uniform block)",
                    ))
        brace_depth = max(0, brace_depth + stripped.count("{") - stripped.count("}"))
    return issues


def parse_stage_io_declarations(src):
    """Parse top-level GLSL in/out declarations, returning (decls, errors).

    Each decl is (lineno, direction, glsl_type, var_name, location_or_None, is_flat).
    """
    clean = strip_glsl_comments(src)
    decls = []
    issues = []
    brace_depth = 0
    seen_locations = {}  # (direction, loc) -> (lineno, var_name)

    io_re = re.compile(
        r"^(?P<layout>layout\s*\((?P<layout_args>[^)]*)\)\s*)?"
        r"(?P<pre_q>(?:(?:flat|smooth|noperspective|centroid|sample|invariant|precise|highp|mediump|lowp)\s+)*)"
        r"(?P<dir>in|out)\s+"
        r"(?P<post_q>(?:(?:flat|smooth|noperspective|centroid|sample|highp|mediump|lowp)\s+)*)"
        r"(?P<type>[A-Za-z_]\w*)\s+"
        r"(?P<name>[A-Za-z_]\w*)(?:\s*\[[^\]]*\])?\s*;"
    )

    for lineno, line in enumerate(clean.splitlines(), 1):
        stripped = line.strip()
        if brace_depth == 0 and stripped and not stripped.startswith("#"):
            m = io_re.match(stripped)
            if m:
                direction = m.group("dir")
                glsl_type = m.group("type")
                var_name = m.group("name")
                layout_args = m.group("layout_args") or ""
                qualifiers = (m.group("pre_q") or "") + " " + (m.group("post_q") or "")
                is_flat = bool(re.search(r"\bflat\b", qualifiers))
                loc_m = re.search(r"\blocation\s*=\s*(\d+)", layout_args)
                loc = int(loc_m.group(1)) if loc_m else None
                decls.append((lineno, direction, glsl_type, var_name, loc, is_flat))
                if loc is None:
                    issues.append((lineno, f"missing explicit layout(location = N) on '{direction} {glsl_type} {var_name}'"))
                else:
                    key = (direction, loc)
                    if key in seen_locations:
                        prev_ln, prev_name = seen_locations[key]
                        issues.append((
                            lineno,
                            f"duplicate layout(location = {loc}) on {direction} '{var_name}' (already used by '{prev_name}' at line {prev_ln})",
                        ))
                    else:
                        seen_locations[key] = (lineno, var_name)
        brace_depth = max(0, brace_depth + stripped.count("{") - stripped.count("}"))

    return decls, issues


def check_stage_location_matching(vsh_src, fsh_src):
    """Verify .vsh out layout(location), types, and flat qualifiers match .fsh in 1:1 (MC 26.4 PipelineValidator)."""
    v_decls, v_issues = parse_stage_io_declarations(vsh_src)
    f_decls, f_issues = parse_stage_io_declarations(fsh_src)

    issues = []
    for ln, msg in v_issues:
        issues.append(f".vsh:{ln}: {msg}")
    for ln, msg in f_issues:
        issues.append(f".fsh:{ln}: {msg}")

    v_outs = {loc: (gtype, vname, ln, is_flat) for ln, d, gtype, vname, loc, is_flat in v_decls if d == "out" and loc is not None}
    f_ins = {loc: (gtype, vname, ln, is_flat) for ln, d, gtype, vname, loc, is_flat in f_decls if d == "in" and loc is not None}

    for loc, (ftype, fname, fln, f_flat) in sorted(f_ins.items()):
        if loc not in v_outs:
            issues.append(f".fsh:{fln}: layout(location = {loc}) in '{ftype} {fname}' has no matching .vsh out location")
        else:
            vtype, vname, vln, v_flat = v_outs[loc]
            if vtype != ftype:
                issues.append(
                    f"location={loc} type mismatch: .vsh:{vln} out '{vtype} {vname}' vs .fsh:{fln} in '{ftype} {fname}'"
                )
            elif v_flat != f_flat:
                issues.append(
                    f"location={loc} flat qualifier mismatch: .vsh:{vln} flat={v_flat} vs .fsh:{fln} flat={f_flat}"
                )

    for loc, (vtype, vname, vln, _v_flat) in sorted(v_outs.items()):
        if loc not in f_ins:
            issues.append(f".vsh:{vln}: layout(location = {loc}) out '{vtype} {vname}' has no matching .fsh in location")

    return issues


def _depth_macro_branch_state(stack):
    """Return 'vulkan_only', 'opengl_only', or 'unguarded' based on active #ifdef stack."""
    for kind, active_branch in reversed(stack):
        if kind == "depth_macro":
            return active_branch
    return "unguarded"


def find_unguarded_vulkan_ndc_hazards(src):
    """Detect Vulkan NDC clip-space & depth hazards not guarded for OpenGL-only under RENDERPEARL_DEPTH_IS_ZERO_TO_ONE.

    Catches:
      1. Negative clip-space Z assignments (`gl_Position.z = -...`) outside the OpenGL-only branch.
      2. OpenGL NDC depth reconstruction (`depth * 2.0 - 1.0`, `2.0 * d - 1.0`, `(d - 0.5) * 2.0`)
         outside the OpenGL-only branch (while allowing UV XY transforms like `sampleUv * 2.0 - 1.0`).
    """
    clean = strip_glsl_comments(src)
    issues = []
    stack = []  # entries: (kind: "depth_macro"|"other", branch: "vulkan_only"|"opengl_only"|"other")

    neg_z_re = re.compile(r"\bgl_Position\s*\.\s*z\s*=\s*-")
    # Match `<lhs> * 2.0 - 1.0` or `2.0 * <lhs> - 1.0` or `(<lhs> - 0.5) * 2.0`
    mul2_minus1_re = re.compile(
        r"(?P<expr>[A-Za-z_]\w*(?:\.[xyzwrgba]+|\([^()]*\)(?:\.[xyzwrgba]+)?)*)\s*\*\s*2\.0(?:f)?\s*-\s*1\.0(?:f)?"
        r"|2\.0(?:f)?\s*\*\s*(?P<expr2>[A-Za-z_]\w*(?:\.[xyzwrgba]+|\([^()]*\)(?:\.[xyzwrgba]+)?)?)\s*-\s*1\.0(?:f)?"
        r"|\(\s*(?P<expr3>[A-Za-z_]\w*(?:\.[xyzwrgba]+)?)\s*-\s*0\.5(?:f)?\s*\)\s*\*\s*2\.0(?:f)?"
    )

    for lineno, line in enumerate(clean.splitlines(), 1):
        stripped = line.strip()
        # Track preprocessor #if / #ifdef / #ifndef / #else / #elif / #endif
        if stripped.startswith("#"):
            if re.match(r"^#\s*ifdef\s+RENDERPEARL_DEPTH_IS_ZERO_TO_ONE\b", stripped):
                stack.append(("depth_macro", "vulkan_only"))
            elif re.match(r"^#\s*ifndef\s+RENDERPEARL_DEPTH_IS_ZERO_TO_ONE\b", stripped):
                stack.append(("depth_macro", "opengl_only"))
            elif re.match(r"^#\s*if\s+!\s*defined\s*\(\s*RENDERPEARL_DEPTH_IS_ZERO_TO_ONE\s*\)", stripped):
                stack.append(("depth_macro", "opengl_only"))
            elif re.match(r"^#\s*if\s+defined\s*\(\s*RENDERPEARL_DEPTH_IS_ZERO_TO_ONE\s*\)", stripped):
                stack.append(("depth_macro", "vulkan_only"))
            elif re.match(r"^#\s*if(?:def|ndef)?\b", stripped):
                stack.append(("other", "other"))
            elif re.match(r"^#\s*else\b", stripped):
                if stack and stack[-1][0] == "depth_macro":
                    flipped = "opengl_only" if stack[-1][1] == "vulkan_only" else "vulkan_only"
                    stack[-1] = ("depth_macro", flipped)
            elif re.match(r"^#\s*elif\b", stripped):
                if stack and stack[-1][0] == "depth_macro":
                    if "RENDERPEARL_DEPTH_IS_ZERO_TO_ONE" in stripped:
                        is_neg = "!defined" in stripped
                        stack[-1] = ("depth_macro", "opengl_only" if is_neg else "vulkan_only")
                    else:
                        stack[-1] = ("other", "other")
            elif re.match(r"^#\s*endif\b", stripped):
                if stack:
                    stack.pop()
            continue

        branch = _depth_macro_branch_state(stack)
        if branch == "opengl_only":
            continue

        if neg_z_re.search(stripped):
            issues.append((
                lineno,
                f"unguarded negative clip-space Z ({branch}) — clips to 0 on Vulkan [0,1] NDC: {stripped}",
            ))

        for m in mul2_minus1_re.finditer(stripped):
            expr = m.group("expr") or m.group("expr2") or m.group("expr3") or ""
            if _is_depth_ndc_expr(expr, stripped, m.start()):
                issues.append((
                    lineno,
                    f"unguarded OpenGL depth-to-NDC transform ({branch}) — wrap under #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE: {stripped}",
                ))
                break

    return issues


def _is_depth_ndc_expr(expr, line, match_start):
    """Determine if `<expr> * 2.0 - 1.0` represents a depth-to-NDC transform rather than a UV XY transform."""
    if not expr:
        return False
    if _UV_IDENT_RE.search(expr):
        return False
    # Direct texture/texelFetch of a depth sampler
    if "depth" in expr.lower():
        return True
    # Base identifier or swizzled .z / .r component
    base = expr.split("(")[0].split(".")[0]
    if _DEPTH_IDENT_RE.match(base):
        return True
    if expr.endswith(".z") and not _UV_IDENT_RE.search(base):
        return True
    # Also check if inside vec4(xyExpr, <expr> * 2.0 - 1.0, 1.0) as the Z slot
    prefix = line[:match_start]
    if re.search(r"\bvec4\s*\([^,]+,\s*$", prefix):
        return True
    return False


def find_nested_parenthesized_ternaries(src):
    """Return [(lineno, line)] for parenthesized ternaries nested inside arithmetic/comparison expressions."""
    issues = []
    for lineno, line in enumerate(strip_glsl_comments(src).splitlines(), 1):
        stripped = line.strip()
        if "?" not in stripped:
            continue
        if (
            re.search(r"(?:[+\-*/<>]=?|==|!=|\b(?:if|while)\s*\()\s*[^;]*\([^()]*\?[^()]*:[^()]*\)", stripped)
            or re.search(r"\([^()]*\?[^()]*:[^()]*\)\s*(?:[+\-*/<>]=?|==|!=)", stripped)
        ):
            issues.append((lineno, f"nested parenthesized ternary in expression (cross-driver/AST hazard): {stripped}"))
    return issues


def find_glsl_unsafe_pow_calls(src):
    """Return [(lineno, line)] for GLSL pow(x, y) calls risking pow(negative) or pow(0.0, y) UB."""
    issues = []
    for lineno, line in enumerate(strip_glsl_comments(src).splitlines(), 1):
        if "pow(" not in line:
            continue
        stripped = line.strip()
        if "1.0 - " in stripped and "max(" not in stripped:
            issues.append((lineno, f"unsafe pow() base (possible <= 0.0 UB; guard with max(x, 1.0e-4)): {stripped}"))
        elif re.search(r"\bpow\s*\(\s*(?:-\s*\w|\([^)]*-[^)]*\)|0\.0\b)", stripped):
            issues.append((lineno, f"unsafe pow() base (possible negative/zero UB; guard with max(x, 1.0e-4)): {stripped}"))
        elif re.search(r"\bpow\s*\(\s*clamp\s*\([^,]+,\s*0\.0\b", stripped) and "max(" not in stripped:
            issues.append((lineno, f"unsafe pow(clamp(..., 0.0, ...)) base (use >= 1.0e-4 positive floor): {stripped}"))
        elif re.search(r"\bpow\s*\(\s*[A-Za-z_]\w*\s*-\s*[A-Za-z0-9_.]+\s*,", stripped) and "max(" not in stripped:
            issues.append((lineno, f"unsafe pow(a - b, y) without max() positive guard: {stripped}"))
    return issues


def compile_glsl_stage_dual_macro(stage_flag, stage_label, src_text, include_dir, glslc_exe=None):
    """Compile one GLSL stage with glslc --target-env=vulkan1.2 TWICE:
      - Pass A: -DRENDERPEARL_DEPTH_IS_ZERO_TO_ONE (Vulkan)
      - Pass B: without macro (OpenGL fallback)

    Returns (errors: list[str], passes_run: int).
    """
    exe = glslc_exe or glslc_path
    if not exe or not os.path.isfile(exe):
        return [f"{stage_label}: glslc executable not found ({exe!r})"], 0

    rewritten = rewrite_minecraft_includes(src_text)
    errors = []
    passes_run = 0

    with tempfile.TemporaryDirectory(prefix="zoltraak_spirv_") as td:
        ext = ".vert" if stage_flag == "vert" else ".frag"
        src_file = os.path.join(td, f"shader{ext}")
        with open(src_file, "w", encoding="utf-8", newline="\n") as sf:
            sf.write(rewritten)

        modes = (
            ("Vulkan[DEPTH_0_TO_1]", ["-DRENDERPEARL_DEPTH_IS_ZERO_TO_ONE"]),
            ("OpenGL[DEPTH_-1_TO_1]", []),
        )
        for mode_label, extra_defs in modes:
            spv_out = os.path.join(td, f"out_{passes_run}.spv")
            cmd = [exe, "--target-env=vulkan1.2", "-fauto-bind-uniforms"]
            cmd.extend(extra_defs)
            if include_dir and os.path.isdir(include_dir):
                cmd.extend(["-I", include_dir])
            cmd.extend([f"-fshader-stage={stage_flag}", src_file, "-o", spv_out])
            res = run_cmd(cmd)
            passes_run += 1
            if res.returncode != 0:
                detail = (res.stderr or res.stdout or "(no glslc output)").strip()
                first_lines = " | ".join(detail.splitlines()[:3])
                errors.append(f"{stage_label} [{mode_label}]: glslc SPIR-V error: {first_lines}")
            elif not os.path.isfile(spv_out) or os.path.getsize(spv_out) < 20:
                errors.append(f"{stage_label} [{mode_label}]: glslc produced empty/invalid SPIR-V output")

    return errors, passes_run


def validate_shader_pair(stem, vsh_src, fsh_src, include_dir=None, glslc_exe=None):
    """Run all static Vulkan GLSL checks AND dual-macro glslc SPIR-V compilation on a (.vsh, .fsh) pair."""
    errors = []

    for stage_ext, stage_src in ((".vsh", vsh_src), (".fsh", fsh_src)):
        for ln, msg in find_glsl_version_issues(stage_src):
            errors.append(f"{stem}{stage_ext}:{ln}: {msg}")
        for ln, msg in find_glsl_moj_import(stage_src):
            errors.append(f"{stem}{stage_ext}:{ln}: {msg}")
        for ln, msg in find_glsl_standalone_non_opaque_uniforms(stage_src):
            errors.append(f"{stem}{stage_ext}:{ln}: {msg}")
        for ln, msg in find_unguarded_vulkan_ndc_hazards(stage_src):
            errors.append(f"{stem}{stage_ext}:{ln}: {msg}")
        for ln, msg in find_nested_parenthesized_ternaries(stage_src):
            errors.append(f"{stem}{stage_ext}:{ln}: {msg}")
        for ln, msg in find_glsl_unsafe_pow_calls(stage_src):
            errors.append(f"{stem}{stage_ext}:{ln}: {msg}")

    for msg in check_stage_location_matching(vsh_src, fsh_src):
        errors.append(f"{stem}: {msg}")

    total_passes = 0
    for stage_flag, stage_ext, stage_src in (("vert", ".vsh", vsh_src), ("frag", ".fsh", fsh_src)):
        spv_errs, runs = compile_glsl_stage_dual_macro(
            stage_flag, f"{stem}{stage_ext}", stage_src, include_dir, glslc_exe=glslc_exe
        )
        total_passes += runs
        errors.extend(spv_errs)

    return len(errors) == 0, errors, total_passes


def verify_shader_directory(shader_dir, libs_dir=None, glslc_exe=None, mod_include_dir=None, expected_stems=None):
    """Gate 2 reusable entry point: validate all .vsh/.fsh shaders under shader_dir with dual-macro SPIR-V.

    When expected_stems is provided, enforces exact 1:1 completeness against expected_stems (no bootstrap fallback).
    Returns (ok: bool, errors: list[str], stats: dict).
    """
    exe = glslc_exe or glslc_path
    libs = libs_dir or os.path.join(BASE_DIR, "libs_26_4")
    errors = []
    stats = {"shaders": 0, "spirv_passes": 0, "includes_extracted": 0, "bootstrap": False}

    if not exe or not os.path.isfile(exe):
        errors.append(f"Vulkan SDK glslc not found (expected {DEFAULT_GLSLC_PATH} or --glslc / VULKAN_SDK)")
        return False, errors, stats

    with tempfile.TemporaryDirectory(prefix="zoltraak_mc_inc_") as inc_dir:
        stats["includes_extracted"] = extract_minecraft_shader_includes(libs, inc_dir, mod_include_dir)

        if not shader_dir or not os.path.isdir(shader_dir):
            if expected_stems is not None:
                errors.append(f"Missing core shader directory: {shader_dir}")
                return False, errors, stats
            stats["bootstrap"] = True
            return True, [], stats

        legacy_jsons = []
        vsh_map = {}
        fsh_map = {}
        for r, _, files in os.walk(shader_dir):
            for fname in sorted(files):
                full = os.path.join(r, fname)
                rel = os.path.relpath(full, shader_dir).replace("\\", "/")
                if fname.endswith(".json"):
                    legacy_jsons.append(rel)
                elif fname.endswith(".vsh"):
                    vsh_map[rel[:-4]] = full
                elif fname.endswith(".fsh"):
                    fsh_map[rel[:-4]] = full

        if legacy_jsons:
            errors.append(
                f"Legacy MC 1.21 shaders/core/*.json definitions forbidden in MC 26.4 (use RenderPipeline): {legacy_jsons[:5]}"
            )

        all_stems = sorted(set(vsh_map) | set(fsh_map))
        if expected_stems is not None:
            expected_set = set(expected_stems)
            missing = sorted(expected_set - set(all_stems))
            extra = sorted(set(all_stems) - expected_set)
            if missing:
                errors.append(f"Missing expected core shader(s) ({len(missing)}): {missing[:10]}")
            if extra:
                errors.append(f"Unexpected extra core shader(s) ({len(extra)}): {extra[:10]}")
        elif not all_stems and not legacy_jsons:
            stats["bootstrap"] = True
            return True, [], stats

        for stem in all_stems:
            if stem not in vsh_map:
                errors.append(f"{stem}: missing vertex shader .vsh")
                continue
            if stem not in fsh_map:
                errors.append(f"{stem}: missing fragment shader .fsh")
                continue
            with open(vsh_map[stem], "r", encoding="utf-8") as vf:
                vsh_src = vf.read()
            with open(fsh_map[stem], "r", encoding="utf-8") as ff:
                fsh_src = ff.read()
            _, pair_errs, passes = validate_shader_pair(stem, vsh_src, fsh_src, include_dir=inc_dir, glslc_exe=exe)
            stats["shaders"] += 1
            stats["spirv_passes"] += passes
            errors.extend(pair_errs)

    return len(errors) == 0, errors, stats


def run_shader_gate(base_dir=None, rep=None):
    """Execute Gate 2 against src/main/resources/assets/zoltraak_cinematic/shaders/core/."""
    root = base_dir or BASE_DIR
    shader_dir = os.path.join(root, "src", "main", "resources", "assets", MOD_ID, "shaders", "core")
    mod_inc_dir = os.path.join(root, "src", "main", "resources", "assets", MOD_ID, "shaders", "include")
    libs_dir = os.path.join(root, "libs_26_4")

    if rep is None:
        print("\n==================================================")
        print("  GATE 2: Offline Dual-Macro SPIR-V Shader Hard Gate")
        print("==================================================")

    ok, errors, stats = verify_shader_directory(
        shader_dir,
        libs_dir=libs_dir,
        glslc_exe=glslc_path,
        mod_include_dir=mod_inc_dir,
        expected_stems=CORE_SHADER_NAMES,
    )
    expected_count = len(CORE_SHADER_NAMES)
    expected_passes = expected_count * 4
    if ok and (stats["shaders"] != expected_count or stats["spirv_passes"] != expected_passes):
        ok = False
        errors.append(
            f"Expected {expected_count} shaders / {expected_passes} SPIR-V passes, "
            f"got {stats['shaders']} shaders / {stats['spirv_passes']} passes"
        )

    pass_msg = (
        f"Dual-Macro SPIR-V Gate: {stats['shaders']}/{expected_count} core shader(s) passed "
        f"{stats['spirv_passes']}/{expected_passes} SPIR-V compilation passes (Vulkan + OpenGL macro modes, "
        f"{stats['includes_extracted']} MC 26.4 includes)"
    )
    fail_msg = f"Dual-Macro SPIR-V Gate failed ({len(errors)} error(s)):\n    " + "\n    ".join(errors[:15])

    if rep is not None:
        rep.check(ok, pass_msg, fail_msg)
    else:
        print(f"  [{'PASS' if ok else 'FAIL'}] {pass_msg if ok else fail_msg}")
    return ok


# ==============================================================================
# Gate 3: Shader <-> RenderPipeline Sync Gate
# ==============================================================================
def verify_shader_pipeline_sync(rep, base_dir=None):
    """Gate 3: Validate ZoltraakRenderPipelines.java against all 32 CORE_SHADER_NAMES."""
    root = base_dir or BASE_DIR
    pipelines_java = os.path.join(
        root, "src", "main", "java", "com", "frierenflight", "zoltraakcinematic",
        "client", "renderer", "ZoltraakRenderPipelines.java",
    )
    shader_dir = os.path.join(root, "src", "main", "resources", "assets", MOD_ID, "shaders", "core")

    shader_stems = sorted(
        {
            os.path.splitext(f)[0]
            for f in (os.listdir(shader_dir) if os.path.isdir(shader_dir) else [])
            if f.endswith((".vsh", ".fsh"))
        }
    )

    if not os.path.isfile(pipelines_java):
        rep.check(
            False,
            "",
            f"Shader <-> RenderPipeline Sync: ZoltraakRenderPipelines.java is missing (found {len(shader_stems)} core shaders)!",
        )
        return

    with open(pipelines_java, "r", encoding="utf-8") as pf:
        src = pf.read()

    issues = []
    missing_stems = sorted(set(CORE_SHADER_NAMES) - set(shader_stems))
    extra_stems = sorted(set(shader_stems) - set(CORE_SHADER_NAMES))
    if missing_stems:
        issues.append(f"missing core shader stem(s) on disk: {missing_stems[:8]}")
    if extra_stems:
        issues.append(f"unexpected extra core shader stem(s) on disk: {extra_stems[:8]}")

    # Check every core shader stem is referenced in ZoltraakRenderPipelines.java
    for stem in CORE_SHADER_NAMES:
        if f'"{stem}"' not in src and f"/{stem}" not in src:
            issues.append(f"unregistered core shader '{stem}' not referenced in ZoltraakRenderPipelines.java")

    # Check Vulkan minimum push-constant size budget (<= 128 bytes)
    for m in re.finditer(r"withPushConstantSize\s*\(\s*(\d+)\s*\)", src):
        pc_bytes = int(m.group(1))
        if pc_bytes <= 0 or pc_bytes > 128:
            issues.append(f"withPushConstantSize({pc_bytes}) violates Vulkan 128-byte minimum guarantee")

    # Check duplicate sampler names inside any BindGroupLayout builder chain
    for block_m in re.finditer(r"BindGroupLayout\.builder\s*\(\s*\)(.*?)\.build\s*\(\s*\)", src, flags=re.DOTALL):
        names = re.findall(r'\bwith(?:Sampler|Texture|Uniform)\w*\s*\(\s*"([^"]+)"', block_m.group(1))
        seen = set()
        for nm in names:
            if nm in seen:
                issues.append(f"duplicate binding name '{nm}' inside BindGroupLayout builder")
            seen.add(nm)

    rep.check(
        not issues,
        f"Shader <-> RenderPipeline Sync: ZoltraakRenderPipelines.java synced with {len(shader_stems)}/{len(CORE_SHADER_NAMES)} core shader(s), push constants <= 128B",
        f"Shader <-> RenderPipeline Sync issues: {issues[:8]}",
    )


# ==============================================================================
# Packaging & Gate 4: BytecodeLinkVerifierV4 (OW2 ASM 9.11)
# ==============================================================================
def stamp_manifest_version(src, dst):
    """Copy neoforge.mods.toml while replacing ${mod_version} if present."""
    with open(src, "r", encoding="utf-8") as rf:
        content = rf.read().replace("${mod_version}", MOD_VERSION)
    with open(dst, "w", encoding="utf-8", newline="\n") as wf:
        wf.write(content)


def bundle_legal_files(stage_dir, base_dir=None):
    """Bundle LICENSE and NOTICE.txt into both JAR root and META-INF/."""
    root = base_dir or BASE_DIR
    meta_dir = os.path.join(stage_dir, "META-INF")
    os.makedirs(meta_dir, exist_ok=True)
    for fname in ("LICENSE", "NOTICE.txt"):
        src = os.path.join(root, fname)
        if os.path.isfile(src):
            shutil.copy2(src, os.path.join(stage_dir, fname))
            shutil.copy2(src, os.path.join(meta_dir, fname))


def sha256_file(path):
    """Return lowercase hexadecimal SHA-256 digest of a file."""
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def resolve_deploy_dirs(deploy_dirs=None):
    """Resolve deploy target directories from --deploy-dir, ZOLTRAAK_V4_DEPLOY_DIRS, or DEFAULT_DEPLOY_DIR."""
    dirs = [d.strip() for d in (deploy_dirs or []) if d and d.strip()]
    if not dirs:
        env_val = os.environ.get("ZOLTRAAK_V4_DEPLOY_DIRS", "")
        if env_val:
            dirs.extend(p.strip() for p in env_val.split(os.pathsep) if p.strip())
    if not dirs:
        dirs.append(DEFAULT_DEPLOY_DIR)
    return dirs


def package_jar(base_dir=None, deploy=False, deploy_dirs=None):
    """Package compiled classes, MC 26.4 resources, and legal files into the v4.0 NeoForge 26.4 JAR."""
    root = base_dir or BASE_DIR
    classes_dir = os.path.join(root, "build", "v4", "classes")
    stage_dir = os.path.join(root, "build", "v4", "stage")
    res_dir = os.path.join(root, "src", "main", "resources")
    out_jar = os.path.join(root, JAR_NAME)

    print("\n==================================================")
    print(f"  PACKAGING: {JAR_NAME}")
    print("==================================================")

    if not os.path.isdir(classes_dir):
        print("  [INFO] Compiled classes not found; running Gate 1 compilation first...")
        if not compile_main(root):
            return None

    if os.path.exists(stage_dir):
        shutil.rmtree(stage_dir)
    shutil.copytree(classes_dir, stage_dir)

    if os.path.isdir(res_dir):
        for r, _, files in os.walk(res_dir):
            rel = os.path.relpath(r, res_dir)
            target_root = os.path.join(stage_dir, rel) if rel != "." else stage_dir
            os.makedirs(target_root, exist_ok=True)
            rel_posix = "" if rel == "." else rel.replace(os.sep, "/")
            for fname in files:
                src_p = os.path.join(r, fname)
                dst_p = os.path.join(target_root, fname)
                if rel_posix == "META-INF" and fname == "neoforge.mods.toml":
                    stamp_manifest_version(src_p, dst_p)
                else:
                    shutil.copy2(src_p, dst_p)

    bundle_legal_files(stage_dir, root)

    manifest_path = os.path.join(root, "build", "v4", "MANIFEST.MF")
    os.makedirs(os.path.dirname(manifest_path), exist_ok=True)
    with open(manifest_path, "w", encoding="utf-8", newline="\n") as mf:
        mf.write(
            "Manifest-Version: 1.0\n"
            "Implementation-Title: Zoltraak: Cinematic Edition\n"
            f"Implementation-Version: {MOD_VERSION}\n"
            f"Specification-Title: {MOD_ID}\n"
            f"Specification-Version: {MOD_VERSION}\n"
        )

    if os.path.exists(out_jar):
        os.remove(out_jar)

    res = run_cmd([jar_path, "--create", "--file", out_jar, "--manifest", manifest_path, "-C", stage_dir, "."])
    if res.returncode != 0:
        print("  [FAIL] JAR creation failed!")
        print(res.stderr.rstrip())
        return None

    jar_size = os.path.getsize(out_jar)
    jar_sha256 = sha256_file(out_jar)
    print(f"  [PASS] Created: {out_jar} ({jar_size:,} bytes | SHA-256: {jar_sha256})")

    if deploy:
        ok_dep, _ = deploy_jar(out_jar, deploy_dirs=deploy_dirs)
        if not ok_dep:
            return None
    return out_jar


def deploy_jar(out_jar, deploy_dirs=None):
    """Copy the built v4.0 JAR into target NeoForge 26.4 mods folders (defaults to CurseForge 26.4 mods).

    Removes ONLY stale `zoltraak_cinematic-*.jar` files in each target directory (never touching other mods),
    verifies destination SHA-256 matches the built JAR, and prints exact size + SHA-256.
    Returns (ok: bool, deployed: list[dict]).
    """
    if not out_jar or not os.path.isfile(out_jar):
        print(f"  [Deploy FAIL] Built JAR not found: {out_jar}")
        return False, []

    src_size = os.path.getsize(out_jar)
    src_sha256 = sha256_file(out_jar)
    dirs = resolve_deploy_dirs(deploy_dirs)
    jar_prefix = f"{MOD_ID}-"

    all_ok = True
    deployed = []
    for target_dir in dirs:
        if not os.path.isdir(target_dir):
            print(f"  [Deploy FAIL] Target directory does not exist: {target_dir}")
            all_ok = False
            continue
        removed = []
        for existing in sorted(os.listdir(target_dir)):
            if existing.startswith(jar_prefix) and existing.lower().endswith(".jar"):
                cand = os.path.join(target_dir, existing)
                if os.path.isfile(cand):
                    os.remove(cand)
                    removed.append(existing)
        dest = os.path.join(target_dir, os.path.basename(out_jar))
        shutil.copy2(out_jar, dest)
        dest_size = os.path.getsize(dest)
        dest_sha256 = sha256_file(dest)
        if dest_size != src_size or dest_sha256 != src_sha256:
            print(f"  [Deploy FAIL] Integrity mismatch after copying to {dest}")
            all_ok = False
            continue
        if removed:
            print(f"  [Deploy] Removed stale mod JAR(s): {', '.join(removed)}")
        print(f"  [Deploy] Copied to: {dest}")
        print(f"  [Deploy] Size: {dest_size:,} bytes | SHA-256: {dest_sha256}")
        deployed.append({
            "path": dest,
            "size": dest_size,
            "sha256": dest_sha256,
            "removed": removed,
        })

    return all_ok and bool(deployed), deployed


def ensure_bytecode_verifier_compiled(base_dir=None):
    """Compile tools_v4/verify/BytecodeLinkVerifierV4.java against tools_v4/asm/*.jar using JDK 25."""
    root = base_dir or BASE_DIR
    src_file = os.path.join(root, "tools_v4", "verify", "BytecodeLinkVerifierV4.java")
    asm_dir = os.path.join(root, "tools_v4", "asm")
    out_dir = os.path.join(root, "build", "v4", "verifier", "classes")
    cls_file = os.path.join(out_dir, "BytecodeLinkVerifierV4.class")

    if not os.path.isfile(src_file):
        return None, None, f"BytecodeLinkVerifierV4 source missing: {src_file}"
    if not os.path.isdir(asm_dir):
        return None, None, f"OW2 ASM directory missing: {asm_dir}"

    asm_jars = sorted(
        os.path.join(asm_dir, f) for f in os.listdir(asm_dir) if f.lower().endswith(".jar")
    )
    if not asm_jars:
        return None, None, f"No ASM 9.11 JARs found in {asm_dir}"

    asm_cp = os.pathsep.join(asm_jars)
    needs_compile = (not os.path.isfile(cls_file)) or (os.path.getmtime(src_file) > os.path.getmtime(cls_file))
    if needs_compile:
        os.makedirs(out_dir, exist_ok=True)
        res = run_cmd([
            javac_path, "-encoding", "UTF-8", "--release", "25", "-proc:none",
            "-cp", asm_cp, "-d", out_dir, src_file,
        ])
        if res.returncode != 0:
            return None, None, f"Failed to compile BytecodeLinkVerifierV4.java:\n{res.stderr.strip()}"

    return out_dir, asm_cp, None


def run_bytecode_verifier(
    mod_jar,
    libs_dir=None,
    optional_libs_dir=None,
    extra_jars=None,
    mixin_config=None,
    skip_link_check=False,
    base_dir=None,
):
    """Gate 4 reusable entry point: invoke BytecodeLinkVerifierV4 and return (returncode, stdout, stderr)."""
    out_dir, asm_cp, err = ensure_bytecode_verifier_compiled(base_dir)
    if err:
        return 2, "", err

    cmd = [
        java_path, "-cp", f"{out_dir}{os.pathsep}{asm_cp}",
        "BytecodeLinkVerifierV4",
        "--mod-jar", os.path.abspath(mod_jar),
    ]
    if libs_dir and os.path.isdir(libs_dir):
        cmd.extend(["--libs-dir", os.path.abspath(libs_dir)])
    if optional_libs_dir and os.path.isdir(optional_libs_dir):
        cmd.extend(["--optional-libs-dir", os.path.abspath(optional_libs_dir)])
    for ej in (extra_jars or []):
        cmd.extend(["--extra-jar", os.path.abspath(ej)])
    if mixin_config:
        cmd.extend(["--mixin-config", mixin_config])
    if skip_link_check:
        cmd.append("--skip-link-check")

    res = run_cmd(cmd)
    return res.returncode, res.stdout, res.stderr


def verify_bytecode_links_gate(rep, jar_file, base_dir=None):
    """Run Gate 4 (BytecodeLinkVerifierV4) against the built mod JAR and libs_26_4/."""
    root = base_dir or BASE_DIR
    libs_dir = os.path.join(root, "libs_26_4")
    mixin_cfg = None
    with zipfile.ZipFile(jar_file, "r") as zf:
        candidate = f"{MOD_ID}.mixins.json"
        if candidate in zf.namelist():
            mixin_cfg = candidate

    rc, out, err = run_bytecode_verifier(
        jar_file,
        libs_dir=libs_dir if os.path.isdir(libs_dir) else None,
        mixin_config=mixin_cfg,
        base_dir=root,
    )
    summary = (out or err).strip()
    first_line = summary.splitlines()[0] if summary else "(no output)"
    rep.check(
        rc == 0,
        f"BytecodeLinkVerifierV4 (ASM 9.11): {first_line}",
        f"BytecodeLinkVerifierV4 failed (exit={rc}):\n{summary}",
    )


# ==============================================================================
# Gate 5: MC 26.4 Asset, Client Item Definitions, Lang, Sound, Data & Legal Gate
# ==============================================================================
def parse_json_no_dupes(raw_text):
    """Parse JSON while rejecting duplicate object keys."""
    def _reject_dups(pairs):
        out = {}
        for k, v in pairs:
            if k in out:
                raise ValueError(f"duplicate JSON key '{k}'")
            out[k] = v
        return out

    return json.loads(raw_text, object_pairs_hook=_reject_dups)


def extract_lang_placeholders(text):
    """Extract printf/Minecraft format specifiers (ignoring escaped '%%') from a localization string."""
    cleaned = text.replace("%%", "")
    return re.findall(r"%(?:\d+\$)?[-+#0,(]*\d*(?:\.\d+)?[dfsxXegG]", cleaned)


def find_malformed_lang_placeholders(text):
    """Return malformed numbered placeholders (e.g. '%1', '%2', '%1$') missing a valid '$<fmt>' conversion."""
    cleaned = text.replace("%%", "")
    without_valid = re.sub(r"%\d+\$[-+#0,(]*\d*(?:\.\d+)?[dfsxXegG]", "", cleaned)
    return re.findall(r"%\d+\$?", without_valid)


def validate_lang_parity(en_d, th_d, min_keys=MIN_LANG_KEYS):
    """Validate 100% EN<->TH key & placeholder parity, minimum key count, zero blanks, and zero malformed placeholders."""
    issues = []
    if len(en_d) < min_keys:
        issues.append(f"en_us.json key count {len(en_d)} < required minimum {min_keys}")
    missing_th = sorted(set(en_d) - set(th_d))
    extra_th = sorted(set(th_d) - set(en_d))
    if missing_th:
        issues.append(f"missing in th_th.json ({len(missing_th)}): {missing_th[:5]}")
    if extra_th:
        issues.append(f"extra in th_th.json ({len(extra_th)}): {extra_th[:5]}")
    blanks = [
        f"{lang}:{k}"
        for lang, d in (("en_us", en_d), ("th_th", th_d))
        for k, v in d.items()
        if not isinstance(v, str) or not v.strip()
    ]
    if blanks:
        issues.append(f"blank/non-string lang values ({len(blanks)}): {blanks[:5]}")
    malformed = []
    for lang, d in (("en_us", en_d), ("th_th", th_d)):
        for k, v in sorted(d.items()):
            if isinstance(v, str):
                bad = find_malformed_lang_placeholders(v)
                if bad:
                    malformed.append(f"{lang}:{k}={bad}")
    if malformed:
        issues.append(f"malformed numbered placeholders missing '$s' ({len(malformed)}): {malformed[:5]}")
    fmt_diff = [
        k for k in sorted(set(en_d) & set(th_d))
        if isinstance(en_d[k], str) and isinstance(th_d[k], str)
        and extract_lang_placeholders(en_d[k]) != extract_lang_placeholders(th_d[k])
    ]
    if fmt_diff:
        issues.append(f"placeholder mismatch between en_us & th_th ({len(fmt_diff)}): {fmt_diff[:5]}")
    return issues


def inspect_ogg_bytes(raw_bytes):
    """Validate Ogg Vorbis magic header and mono 3D-spatializable channel count."""
    if not raw_bytes or raw_bytes[:4] != b"OggS":
        return False, "missing OggS magic header"
    idx = raw_bytes.find(b"\x01vorbis")
    if idx == -1 or len(raw_bytes) < idx + 16:
        return False, "missing Vorbis identification header"
    channels = raw_bytes[idx + 11]
    sample_rate = int.from_bytes(raw_bytes[idx + 12 : idx + 16], "little")
    if channels != 1:
        return False, f"expected mono (1ch) for 3D attenuation, got {channels}ch"
    if sample_rate <= 0:
        return False, f"invalid sample_rate={sample_rate}"
    return True, f"mono {sample_rate}Hz"


def validate_neoforge_mods_toml(toml_text):
    """Validate NeoForge 26.4 neoforge.mods.toml metadata & zero required third-party dependencies."""
    issues = []
    if "${mod_version}" in toml_text:
        issues.append("unstamped '${mod_version}' placeholder")
    if f'modId="{MOD_ID}"' not in toml_text and f'modId = "{MOD_ID}"' not in toml_text:
        issues.append(f"missing modId=\"{MOD_ID}\"")
    if f'version="{MOD_VERSION}"' not in toml_text and f'version = "{MOD_VERSION}"' not in toml_text:
        issues.append(f"missing version=\"{MOD_VERSION}\"")
    if 'license="All Rights Reserved"' not in toml_text and 'license = "All Rights Reserved"' not in toml_text:
        issues.append('missing license="All Rights Reserved"')

    # Parse [[dependencies.zoltraak_cinematic]] blocks
    dep_blocks = re.split(r"(?m)^\s*\[\[dependencies\.zoltraak_cinematic\]\]\s*$", toml_text)[1:]
    required_mods = set()
    for blk in dep_blocks:
        # Stop at the next TOML table header if any
        next_hdr = re.search(r"(?m)^\s*\[", blk)
        section = blk[: next_hdr.start()] if next_hdr else blk
        mid_m = re.search(r'modId\s*=\s*"([^"]+)"', section)
        type_m = re.search(r'type\s*=\s*"([^"]+)"', section)
        ver_m = re.search(r'versionRange\s*=\s*"([^"]+)"', section)
        if not mid_m:
            continue
        dep_id = mid_m.group(1)
        dep_type = type_m.group(1) if type_m else "required"
        dep_ver = ver_m.group(1) if ver_m else ""
        if dep_type == "required":
            required_mods.add(dep_id)
            if dep_id not in ("neoforge", "minecraft"):
                issues.append(f"forbidden required third-party dependency '{dep_id}' (v4.0 must be standalone)")
            elif "26.4" not in dep_ver:
                issues.append(f"required dependency '{dep_id}' versionRange '{dep_ver}' does not target 26.4")

    for must_have in ("neoforge", "minecraft"):
        if must_have not in required_mods:
            issues.append(f"missing required dependency '{must_have}'")

    return issues


def validate_pack_mcmeta(pack_data, version_json=None):
    """Validate MC 26.4 pack.mcmeta against version.json pack_version when available."""
    issues = []
    if not isinstance(pack_data, dict) or not isinstance(pack_data.get("pack"), dict):
        return ["missing top-level 'pack' object"]
    pack = pack_data["pack"]
    if not pack.get("description"):
        issues.append("missing pack.description")

    res_major = 104
    data_major = 129
    if isinstance(version_json, dict) and isinstance(version_json.get("pack_version"), dict):
        pv = version_json["pack_version"]
        res_major = int(pv.get("resource_major", res_major))
        data_major = int(pv.get("data_major", data_major))

    def _extract_major(val):
        if isinstance(val, int) and not isinstance(val, bool):
            return val
        if isinstance(val, list) and val and isinstance(val[0], int):
            return val[0]
        return None

    min_maj = _extract_major(pack.get("min_format"))
    max_maj = _extract_major(pack.get("max_format"))
    pf = pack.get("pack_format")

    if min_maj is None or max_maj is None:
        issues.append("MC 26.4 pack.mcmeta requires both min_format and max_format")
    else:
        if min_maj > max_maj:
            issues.append(f"min_format ({min_maj}) > max_format ({max_maj})")
        if not (min_maj <= res_major <= max_maj):
            issues.append(f"resource_major {res_major} outside [min_format={min_maj}, max_format={max_maj}]")
        if not (min_maj <= data_major <= max_maj):
            issues.append(f"data_major {data_major} outside [min_format={min_maj}, max_format={max_maj}]")
        if pf is not None:
            if not isinstance(pf, int) or not (min_maj <= pf <= max_maj):
                issues.append(f"pack_format ({pf!r}) must be an int within [{min_maj}, {max_maj}]")
            elif pf != res_major:
                issues.append(f"pack_format ({pf}) != MC 26.4 resource_major ({res_major})")
        if "supported_formats" in pack:
            issues.append("MC 26.4 forbids supported_formats when min_format > 81")

    return issues


def validate_client_item_definition(entry_path, data):
    """Validate an MC 26.4 Client Item Definition (assets/<ns>/items/<name>.json)."""
    issues = []
    if not isinstance(data, dict):
        return [f"{entry_path}: root must be JSON object"]
    model = data.get("model")
    if not isinstance(model, dict):
        return [f"{entry_path}: missing 'model' object"]
    mtype = model.get("type")
    if not isinstance(mtype, str) or not mtype:
        issues.append(f"{entry_path}: model missing 'type'")
    elif mtype == "minecraft:model":
        if not isinstance(model.get("model"), str) or not model["model"]:
            issues.append(f"{entry_path}: minecraft:model missing 'model' reference")
    elif mtype == "minecraft:select":
        if not isinstance(model.get("property"), str) or not model["property"]:
            issues.append(f"{entry_path}: minecraft:select missing 'property'")
        if not isinstance(model.get("cases"), list) or not model["cases"]:
            issues.append(f"{entry_path}: minecraft:select missing non-empty 'cases'")
        if not isinstance(model.get("fallback"), dict):
            issues.append(f"{entry_path}: minecraft:select missing 'fallback'")
    return issues


def validate_qual_boss_geo_and_anim(geo_data, anim_data):
    """Validate qual_boss.geo.json (27 bones, 94 cubes, 256x256 UV) & qual_boss.animation.json (6 clips)."""
    issues = []
    if geo_data is not None:
        if geo_data.get("format_version") != "1.12.0":
            issues.append(f"qual_boss.geo.json format_version={geo_data.get('format_version')!r} (expected '1.12.0')")
        geoms = geo_data.get("minecraft:geometry")
        if not isinstance(geoms, list) or not geoms:
            issues.append("qual_boss.geo.json missing minecraft:geometry list")
        else:
            g0 = geoms[0]
            desc = g0.get("description", {})
            tw = desc.get("texture_width")
            th = desc.get("texture_height")
            if (tw, th) != (256, 256):
                issues.append(f"qual_boss.geo.json texture dims=({tw}, {th}), expected (256, 256)")
            bones = g0.get("bones", [])
            cube_count = sum(len(b.get("cubes", [])) for b in bones if isinstance(b, dict))
            if len(bones) != 27:
                issues.append(f"qual_boss.geo.json bone count={len(bones)}, expected 27")
            if cube_count != 94:
                issues.append(f"qual_boss.geo.json cube count={cube_count}, expected 94")
            bone_names = {b.get("name") for b in bones if isinstance(b, dict)}
            for b in bones:
                parent = b.get("parent")
                if parent and parent not in bone_names:
                    issues.append(f"qual_boss.geo.json bone '{b.get('name')}' references unknown parent '{parent}'")

    if anim_data is not None:
        if anim_data.get("format_version") != "1.8.0":
            issues.append(f"qual_boss.animation.json format_version={anim_data.get('format_version')!r} (expected '1.8.0')")
        anims = anim_data.get("animations", {})
        if not isinstance(anims, dict) or len(anims) != 6:
            issues.append(f"qual_boss.animation.json clip count={len(anims) if isinstance(anims, dict) else 0}, expected 6")

    return issues


def validate_core_shader_bundle(jar_names, expected_stems=CORE_SHADER_NAMES):
    """Validate bundled JAR core shaders: exact 32 stems (64 .vsh/.fsh) and zero legacy .json files."""
    prefix = f"assets/{MOD_ID}/shaders/core/"
    entries = [n for n in jar_names if n.startswith(prefix) and not n.endswith("/")]
    issues = []
    legacy_jsons = sorted(n for n in entries if n.endswith(".json"))
    if legacy_jsons:
        issues.append(f"forbidden shaders/core/*.json in JAR ({len(legacy_jsons)}): {legacy_jsons[:5]}")
    vsh_stems = {n[len(prefix):-4] for n in entries if n.endswith(".vsh")}
    fsh_stems = {n[len(prefix):-4] for n in entries if n.endswith(".fsh")}
    expected_set = set(expected_stems)
    missing_vsh = sorted(expected_set - vsh_stems)
    extra_vsh = sorted(vsh_stems - expected_set)
    missing_fsh = sorted(expected_set - fsh_stems)
    extra_fsh = sorted(fsh_stems - expected_set)
    if missing_vsh:
        issues.append(f"missing .vsh in JAR ({len(missing_vsh)}): {missing_vsh[:5]}")
    if extra_vsh:
        issues.append(f"unexpected .vsh in JAR ({len(extra_vsh)}): {extra_vsh[:5]}")
    if missing_fsh:
        issues.append(f"missing .fsh in JAR ({len(missing_fsh)}): {missing_fsh[:5]}")
    if extra_fsh:
        issues.append(f"unexpected .fsh in JAR ({len(extra_fsh)}): {extra_fsh[:5]}")
    return issues


def validate_client_item_definitions_bundle(
    item_defs_map,
    jar_names=None,
    mod_items_java_src=None,
    expected_items=EXPECTED_CLIENT_ITEM_DEFS,
    expected_spells=EXPECTED_SPELLS,
):
    """Validate exact 24 Client Item Definitions matching ModCinematicItems + 12-spell spell_scroll.json."""
    issues = []
    expected_set = set(expected_items)
    actual_set = set(item_defs_map.keys())
    missing = sorted(expected_set - actual_set)
    extra = sorted(actual_set - expected_set)
    if missing:
        issues.append(f"missing items/*.json ({len(missing)}): {missing[:8]}")
    if extra:
        issues.append(f"unexpected items/*.json ({len(extra)}): {extra[:8]}")

    if mod_items_java_src is not None:
        java_items = set(re.findall(r'ITEMS\.registerItem\s*\(\s*"([^"]+)"', mod_items_java_src))
        if java_items != expected_set:
            missing_in_const = sorted(java_items - expected_set)
            missing_in_java = sorted(expected_set - java_items)
            issues.append(
                f"ModCinematicItems drift vs EXPECTED_CLIENT_ITEM_DEFS: "
                f"only_in_java={missing_in_const[:5]}, only_in_expected={missing_in_java[:5]}"
            )

    for stem, data in sorted(item_defs_map.items()):
        issues.extend(validate_client_item_definition(f"items/{stem}.json", data))

    scroll_def = item_defs_map.get("spell_scroll")
    if isinstance(scroll_def, dict):
        model = scroll_def.get("model")
        if not isinstance(model, dict) or model.get("type") != "minecraft:select":
            issues.append("items/spell_scroll.json must use model.type == 'minecraft:select'")
        else:
            prop = model.get("property")
            if prop != f"{MOD_ID}:spell_scroll":
                issues.append(
                    f"items/spell_scroll.json property={prop!r} (expected '{MOD_ID}:spell_scroll')"
                )
            cases = model.get("cases", [])
            seen_spells = []
            model_refs = []
            for idx, case in enumerate(cases):
                if not isinstance(case, dict):
                    issues.append(f"items/spell_scroll.json case[{idx}] is not an object")
                    continue
                when_val = case.get("when")
                if isinstance(when_val, list):
                    seen_spells.extend(when_val)
                elif isinstance(when_val, str):
                    seen_spells.append(when_val)
                cmodel = case.get("model")
                if isinstance(cmodel, dict) and isinstance(cmodel.get("model"), str):
                    model_refs.append(cmodel["model"])
            fallback = model.get("fallback")
            if isinstance(fallback, dict) and isinstance(fallback.get("model"), str):
                model_refs.append(fallback["model"])

            if len(seen_spells) != len(set(seen_spells)):
                issues.append("items/spell_scroll.json contains duplicate spell cases")
            missing_spells = sorted(set(expected_spells) - set(seen_spells))
            extra_spells = sorted(set(seen_spells) - set(expected_spells))
            if missing_spells:
                issues.append(f"items/spell_scroll.json missing spell case(s) ({len(missing_spells)}): {missing_spells[:6]}")
            if extra_spells:
                issues.append(f"items/spell_scroll.json unexpected spell case(s) ({len(extra_spells)}): {extra_spells[:6]}")

            if jar_names is not None:
                for ref in model_refs:
                    if ref.startswith(f"{MOD_ID}:"):
                        rel = ref.split(":", 1)[1]
                        model_entry = f"assets/{MOD_ID}/models/{rel}.json"
                        if model_entry not in jar_names:
                            issues.append(f"items/spell_scroll.json references missing model '{model_entry}'")

    return issues


def validate_recipes_and_data_cleanliness(
    recipe_map,
    data_json_texts,
    expected_recipes=EXPECTED_RECIPES,
    expected_scroll_recipes=EXPECTED_SCROLL_RECIPES,
    expected_spells=EXPECTED_SPELLS,
):
    """Validate exact 20 recipes, 8 bound SpellScrollData recipes, and zero irons_spellbooks/geckolib data refs."""
    issues = []
    expected_set = set(expected_recipes)
    actual_set = set(recipe_map.keys())
    missing = sorted(expected_set - actual_set)
    extra = sorted(actual_set - expected_set)
    if missing:
        issues.append(f"missing recipe(s) ({len(missing)}): {missing[:8]}")
    if extra:
        issues.append(f"unexpected recipe(s) ({len(extra)}): {extra[:8]}")

    scroll_item_id = f"{MOD_ID}:spell_scroll"
    scroll_comp_key = f"{MOD_ID}:spell_scroll"
    expected_spell_set = set(expected_spells)

    for stem, expected_spell in sorted(expected_scroll_recipes.items()):
        rdata = recipe_map.get(stem)
        if not isinstance(rdata, dict):
            issues.append(f"bound scroll recipe '{stem}' missing or invalid JSON object")
            continue
        result = rdata.get("result")
        if not isinstance(result, dict):
            issues.append(f"bound scroll recipe '{stem}' missing 'result' object")
            continue
        if result.get("id") != scroll_item_id:
            issues.append(f"bound scroll recipe '{stem}' result.id={result.get('id')!r} (expected '{scroll_item_id}')")
        comps = result.get("components")
        scroll_data = comps.get(scroll_comp_key) if isinstance(comps, dict) else None
        if not isinstance(scroll_data, dict):
            issues.append(f"bound scroll recipe '{stem}' missing result.components['{scroll_comp_key}']")
            continue
        spell_id = scroll_data.get("spell_id")
        level = scroll_data.get("level")
        locked = scroll_data.get("locked")
        if spell_id != expected_spell or spell_id not in expected_spell_set:
            issues.append(
                f"bound scroll recipe '{stem}' SpellScrollData.spell_id={spell_id!r} (expected '{expected_spell}')"
            )
        if not isinstance(level, int) or isinstance(level, bool) or level < 1:
            issues.append(f"bound scroll recipe '{stem}' SpellScrollData.level={level!r} (expected int >= 1)")
        if locked is not True:
            issues.append(f"bound scroll recipe '{stem}' SpellScrollData.locked={locked!r} (expected True)")

    for stem, rdata in sorted(recipe_map.items()):
        if stem in expected_scroll_recipes or not isinstance(rdata, dict):
            continue
        res = rdata.get("result")
        if isinstance(res, dict) and res.get("id") == scroll_item_id:
            issues.append(f"unexpected extra recipe '{stem}' outputting '{scroll_item_id}'")

    for entry_path, raw_text in sorted(data_json_texts.items()):
        lowered = raw_text.lower()
        for bad_tok in FORBIDDEN_DATA_TOKENS:
            if bad_tok in lowered:
                issues.append(f"forbidden legacy token '{bad_tok}' found in {entry_path}")
                break

    return issues


def validate_world_data_sets(
    jar_names,
    expected_loot=EXPECTED_LOOT_TABLES,
    expected_damage=EXPECTED_DAMAGE_TYPES,
    expected_worldgen=EXPECTED_WORLDGEN_JSONS,
):
    """Validate exact 6 loot tables, 5 custom damage types, and 2 King's Tomb worldgen JSONs."""
    issues = []

    def _check_set(label, prefix, expected_items):
        actual = {
            n[len(prefix):-5]
            for n in jar_names
            if n.startswith(prefix) and n.endswith(".json")
        }
        exp = set(expected_items)
        miss = sorted(exp - actual)
        ext = sorted(actual - exp)
        if miss:
            issues.append(f"missing {label} ({len(miss)}): {miss[:5]}")
        if ext:
            issues.append(f"unexpected {label} ({len(ext)}): {ext[:5]}")

    _check_set("loot_table", f"data/{MOD_ID}/loot_table/", expected_loot)
    _check_set("damage_type", f"data/{MOD_ID}/damage_type/", expected_damage)
    _check_set("worldgen", f"data/{MOD_ID}/worldgen/", expected_worldgen)
    return issues


def validate_mixins_and_logo(jar_names, mixins_data, logo_bytes):
    """Validate logo.png PNG header and zoltraak_cinematic.mixins.json JAVA_25 config."""
    issues = []
    if "logo.png" not in jar_names or not logo_bytes:
        issues.append("missing logo.png in JAR")
    elif not logo_bytes.startswith(b"\x89PNG\r\n\x1a\n"):
        issues.append("logo.png does not have a valid PNG signature")

    mixin_entry = f"{MOD_ID}.mixins.json"
    if mixin_entry not in jar_names or not isinstance(mixins_data, dict):
        issues.append(f"missing or invalid {mixin_entry} in JAR")
    else:
        if mixins_data.get("compatibilityLevel") != "JAVA_25":
            issues.append(
                f"{mixin_entry} compatibilityLevel={mixins_data.get('compatibilityLevel')!r} (expected 'JAVA_25')"
            )
        if mixins_data.get("package") != "com.frierenflight.zoltraakcinematic.mixin":
            issues.append(f"{mixin_entry} unexpected package={mixins_data.get('package')!r}")
        client_mixins = mixins_data.get("client")
        if not isinstance(client_mixins, list) or not client_mixins:
            issues.append(f"{mixin_entry} missing non-empty 'client' mixin list")
    return issues


def validate_root_docs_exist(base_dir, expected_docs=EXPECTED_ROOT_DOCS):
    """Validate all required release documentation & legal files exist and are non-empty in repo root."""
    issues = []
    for doc_name in expected_docs:
        doc_path = os.path.join(base_dir, doc_name)
        if not os.path.isfile(doc_path):
            issues.append(f"missing root doc: {doc_name}")
        elif os.path.getsize(doc_path) <= 0:
            issues.append(f"empty root doc: {doc_name}")
    return issues


def verify_package_assets_and_legal(rep, jar_file, base_dir=None):
    """Gate 5: Validate built JAR bytecode compliance, legal bundle, root docs, shaders, items, recipes, data, lang, sounds & geo."""
    root = base_dir or BASE_DIR
    version_json = read_mc_version_json(os.path.join(root, "libs_26_4"))

    with zipfile.ZipFile(jar_file, "r") as zf:
        names = set(zf.namelist())

        # 1. Bytecode major version & zero leaked test/shaded classes
        bad_versions = []
        leaked_classes = []
        class_entries = [n for n in names if n.endswith(".class") and not n.startswith("META-INF/")]
        for entry in class_entries:
            if entry.startswith((
                "com/frierenflight/zoltraakcinematic/test/",
                "net/minecraft/",
                "com/mojang/",
                "org/objectweb/asm/",
                "net/minecraftforge/",
            )):
                leaked_classes.append(entry)
            hdr = zf.read(entry)[:8]
            major = int.from_bytes(hdr[6:8], "big")
            if major > EXPECTED_JAVA_MAJOR:
                bad_versions.append((entry, major))
        rep.check(
            len(class_entries) > 0 and not bad_versions and not leaked_classes,
            f"JAR bytecode hygiene: {len(class_entries)} class(es) <= Java 25 (major {EXPECTED_JAVA_MAJOR}), 0 test/third-party leaks",
            f"JAR bytecode hygiene failed: count={len(class_entries)}, bad_versions={bad_versions[:5]}, leaked={leaked_classes[:5]}",
        )

        # 2. Legal bundle (LICENSE + NOTICE.txt at JAR root and META-INF/)
        for legal_name in ("LICENSE", "NOTICE.txt"):
            has_root = legal_name in names
            has_meta = f"META-INF/{legal_name}" in names
            txt = zf.read(legal_name).decode("utf-8", errors="ignore") if has_root else ""
            has_notice = ("All Rights Reserved" in txt) and ("Aling7788565" in txt)
            rep.check(
                has_root and has_meta and has_notice,
                f"Legal bundle ({legal_name}): verified at JAR root and META-INF/ (All Rights Reserved)",
                f"Legal bundle ({legal_name}) invalid: root={has_root}, META-INF={has_meta}, copyright={has_notice}",
            )

        # 3. Root documentation & legal files in repo root
        doc_issues = validate_root_docs_exist(root)
        rep.check(
            not doc_issues,
            f"Root documentation suite: all {len(EXPECTED_ROOT_DOCS)}/{len(EXPECTED_ROOT_DOCS)} files verified ({', '.join(EXPECTED_ROOT_DOCS)})",
            f"Root documentation suite incomplete: {doc_issues}",
        )

        # 4. META-INF/neoforge.mods.toml
        toml_entry = "META-INF/neoforge.mods.toml"
        if toml_entry in names:
            toml_issues = validate_neoforge_mods_toml(zf.read(toml_entry).decode("utf-8"))
            rep.check(
                not toml_issues,
                f"Mod manifest ({toml_entry}): modId={MOD_ID}, version={MOD_VERSION}, zero required third-party dependencies",
                f"Mod manifest ({toml_entry}) invalid: {toml_issues}",
            )
        else:
            rep.check(False, "", f"Missing {toml_entry} in JAR")

        # 5. pack.mcmeta
        if "pack.mcmeta" in names:
            pack_data = parse_json_no_dupes(zf.read("pack.mcmeta").decode("utf-8"))
            pack_issues = validate_pack_mcmeta(pack_data, version_json)
            pv_note = ""
            if version_json and "pack_version" in version_json:
                pv = version_json["pack_version"]
                pv_note = f" (verified against version.json resource={pv.get('resource_major')}, data={pv.get('data_major')})"
            rep.check(
                not pack_issues,
                f"pack.mcmeta: valid MC 26.4 format range{pv_note}",
                f"pack.mcmeta invalid: {pack_issues}",
            )
        else:
            rep.check(False, "", "Missing pack.mcmeta in JAR")

        # 6. logo.png & zoltraak_cinematic.mixins.json
        logo_bytes = zf.read("logo.png") if "logo.png" in names else b""
        mixin_entry = f"{MOD_ID}.mixins.json"
        mixins_data = json.loads(zf.read(mixin_entry).decode("utf-8")) if mixin_entry in names else None
        ml_issues = validate_mixins_and_logo(names, mixins_data, logo_bytes)
        rep.check(
            not ml_issues,
            f"Mod branding & Mixin config: logo.png (PNG) & {mixin_entry} (JAVA_25) verified",
            f"Mod branding & Mixin config invalid: {ml_issues}",
        )

        # 7. All JSON & MCMETA entries parse with zero duplicate keys
        bad_json = []
        json_count = 0
        for entry in sorted(names):
            if entry.endswith((".json", ".mcmeta")):
                json_count += 1
                try:
                    parse_json_no_dupes(zf.read(entry).decode("utf-8"))
                except Exception as exc:
                    bad_json.append((entry, str(exc)))
        rep.check(
            not bad_json,
            f"JSON/MCMETA syntax: all {json_count} file(s) parsed cleanly with zero duplicate keys",
            f"Invalid JSON/MCMETA in JAR: {bad_json[:5]}",
        )

        # 8. Core shaders bundled in JAR (exact 32 stems -> 64 .vsh/.fsh, 0 .json)
        shader_bundle_issues = validate_core_shader_bundle(names)
        rep.check(
            not shader_bundle_issues,
            f"Core shader bundle: {len(CORE_SHADER_NAMES)}/{len(CORE_SHADER_NAMES)} stems ({len(CORE_SHADER_NAMES) * 2} .vsh/.fsh, 0 .json) verified in JAR",
            f"Core shader bundle invalid: {shader_bundle_issues[:8]}",
        )

        # 9. Client Item Definitions (exact 24 items/*.json matching ModCinematicItems + 12-spell spell_scroll.json)
        item_def_prefix = f"assets/{MOD_ID}/items/"
        item_defs_map = {
            n[len(item_def_prefix):-5]: json.loads(zf.read(n).decode("utf-8"))
            for n in sorted(names)
            if n.startswith(item_def_prefix) and n.endswith(".json")
        }
        mod_items_path = os.path.join(
            root, "src", "main", "java", "com", "frierenflight", "zoltraakcinematic",
            "registry", "ModCinematicItems.java",
        )
        mod_items_src = None
        if os.path.isfile(mod_items_path):
            with open(mod_items_path, "r", encoding="utf-8") as mif:
                mod_items_src = mif.read()
        item_issues = validate_client_item_definitions_bundle(
            item_defs_map,
            jar_names=names,
            mod_items_java_src=mod_items_src,
        )
        rep.check(
            not item_issues,
            f"Client Item Definitions: {len(item_defs_map)}/{len(EXPECTED_CLIENT_ITEM_DEFS)} items/*.json + spell_scroll.json ({len(EXPECTED_SPELLS)}/{len(EXPECTED_SPELLS)} spells) verified",
            f"Client Item Definition errors: {item_issues[:8]}",
        )

        # 10. Recipes (exact 20, 8 bound SpellScrollData recipes) & zero irons_spellbooks/geckolib in data JSONs
        recipe_prefix = f"data/{MOD_ID}/recipe/"
        recipe_map = {
            n[len(recipe_prefix):-5]: json.loads(zf.read(n).decode("utf-8"))
            for n in sorted(names)
            if n.startswith(recipe_prefix) and n.endswith(".json")
        }
        data_json_texts = {
            n: zf.read(n).decode("utf-8", errors="replace")
            for n in sorted(names)
            if n.startswith("data/") and n.endswith(".json")
        }
        recipe_issues = validate_recipes_and_data_cleanliness(recipe_map, data_json_texts)
        rep.check(
            not recipe_issues,
            f"Recipes & data cleanliness: {len(recipe_map)}/{len(EXPECTED_RECIPES)} recipes ({len(EXPECTED_SCROLL_RECIPES)} bound scrolls), 0 irons_spellbooks/geckolib refs across {len(data_json_texts)} data JSONs",
            f"Recipes & data cleanliness failed: {recipe_issues[:8]}",
        )

        # 11. Loot tables (6), custom damage types (5), and King's Tomb worldgen JSONs (2)
        world_data_issues = validate_world_data_sets(names)
        rep.check(
            not world_data_issues,
            f"World & combat data sets: {len(EXPECTED_LOOT_TABLES)} loot tables, {len(EXPECTED_DAMAGE_TYPES)} damage types, {len(EXPECTED_WORLDGEN_JSONS)} King's Tomb worldgen JSONs verified",
            f"World & combat data sets invalid: {world_data_issues[:8]}",
        )

        # 12. Localization parity (mandatory en_us.json <-> th_th.json >= 398 keys, 0 malformed %1/%2)
        en_path = f"assets/{MOD_ID}/lang/en_us.json"
        th_path = f"assets/{MOD_ID}/lang/th_th.json"
        if en_path in names and th_path in names:
            en_d = json.loads(zf.read(en_path).decode("utf-8"))
            th_d = json.loads(zf.read(th_path).decode("utf-8"))
            lang_issues = validate_lang_parity(en_d, th_d)
            rep.check(
                not lang_issues,
                f"Localization parity: en_us.json & th_th.json matched 100% ({len(en_d)} keys >= {MIN_LANG_KEYS}, 0 blanks, 0 malformed placeholders)",
                f"Localization parity failed: {lang_issues[:8]}",
            )
        else:
            rep.check(False, "", f"Missing required localization file(s): en_us={en_path in names}, th_th={th_path in names}")

        # 13. Sound integrity (mandatory 19 mono Vorbis .ogg + 25 sounds.json events)
        sounds_path = f"assets/{MOD_ID}/sounds.json"
        bundled_oggs = {n for n in names if n.startswith(f"assets/{MOD_ID}/sounds/") and n.endswith(".ogg")}
        sound_issues = []
        event_count = 0
        if sounds_path not in names:
            sound_issues.append("missing assets/zoltraak_cinematic/sounds.json")
        else:
            sdata = json.loads(zf.read(sounds_path).decode("utf-8"))
            event_count = len(sdata)
            if event_count != EXPECTED_SOUND_EVENT_COUNT:
                sound_issues.append(
                    f"sounds.json event count={event_count}, expected {EXPECTED_SOUND_EVENT_COUNT}"
                )
            if len(bundled_oggs) != EXPECTED_OGG_COUNT:
                sound_issues.append(
                    f"bundled .ogg count={len(bundled_oggs)}, expected {EXPECTED_OGG_COUNT}"
                )
            ref_oggs = set()
            for ev_key, entry in sdata.items():
                for snd in entry.get("sounds", []):
                    raw = snd["name"] if isinstance(snd, dict) else snd
                    ns, rel = raw.split(":", 1) if ":" in raw else (MOD_ID, raw)
                    if ns == MOD_ID:
                        op = f"assets/{MOD_ID}/sounds/{rel}.ogg"
                        ref_oggs.add(op)
                        if op not in names:
                            sound_issues.append(f"missing:{op}")
                        else:
                            ok_ogg, detail = inspect_ogg_bytes(zf.read(op))
                            if not ok_ogg:
                                sound_issues.append(f"{op}:{detail}")
            for orphan in sorted(bundled_oggs - ref_oggs):
                sound_issues.append(f"orphan:{orphan}")
        rep.check(
            not sound_issues,
            f"Audio integrity: {len(bundled_oggs)}/{EXPECTED_OGG_COUNT} mono Vorbis .ogg files & {event_count}/{EXPECTED_SOUND_EVENT_COUNT} sounds.json events verified",
            f"Audio integrity failed: {sound_issues[:8]}",
        )

        # 14. Qual Boss Geo & Animation integrity (mandatory)
        geo_path = f"assets/{MOD_ID}/geo/entity/qual_boss.geo.json"
        anim_path = f"assets/{MOD_ID}/animations/entity/qual_boss.animation.json"
        geo_data = json.loads(zf.read(geo_path).decode("utf-8")) if geo_path in names else None
        anim_data = json.loads(zf.read(anim_path).decode("utf-8")) if anim_path in names else None
        q_issues = []
        if geo_data is None:
            q_issues.append("missing qual_boss.geo.json")
        if anim_data is None:
            q_issues.append("missing qual_boss.animation.json")
        q_issues.extend(validate_qual_boss_geo_and_anim(geo_data, anim_data))
        rep.check(
            not q_issues,
            "Qual Boss Bedrock Geo & Animations: qual_boss.geo.json (27 bones, 94 cubes, 256x256) & qual_boss.animation.json (6 clips) verified",
            f"Qual Boss Geo/Anim integrity failed: {q_issues[:8]}",
        )

        # 15. Data directory hygiene (ban legacy 1.20.1 plural dirs)
        legacy_plural = [
            n for n in names
            if re.match(r"^data/[^/]+/(?:recipes|loot_tables|tags/(?:items|blocks|entity_types))/", n)
        ]
        rep.check(
            not legacy_plural,
            "Data pack layout: zero legacy MC 1.20.1 plural directories",
            f"Legacy 1.20.1 plural data directories forbidden in MC 26.4: {legacy_plural[:5]}",
        )


# ==============================================================================
# Gate 6: Pure-Java Unit Tests (Zero MC/NeoForge JARs) & Python Unit Tests
# ==============================================================================
def _collect_shimmed_fqns(test_src_dir):
    """Return set of fully qualified class names defined as test-only shims under src/test/java/."""
    shimmed = set()
    if not os.path.isdir(test_src_dir):
        return shimmed
    for r, _, files in os.walk(test_src_dir):
        for fname in files:
            if not fname.endswith(".java"):
                continue
            rel = os.path.relpath(os.path.join(r, fname), test_src_dir).replace(os.sep, "/")
            fqn = rel[:-5].replace("/", ".")
            if not fqn.startswith("com.frierenflight.zoltraakcinematic.test."):
                shimmed.add(fqn)
    return shimmed


def _collect_pure_java_main_sources(main_src_dir, shimmed_fqns):
    """Return src/main/java files that depend only on JDK 25, com.frierenflight.*, or test-only shims."""
    pure_files = []
    if not os.path.isdir(main_src_dir):
        return pure_files
    import_re = re.compile(r"^\s*import\s+(?:static\s+)?([A-Za-z0-9_.*]+)\s*;", re.MULTILINE)
    for r, _, files in os.walk(main_src_dir):
        for fname in sorted(files):
            if not fname.endswith(".java"):
                continue
            fp = os.path.join(r, fname)
            with open(fp, "r", encoding="utf-8") as rf:
                src = rf.read()
            is_pure = True
            for m in import_re.finditer(src):
                imp = m.group(1)
                if imp.startswith(("java.", "javax.", "com.frierenflight.")):
                    continue
                if imp in shimmed_fqns or any(imp.startswith(s + ".") for s in shimmed_fqns):
                    continue
                is_pure = False
                break
            if is_pure:
                pure_files.append(fp)
    return pure_files


def run_java_unit_tests(base_dir=None):
    """Gate 6a: Compile Pure-Java production classes + src/test/java with JDK 25 (ZERO MC/NeoForge JARs) and run ZoltraakUnitTestRunner."""
    root = base_dir or BASE_DIR
    main_src = os.path.join(root, "src", "main", "java")
    test_src = os.path.join(root, "src", "test", "java")

    print("\n==================================================")
    print("  GATE 6a: Pure-Java Unit Tests (JDK 25, Zero MC JARs)")
    print("==================================================")

    if not os.path.isdir(test_src):
        print(f"  [SKIP] No Java unit tests directory at {test_src}")
        return True

    shimmed_fqns = _collect_shimmed_fqns(test_src)
    pure_main_files = _collect_pure_java_main_sources(main_src, shimmed_fqns)

    test_files = []
    test_classes = []
    for r, _, files in os.walk(test_src):
        for fname in sorted(files):
            if not fname.endswith(".java"):
                continue
            fp = os.path.join(r, fname)
            test_files.append(fp)
            if fname.endswith("Test.java") and fname != "UnitTest.java":
                rel = os.path.relpath(fp, test_src).replace(os.sep, "/")
                test_classes.append(rel[:-5].replace("/", "."))

    if not test_classes:
        print("  [SKIP] No *Test.java classes found under src/test/java/")
        return True

    test_bin = os.path.join(root, "build", "v4", "test", "classes")
    if os.path.exists(test_bin):
        shutil.rmtree(test_bin)
    os.makedirs(test_bin, exist_ok=True)

    all_compile_files = pure_main_files + test_files
    argfile = os.path.join(root, "build", "v4", "test", "sources.args")
    argfile_rel = os.path.relpath(argfile, root)
    test_bin_rel = os.path.relpath(test_bin, root)
    write_relative_argfile(argfile, all_compile_files, root)

    print(
        f"  [Compile] Compiling {len(pure_main_files)} pure-Java main file(s) + "
        f"{len(test_files)} test file(s) with JDK 25 (--release 25, zero external JARs)..."
    )
    try:
        res_cmp = run_cmd(
            [javac_path, "-encoding", "UTF-8", "--release", "25", "-proc:none", "-d", test_bin_rel, f"@{argfile_rel}"],
            cwd=root,
        )
    finally:
        if os.path.exists(argfile):
            os.remove(argfile)

    if res_cmp.returncode != 0:
        print("  [FAIL] Pure-Java unit test compilation failed!")
        if res_cmp.stderr:
            print(res_cmp.stderr.rstrip())
        return False

    res_dir = os.path.join(root, "src", "main", "resources")
    run_cp_parts = [test_bin]
    if os.path.isdir(res_dir):
        run_cp_parts.append(res_dir)
    run_cp = os.pathsep.join(run_cp_parts)

    cmd = [
        java_path, "-cp", run_cp,
        "com.frierenflight.zoltraakcinematic.test.ZoltraakUnitTestRunner",
    ] + sorted(test_classes)
    res_run = run_cmd(cmd, cwd=root)
    if res_run.stdout:
        print(res_run.stdout.rstrip())
    if res_run.stderr:
        print(res_run.stderr.rstrip())
    return res_run.returncode == 0


def run_python_unit_tests(base_dir=None):
    """Gate 6b: Run Python unit & mutation tests under tests_v4/python/."""
    root = base_dir or BASE_DIR
    tests_dir = os.path.join(root, "tests_v4", "python")

    print("\n==================================================")
    print("  GATE 6b: Python Unit & Mutation Tests (tests_v4/python/)")
    print("==================================================")

    if not os.path.isdir(tests_dir):
        print(f"  [SKIP] No Python unit tests directory at {tests_dir}")
        return True

    loader = unittest.TestLoader()
    suite = loader.discover(tests_dir, pattern="test_*.py")
    runner = unittest.TextTestRunner(stream=sys.stdout, verbosity=1)
    result = runner.run(suite)
    return result.wasSuccessful()


def run_live_server_qa(
    base_dir=None,
    jar_file=None,
    server_dir=None,
    stress_preset=None,
    bootstrap_server=False,
    skip_stress=False,
    extra_args=None,
):
    """Delegate headless Dedicated Server 26.4 QA & stress benchmarking to tools_v4/run_server_test_v4.py."""
    root = base_dir or BASE_DIR
    script_path = os.path.join(root, "tools_v4", "run_server_test_v4.py")

    print("\n==================================================")
    print("  LIVE SERVER QA: Headless NeoForge 26.4 Runner")
    print("==================================================")

    if not os.path.isfile(script_path):
        print(f"  [FAIL] Missing live server QA runner: {script_path}")
        return False

    cmd = [sys.executable, script_path]
    if server_dir:
        cmd.extend(["--server-dir", server_dir])
    if bootstrap_server:
        cmd.append("--bootstrap-server")
    if jar_file:
        cmd.extend(["--jar", os.path.abspath(jar_file)])
    if jdk25_home:
        cmd.extend(["--jdk25", jdk25_home])
    if stress_preset:
        cmd.extend(["--stress-preset", stress_preset])
    if skip_stress:
        cmd.append("--skip-stress")
    if extra_args:
        cmd.extend(extra_args)

    res = subprocess.run(cmd, cwd=root)
    return res.returncode == 0


# ==============================================================================
# Full Verification Pipeline (--verify)
# ==============================================================================
def run_full_verify(base_dir=None, deploy=False, deploy_dirs=None):
    """Execute the complete 6-Gate verification pipeline end-to-end."""
    root = base_dir or BASE_DIR
    rep = Reporter()

    # Gate 1: Compile
    if not compile_main(root):
        return False

    # Gate 2: Dual-Macro SPIR-V Shader Hard Gate
    print("\n==================================================")
    print("  GATE 2 & 3: SPIR-V Shaders & RenderPipeline Sync")
    print("==================================================")
    run_shader_gate(root, rep=rep)

    # Gate 3: Shader <-> RenderPipeline Sync
    verify_shader_pipeline_sync(rep, base_dir=root)

    # Package JAR (defer --deploy until all 6 Hard Gates pass!)
    jar_file = package_jar(root, deploy=False)
    if not jar_file:
        return False

    # Gate 4 & 5: BytecodeLinkVerifierV4 + Asset/Data/Legal Bundle Gate
    print("\n==================================================")
    print("  GATE 4 & 5: BytecodeLinkVerifierV4 & Package Audit")
    print("==================================================")
    verify_bytecode_links_gate(rep, jar_file, base_dir=root)
    verify_package_assets_and_legal(rep, jar_file, base_dir=root)

    # Gate 6a: Pure-Java Unit Tests
    if not run_java_unit_tests(root):
        rep.all_passed = False

    # Gate 6b: Python Unit & Mutation Tests
    if not run_python_unit_tests(root):
        rep.all_passed = False

    if rep.all_passed and deploy:
        ok_dep, _ = deploy_jar(jar_file, deploy_dirs=deploy_dirs)
        if not ok_dep:
            rep.all_passed = False

    print("\n==================================================")
    if rep.all_passed:
        print(f"  ALL 6 HARD GATES PASSED ({rep.passed_count} checks passed, 0 failed)!")
    else:
        print(f"  VERIFICATION FAILED ({rep.passed_count} passed, {rep.failed_count} failed — check output above).")
    print("==================================================")
    return rep.all_passed


def main(argv=None):
    parser = argparse.ArgumentParser(
        description="Clean-room v4.0 Build & Verification Suite for Zoltraak: Cinematic Edition (MC 26.4 / JDK 25 / Vulkan)"
    )
    parser.add_argument("--jdk25", default=None, help="Override JDK 25 home directory")
    parser.add_argument("--glslc", default=None, help="Override Vulkan SDK glslc executable path")
    parser.add_argument("--clean", action="store_true", help="Remove temporary build/v4 staging directory (preserves build/server_26_4)")
    parser.add_argument("--compile", action="store_true", help="Run Gate 1: JDK 25 unobfuscated compilation")
    parser.add_argument("--check-shaders", action="store_true", help="Run Gate 2: Offline Dual-Macro SPIR-V shader check")
    parser.add_argument("--package", action="store_true", help="Compile (if needed) and package the v4.0 NeoForge 26.4 JAR")
    parser.add_argument("--unit-test", action="store_true", help="Run Gate 6: Pure-Java unit tests and Python mutation/unit tests")
    parser.add_argument("--verify", action="store_true", help="Run ALL 6 Hard Gates end-to-end")
    parser.add_argument("--deploy", action="store_true", help=f"Copy built JAR to --deploy-dir, ZOLTRAAK_V4_DEPLOY_DIRS, or {DEFAULT_DEPLOY_DIR}")
    parser.add_argument("--deploy-dir", action="append", default=[], help="Target mods folder for --deploy (repeatable)")
    parser.add_argument("--live-server-qa", action="store_true", help="Run headless Dedicated Server 26.4 QA via tools_v4/run_server_test_v4.py")
    parser.add_argument("--server-dir", default=None, help="Dedicated Server 26.4 directory forwarded to --live-server-qa")
    parser.add_argument("--stress-preset", default=None, choices=["standard", "raid"], help="Stress preset forwarded to --live-server-qa")
    parser.add_argument("--bootstrap-server", action="store_true", help="Forward --bootstrap-server to --live-server-qa")
    parser.add_argument("--skip-stress", action="store_true", help="Forward --skip-stress to --live-server-qa")
    args = parser.parse_args(argv)

    configure_toolchain(jdk25_override=args.jdk25, glslc_override=args.glslc)

    if args.clean:
        clean_build()
        if not (args.compile or args.check_shaders or args.package or args.unit_test or args.verify or args.live_server_qa):
            return 0

    if args.verify:
        ok = run_full_verify(deploy=args.deploy, deploy_dirs=args.deploy_dir)
        if ok and args.live_server_qa:
            ok = run_live_server_qa(
                jar_file=os.path.join(BASE_DIR, JAR_NAME),
                server_dir=args.server_dir,
                stress_preset=args.stress_preset,
                bootstrap_server=args.bootstrap_server,
                skip_stress=args.skip_stress,
            )
        return 0 if ok else 1

    # Default action if no task flags were supplied: compile + package
    explicit_any = args.compile or args.check_shaders or args.package or args.unit_test or args.live_server_qa
    ok = True
    built_jar = None
    if args.compile or not explicit_any:
        ok = compile_main() and ok
    if args.check_shaders:
        ok = run_shader_gate() and ok
    if args.package or not explicit_any:
        built_jar = package_jar(deploy=args.deploy, deploy_dirs=args.deploy_dir)
        ok = (built_jar is not None) and ok
    if args.unit_test:
        ok = run_java_unit_tests() and ok
        ok = run_python_unit_tests() and ok
    if args.live_server_qa and ok:
        qa_jar = built_jar or os.path.join(BASE_DIR, JAR_NAME)
        if not os.path.isfile(qa_jar):
            qa_jar = package_jar(deploy=False)
        if not qa_jar:
            ok = False
        else:
            ok = run_live_server_qa(
                jar_file=qa_jar,
                server_dir=args.server_dir,
                stress_preset=args.stress_preset,
                bootstrap_server=args.bootstrap_server,
                skip_stress=args.skip_stress,
            )

    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
