#!/usr/bin/env python3
# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""Headless Dedicated-Server QA & Stress Auto-Runner for Zoltraak: Cinematic Edition.

Deploys the compiled mod JAR into a local NeoForge 1.21.1 or Forge 1.20.1 server directory,
boots the server with an isolated temporary world (--world zoltraak_qa_tmp nogui),
executes `/zoltraak selftest` and `/zoltraak stress <standard|raid> <maxP95Mspt>` via stdin,
audits boot/runtime/shutdown logs for errors or leaks, cleans up the temporary world safely,
and exits with code 0 (PASS) or 1 (FAIL).

Zero external pip dependencies (Python 3 standard library only).
"""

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

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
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

RE_DONE = re.compile(r"Done \([0-9.,]+s\)! For help, type \"help\"")
RE_PASS = re.compile(r"\[ZOLTRAAK-QA\]\s+PASS\s+(\S+)(?:\s+\((.*)\))?")
RE_FAIL = re.compile(r"\[ZOLTRAAK-QA\]\s+FAIL\s+(\S+):\s*(.*)")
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

# Fatal patterns checked strictly on non-INFO/DEBUG lines to avoid benign third-party probe logs
NON_INFO_FATAL_PATTERNS = [
    re.compile(r"\bNoClassDefFoundError\b"),
    re.compile(r"\bClassNotFoundException\b"),
    re.compile(r"\bNoSuchMethodError\b"),
    re.compile(r"\bNoSuchFieldError\b"),
    re.compile(r"\bAbstractMethodError\b"),
    re.compile(r"\bIncompatibleClassChangeError\b"),
    re.compile(r"\bLinkageError\b"),
    re.compile(r"\bVerifyError\b"),
]

ALWAYS_FATAL_PATTERNS = [
    re.compile(r"\bMixinApplyError\b"),
    re.compile(r"\bInvalidMixinException\b"),
    re.compile(r"Failed to load datapack", re.IGNORECASE),
    re.compile(r"Encountered an unexpected exception"),
    re.compile(r"Exception ticking world"),
    re.compile(r"This crash report has been saved to:"),
]

MOD_STACKFRAME_PATTERN = re.compile(r"^\s*at\s+com\.frierenflight\.zoltraakcinematic\.")
MOD_ERROR_PATTERN = re.compile(r"(?:/ERROR\]|ERROR:).*(?:zoltraak_cinematic|zoltraakcinematic|Zoltraak)", re.IGNORECASE)
MOD_WARN_PATTERN = re.compile(r"(?:/WARN\]|WARN:).*(?:zoltraak_cinematic|zoltraakcinematic|Zoltraak)", re.IGNORECASE)


def _version_sort_key(args_file_path):
    """Sort loader version directories numerically (e.g. 47.4.32 > 47.4.9, 21.1.266 > 21.1.99)."""
    version_dir = os.path.basename(os.path.dirname(args_file_path))
    parts = re.split(r"(\d+)", version_dir)
    key = []
    for part in parts:
        if part.isdigit():
            key.append((1, int(part), ""))
        else:
            key.append((0, 0, part.lower()))
    return key


def read_configured_level_name(server_dir):
    """Return the configured level-name from server.properties if present, else 'world'."""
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


def validate_world_name(server_dir, world_name):
    """Strictly validate a temporary QA world name to prevent path traversal or deleting live worlds."""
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
        raise ValueError(f"world_name {world_name!r} matches server.properties level-name; refusing to touch live world")

    server_real = os.path.realpath(server_dir)
    candidate_raw = os.path.join(server_real, world_name)
    if os.path.islink(candidate_raw):
        raise ValueError(f"Refusing to delete symlinked world path: {candidate_raw}")
    candidate_real = os.path.realpath(candidate_raw)
    if os.path.commonpath([server_real, candidate_real]) != server_real or candidate_real == server_real:
        raise ValueError(f"Resolved world path escapes server_dir: {candidate_real}")
    return candidate_real


def find_mod_jar(repo_root, loader, jar_override=None):
    """Locate the target loader's built mod JAR."""
    if jar_override:
        abs_jar = os.path.abspath(jar_override)
        if not os.path.isfile(abs_jar):
            raise FileNotFoundError(f"Specified JAR not found: {abs_jar}")
        return abs_jar

    pattern = os.path.join(repo_root, f"zoltraak_cinematic-{loader}-*.jar")
    candidates = sorted(glob.glob(pattern), key=os.path.getmtime, reverse=True)
    if not candidates:
        raise FileNotFoundError(
            f"No built JAR matching {pattern}. Run: python build_multiloader.py --target {loader} --verify"
        )
    return candidates[0]


def deploy_mod_jar(jar_path, server_dir):
    """Replace any existing zoltraak_cinematic-*.jar inside <server_dir>/mods/."""
    mods_dir = os.path.join(server_dir, "mods")
    os.makedirs(mods_dir, exist_ok=True)
    for existing in glob.glob(os.path.join(mods_dir, "zoltraak_cinematic-*.jar")):
        os.remove(existing)
    dest = os.path.join(mods_dir, os.path.basename(jar_path))
    shutil.copy2(jar_path, dest)
    return dest


def check_eula_accepted(server_dir):
    """Return True if eula.txt exists and contains eula=true (allowing surrounding whitespace)."""
    eula_path = os.path.join(server_dir, "eula.txt")
    if not os.path.isfile(eula_path):
        return False
    with open(eula_path, "r", encoding="utf-8", errors="replace") as f:
        for raw in f:
            if RE_EULA_TRUE.match(raw.strip()):
                return True
    return False


def build_launch_command(server_dir, loader, world_name, java_exe="java", extra_jvm_args=None, is_windows=None):
    """Construct a direct JVM invocation (avoiding run.bat pause hangs) for NeoForge 1.21.1 or Forge 1.20.1."""
    if is_windows is None:
        is_windows = os.name == "nt"
    args_filename = "win_args.txt" if is_windows else "unix_args.txt"

    if loader == "neoforge":
        lib_globs = [
            os.path.join(server_dir, "libraries", "net", "neoforged", "neoforge", "*", args_filename),
        ]
    elif loader == "forge":
        lib_globs = [
            os.path.join(server_dir, "libraries", "net", "minecraftforge", "forge", "*", args_filename),
        ]
    else:
        raise ValueError(f"Unsupported loader: {loader}")

    args_file = None
    for pat in lib_globs:
        matches = sorted(glob.glob(pat), key=_version_sort_key, reverse=True)
        if matches:
            args_file = matches[0]
            break

    cmd = [java_exe]
    user_jvm_args = os.path.join(server_dir, "user_jvm_args.txt")
    if os.path.isfile(user_jvm_args):
        cmd.append("@user_jvm_args.txt")
    else:
        cmd.extend(["-Xms1G", "-Xmx4G"])

    if extra_jvm_args:
        cmd.extend(extra_jvm_args)

    if args_file:
        rel_args = os.path.relpath(args_file, server_dir)
        cmd.append("@" + rel_args)
    else:
        server_jar = os.path.join(server_dir, "server.jar")
        if os.path.isfile(server_jar):
            cmd.extend(["-jar", "server.jar"])
        else:
            raise FileNotFoundError(
                f"Could not find {args_filename} under {server_dir}/libraries/ or server.jar in {server_dir}"
            )

    cmd.extend(["--world", world_name, "nogui"])
    return cmd


class QaLogAnalyzer:
    """Line-by-line parser for dedicated server stdout/stderr & [ZOLTRAAK-QA] markers."""

    def __init__(self):
        self.server_ready = False
        self.selftest_passes = []
        self.selftest_fails = []
        self.selftest_complete = None
        self.stress_metrics = None
        self.stress_complete = None
        self.fatal_errors = []
        self.mod_warnings = []

    def feed(self, line):
        clean = line.rstrip("\r\n")
        if not self.server_ready and RE_DONE.search(clean):
            self.server_ready = True

        m_pass = RE_PASS.search(clean)
        if m_pass:
            self.selftest_passes.append((m_pass.group(1), m_pass.group(2) or ""))
            return

        m_fail = RE_FAIL.search(clean)
        if m_fail:
            self.selftest_fails.append((m_fail.group(1), m_fail.group(2).strip()))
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
            for pat in NON_INFO_FATAL_PATTERNS:
                if pat.search(clean):
                    self.fatal_errors.append(clean)
                    return

        if MOD_ERROR_PATTERN.search(clean):
            self.fatal_errors.append(clean)
            return

        if MOD_WARN_PATTERN.search(clean):
            self.mod_warnings.append(clean)

    def evaluate(self, require_selftest=True, require_stress=True, max_p95_mspt=45.0, exit_code=0):
        reasons = []
        if not self.server_ready:
            reasons.append("Server never reached 'Done (...)' ready state")
        if exit_code is not None and exit_code != 0:
            reasons.append(f"Server process exited with non-zero exit code {exit_code}")
        if self.fatal_errors:
            reasons.append(f"Detected {len(self.fatal_errors)} fatal/mod ERROR or stacktrace line(s)")
        if self.selftest_fails:
            reasons.append(f"Recorded {len(self.selftest_fails)} [ZOLTRAAK-QA] FAIL line(s)")
        if require_selftest:
            if not self.selftest_complete:
                reasons.append("Missing [ZOLTRAAK-QA] SELFTEST_COMPLETE marker")
            else:
                sc = self.selftest_complete
                if sc["status"] != "PASS" or sc["failed"] > 0 or sc["total"] <= 0 or sc["passed"] != sc["total"]:
                    reasons.append(f"Selftest failed ({sc['passed']}/{sc['total']} passed, failed={sc['failed']})")
        if require_stress:
            if not self.stress_complete or not self.stress_metrics:
                reasons.append("Missing [ZOLTRAAK-QA] STRESS metrics/completion markers")
            else:
                sm = self.stress_metrics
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


def _reader_thread(pipe, out_queue):
    try:
        for line in iter(pipe.readline, ""):
            out_queue.put(line)
    except (OSError, ValueError):
        pass
    finally:
        out_queue.put(None)


def _send_command(proc, command):
    if proc and proc.stdin and proc.poll() is None:
        try:
            proc.stdin.write(command + "\n")
            proc.stdin.flush()
            return True
        except (BrokenPipeError, OSError, ValueError):
            return False
    return False


def _cleanup_world(server_dir, world_name):
    world_path = validate_world_name(server_dir, world_name)
    if os.path.isdir(world_path):
        shutil.rmtree(world_path, ignore_errors=True)


def run_qa(args):
    if args.timeout <= 0 or args.stop_timeout <= 0 or not math.isfinite(args.max_p95_mspt) or args.max_p95_mspt <= 0.0:
        print("[ERROR] --timeout, --stop-timeout, and --max-p95-mspt must be finite positive numbers")
        return 1

    server_dir = os.path.abspath(args.server_dir)
    if not os.path.isdir(server_dir):
        print(f"[ERROR] Server directory does not exist: {server_dir}")
        return 1

    try:
        validate_world_name(server_dir, args.world_name)
    except ValueError as exc:
        print(f"[ERROR] {exc}")
        return 1

    if not check_eula_accepted(server_dir):
        print(f"[ERROR] eula.txt missing or not set to eula=true in {server_dir}")
        return 1

    if not args.no_deploy:
        jar_path = find_mod_jar(REPO_ROOT, args.loader, args.jar)
        deployed = deploy_mod_jar(jar_path, server_dir)
        print(f"[QA] Deployed {os.path.basename(jar_path)} -> {deployed}")

    if not args.keep_world:
        _cleanup_world(server_dir, args.world_name)

    cmd = build_launch_command(server_dir, args.loader, args.world_name, java_exe=args.java)
    print(f"[QA] Launching {args.loader} server in {server_dir} (world={args.world_name})...")

    analyzer = QaLogAnalyzer()
    run_selftest = not args.skip_selftest
    run_stress = args.stress != "none"

    proc = None
    reader = None
    line_queue = None
    exit_code = None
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

        deadline = time.monotonic() + args.timeout
        selftest_sent = False
        stress_sent = False
        stop_sent = False
        stop_deadline = None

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

            analyzer.feed(line)
            if args.verbose or QA_PREFIX in line:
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
                        _send_command(proc, f"zoltraak stress {args.stress} {args.max_p95_mspt:g}")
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
                    proc.wait(timeout=min(10, args.stop_timeout))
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
            _cleanup_world(server_dir, args.world_name)

    passed, reasons = analyzer.evaluate(
        require_selftest=run_selftest,
        require_stress=run_stress,
        max_p95_mspt=args.max_p95_mspt,
        exit_code=exit_code,
    )

    print("\n================ ZOLTRAAK SERVER QA SUMMARY ================")
    print(f"Loader   : {args.loader}")
    if analyzer.selftest_complete:
        sc = analyzer.selftest_complete
        print(f"Selftest : {sc['status']} ({sc['passed']}/{sc['total']} passed, {sc['failed']} failed)")
    elif run_selftest:
        print("Selftest : INCOMPLETE")
    if analyzer.stress_metrics:
        sm = analyzer.stress_metrics
        print(
            f"Stress   : {sm['preset']} ticks={sm['ticks']} avg={sm['avg_mspt']:.2f}ms "
            f"p50={sm['p50_mspt']:.2f}ms p95={sm['p95_mspt']:.2f}ms max={sm['max_mspt']:.2f}ms "
            f"heap={sm['heap_delta_mb']:+.1f}MB leftovers={sm['entities_after_cleanup']}"
        )
    elif run_stress:
        print("Stress   : INCOMPLETE")
    print(f"Logs     : fatal_errors={len(analyzer.fatal_errors)} mod_warnings={len(analyzer.mod_warnings)} exit_code={exit_code}")
    if analyzer.selftest_fails:
        for name, reason in analyzer.selftest_fails:
            print(f"  [FAIL] {name}: {reason}")
    if analyzer.fatal_errors:
        for err in analyzer.fatal_errors[:8]:
            print(f"  [ERROR] {err}")
    print(f"Verdict  : {'PASS' if passed else 'FAIL'}")
    if reasons:
        for r in reasons:
            print(f"  - {r}")
    print("============================================================")
    return 0 if passed else 1


def main():
    parser = argparse.ArgumentParser(description="Automated headless Dedicated-Server QA runner for Zoltraak: Cinematic Edition")
    parser.add_argument("--server-dir", required=True, help="Path to local NeoForge/Forge dedicated server directory")
    parser.add_argument("--loader", required=True, choices=["neoforge", "forge"], help="Target mod loader")
    parser.add_argument("--jar", default=None, help="Optional explicit mod JAR path (defaults to latest built JAR in repo root)")
    parser.add_argument("--no-deploy", action="store_true", help="Skip copying built JAR into <server-dir>/mods/")
    parser.add_argument("--skip-selftest", action="store_true", help="Skip `/zoltraak selftest`")
    parser.add_argument("--stress", default="standard", choices=["none", "standard", "raid"], help="Stress preset to execute (default: standard)")
    parser.add_argument("--world-name", default="zoltraak_qa_tmp", help="Temporary world directory name (must start with zoltraak_qa_)")
    parser.add_argument("--keep-world", action="store_true", help="Keep temporary world folder after run")
    parser.add_argument("--timeout", type=int, default=180, help="Overall run timeout in seconds (default: 180)")
    parser.add_argument("--stop-timeout", type=int, default=45, help="Graceful shutdown timeout after /stop in seconds (default: 45)")
    parser.add_argument("--max-p95-mspt", type=float, default=45.0, help="Maximum allowed p95 MSPT during stress benchmark (default: 45.0)")
    parser.add_argument("--java", default="java", help="Java executable path (default: java)")
    parser.add_argument("--verbose", action="store_true", help="Stream full server stdout/stderr")
    args = parser.parse_args()
    sys.exit(run_qa(args))


if __name__ == "__main__":
    main()
