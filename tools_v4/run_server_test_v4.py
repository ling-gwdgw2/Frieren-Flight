#!/usr/bin/env python3
# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""Headless Dedicated-Server 26.4 QA & Stress Auto-Runner for Zoltraak: Cinematic Edition v4.0.

Optionally bootstraps a real NeoForge 26.4 (`26.4.0.34-beta`) Dedicated Server under a
gitignored directory (default: `build/server_26_4`), deploys the compiled v4.0 mod JAR
into `<server-dir>/mods/`, boots the server on JDK 25 with an isolated temporary Overworld
(`--world zoltraak_qa_tmp nogui`), runs `/zoltraak selftest` (14 integration cases) and
`/zoltraak stress <standard|raid> <maxP95Mspt>` (200-tick MSPT & cleanup benchmark) via stdin,
audits ALL captured console output AND `logs/latest.log` for fatal/datapack/Mixin/mod errors
or warnings, cleans up the temporary world safely, and exits with code 0 (PASS) or 1 (FAIL).

Zero external pip dependencies (Python 3 standard library only).
"""

from __future__ import annotations

import argparse
import glob
import math
import os
import queue
import re
import shutil
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.request
from typing import Any, Dict, Iterable, List, Optional, Tuple, Union

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_SERVER_DIR = os.path.join("build", "server_26_4")
DEFAULT_NEOFORGE_VERSION = "26.4.0.34-beta"
NEOFORGE_INSTALLER_URL_TEMPLATE = (
    "https://maven.neoforged.net/releases/net/neoforged/neoforge/"
    "{version}/neoforge-{version}-installer.jar"
)
DEFAULT_JDK25_HOME = r"C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot"
DEFAULT_MAX_P95_MSPT = 35.0
EXPECTED_SELFTEST_CASES = 14

QA_PREFIX = "[ZOLTRAAK-QA]"
QA_WORLD_PREFIX = "zoltraak_qa_"

RESERVED_WORLD_NAMES = frozenset({
    "world",
    "world_nether",
    "world_the_end",
    "mods",
    "config",
    "defaultconfigs",
    "libraries",
    "logs",
    "crash-reports",
})

RE_SAFE_WORLD_NAME = re.compile(r"^[A-Za-z0-9._-]+$")
RE_EULA_TRUE = re.compile(r"^eula\s*=\s*true$", re.IGNORECASE)
RE_INFO_OR_DEBUG_LINE = re.compile(r"/(?:INFO|DEBUG|TRACE)\]")

RE_DONE = re.compile(r"Done \(([0-9.,]+s)\)! For help, type \"help\"")
RE_PASS = re.compile(r"\[ZOLTRAAK-QA\]\s+PASS\s+(\S+)(?:\s+\((.*)\))?")
RE_FAIL = re.compile(r"\[ZOLTRAAK-QA\]\s+FAIL\s+(\S+):\s*(.*)")
RE_QA_WARN = re.compile(r"\[ZOLTRAAK-QA\]\s+WARN\b")
RE_SELFTEST_COMPLETE = re.compile(
    r"\[ZOLTRAAK-QA\]\s+SELFTEST_COMPLETE\s+passed=(\d+)\s+failed=(\d+)\s+total=(\d+)\s+status=(\w+)"
)
RE_STRESS_METRICS = re.compile(
    r"\[ZOLTRAAK-QA\]\s+STRESS\s+(\S+):\s+ticks=(\d+)\s+avg_mspt=([0-9.]+)\s+p50_mspt=([0-9.]+)\s+"
    r"p95_mspt=([0-9.]+)\s+max_mspt=([0-9.]+)\s+server_avg_mspt=([0-9.]+)\s+"
    r"heap_delta_mb=([+-]?[0-9.]+)\s+entities_after_cleanup=(\d+)"
)
RE_STRESS_COMPLETE = re.compile(
    r"\[ZOLTRAAK-QA\]\s+STRESS_COMPLETE\s+preset=(\S+)\s+status=(\w+)"
)

# Benign non-mod Netty OS transport probes emitted by MC 26.4 DebugFile appender when probing Linux/macOS native libs on Windows
BENIGN_PLATFORM_PROBE_PATTERNS = (
    re.compile(r"Could not initialize class io\.netty\.channel\.(?:kqueue|epoll)\.Native"),
)

# Fatal patterns checked strictly on non-INFO/DEBUG/TRACE lines
NON_INFO_FATAL_PATTERNS = (
    re.compile(r"\bNoClassDefFoundError\b"),
    re.compile(r"\bClassNotFoundException\b"),
    re.compile(r"\bNoSuchMethodError\b"),
    re.compile(r"\bNoSuchFieldError\b"),
    re.compile(r"\bAbstractMethodError\b"),
    re.compile(r"\bIncompatibleClassChangeError\b"),
    re.compile(r"\bLinkageError\b"),
    re.compile(r"\bVerifyError\b"),
)

# Fatal patterns checked unconditionally on every log line
ALWAYS_FATAL_PATTERNS = (
    re.compile(r"\bMixinApplyError\b"),
    re.compile(r"\bInvalidMixinException\b"),
    re.compile(r"Failed to load datapack", re.IGNORECASE),
    re.compile(r"Couldn't parse data file", re.IGNORECASE),
    re.compile(r"Failed to parse", re.IGNORECASE),
    re.compile(r"Encountered an unexpected exception"),
    re.compile(r"Exception ticking world"),
    re.compile(r"This crash report has been saved to:"),
)

MOD_STACKFRAME_PATTERN = re.compile(r"^\s*at\s+com\.frierenflight\.zoltraakcinematic\.")
MOD_ERROR_PATTERN = re.compile(
    r"(?:/ERROR\]|ERROR:).*(?:zoltraak_cinematic|zoltraakcinematic|Zoltraak)",
    re.IGNORECASE,
)
MOD_WARN_PATTERN = re.compile(
    r"(?:/WARN\]|WARN:).*(?:zoltraak_cinematic|zoltraakcinematic|Zoltraak)",
    re.IGNORECASE,
)


def _version_sort_key(args_file_path: str) -> List[Tuple[int, int, str]]:
    """Sort NeoForge version directories numerically (e.g. 26.4.0.34-beta > 26.4.0.9-beta)."""
    version_dir = os.path.basename(os.path.dirname(args_file_path))
    parts = re.split(r"(\d+)", version_dir)
    key: List[Tuple[int, int, str]] = []
    for part in parts:
        if part.isdigit():
            key.append((1, int(part), ""))
        else:
            key.append((0, 0, part.lower()))
    return key


def resolve_jdk25_java(jdk25_override: Optional[str] = None) -> str:
    """Resolve the JDK 25 `java` executable from an explicit home/executable override, env, or default path."""
    ext = ".exe" if os.name == "nt" else ""
    if jdk25_override:
        cand = os.path.abspath(jdk25_override)
        if os.path.isfile(cand):
            return cand
        bin_java = os.path.join(cand, "bin", f"java{ext}")
        if os.path.isfile(bin_java):
            return bin_java
        raise FileNotFoundError(f"Specified --jdk25 path does not contain java{ext}: {jdk25_override}")

    candidates = (
        os.environ.get("JAVA25_HOME"),
        DEFAULT_JDK25_HOME if os.name == "nt" else None,
        os.environ.get("JAVA_HOME"),
    )
    for home in candidates:
        if home:
            bin_java = os.path.join(home, "bin", f"java{ext}")
            if os.path.isfile(bin_java):
                return os.path.abspath(bin_java)
    found = shutil.which("java")
    if found:
        return found
    return "java"


def read_configured_level_name(server_dir: str) -> str:
    """Return the configured `level-name` from server.properties if present, else 'world'."""
    props_path = os.path.join(server_dir, "server.properties")
    if not os.path.isfile(props_path):
        return "world"
    with open(props_path, "r", encoding="utf-8", errors="replace") as f:
        for raw in f:
            line = raw.strip()
            if not line or line.startswith("#"):
                continue
            if "=" in line:
                k, v = line.split("=", 1)
                if k.strip().lower() == "level-name":
                    val = v.strip()
                    if val:
                        return val
    return "world"


def validate_world_name(server_dir: str, world_name: str) -> str:
    """Strictly validate a temporary QA world name to prevent path traversal or touching live worlds."""
    if not isinstance(world_name, str) or not world_name:
        raise ValueError("world_name must be a non-empty string")
    if "/" in world_name or "\\" in world_name or ":" in world_name or ".." in world_name:
        raise ValueError(f"Unsafe world_name (contains path separator or traversal): {world_name!r}")
    if world_name in (".", "..") or not RE_SAFE_WORLD_NAME.match(world_name):
        raise ValueError(f"Unsafe world_name (must match [A-Za-z0-9._-]+): {world_name!r}")
    if not world_name.startswith(QA_WORLD_PREFIX):
        raise ValueError(f"world_name must start with {QA_WORLD_PREFIX!r} for safety: {world_name!r}")
    if world_name.lower() in RESERVED_WORLD_NAMES:
        raise ValueError(f"world_name cannot be a reserved server directory: {world_name!r}")

    configured_level = read_configured_level_name(server_dir)
    if world_name.lower() == configured_level.lower():
        raise ValueError(
            f"world_name {world_name!r} matches server.properties level-name; refusing to touch live world"
        )

    server_real = os.path.realpath(server_dir)
    candidate_raw = os.path.join(server_real, world_name)
    if os.path.islink(candidate_raw):
        raise ValueError(f"Refusing to touch symlinked world path: {candidate_raw}")
    candidate_real = os.path.realpath(candidate_raw)
    if os.path.commonpath([server_real, candidate_real]) != server_real or candidate_real == server_real:
        raise ValueError(f"Resolved world path escapes server_dir: {candidate_real}")
    return candidate_real


def find_neoforge_args_file(server_dir: str, is_windows: Optional[bool] = None) -> Optional[str]:
    """Locate the highest-version NeoForge `win_args.txt` (Windows) or `unix_args.txt` (POSIX)."""
    if is_windows is None:
        is_windows = os.name == "nt"
    args_filename = "win_args.txt" if is_windows else "unix_args.txt"
    pattern = os.path.join(server_dir, "libraries", "net", "neoforged", "neoforge", "*", args_filename)
    matches = sorted(glob.glob(pattern), key=_version_sort_key, reverse=True)
    return matches[0] if matches else None


def find_mod_jar(repo_root: str = REPO_ROOT, jar_override: Optional[str] = None) -> str:
    """Locate the built NeoForge 26.4 v4.0 mod JAR."""
    if jar_override:
        abs_jar = os.path.abspath(jar_override)
        if not os.path.isfile(abs_jar):
            raise FileNotFoundError(f"Specified JAR not found: {abs_jar}")
        return abs_jar

    pattern = os.path.join(repo_root, "zoltraak_cinematic-neoforge-26.4-*.jar")
    candidates = sorted(glob.glob(pattern), key=os.path.getmtime, reverse=True)
    if not candidates:
        raise FileNotFoundError(
            f"No built v4.0 JAR matching {pattern}. Run: python build_v4.py --clean --verify"
        )
    return candidates[0]


def deploy_mod_jar(jar_path: str, server_dir: str) -> str:
    """Replace any stale `zoltraak_cinematic-*.jar` inside `<server_dir>/mods/` with `jar_path`."""
    mods_dir = os.path.join(server_dir, "mods")
    os.makedirs(mods_dir, exist_ok=True)
    for existing in glob.glob(os.path.join(mods_dir, "zoltraak_cinematic-*.jar")):
        os.remove(existing)
    dest = os.path.join(mods_dir, os.path.basename(jar_path))
    shutil.copy2(jar_path, dest)
    return dest


def check_eula_accepted(server_dir: str) -> bool:
    """Return True if `eula.txt` exists in `server_dir` and sets `eula=true`."""
    eula_path = os.path.join(server_dir, "eula.txt")
    if not os.path.isfile(eula_path):
        return False
    with open(eula_path, "r", encoding="utf-8", errors="replace") as f:
        for raw in f:
            if RE_EULA_TRUE.match(raw.strip()):
                return True
    return False


def ensure_server_config(server_dir: str) -> None:
    """Write `eula.txt` (`eula=true`) and minimal headless QA `server.properties` in `server_dir`."""
    os.makedirs(server_dir, exist_ok=True)
    eula_path = os.path.join(server_dir, "eula.txt")
    with open(eula_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("# Auto-generated by Zoltraak v4.0 QA runner (for local automated testing)\n")
        f.write("eula=true\n")

    props_path = os.path.join(server_dir, "server.properties")
    default_props = [
        "# Auto-generated by Zoltraak v4.0 Dedicated Server 26.4 QA Bootstrap",
        "online-mode=false",
        "enable-command-block=false",
        "spawn-protection=0",
        "view-distance=6",
        "simulation-distance=6",
        "level-type=minecraft:normal",
        "level-name=world",
        "pause-when-empty-seconds=0",
        "use-native-transport=false",
        "enforce-secure-profile=false",
        "max-players=4",
        "motd=Zoltraak Cinematic v4.0 QA Server",
    ]
    with open(props_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(default_props) + "\n")


def bootstrap_neoforge_server(
    server_dir: str,
    jdk25_java: str,
    neoforge_version: str = DEFAULT_NEOFORGE_VERSION,
    installer_url: Optional[str] = None,
) -> str:
    """Download NeoForge 26.4 installer if needed, install Dedicated Server with JDK 25, and write QA configs."""
    server_dir = os.path.abspath(server_dir)
    os.makedirs(server_dir, exist_ok=True)
    existing_args = find_neoforge_args_file(server_dir)
    if existing_args:
        ensure_server_config(server_dir)
        print(f"[Bootstrap] NeoForge server already installed: {existing_args}")
        return existing_args

    installer_name = f"neoforge-{neoforge_version}-installer.jar"
    installer_path = os.path.join(server_dir, installer_name)
    url = installer_url or NEOFORGE_INSTALLER_URL_TEMPLATE.format(version=neoforge_version)

    if not os.path.isfile(installer_path) or os.path.getsize(installer_path) < 1024:
        print(f"[Bootstrap] Downloading {url} ...")
        req = urllib.request.Request(url, headers={"User-Agent": "ZoltraakCinematicQA/4.0"})
        tmp_path = installer_path + ".part"
        try:
            with urllib.request.urlopen(req, timeout=120) as resp, open(tmp_path, "wb") as out:
                shutil.copyfileobj(resp, out)
            os.replace(tmp_path, installer_path)
        except Exception:
            if os.path.exists(tmp_path):
                try:
                    os.remove(tmp_path)
                except OSError:
                    pass
            raise
        size_mb = os.path.getsize(installer_path) / (1024.0 * 1024.0)
        print(f"[Bootstrap] Downloaded {installer_name} ({size_mb:.2f} MB)")
    else:
        print(f"[Bootstrap] Reusing cached installer: {installer_path}")

    print(f"[Bootstrap] Running NeoForge {neoforge_version} --installServer with {jdk25_java} ...")
    install_cmd = [jdk25_java, "-jar", installer_path, "--installServer"]
    result = subprocess.run(
        install_cmd,
        cwd=server_dir,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    if result.returncode != 0:
        tail = (result.stdout or "")[-2000:] + "\n" + (result.stderr or "")[-2000:]
        raise RuntimeError(
            f"NeoForge --installServer failed with exit code {result.returncode}:\n{tail}"
        )

    args_file = find_neoforge_args_file(server_dir)
    if not args_file:
        raise FileNotFoundError(
            f"NeoForge --installServer finished cleanly but win_args.txt/unix_args.txt was not found under {server_dir}"
        )

    ensure_server_config(server_dir)
    print(f"[Bootstrap] Dedicated Server 26.4 ready: {args_file}")
    return args_file


def build_launch_command(
    server_dir: str,
    world_name: str,
    java_exe: str = "java",
    extra_jvm_args: Optional[List[str]] = None,
    is_windows: Optional[bool] = None,
) -> List[str]:
    """Construct a direct JDK 25 JVM launch command (no run.bat pause hangs) for NeoForge 26.4."""
    args_file = find_neoforge_args_file(server_dir, is_windows=is_windows)
    if not args_file:
        args_name = "win_args.txt" if (os.name == "nt" if is_windows is None else is_windows) else "unix_args.txt"
        raise FileNotFoundError(
            f"Could not find {args_name} under {server_dir}/libraries/net/neoforged/neoforge/. "
            "Run with --bootstrap-server to install NeoForge 26.4."
        )

    cmd = [java_exe]
    user_jvm_args = os.path.join(server_dir, "user_jvm_args.txt")
    if os.path.isfile(user_jvm_args):
        cmd.append("@user_jvm_args.txt")
    else:
        cmd.extend(["-Xms1G", "-Xmx4G"])

    if extra_jvm_args:
        cmd.extend(extra_jvm_args)

    rel_args = os.path.relpath(args_file, server_dir)
    cmd.append("@" + rel_args)
    cmd.extend(["--world", world_name, "nogui"])
    return cmd


class QaLogAnalyzer:
    """Line-by-line parser for NeoForge 26.4 dedicated server logs & `[ZOLTRAAK-QA]` markers."""

    def __init__(self) -> None:
        self.server_ready: bool = False
        self.boot_time_str: Optional[str] = None
        self.selftest_passes: List[Tuple[str, str]] = []
        self.selftest_fails: List[Tuple[str, str]] = []
        self.selftest_complete: Optional[Dict[str, Any]] = None
        self.stress_metrics: Optional[Dict[str, Any]] = None
        self.stress_complete: Optional[Dict[str, Any]] = None
        self.fatal_errors: List[str] = []
        self.mod_warnings: List[str] = []

    def feed(self, line: str) -> None:
        clean = line.rstrip("\r\n")
        if not self.server_ready:
            m_done = RE_DONE.search(clean)
            if m_done:
                self.server_ready = True
                self.boot_time_str = m_done.group(1)

        m_pass = RE_PASS.search(clean)
        if m_pass:
            self.selftest_passes.append((m_pass.group(1), m_pass.group(2) or ""))
            return

        m_fail = RE_FAIL.search(clean)
        if m_fail:
            self.selftest_fails.append((m_fail.group(1), m_fail.group(2).strip()))
            return

        if RE_QA_WARN.search(clean):
            self.mod_warnings.append(clean)
            return

        m_st_done = RE_SELFTEST_COMPLETE.search(clean)
        if m_st_done:
            self.selftest_complete = {
                "passed": int(m_st_done.group(1)),
                "failed": int(m_st_done.group(2)),
                "total": int(m_st_done.group(3)),
                "status": m_st_done.group(4),
            }
            return

        m_stress = RE_STRESS_METRICS.search(clean)
        if m_stress:
            self.stress_metrics = {
                "preset": m_stress.group(1),
                "ticks": int(m_stress.group(2)),
                "avg_mspt": float(m_stress.group(3)),
                "p50_mspt": float(m_stress.group(4)),
                "p95_mspt": float(m_stress.group(5)),
                "max_mspt": float(m_stress.group(6)),
                "server_avg_mspt": float(m_stress.group(7)),
                "heap_delta_mb": float(m_stress.group(8)),
                "entities_after_cleanup": int(m_stress.group(9)),
            }
            return

        m_stress_done = RE_STRESS_COMPLETE.search(clean)
        if m_stress_done:
            self.stress_complete = {
                "preset": m_stress_done.group(1),
                "status": m_stress_done.group(2),
            }
            return

        # Catch multi-line stacktrace frames belonging directly to our mod
        if MOD_STACKFRAME_PATTERN.search(clean):
            self.fatal_errors.append(clean)
            return

        for pat in ALWAYS_FATAL_PATTERNS:
            if pat.search(clean):
                self.fatal_errors.append(clean)
                return

        if not RE_INFO_OR_DEBUG_LINE.search(clean):
            if not any(bp.search(clean) for bp in BENIGN_PLATFORM_PROBE_PATTERNS):
                for pat in NON_INFO_FATAL_PATTERNS:
                    if pat.search(clean):
                        self.fatal_errors.append(clean)
                        return

        if MOD_ERROR_PATTERN.search(clean):
            self.fatal_errors.append(clean)
            return

        if MOD_WARN_PATTERN.search(clean):
            self.mod_warnings.append(clean)

    def merge_audit_findings(self, other: "QaLogAnalyzer") -> None:
        """Merge unique fatal errors, mod warnings, and missing markers from `logs/latest.log`."""
        seen_fatal = set(self.fatal_errors)
        for err in other.fatal_errors:
            if err not in seen_fatal:
                self.fatal_errors.append(err)
                seen_fatal.add(err)

        seen_warn = set(self.mod_warnings)
        for warn in other.mod_warnings:
            if warn not in seen_warn:
                self.mod_warnings.append(warn)
                seen_warn.add(warn)

        if not self.server_ready and other.server_ready:
            self.server_ready = True
            self.boot_time_str = other.boot_time_str
        if self.selftest_complete is None and other.selftest_complete is not None:
            self.selftest_complete = other.selftest_complete
        if not self.selftest_passes and other.selftest_passes:
            self.selftest_passes = list(other.selftest_passes)
        if not self.selftest_fails and other.selftest_fails:
            self.selftest_fails = list(other.selftest_fails)
        if self.stress_metrics is None and other.stress_metrics is not None:
            self.stress_metrics = other.stress_metrics
        if self.stress_complete is None and other.stress_complete is not None:
            self.stress_complete = other.stress_complete

    def evaluate(
        self,
        require_selftest: bool = True,
        require_stress: bool = True,
        expected_selftest_total: Optional[int] = EXPECTED_SELFTEST_CASES,
        max_p95_mspt: float = DEFAULT_MAX_P95_MSPT,
        exit_code: Optional[int] = 0,
        fail_on_mod_warnings: bool = True,
    ) -> Tuple[bool, List[str]]:
        reasons: List[str] = []
        if not self.server_ready:
            reasons.append("Server never reached 'Done (...)' ready state")
        if exit_code is not None and exit_code != 0:
            reasons.append(f"Server process exited with non-zero exit code {exit_code}")
        if self.fatal_errors:
            reasons.append(f"Detected {len(self.fatal_errors)} fatal/datapack/Mixin/mod ERROR or stacktrace line(s)")
        if fail_on_mod_warnings and self.mod_warnings:
            reasons.append(f"Detected {len(self.mod_warnings)} unhandled mod WARN line(s)")
        if self.selftest_fails:
            reasons.append(f"Recorded {len(self.selftest_fails)} [ZOLTRAAK-QA] FAIL line(s)")
        if require_selftest:
            if not self.selftest_complete:
                reasons.append("Missing [ZOLTRAAK-QA] SELFTEST_COMPLETE marker")
            else:
                sc = self.selftest_complete
                if sc["status"] != "PASS" or sc["failed"] > 0 or sc["total"] <= 0 or sc["passed"] != sc["total"]:
                    reasons.append(
                        f"Selftest failed ({sc['passed']}/{sc['total']} passed, failed={sc['failed']}, status={sc['status']})"
                    )
                elif expected_selftest_total is not None and (
                    sc["total"] != expected_selftest_total or sc["passed"] != expected_selftest_total
                ):
                    reasons.append(
                        f"Selftest expected exact {expected_selftest_total}/{expected_selftest_total} cases, "
                        f"got {sc['passed']}/{sc['total']}"
                    )
        if require_stress:
            if not self.stress_complete or not self.stress_metrics:
                reasons.append("Missing [ZOLTRAAK-QA] STRESS metrics/completion markers")
            else:
                sm = self.stress_metrics
                if self.stress_complete["status"] != "PASS":
                    reasons.append(f"Stress completion status was {self.stress_complete['status']!r}, expected 'PASS'")
                if sm["ticks"] <= 0:
                    reasons.append("Stress benchmark recorded 0 ticks")
                if sm["p95_mspt"] > max_p95_mspt:
                    reasons.append(
                        f"Stress p95_mspt {sm['p95_mspt']:.2f}ms exceeded threshold {max_p95_mspt:.2f}ms"
                    )
                if sm["entities_after_cleanup"] != 0:
                    reasons.append(
                        f"Stress cleanup leaked {sm['entities_after_cleanup']} entity/tracker(s)"
                    )
        return (len(reasons) == 0), reasons


def analyze_server_log(
    lines: Union[str, Iterable[str]],
    require_selftest: bool = True,
    require_stress: bool = True,
    expected_selftest_total: Optional[int] = EXPECTED_SELFTEST_CASES,
    max_p95_mspt: float = DEFAULT_MAX_P95_MSPT,
    exit_code: Optional[int] = 0,
    fail_on_mod_warnings: bool = True,
) -> Dict[str, Any]:
    """Pure log-analysis helper returning structured QA audit results for unit testing & live runs."""
    analyzer = QaLogAnalyzer()
    line_iter = lines.splitlines() if isinstance(lines, str) else lines
    for line in line_iter:
        analyzer.feed(line)

    passed, reasons = analyzer.evaluate(
        require_selftest=require_selftest,
        require_stress=require_stress,
        expected_selftest_total=expected_selftest_total,
        max_p95_mspt=max_p95_mspt,
        exit_code=exit_code,
        fail_on_mod_warnings=fail_on_mod_warnings,
    )
    return {
        "passed": passed,
        "reasons": reasons,
        "server_ready": analyzer.server_ready,
        "boot_time": analyzer.boot_time_str,
        "selftest_passes": list(analyzer.selftest_passes),
        "selftest_fails": list(analyzer.selftest_fails),
        "selftest_complete": analyzer.selftest_complete,
        "stress_metrics": analyzer.stress_metrics,
        "stress_complete": analyzer.stress_complete,
        "fatal_errors": list(analyzer.fatal_errors),
        "mod_warnings": list(analyzer.mod_warnings),
    }


def _reader_thread(pipe: Any, out_queue: "queue.Queue[Optional[str]]") -> None:
    try:
        for line in iter(pipe.readline, ""):
            out_queue.put(line)
    except (OSError, ValueError):
        pass
    finally:
        out_queue.put(None)


def _send_command(proc: Optional[subprocess.Popen], command: str) -> bool:
    if proc and proc.stdin and proc.poll() is None:
        try:
            proc.stdin.write(command + "\n")
            proc.stdin.flush()
            return True
        except (BrokenPipeError, OSError, ValueError):
            return False
    return False


def _cleanup_world(server_dir: str, world_name: str) -> None:
    world_path = validate_world_name(server_dir, world_name)
    if os.path.isdir(world_path):
        shutil.rmtree(world_path, ignore_errors=True)


def run_qa(args: argparse.Namespace) -> int:
    if (
        args.timeout <= 0
        or args.stop_timeout <= 0
        or not math.isfinite(args.max_p95_mspt)
        or args.max_p95_mspt <= 0.0
    ):
        print("[ERROR] --timeout, --stop-timeout, and --max-p95-mspt must be finite positive numbers")
        return 1

    server_dir = (
        args.server_dir
        if os.path.isabs(args.server_dir)
        else os.path.abspath(os.path.join(REPO_ROOT, args.server_dir))
    )

    try:
        java_exe = resolve_jdk25_java(args.jdk25)
    except FileNotFoundError as exc:
        print(f"[ERROR] {exc}")
        return 1

    if args.bootstrap_server:
        try:
            bootstrap_neoforge_server(
                server_dir=server_dir,
                jdk25_java=java_exe,
                neoforge_version=args.neoforge_version,
            )
        except Exception as exc:
            print(f"[ERROR] Server bootstrap failed: {exc}")
            return 1

    if not os.path.isdir(server_dir):
        print(f"[ERROR] Server directory does not exist: {server_dir} (pass --bootstrap-server to create it)")
        return 1

    try:
        validate_world_name(server_dir, args.world)
    except ValueError as exc:
        print(f"[ERROR] {exc}")
        return 1

    if not check_eula_accepted(server_dir):
        print(f"[ERROR] eula.txt missing or not set to eula=true in {server_dir}")
        return 1

    if not args.no_deploy:
        try:
            jar_path = find_mod_jar(REPO_ROOT, args.jar)
            deployed = deploy_mod_jar(jar_path, server_dir)
            print(f"[QA] Deployed {os.path.basename(jar_path)} -> {deployed}")
        except Exception as exc:
            print(f"[ERROR] Failed to deploy mod JAR: {exc}")
            return 1

    mods_dir = os.path.join(server_dir, "mods")
    installed_mods = sorted(
        f for f in os.listdir(mods_dir) if f.lower().endswith(".jar")
    ) if os.path.isdir(mods_dir) else []
    print(f"[QA] Mods in {mods_dir} ({len(installed_mods)}): {installed_mods}")

    if not args.keep_world:
        _cleanup_world(server_dir, args.world)

    try:
        cmd = build_launch_command(server_dir, args.world, java_exe=java_exe)
    except FileNotFoundError as exc:
        print(f"[ERROR] {exc}")
        return 1

    print(f"[QA] Launching NeoForge 26.4 Dedicated Server in {server_dir} (world={args.world})...")
    print(f"[QA] JDK 25 : {java_exe}")

    analyzer = QaLogAnalyzer()
    run_selftest = not args.skip_selftest
    run_stress = not args.skip_stress
    latest_log_path = os.path.join(server_dir, "logs", "latest.log")
    run_start_wall = time.time()
    run_start_mono = time.monotonic()

    proc: Optional[subprocess.Popen] = None
    reader: Optional[threading.Thread] = None
    line_queue: Optional["queue.Queue[Optional[str]]"] = None
    exit_code: Optional[int] = None
    wall_boot_seconds: Optional[float] = None

    try:
        proc = subprocess.Popen(
            cmd,
            cwd=server_dir,
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            encoding="utf-8",
            errors="replace",
            bufsize=1,
        )
        line_queue = queue.Queue()
        reader = threading.Thread(target=_reader_thread, args=(proc.stdout, line_queue), daemon=True)
        reader.start()

        deadline = run_start_mono + args.timeout
        selftest_sent = False
        stress_sent = False
        stop_sent = False
        stop_deadline: Optional[float] = None

        while True:
            now = time.monotonic()
            if stop_sent and stop_deadline is not None and now >= stop_deadline:
                analyzer.fatal_errors.append("Timed out waiting for graceful server shutdown after /stop")
                break
            if not stop_sent and now >= deadline:
                analyzer.fatal_errors.append(f"Timed out after {args.timeout}s waiting for QA completion")
                _send_command(proc, "stop")
                stop_sent = True
                stop_deadline = now + args.stop_timeout

            try:
                line = line_queue.get(timeout=0.25)
            except queue.Empty:
                if proc.poll() is not None:
                    break
                continue

            if line is None:
                break

            was_ready = analyzer.server_ready
            analyzer.feed(line)
            if not was_ready and analyzer.server_ready:
                wall_boot_seconds = time.monotonic() - run_start_mono

            if args.verbose or QA_PREFIX in line or RE_DONE.search(line):
                sys.stdout.write(line)
                sys.stdout.flush()

            if analyzer.server_ready and not selftest_sent:
                if run_selftest:
                    _send_command(proc, "zoltraak selftest")
                selftest_sent = True

            if selftest_sent and not stress_sent:
                selftest_done = (not run_selftest) or (analyzer.selftest_complete is not None)
                if selftest_done:
                    if run_stress:
                        _send_command(proc, f"zoltraak stress {args.stress_preset} {args.max_p95_mspt:g}")
                    stress_sent = True

            if stress_sent and not stop_sent:
                stress_done = (not run_stress) or (analyzer.stress_complete is not None)
                if stress_done:
                    _send_command(proc, "stop")
                    stop_sent = True
                    stop_deadline = time.monotonic() + args.stop_timeout
    finally:
        if proc is not None:
            if proc.poll() is None:
                _send_command(proc, "stop")
            if proc.stdin is not None:
                try:
                    proc.stdin.close()
                except OSError:
                    pass
            if proc.poll() is None:
                try:
                    proc.wait(timeout=min(15, args.stop_timeout))
                except subprocess.TimeoutExpired:
                    proc.terminate()
                    try:
                        proc.wait(timeout=10)
                    except subprocess.TimeoutExpired:
                        proc.kill()
                        proc.wait(timeout=5)
            exit_code = proc.returncode
        if reader is not None:
            reader.join(timeout=5.0)
        if line_queue is not None:
            while True:
                try:
                    rem = line_queue.get_nowait()
                except queue.Empty:
                    break
                if rem is None:
                    continue
                analyzer.feed(rem)
                if args.verbose or QA_PREFIX in rem:
                    sys.stdout.write(rem)
                    sys.stdout.flush()
        if proc is not None and proc.stdout is not None:
            try:
                proc.stdout.close()
            except OSError:
                pass
        if not args.keep_world:
            _cleanup_world(server_dir, args.world)

    # Secondary full-file audit of logs/latest.log to catch any messages not flushed to console
    if os.path.isfile(latest_log_path) and os.path.getmtime(latest_log_path) >= run_start_wall - 2.0:
        file_analyzer = QaLogAnalyzer()
        with open(latest_log_path, "r", encoding="utf-8", errors="replace") as lf:
            for log_line in lf:
                file_analyzer.feed(log_line)
        analyzer.merge_audit_findings(file_analyzer)

    passed, reasons = analyzer.evaluate(
        require_selftest=run_selftest,
        require_stress=run_stress,
        expected_selftest_total=EXPECTED_SELFTEST_CASES,
        max_p95_mspt=args.max_p95_mspt,
        exit_code=exit_code,
        fail_on_mod_warnings=not args.allow_mod_warnings,
    )

    print("\n============= ZOLTRAAK v4.0 (MC 26.4) SERVER QA SUMMARY =============")
    print(f"Server   : NeoForge 26.4 ({server_dir})")
    print(f"Mods     : {len(installed_mods)} JAR(s) -> {', '.join(installed_mods) if installed_mods else 'none'}")
    if analyzer.boot_time_str or wall_boot_seconds is not None:
        wall_str = f"{wall_boot_seconds:.2f}s wall" if wall_boot_seconds is not None else "n/a"
        print(f"Boot     : {analyzer.boot_time_str or 'n/a'} server Done ({wall_str})")
    if analyzer.selftest_complete:
        sc = analyzer.selftest_complete
        print(f"Selftest : {sc['status']} ({sc['passed']}/{sc['total']} passed, {sc['failed']} failed)")
    elif run_selftest:
        print("Selftest : INCOMPLETE")
    if analyzer.stress_metrics:
        sm = analyzer.stress_metrics
        st_status = analyzer.stress_complete["status"] if analyzer.stress_complete else "INCOMPLETE"
        print(
            f"Stress   : {st_status} [{sm['preset']}] ticks={sm['ticks']} avg={sm['avg_mspt']:.2f}ms "
            f"p50={sm['p50_mspt']:.2f}ms p95={sm['p95_mspt']:.2f}ms max={sm['max_mspt']:.2f}ms "
            f"server_avg={sm['server_avg_mspt']:.2f}ms heap={sm['heap_delta_mb']:+.1f}MB "
            f"leftovers={sm['entities_after_cleanup']}"
        )
    elif run_stress:
        print("Stress   : INCOMPLETE")
    print(
        f"Logs     : fatal_errors={len(analyzer.fatal_errors)} "
        f"mod_warnings={len(analyzer.mod_warnings)} exit_code={exit_code}"
    )
    if analyzer.selftest_fails:
        for name, reason in analyzer.selftest_fails:
            print(f"  [FAIL] {name}: {reason}")
    if analyzer.fatal_errors:
        for err in analyzer.fatal_errors[:12]:
            print(f"  [ERROR] {err}")
    if analyzer.mod_warnings:
        for warn in analyzer.mod_warnings[:12]:
            print(f"  [WARN] {warn}")
    print(f"Verdict  : {'PASS' if passed else 'FAIL'}")
    if reasons:
        for r in reasons:
            print(f"  - {r}")
    print("=====================================================================")
    return 0 if passed else 1


def build_arg_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="Automated headless NeoForge 26.4 Dedicated Server QA & Stress runner for Zoltraak v4.0"
    )
    parser.add_argument(
        "--server-dir",
        default=DEFAULT_SERVER_DIR,
        help=f"Path to NeoForge 26.4 dedicated server directory (default: {DEFAULT_SERVER_DIR})",
    )
    parser.add_argument(
        "--bootstrap-server",
        action="store_true",
        help="Download NeoForge 26.4 installer if missing, run --installServer with JDK 25, and write QA server configs",
    )
    parser.add_argument(
        "--neoforge-version",
        default=DEFAULT_NEOFORGE_VERSION,
        help=f"NeoForge version to bootstrap (default: {DEFAULT_NEOFORGE_VERSION})",
    )
    parser.add_argument(
        "--jar",
        default=None,
        help="Explicit mod JAR path (defaults to latest zoltraak_cinematic-neoforge-26.4-*.jar in repo root)",
    )
    parser.add_argument(
        "--jdk25",
        default=None,
        help="Path to JDK 25 home directory or java executable (defaults to JAVA25_HOME / standard Eclipse Adoptium path)",
    )
    parser.add_argument(
        "--world",
        "--world-name",
        dest="world",
        default="zoltraak_qa_tmp",
        help="Temporary world directory name (must start with zoltraak_qa_)",
    )
    parser.add_argument(
        "--stress-preset",
        default="standard",
        choices=["standard", "raid"],
        help="Stress preset to execute (default: standard)",
    )
    parser.add_argument(
        "--max-p95-mspt",
        type=float,
        default=DEFAULT_MAX_P95_MSPT,
        help=f"Maximum allowed p95 MSPT during stress benchmark (default: {DEFAULT_MAX_P95_MSPT})",
    )
    parser.add_argument("--skip-stress", action="store_true", help="Skip `/zoltraak stress` benchmark")
    parser.add_argument("--skip-selftest", action="store_true", help="Skip `/zoltraak selftest`")
    parser.add_argument("--no-deploy", action="store_true", help="Skip copying mod JAR into <server-dir>/mods/")
    parser.add_argument("--keep-world", action="store_true", help="Keep temporary world folder after run")
    parser.add_argument(
        "--timeout",
        type=int,
        default=240,
        help="Overall QA run timeout in seconds (default: 240)",
    )
    parser.add_argument(
        "--stop-timeout",
        type=int,
        default=60,
        help="Graceful shutdown timeout after /stop in seconds (default: 60)",
    )
    parser.add_argument("--allow-mod-warnings", action="store_true", help="Do not fail on mod WARN log lines")
    parser.add_argument("--verbose", action="store_true", help="Stream full server stdout/stderr")
    return parser


def main(argv: Optional[List[str]] = None) -> None:
    parser = build_arg_parser()
    args = parser.parse_args(argv)
    sys.exit(run_qa(args))


if __name__ == "__main__":
    main()
