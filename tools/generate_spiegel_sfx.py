# Copyright (c) 2026 Aling7788565. All Rights Reserved.
"""
Clean-Room Pure-Python DSP + imageio_ffmpeg Ogg Vorbis SFX Synthesizer
for Spiegel (Water-Mirror Demon) in Zoltraak: Cinematic Edition.

Generates 8 original 44.1 kHz Ogg Vorbis (.ogg) sound effects under:
  src/main/resources/assets/zoltraak_cinematic/sounds/
    1. spiegel_awaken.ogg          - Resonant water-mirror bell swell + ascending crystal chord
    2. spiegel_shield_deflect.ogg  - Sharp prismatic amethyst-glass deflection ring
    3. spiegel_blindspot_chime.ogg - Ethereal crystalline chime signaling Mana Blindspot window
    4. spiegel_core_shatter.ogg    - Layered crystal glass fracture + deep resonant collapse
    5. mirror_refraction_cast.ogg  - Crisp liquid-mirror prism snap & harmonic rebound ping
    6. mirror_clone_swap.ogg       - Water-mirror phase-shift swoosh + glass shatter swap chord

Usage:
  python tools/generate_spiegel_sfx.py
"""

from __future__ import annotations

import math
import random
import struct
import subprocess
import tempfile
import wave
from pathlib import Path
from typing import List

import imageio_ffmpeg

REPO_ROOT = Path(__file__).resolve().parent.parent
SOUNDS_DIR = REPO_ROOT / "src" / "main" / "resources" / "assets" / "zoltraak_cinematic" / "sounds"
SR = 44100
TWO_PI = 2.0 * math.pi


def _env(t: float, attack: float, decay: float, dur: float) -> float:
    if t < 0.0 or t > dur:
        return 0.0
    a = min(1.0, t / max(1e-5, attack))
    d = math.exp(-max(0.0, t - attack) / max(1e-4, decay))
    tail = min(1.0, (dur - t) / max(1e-4, min(0.06, dur * 0.2)))
    return a * d * tail


def _normalize_and_encode(samples: List[float], out_ogg: Path, peak_target: float = 0.86) -> None:
    peak = max((abs(s) for s in samples), default=1.0)
    scale = (peak_target / peak) if peak > 1e-6 else 1.0
    pcm = bytearray()
    for s in samples:
        v = max(-1.0, min(1.0, s * scale))
        # Soft saturator for warm musical headroom
        v = math.tanh(v * 1.15) / math.tanh(1.15)
        pcm.extend(struct.pack("<h", int(round(v * 32767.0))))

    out_ogg.parent.mkdir(parents=True, exist_ok=True)
    ffmpeg_exe = imageio_ffmpeg.get_ffmpeg_exe()
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tf:
        wav_path = Path(tf.name)
    try:
        with wave.open(str(wav_path), "wb") as wf:
            wf.setnchannels(1)
            wf.setsampwidth(2)
            wf.setframerate(SR)
            wf.writeframes(bytes(pcm))
        cmd = [
            ffmpeg_exe, "-y", "-loglevel", "error",
            "-i", str(wav_path),
            "-c:a", "libvorbis", "-q:a", "5",
            str(out_ogg),
        ]
        res = subprocess.run(cmd, capture_output=True, text=True)
        if res.returncode != 0:
            raise RuntimeError(f"ffmpeg failed for {out_ogg.name}: {res.stderr}")
    finally:
        wav_path.unlink(missing_ok=True)

    header = out_ogg.read_bytes()[:4]
    if header != b"OggS":
        raise RuntimeError(f"Invalid OggS header on {out_ogg}")
    print(f"[PASS] {out_ogg.relative_to(REPO_ROOT)} ({out_ogg.stat().st_size} bytes)")


def synth_spiegel_awaken() -> List[float]:
    """2.3s subterranean water-mirror bell swell + ascending crystalline harmonic chimes."""
    dur = 2.3
    n = int(SR * dur)
    out = [0.0] * n
    rng = random.Random(2601)
    # Ascending ethereal D-minor-9 crystalline partials
    chimes = [
        (0.02, 293.66, 1.30, 0.55),  # D4
        (0.08, 440.00, 1.15, 0.45),  # A4
        (0.24, 587.33, 1.05, 0.42),  # D5
        (0.42, 659.25, 0.95, 0.36),  # E5
        (0.62, 880.00, 0.90, 0.32),  # A5
        (0.84, 1174.66, 0.85, 0.28), # D6
        (1.06, 1318.51, 0.75, 0.22), # E6
    ]
    lp = 0.0
    for i in range(n):
        t = i / SR
        # Deep watery mirror sub-resonance swell
        sub_env = _env(t, 0.38, 0.95, dur)
        vib = 1.0 + 0.004 * math.sin(TWO_PI * 5.2 * t)
        val = (
            0.48 * math.sin(TWO_PI * 146.83 * vib * t) * sub_env
            + 0.24 * math.sin(TWO_PI * 220.0 * vib * t) * sub_env
        )
        # Shimmering crystalline chime cascade
        for t0, freq, dec, amp in chimes:
            dt = t - t0
            if dt >= 0.0:
                ce = _env(dt, 0.012, dec, dur - t0)
                val += amp * ce * (
                    0.70 * math.sin(TWO_PI * freq * dt)
                    + 0.22 * math.sin(TWO_PI * freq * 2.003 * dt)
                    + 0.08 * math.sin(TWO_PI * freq * 3.01 * dt)
                )
        # Soft watery shimmer bed
        noise = rng.uniform(-1.0, 1.0)
        lp = lp * 0.93 + noise * 0.07
        val += lp * 0.16 * _env(t, 0.25, 0.75, dur)
        out[i] = val
    return out


def synth_spiegel_shield_deflect() -> List[float]:
    """0.62s crisp prismatic amethyst-crystal deflection ping."""
    dur = 0.62
    n = int(SR * dur)
    out = [0.0] * n
    rng = random.Random(2602)
    partials = [(1396.9, 1.0, 0.22), (2093.0, 0.75, 0.18), (2793.8, 0.45, 0.14), (3699.9, 0.30, 0.10)]
    for i in range(n):
        t = i / SR
        # Sharp glassy impact transient (first 18ms)
        click = rng.uniform(-1.0, 1.0) * math.exp(-t / 0.008) * 0.35
        val = click
        for freq, amp, dec in partials:
            bend = freq * (1.0 + 0.018 * math.exp(-t / 0.025))
            val += amp * _env(t, 0.002, dec, dur) * math.sin(TWO_PI * bend * t)
        out[i] = val
    return out


def synth_spiegel_blindspot_chime() -> List[float]:
    """1.20s unmistakable ethereal silver-bell chord signaling Blindspot window."""
    dur = 1.20
    n = int(SR * dur)
    out = [0.0] * n
    notes = [
        (0.00, 659.25, 0.55, 0.65),   # E5
        (0.09, 987.77, 0.60, 0.58),   # B5
        (0.18, 1318.51, 0.68, 0.55),  # E6
        (0.28, 1975.53, 0.55, 0.32),  # B6 glass sparkle
    ]
    for i in range(n):
        t = i / SR
        val = 0.18 * _env(t, 0.05, 0.55, dur) * math.sin(TWO_PI * 329.63 * t)
        for t0, freq, dec, amp in notes:
            dt = t - t0
            if dt >= 0.0:
                e = _env(dt, 0.005, dec, dur - t0)
                shimmer = 0.85 + 0.15 * math.sin(TWO_PI * 8.5 * dt)
                val += amp * e * shimmer * (
                    0.75 * math.sin(TWO_PI * freq * dt)
                    + 0.25 * math.sin(TWO_PI * freq * 2.002 * dt)
                )
        out[i] = val
    return out


def synth_spiegel_core_shatter() -> List[float]:
    """1.85s dramatic multi-shard crystal collapse + deep resonant sub-bass burst."""
    dur = 1.85
    n = int(SR * dur)
    out = [0.0] * n
    rng = random.Random(2604)
    # 24 tumbling crystal shard micro-tinkles cascading across 0.0..0.75s
    shards = [
        (rng.uniform(0.0, 0.70), rng.uniform(1100.0, 4800.0), rng.uniform(0.04, 0.18), rng.uniform(0.14, 0.36))
        for _ in range(24)
    ]
    phase_sub = 0.0
    hp_prev = 0.0
    for i in range(n):
        t = i / SR
        # Deep collapsing sub-bass drop (135 Hz -> 38 Hz)
        sub_freq = 38.0 + 97.0 * math.exp(-t / 0.28)
        phase_sub += TWO_PI * sub_freq / SR
        sub = 0.82 * _env(t, 0.006, 0.48, dur) * math.sin(phase_sub)

        # Crisp shattering glass broadband burst
        raw = rng.uniform(-1.0, 1.0)
        hp = raw - 0.72 * hp_prev
        hp_prev = raw
        crack = hp * (0.65 * math.exp(-t / 0.09) + 0.28 * math.exp(-max(0.0, t - 0.12) / 0.22))

        val = sub + crack
        for t0, freq, dec, amp in shards:
            dt = t - t0
            if 0.0 <= dt <= dec * 4.5:
                val += amp * math.exp(-dt / dec) * math.sin(TWO_PI * freq * dt)
        out[i] = val
    return out


def synth_mirror_refraction_cast() -> List[float]:
    """0.72s crisp liquid-glass prism conjure & harmonic refraction rebound."""
    dur = 0.72
    n = int(SR * dur)
    out = [0.0] * n
    phase = 0.0
    for i in range(n):
        t = i / SR
        # Upward crystalline prism chirp (720 Hz -> 1480 Hz over 90ms)
        f_sweep = 720.0 + 760.0 * (1.0 - math.exp(-t / 0.045))
        phase += TWO_PI * f_sweep / SR
        chirp = 0.55 * _env(t, 0.004, 0.16, dur) * math.sin(phase)
        # Shimmering fifth + octave mirror resonance
        bell = (
            0.46 * _env(t, 0.008, 0.28, dur) * math.sin(TWO_PI * 1046.50 * t)
            + 0.34 * _env(t, 0.014, 0.26, dur) * math.sin(TWO_PI * 1567.98 * t)
            + 0.22 * _env(t, 0.020, 0.22, dur) * math.sin(TWO_PI * 2093.00 * t)
        )
        out[i] = chirp + bell
    return out


def synth_mirror_clone_swap() -> List[float]:
    """0.95s liquid-mirror phase swoosh + crystalline shatter swap chord."""
    dur = 0.95
    n = int(SR * dur)
    out = [0.0] * n
    rng = random.Random(2606)
    bp1 = 0.0
    bp2 = 0.0
    for i in range(n):
        t = i / SR
        # Water-mirror resonant bandpass whoosh peaking around t=0.14s
        center_f = 420.0 + 1850.0 * math.exp(-((t - 0.14) / 0.12) ** 2)
        alpha = min(0.55, TWO_PI * center_f / SR)
        noise = rng.uniform(-1.0, 1.0)
        bp1 += alpha * (noise - bp1)
        bp2 += alpha * (bp1 - bp2)
        whoosh = (bp1 - bp2) * 1.45 * _env(t, 0.03, 0.22, dur)

        # Crystalline swap crack + airy octave-fifth chord
        crack = rng.uniform(-1.0, 1.0) * math.exp(-abs(t - 0.10) / 0.015) * 0.32
        chord = 0.0
        if t >= 0.06:
            dt = t - 0.06
            ce = _env(dt, 0.010, 0.34, dur - 0.06)
            chord = ce * (
                0.42 * math.sin(TWO_PI * 523.25 * dt)
                + 0.34 * math.sin(TWO_PI * 783.99 * dt)
                + 0.28 * math.sin(TWO_PI * 1046.50 * dt)
                + 0.18 * math.sin(TWO_PI * 1567.98 * dt)
            )
        out[i] = whoosh + crack + chord
    return out


def synth_kings_vault_locked() -> List[float]:
    """0.72s heavy resonant bronze seal thud + metallic lock chime."""
    dur = 0.72
    n = int(SR * dur)
    out = [0.0] * n
    rng = random.Random(2607)
    for i in range(n):
        t = i / SR
        thud = 0.78 * math.exp(-t / 0.14) * math.sin(TWO_PI * (92.0 + 38.0 * math.exp(-t / 0.04)) * t)
        clang = (
            0.35 * _env(t, 0.002, 0.22, dur) * math.sin(TWO_PI * 311.13 * t)
            + 0.24 * _env(t, 0.003, 0.18, dur) * math.sin(TWO_PI * 466.16 * t)
        )
        grit = rng.uniform(-1.0, 1.0) * math.exp(-t / 0.020) * 0.22
        out[i] = thud + clang + grit
    return out


def synth_kings_vault_unseal() -> List[float]:
    """2.50s crystal seal shatter + monumental grinding bronze doors parting open."""
    dur = 2.50
    n = int(SR * dur)
    out = [0.0] * n
    rng = random.Random(2608)
    lp = 0.0
    for i in range(n):
        t = i / SR
        # 1. Arcane seal break chord (t=0..0.9s)
        seal = 0.0
        if t < 1.2:
            se = _env(t, 0.008, 0.42, 1.2)
            seal = se * (
                0.45 * math.sin(TWO_PI * 587.33 * t)
                + 0.34 * math.sin(TWO_PI * 880.00 * t)
                + 0.26 * math.sin(TWO_PI * 1174.66 * t)
            )
        # 2. Heavy stone/bronze doors grinding open (t=0.25..2.45s)
        grind = 0.0
        if t >= 0.22:
            dt = t - 0.22
            ge = _env(dt, 0.18, 1.15, dur - 0.22)
            noise = rng.uniform(-1.0, 1.0)
            lp = lp * 0.90 + noise * 0.10
            rumble = 0.58 * math.sin(TWO_PI * (52.0 + 9.0 * math.sin(TWO_PI * 2.1 * dt)) * dt)
            grind = ge * (rumble + lp * 1.45)
        out[i] = seal + grind
    return out


def main() -> int:
    jobs = [
        ("spiegel_awaken.ogg", synth_spiegel_awaken),
        ("spiegel_shield_deflect.ogg", synth_spiegel_shield_deflect),
        ("spiegel_blindspot_chime.ogg", synth_spiegel_blindspot_chime),
        ("spiegel_core_shatter.ogg", synth_spiegel_core_shatter),
        ("mirror_refraction_cast.ogg", synth_mirror_refraction_cast),
        ("mirror_clone_swap.ogg", synth_mirror_clone_swap),
        ("kings_vault_locked.ogg", synth_kings_vault_locked),
        ("kings_vault_unseal.ogg", synth_kings_vault_unseal),
    ]
    for fname, fn in jobs:
        samples = fn()
        _normalize_and_encode(samples, SOUNDS_DIR / fname)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
