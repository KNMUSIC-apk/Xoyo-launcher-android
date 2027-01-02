#!/usr/bin/env python3
"""Synthetic differential checks; no Android/JNI or production data."""
import pathlib, random, subprocess, tempfile

root = pathlib.Path(__file__).resolve().parents[2]
here = pathlib.Path(__file__).resolve().parent

def run(*args):
    return subprocess.check_output([str(a) for a in args], text=True).strip()

with tempfile.TemporaryDirectory() as tmp:
    tmp = pathlib.Path(tmp)
    jar, exe = tmp / 'reference.jar', tmp / 'fingerprint'
    run('kotlinc', root / 'ZalithLauncher/src/main/java/com/movtery/zalithlauncher/utils/file/MurmurHash2Incremental.kt', here / 'Reference.kt', '-include-runtime', '-d', jar)
    run('rustc', '-O', here / 'fingerprint.rs', '-o', exe)
    rng = random.Random(71024)
    cases = [b'', bytes(range(256)), bytes([0, 9, 10, 13, 32, 255]) * 1500]
    cases += [rng.randbytes(n) for n in [1, 2, 3, 4, 5, 7, 8191, 8192, 8193, 16385, 65537]]
    checked = 0
    for i, data in enumerate(cases):
        path = tmp / 'case.bin'
        path.write_bytes(data)
        for seed in [0, 1, 0xffffffff]:
            for skip in ['-', '9,10,13,32', '0,255']:
                kotlin = run('java', '-jar', jar, path, seed, skip)
                rust = run(exe, path, seed, skip)
                assert rust == kotlin, f'case {i}, seed {seed}, skip {skip}: {rust} != {kotlin}'
                checked += 1
    print(f'PASS: {checked} synthetic Kotlin/Rust MurmurHash2 cases')
