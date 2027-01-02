#!/usr/bin/env python3
# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""Synchronize Minecraft 26.4 + NeoForge 26.4 compile/link JARs, OW2 ASM 9.11,
and optional compile-only mod JARs (Iris 1.12.5, Sodium 0.9.4 inner jarjar)
from a local CurseForge installation into this repository.

Zero third-party Python dependencies (standard library only).
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import shutil
import sys
import zipfile
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, Iterable, List, Optional, Tuple

DEFAULT_CF_INSTALL = Path(r"F:\CurseForge\Install")
DEFAULT_CF_MODS = Path(r"F:\CurseForge\Instances\26.4\mods")
DEFAULT_MC_VERSION = "26.4"
DEFAULT_NF_VERSION = "26.4.0.34-beta"

ASM_ARTIFACTS = (
    "asm",
    "asm-tree",
    "asm-analysis",
    "asm-commons",
    "asm-util",
)

EXPECTED_IRIS_GLOB = "iris-neoforge-1.12.5-mc26.4*.jar"
EXPECTED_SODIUM_GLOB = "sodium-neoforge-0.9.4-mc26.4*.jar"
EXPECTED_SODIUM_INNER = "META-INF/jarjar/net.caffeinemc.sodium-neoforge-0.9.4+mc26.4-mod.jar"


@dataclass(frozen=True)
class MavenArtifact:
    group: str
    artifact: str
    version: str
    classifier: str
    rel_path: str
    sha1: Optional[str]
    source_manifest: str

    @property
    def dedup_key(self) -> Tuple[str, str, str]:
        return (self.group, self.artifact, self.classifier)

    @property
    def is_native(self) -> bool:
        return self.classifier.startswith("natives-") or "-natives-" in Path(self.rel_path).name


def parse_maven_coord(coord: str) -> Tuple[str, str, str, str]:
    """Parse 'group:artifact:version[:classifier][@ext]' into components."""
    coord_no_ext = coord.split("@", 1)[0]
    parts = coord_no_ext.split(":")
    if len(parts) < 3:
        raise ValueError(f"Invalid Maven coordinate: {coord!r}")
    group, artifact, version = parts[0], parts[1], parts[2]
    classifier = parts[3] if len(parts) >= 4 else ""
    return group, artifact, version, classifier


def evaluate_rules(rules: Optional[List[dict]], os_name: str = "windows") -> bool:
    """Evaluate Mojang version manifest library rules for the target OS."""
    if not rules:
        return True
    allowed = False
    for rule in rules:
        action_allow = rule.get("action") == "allow"
        os_cond = rule.get("os")
        if os_cond is None:
            allowed = action_allow
        else:
            rule_os = os_cond.get("name")
            if rule_os is None or rule_os == os_name:
                allowed = action_allow
    return allowed


def load_manifest_libraries(manifest_path: Path, os_name: str = "windows") -> List[MavenArtifact]:
    """Extract active non-native JAR library entries from a Mojang/NeoForge JSON manifest."""
    if not manifest_path.is_file():
        raise FileNotFoundError(f"Version manifest not found: {manifest_path}")
    data = json.loads(manifest_path.read_text(encoding="utf-8"))
    results: List[MavenArtifact] = []
    for entry in data.get("libraries", []):
        if not evaluate_rules(entry.get("rules"), os_name=os_name):
            continue
        name = entry.get("name")
        if not name:
            continue
        group, artifact, version, classifier = parse_maven_coord(name)
        downloads = entry.get("downloads") or {}
        art_info = downloads.get("artifact") or {}
        rel_path = art_info.get("path")
        if not rel_path:
            # Construct standard Maven path fallback if downloads.artifact is absent
            suffix = f"-{classifier}" if classifier else ""
            rel_path = (
                f"{group.replace('.', '/')}/{artifact}/{version}/"
                f"{artifact}-{version}{suffix}.jar"
            )
        ma = MavenArtifact(
            group=group,
            artifact=artifact,
            version=version,
            classifier=classifier,
            rel_path=rel_path,
            sha1=art_info.get("sha1"),
            source_manifest=manifest_path.name,
        )
        if ma.is_native:
            continue
        results.append(ma)
    return results


def sha1_file(path: Path) -> str:
    h = hashlib.sha1()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def verify_jar_valid(path: Path) -> None:
    if not path.is_file() or path.stat().st_size == 0:
        raise RuntimeError(f"JAR is missing or empty: {path}")
    try:
        with zipfile.ZipFile(path, "r") as zf:
            if zf.namelist() is None:
                raise RuntimeError(f"Unreadable ZIP central directory: {path}")
    except zipfile.BadZipFile as exc:
        raise RuntimeError(f"Corrupt JAR archive: {path}") from exc


def copy_if_needed(src: Path, dst: Path, expected_sha1: Optional[str] = None) -> str:
    """Copy src -> dst unless dst already matches by size + SHA-1. Returns status string."""
    if not src.is_file():
        raise FileNotFoundError(f"Source JAR missing: {src}")
    dst.parent.mkdir(parents=True, exist_ok=True)
    src_size = src.stat().st_size
    if dst.is_file() and dst.stat().st_size == src_size:
        if expected_sha1:
            if sha1_file(dst).lower() == expected_sha1.lower():
                return "unchanged"
        elif sha1_file(dst) == sha1_file(src):
            return "unchanged"
    shutil.copy2(src, dst)
    if expected_sha1:
        actual = sha1_file(dst).lower()
        if actual != expected_sha1.lower():
            raise RuntimeError(
                f"SHA-1 mismatch for {dst.name}: expected {expected_sha1}, got {actual}"
            )
    verify_jar_valid(dst)
    return "copied"


def extract_zip_member(archive_path: Path, member_name: str, dst: Path) -> str:
    """Extract a single inner JAR from archive_path into dst if changed."""
    if not archive_path.is_file():
        raise FileNotFoundError(f"Outer archive missing: {archive_path}")
    with zipfile.ZipFile(archive_path, "r") as zf:
        if member_name not in zf.namelist():
            raise KeyError(f"Member {member_name!r} not found inside {archive_path}")
        payload = zf.read(member_name)
    dst.parent.mkdir(parents=True, exist_ok=True)
    new_sha1 = hashlib.sha1(payload).hexdigest()
    if dst.is_file() and dst.stat().st_size == len(payload) and sha1_file(dst) == new_sha1:
        return "unchanged"
    dst.write_bytes(payload)
    verify_jar_valid(dst)
    return "extracted"


def find_single_match(directory: Path, pattern: str, label: str) -> Path:
    matches = sorted(directory.glob(pattern))
    if not matches:
        raise FileNotFoundError(f"Could not locate {label} matching {pattern!r} in {directory}")
    return matches[-1]


def sync_all(
    repo_root: Path,
    cf_install: Path,
    cf_mods: Path,
    mc_version: str,
    nf_version: str,
    clean: bool = False,
) -> Dict[str, int]:
    libs_src = cf_install / "libraries"
    versions_src = cf_install / "versions"

    mc_manifest = versions_src / mc_version / f"{mc_version}.json"
    nf_manifest = versions_src / f"neoforge-{nf_version}" / f"neoforge-{nf_version}.json"

    libs_dst = repo_root / "libs_26_4"
    optional_dst = libs_dst / "optional"
    asm_dst = repo_root / "tools_v4" / "asm"

    if clean:
        for target_dir in (libs_dst, asm_dst):
            if target_dir.exists():
                shutil.rmtree(target_dir)

    libs_dst.mkdir(parents=True, exist_ok=True)
    optional_dst.mkdir(parents=True, exist_ok=True)
    asm_dst.mkdir(parents=True, exist_ok=True)

    # 1. Resolve merged runtime/compile libraries from MC 26.4 + NeoForge 26.4 manifests
    merged: Dict[Tuple[str, str, str], MavenArtifact] = {}
    for artifact in load_manifest_libraries(mc_manifest):
        merged[artifact.dedup_key] = artifact
    for artifact in load_manifest_libraries(nf_manifest):
        # NeoForge manifest entries override vanilla if coordinates overlap
        merged[artifact.dedup_key] = artifact

    # 2. Add FML-bootstrapped Minecraft patched client + NeoForge universal JARs
    core_jars: List[Tuple[Path, str, Optional[str]]] = [
        (
            libs_src
            / "net"
            / "neoforged"
            / "minecraft-client-patched"
            / nf_version
            / f"minecraft-client-patched-{nf_version}.jar",
            f"minecraft-client-patched-{nf_version}.jar",
            None,
        ),
        (
            libs_src
            / "net"
            / "neoforged"
            / "neoforge"
            / nf_version
            / f"neoforge-{nf_version}-universal.jar",
            f"neoforge-{nf_version}-universal.jar",
            None,
        ),
    ]

    copied_count = 0
    unchanged_count = 0
    expected_lib_names: set[str] = set()

    for src_path, dst_name, sha1 in core_jars:
        dst_path = libs_dst / dst_name
        status = copy_if_needed(src_path, dst_path, expected_sha1=sha1)
        expected_lib_names.add(dst_name)
        copied_count += int(status == "copied")
        unchanged_count += int(status == "unchanged")

    # 3. Copy every merged manifest library JAR into libs_26_4/
    asm_artifacts_found: Dict[str, Tuple[Path, Optional[str]]] = {}
    for artifact in sorted(merged.values(), key=lambda a: a.rel_path):
        src_path = libs_src / Path(artifact.rel_path)
        dst_name = src_path.name
        dst_path = libs_dst / dst_name
        status = copy_if_needed(src_path, dst_path, expected_sha1=artifact.sha1)
        expected_lib_names.add(dst_name)
        copied_count += int(status == "copied")
        unchanged_count += int(status == "unchanged")
        if artifact.group == "org.ow2.asm" and artifact.artifact in ASM_ARTIFACTS:
            asm_artifacts_found[artifact.artifact] = (src_path, artifact.sha1)

    # 4. Extract NeoForge universal jarjar entries (MixinExtras, NeoForge coremods) into libs_26_4/
    nf_universal_src = core_jars[1][0]
    with zipfile.ZipFile(nf_universal_src, "r") as zf:
        jarjar_entries = sorted(
            name for name in zf.namelist() if name.startswith("META-INF/jarjar/") and name.endswith(".jar")
        )
    extracted_count = 0
    for member in jarjar_entries:
        dst_name = Path(member).name
        dst_path = libs_dst / dst_name
        status = extract_zip_member(nf_universal_src, member, dst_path)
        expected_lib_names.add(dst_name)
        extracted_count += int(status == "extracted")
        unchanged_count += int(status == "unchanged")

    # 5. Populate tools_v4/asm/ with OW2 ASM 9.11 JARs
    asm_copied = 0
    for art_name in ASM_ARTIFACTS:
        if art_name not in asm_artifacts_found:
            raise FileNotFoundError(
                f"Expected OW2 ASM artifact org.ow2.asm:{art_name} in {nf_manifest.name}"
            )
        src_path, sha1 = asm_artifacts_found[art_name]
        dst_path = asm_dst / src_path.name
        status = copy_if_needed(src_path, dst_path, expected_sha1=sha1)
        asm_copied += int(status == "copied")

    # 6. Populate libs_26_4/optional/ with Iris 1.12.5 and Sodium 0.9.4 inner jarjar
    iris_src = find_single_match(cf_mods, EXPECTED_IRIS_GLOB, "Iris 1.12.5 mod JAR")
    copy_if_needed(iris_src, optional_dst / iris_src.name)

    sodium_src = find_single_match(cf_mods, EXPECTED_SODIUM_GLOB, "Sodium 0.9.4 mod JAR")
    with zipfile.ZipFile(sodium_src, "r") as zf:
        if EXPECTED_SODIUM_INNER in zf.namelist():
            sodium_inner = EXPECTED_SODIUM_INNER
        else:
            candidates = [
                n for n in zf.namelist()
                if n.startswith("META-INF/jarjar/") and "sodium" in n.lower() and n.endswith(".jar")
            ]
            if not candidates:
                raise KeyError(f"No inner Sodium jarjar found inside {sodium_src}")
            sodium_inner = sorted(candidates)[-1]
    extract_zip_member(sodium_src, sodium_inner, optional_dst / Path(sodium_inner).name)

    # Final verification count
    libs_jars = sorted(libs_dst.glob("*.jar"))
    optional_jars = sorted(optional_dst.glob("*.jar"))
    asm_jars = sorted(asm_dst.glob("*.jar"))

    print("=== Zoltraak v4.0 (MC 26.4 / NeoForge 26.4) Library Sync Complete ===")
    print(f"Manifests : {mc_manifest.name} + {nf_manifest.name}")
    print(f"libs_26_4/: {len(libs_jars)} JARs ({copied_count} copied, {extracted_count} extracted, {unchanged_count} unchanged)")
    print(f"optional/ : {len(optional_jars)} JARs -> {', '.join(p.name for p in optional_jars)}")
    print(f"tools_v4/asm/: {len(asm_jars)} JARs -> {', '.join(p.name for p in asm_jars)}")
    return {
        "libs_26_4": len(libs_jars),
        "optional": len(optional_jars),
        "asm": len(asm_jars),
    }


def main(argv: Optional[Iterable[str]] = None) -> int:
    parser = argparse.ArgumentParser(
        description="Sync MC 26.4 + NeoForge 26.4 libraries, OW2 ASM 9.11, and optional mod JARs."
    )
    parser.add_argument("--cf-install", type=Path, default=DEFAULT_CF_INSTALL)
    parser.add_argument("--cf-mods", type=Path, default=DEFAULT_CF_MODS)
    parser.add_argument("--mc-version", default=DEFAULT_MC_VERSION)
    parser.add_argument("--nf-version", default=DEFAULT_NF_VERSION)
    parser.add_argument("--clean", action="store_true", help="Remove existing libs_26_4/ and tools_v4/asm/ before syncing")
    args = parser.parse_args(list(argv) if argv is not None else None)

    repo_root = Path(__file__).resolve().parent.parent
    try:
        sync_all(
            repo_root=repo_root,
            cf_install=args.cf_install,
            cf_mods=args.cf_mods,
            mc_version=args.mc_version,
            nf_version=args.nf_version,
            clean=args.clean,
        )
    except Exception as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
