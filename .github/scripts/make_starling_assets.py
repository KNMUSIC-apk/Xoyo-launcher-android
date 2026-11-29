#!/usr/bin/env python3
"""Zip the APK assets Starling's preparer reads: prepare-kit.zip and lowbudget.zip.

Mirrors `assets()` in packaging/android/build_apk.py (upstream commit 97dd365), without the
fonts, shader pack and wasm parts this APK does not use. Needs `exporters/` built first by
tools/build_android_exporters.py.

usage: make_starling_assets.py <StarlingEngine dir> <assets dir>
"""
import json
import sys
import zipfile
from pathlib import Path

# What horizon-prepare reads from its version folder (build_apk.py PREPARE_KIT).
PREPARE_KIT = (
    "research-lock.json",
    "crates/horizon-prepare/src/exporters.rs",
    "mods/horizon/src/test/java",
)


def zip_folder(folder, archive):
    # Fixed dates: the same files make the same zip, which the app tells from the next by its bytes.
    with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED) as z:
        for file in sorted(p for p in folder.rglob("*") if p.is_file()):
            info = zipfile.ZipInfo(file.relative_to(folder).as_posix(), (2026, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, file.read_bytes())


def main():
    root = Path(sys.argv[1]).resolve()
    assets = Path(sys.argv[2])
    assets.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(assets / "prepare-kit.zip", "w", zipfile.ZIP_DEFLATED) as kit:
        for entry in PREPARE_KIT:
            path = root / entry
            files = sorted(path.rglob("*.java")) if path.is_dir() else [path]
            for file in files:
                kit.write(file, file.relative_to(root).as_posix())
        bundle = root / "exporters"
        manifest = json.loads((bundle / "manifest.json").read_text(encoding="utf-8"))
        for name in ["manifest.json", *sorted(manifest["classes"])]:
            kit.write(bundle / name, "exporters/" + name)
    zip_folder(root / "packaging/lowbudget/pack", assets / "lowbudget.zip")
    print(f"prepare-kit.zip and lowbudget.zip written to {assets}")


if __name__ == "__main__":
    main()
