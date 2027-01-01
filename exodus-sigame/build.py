import pathlib
import shutil
import subprocess
import sys
import urllib.request
import zipfile

REPO = pathlib.Path(r"C:\Users\imonh\.gemini\antigravity\scratch\Exodus")
MOD_DIR = REPO / "exodus-sigame"
SRC_JAVA = MOD_DIR / "src" / "main" / "java"
SRC_RES = MOD_DIR / "src" / "main" / "resources"
LIBS_DIR = MOD_DIR / "libs"
JLAYER_JAR = LIBS_DIR / "jlayer-1.0.1.jar"
JLAYER_URL = "https://repo1.maven.org/maven2/javazoom/jlayer/1.0.1/jlayer-1.0.1.jar"
TESTS_DIR = MOD_DIR / "tests"
BUILD_DIR = MOD_DIR / "build"
CLASSES_DIR = BUILD_DIR / "classes"
TEST_CLASSES_DIR = BUILD_DIR / "test_classes"
OUT_JAR = BUILD_DIR / "exodus_sigame-1.0.0.jar"

JAVAC = r"C:\Users\imonh\AppData\Roaming\PrismLauncher\java\java-runtime-delta\bin\javac.exe"
JAVA = r"C:\Users\imonh\AppData\Roaming\PrismLauncher\java\java-runtime-delta\bin\java.exe"
LIBS_ROOT = pathlib.Path(r"C:\Users\imonh\AppData\Roaming\PrismLauncher\libraries")
PRISM_MC = pathlib.Path(r"C:\Users\imonh\AppData\Roaming\PrismLauncher\instances\StaTech Industry 2 Exodus\minecraft")
PRISM_MODS = PRISM_MC / "mods"
PRISM_PACKS = PRISM_MC / "config" / "exodus_sigame"

DEFAULT_REWARDS_JSON = """{
  "enabled": true,
  "minQuestionsPlayed": 3,
  "playerCooldownMinutes": 60,
  "requireNonNegativeScore": false,
  "places": [
    {
      "cases": 3,
      "coinKey": "vCoinLegendary",
      "coins": 2,
      "coinLabel": "Легендарные монеты"
    },
    {
      "cases": 2,
      "coinKey": "vCoinRare",
      "coins": 3,
      "coinLabel": "Редкие монеты"
    },
    {
      "cases": 1,
      "coinKey": "vCoinCommon",
      "coins": 5,
      "coinLabel": "Обычные монеты"
    }
  ],
  "participation": {
    "cases": 1,
    "coinKey": "vCoinCommon",
    "coins": 3,
    "coinLabel": "Обычные монеты"
  }
}
"""


def ensure_jlayer():
    LIBS_DIR.mkdir(parents=True, exist_ok=True)
    if JLAYER_JAR.exists() and JLAYER_JAR.stat().st_size > 100_000:
        try:
            with zipfile.ZipFile(JLAYER_JAR, "r") as z:
                if z.testzip() is None:
                    return JLAYER_JAR
        except Exception:
            JLAYER_JAR.unlink(missing_ok=True)

    print(f"Downloading JLayer 1.0.1 from {JLAYER_URL} ...")
    urllib.request.urlretrieve(JLAYER_URL, JLAYER_JAR)
    if not JLAYER_JAR.exists() or JLAYER_JAR.stat().st_size <= 100_000:
        raise RuntimeError(f"Failed to download valid JLayer jar to {JLAYER_JAR}")
    with zipfile.ZipFile(JLAYER_JAR, "r") as z:
        bad = z.testzip()
        if bad is not None:
            raise RuntimeError(f"Corrupt JLayer jar entry: {bad}")
    print(f"Downloaded JLayer OK ({JLAYER_JAR.stat().st_size:,} bytes)")
    return JLAYER_JAR


def build_classpath():
    exact_jars = [
        LIBS_ROOT / "net/neoforged/neoforge/21.1.264/neoforge-21.1.264-universal.jar",
        LIBS_ROOT / "net/neoforged/neoforge/21.1.264/neoforge-21.1.264-client.jar",
        LIBS_ROOT / "net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar",
        LIBS_ROOT / "net/neoforged/fancymodloader/loader/4.0.45/loader-4.0.45.jar",
        LIBS_ROOT / "net/neoforged/bus/8.0.5/bus-8.0.5.jar",
        LIBS_ROOT / "org/joml/joml/1.10.5/joml-1.10.5.jar",
        LIBS_ROOT / "com/google/code/gson/gson/2.10.1/gson-2.10.1.jar",
        LIBS_ROOT / "org/lwjgl/lwjgl/3.3.3/lwjgl-3.3.3.jar",
        LIBS_ROOT / "org/lwjgl/lwjgl-openal/3.3.3/lwjgl-openal-3.3.3.jar",
        LIBS_ROOT / "org/lwjgl/lwjgl-opengl/3.3.3/lwjgl-opengl-3.3.3.jar",
        LIBS_ROOT / "org/lwjgl/lwjgl-stb/3.3.3/lwjgl-stb-3.3.3.jar",
        JLAYER_JAR,
        PRISM_MODS / "voicechat-neoforge-1.21.1-2.6.28.jar",
    ]
    cp = [str(p) for p in exact_jars if p.exists()]

    wanted_groups = [
        "com/mojang/brigadier",
        "com/mojang/datafixerupper",
        "com/mojang/authlib",
        "com/mojang/logging",
        "com/google/guava/guava",
        "com/google/code/findbugs/jsr305",
        "io/netty",
        "org/slf4j",
        "org/apache/logging/log4j",
        "org/apache/commons/commons-lang3",
        "it/unimi/dsi/fastutil",
        "net/neoforged/mergetool",
        "net/neoforged/srgutils",
        "cpw/mods/modlauncher",
        "cpw/mods/securejarhandler",
        "org/ow2/asm",
        "net/fabricmc/sponge-mixin",
        "net/neoforged/coremods",
    ]
    for grp in wanted_groups:
        gpath = LIBS_ROOT / grp
        if not gpath.exists():
            continue
        for j in sorted(gpath.rglob("*.jar")):
            s = str(j)
            if s not in cp:
                cp.append(s)
    return cp


def run_tests(cp):
    test_files = sorted(str(p) for p in TESTS_DIR.rglob("*.java"))
    if not test_files:
        print("No test files found in tests/")
        return
    if TEST_CLASSES_DIR.exists():
        shutil.rmtree(TEST_CLASSES_DIR)
    TEST_CLASSES_DIR.mkdir(parents=True, exist_ok=True)

    # Keep JLAYER_JAR on test_cp because standalone java.exe does not invoke NeoForge Jar-in-Jar locator
    test_cp = [str(OUT_JAR)] + list(cp)
    argfile = BUILD_DIR / "javac_test_args.txt"
    with open(argfile, "w", encoding="utf-8") as f:
        f.write("--release\n21\n")
        f.write("-encoding\nUTF-8\n")
        f.write("-proc:none\n")
        f.write("-Xlint:-options\n")
        f.write("-d\n\"" + str(TEST_CLASSES_DIR).replace("\\", "/") + "\"\n")
        f.write("-cp\n\"" + ";".join(p.replace("\\", "/") for p in test_cp) + "\"\n")
        for tf in test_files:
            f.write("\"" + tf.replace("\\", "/") + "\"\n")

    print(f"Compiling {len(test_files)} test file(s)...")
    cproc = subprocess.run([JAVAC, f"@{argfile}"], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if cproc.stdout:
        print(cproc.stdout)
    if cproc.stderr:
        print(cproc.stderr)
    if cproc.returncode != 0:
        sys.exit(cproc.returncode)

    run_cp = ";".join([str(TEST_CLASSES_DIR)] + test_cp)
    print("Running SiGameVerifyTest...")
    rproc = subprocess.run([JAVA, "-Djava.awt.headless=true", "-cp", run_cp, "SiGameVerifyTest"],
                           capture_output=True, text=True, encoding="utf-8", errors="replace")
    if rproc.stdout:
        print(rproc.stdout)
    if rproc.stderr:
        print(rproc.stderr)
    if rproc.returncode != 0:
        sys.exit(rproc.returncode)


def main():
    deploy = "--deploy" in sys.argv
    run_test = "--test" in sys.argv

    ensure_jlayer()

    if CLASSES_DIR.exists():
        shutil.rmtree(CLASSES_DIR)
    CLASSES_DIR.mkdir(parents=True, exist_ok=True)

    java_files = sorted(str(p) for p in SRC_JAVA.rglob("*.java"))
    print(f"Found {len(java_files)} Java source files")
    cp = build_classpath()
    print(f"Classpath has {len(cp)} jars")

    argfile = BUILD_DIR / "javac_args.txt"
    with open(argfile, "w", encoding="utf-8") as f:
        f.write("--release\n21\n")
        f.write("-encoding\nUTF-8\n")
        f.write("-proc:none\n")
        f.write("-Xlint:-options\n")
        f.write("-d\n\"" + str(CLASSES_DIR).replace("\\", "/") + "\"\n")
        f.write("-cp\n\"" + ";".join(p.replace("\\", "/") for p in cp) + "\"\n")
        for jf in java_files:
            f.write("\"" + jf.replace("\\", "/") + "\"\n")

    proc = subprocess.run([JAVAC, f"@{argfile}"], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if proc.stdout:
        print(proc.stdout)
    if proc.stderr:
        print(proc.stderr)
    if proc.returncode != 0:
        sys.exit(proc.returncode)

    if OUT_JAR.exists():
        OUT_JAR.unlink()

    jarjar_metadata = """{
  "jars": [
    {
      "identifier": {
        "group": "javazoom",
        "artifact": "jlayer"
      },
      "version": {
        "range": "[1.0.1,)",
        "artifactVersion": "1.0.1"
      },
      "path": "META-INF/jars/jlayer-1.0.1.jar"
    }
  ]
}
"""
    with zipfile.ZipFile(OUT_JAR, "w", compression=zipfile.ZIP_DEFLATED) as z:
        for res in sorted(SRC_RES.rglob("*")):
            if res.is_file():
                arc = res.relative_to(SRC_RES).as_posix()
                z.write(res, arc)
        for cls in sorted(CLASSES_DIR.rglob("*.class")):
            arc = cls.relative_to(CLASSES_DIR).as_posix()
            z.write(cls, arc)
        # Bundle JLayer via NeoForge Jar-in-Jar so NeoForge deduplicates with Ad Astra's jlayer-1.0.1
        # (prevents JPMS split-package ResolutionException for javazoom.jl.decoder)
        z.write(JLAYER_JAR, "META-INF/jars/jlayer-1.0.1.jar", compress_type=zipfile.ZIP_STORED)
        z.writestr("META-INF/jarjar/metadata.json", jarjar_metadata)

    print("Bundled jlayer-1.0.1.jar via NeoForge Jar-in-Jar (META-INF/jarjar/metadata.json)")

    leaks = []
    forbidden_tokens = [
        b"net/minecraft/client",
        b"ru/dimaskama/webcam/client",
        b"voicechat/voice/client",
        b"org/lwjgl/",
        b"javazoom/jl/",
    ]
    with zipfile.ZipFile(OUT_JAR, "r") as z:
        bad = z.testzip()
        assert bad is None, f"Corrupt jar entry: {bad}"
        names = z.namelist()
        assert "META-INF/neoforge.mods.toml" in names
        assert "META-INF/MANIFEST.MF" in names
        assert "META-INF/jarjar/metadata.json" in names, "Missing META-INF/jarjar/metadata.json!"
        assert "META-INF/jars/jlayer-1.0.1.jar" in names, "Missing META-INF/jars/jlayer-1.0.1.jar!"
        assert not any(n.startswith("javazoom/") for n in names), \
            "Flat-shaded javazoom/* entries found in JAR root — causes JPMS split-package conflict!"

        server_classes = [
            n for n in names
            if n.startswith("com/exodus/sigame/") and "/client/" not in n and n.endswith(".class")
        ]
        print(f"Checking {len(server_classes)} common/server classes for client/audio leaks...")
        for sc in server_classes:
            raw = z.read(sc)
            for forbidden in forbidden_tokens:
                if forbidden in raw:
                    note = f"  LEAK! {sc} contains {forbidden.decode()}"
                    print(note)
                    # Only these two classes reference SiGameClient behind FMLEnvironment.dist.isClient()
                    allowed = (sc in ("com/exodus/sigame/ExodusSiGameMod.class", "com/exodus/sigame/SiGameNetworking.class")
                               and forbidden == b"net/minecraft/client")
                    if not allowed:
                        leaks.append(note)
        print(f"JAR OK: {OUT_JAR} ({OUT_JAR.stat().st_size:,} bytes, {len(names)} entries)")

    if leaks:
        print("ERROR: Client/LWJGL/JLayer leaks detected in common/server classes!")
        sys.exit(2)

    if run_test:
        run_tests(cp)

    if deploy:
        PRISM_MODS.mkdir(parents=True, exist_ok=True)
        dest_jar = PRISM_MODS / OUT_JAR.name
        shutil.copy2(OUT_JAR, dest_jar)
        print(f"DEPLOYED JAR -> {dest_jar}")

        PRISM_PACKS.mkdir(parents=True, exist_ok=True)
        demo_src = SRC_RES / "assets" / "exodus_sigame" / "packs" / "winter_exodus.json"
        if demo_src.exists():
            dest_pack = PRISM_PACKS / "winter_exodus.json"
            shutil.copy2(demo_src, dest_pack)
            print(f"DEPLOYED PACK -> {dest_pack}")

        rewards_dest = PRISM_PACKS / "rewards.json"
        if not rewards_dest.exists():
            rewards_dest.write_text(DEFAULT_REWARDS_JSON, encoding="utf-8")
            print(f"CREATED DEFAULT REWARDS CONFIG -> {rewards_dest}")
        else:
            print(f"KEPT EXISTING REWARDS CONFIG -> {rewards_dest}")


if __name__ == "__main__":
    main()
