#!/usr/bin/env python3
"""Build an isolated preview APK. No device access, production keys or install."""

import argparse
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import tempfile
import zipfile


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="New preview APK path")
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[1]
    sdk = Path(os.environ["ANDROID_HOME"]).resolve()
    java = Path(os.environ["JAVA_HOME"]).resolve() / "bin"
    tools = sdk / "build-tools" / "37.0.0"
    android = sdk / "platforms" / "android-35" / "android.jar"
    signer = tools / "lib" / "apksigner.jar"

    with tempfile.TemporaryDirectory(prefix="privateos-preview-") as directory:
        temp = Path(directory)

        def run(*command, **kwargs):
            subprocess.run(command, cwd=temp, check=True, **kwargs)

        shutil.copytree(root / "res", temp / "res")
        strings = temp / "res/values/strings.xml"
        strings.write_text(strings.read_text(encoding="utf-8")
                           .replace(">Private OS<", ">Private OS · Preview<")
                           .replace(">Private OS controls<", ">Controls preview<"), encoding="utf-8")
        run(tools / "aapt2", "compile", "--dir", "res", "-o", "res.zip")
        run(tools / "aapt2", "link", "-I", android, "--manifest", root / "AndroidManifest.xml",
            "--rename-manifest-package", "org.privateos.controls.preview",
            "--min-sdk-version", "35", "--target-sdk-version", "35",
            "--version-code", "1", "--version-name", "preview", "--java", "gen",
            "-o", "base.apk", "res.zip")
        sources = sorted((root / "src").rglob("*.java")) + sorted((temp / "gen").rglob("*.java"))
        run(java / "javac", "-encoding", "UTF-8", "--release", "8",
            "-Xlint:-options", "-classpath", android, "-d", "classes", *sources)
        (temp / "dex").mkdir()
        run(java / "java", "-cp", tools / "lib/d8.jar", "com.android.tools.r8.D8",
            "--min-api", "35", "--lib", android, "--output", "dex",
            *sorted((temp / "classes").rglob("*.class")))
        with zipfile.ZipFile(temp / "base.apk", "a", zipfile.ZIP_DEFLATED) as apk:
            apk.write(temp / "dex/classes.dex", "classes.dex")
        run(tools / "zipalign", "4", "base.apk", "aligned.apk")
        env = dict(os.environ, PREVIEW_PASSWORD=secrets.token_hex(24))
        run(java / "keytool", "-genkeypair", "-keystore", "temp.p12", "-alias", "preview",
            "-storepass:env", "PREVIEW_PASSWORD", "-keyalg", "RSA", "-keysize", "3072",
            "-validity", "7", "-dname", "CN=Disposable Controls Preview", env=env)
        run(java / "java", "-jar", signer, "sign", "--ks", "temp.p12",
            "--ks-pass", "env:PREVIEW_PASSWORD", "--out", "preview.apk", "aligned.apk", env=env)
        run(java / "java", "-jar", signer, "verify", "--verbose", "preview.apk")
        run(tools / "zipalign", "-c", "4", "preview.apk")
        with args.output.open("xb") as out, (temp / "preview.apk").open("rb") as apk:
            shutil.copyfileobj(apk, out)


if __name__ == "__main__":
    main()
