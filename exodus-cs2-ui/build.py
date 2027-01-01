import os
import pathlib
import subprocess
import sys
import zipfile

REPO = pathlib.Path(r"C:\Users\imonh\.gemini\antigravity\scratch\Exodus")
MOD_DIR = REPO / "exodus-cs2-ui"
SRC_JAVA = MOD_DIR / "src" / "main" / "java"
SRC_RES = MOD_DIR / "src" / "main" / "resources"
BUILD_DIR = MOD_DIR / "build"
CLASSES_DIR = BUILD_DIR / "classes"
OUT_JAR = BUILD_DIR / "exodus_cs2_ui-1.0.0.jar"

JAVAC = r"C:\Users\imonh\AppData\Roaming\PrismLauncher\java\java-runtime-delta\bin\javac.exe"
JAR_BIN = r"C:\Users\imonh\AppData\Roaming\PrismLauncher\java\java-runtime-delta\bin\jar.exe"
LIBS_ROOT = pathlib.Path(r"C:\Users\imonh\AppData\Roaming\PrismLauncher\libraries")
SRV_MODS = REPO / "server" / "mods"


def build_classpath():
    # Pick exact 1.21.1 / NeoForge 21.1.264 jars + common libraries (avoid duplicate conflicting versions)
    exact_jars = [
        LIBS_ROOT / "net/neoforged/neoforge/21.1.264/neoforge-21.1.264-universal.jar",
        LIBS_ROOT / "net/neoforged/neoforge/21.1.264/neoforge-21.1.264-client.jar",
        LIBS_ROOT / "net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar",
        LIBS_ROOT / "net/neoforged/fancymodloader/loader/4.0.45/loader-4.0.45.jar",
        LIBS_ROOT / "net/neoforged/bus/8.0.5/bus-8.0.5.jar",
        LIBS_ROOT / "org/joml/joml/1.10.5/joml-1.10.5.jar",
        LIBS_ROOT / "com/google/code/gson/gson/2.10.1/gson-2.10.1.jar",
        SRV_MODS / "mcpskins-1.2.0-neoforge-1.21.1.jar",
        SRV_MODS / "tacz-neoforge-1.21.1-1.2.0-hotfix2.jar",
        SRV_MODS / "travelanchors-1.1.1.jar",
        SRV_MODS / "ftb-library-neoforge-2101.1.37.jar",
        SRV_MODS / "architectury-13.0.11-neoforge.jar",
        SRV_MODS / "Modern-Industrialization-2.5.11.jar",
        SRV_MODS / "extended-industrialization-1.16.4-1.21.1.jar",
        SRV_MODS / "industrialization_overdrive-1.14.0+1.21.1.jar",
        SRV_MODS / "tesseract-api-neoforge-1.12.18-1.21.1.jar",
        SRV_MODS / "appliedenergistics2-19.2.18.jar",
        SRV_MODS / "emi-1.1.24+1.21.1+neoforge.jar",
        SRV_MODS / "enhancedai-4.3.7.0.jar",
        SRV_MODS / "insanelib-2.5.3.1.jar",
    ]
    cp = [str(p) for p in exact_jars if p.exists()]

    # Extract GrandPower Jar-in-Jar from Modern Industrialization (needed to compile against ElectricToolItem)
    mi_jar = SRV_MODS / "Modern-Industrialization-2.5.11.jar"
    if mi_jar.exists():
        jij_dir = BUILD_DIR / "jij"
        jij_dir.mkdir(parents=True, exist_ok=True)
        gp_jar = jij_dir / "GrandPower-3.0.0.jar"
        with zipfile.ZipFile(mi_jar, "r") as z:
            gp_jar.write_bytes(z.read("META-INF/jarjar/GrandPower-3.0.0.jar"))
        cp.append(str(gp_jar))

    # Add remaining required runtime libraries from PrismLauncher/libraries (latest version per artifact)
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


def main():
    if CLASSES_DIR.exists():
        import shutil
        shutil.rmtree(CLASSES_DIR)
    CLASSES_DIR.mkdir(parents=True, exist_ok=True)

    java_files = sorted(str(p) for p in SRC_JAVA.rglob("*.java"))
    print(f"Found {len(java_files)} Java source files")
    cp = build_classpath()
    print(f"Classpath has {len(cp)} jars")

    # Use @argfile to avoid Windows command-line length limit
    argfile = BUILD_DIR / "javac_args.txt"
    with open(argfile, "w", encoding="utf-8") as f:
        f.write("--release\n21\n")
        f.write("-encoding\nUTF-8\n")
        f.write("-proc:none\n")
        f.write("-implicit:none\n")
        f.write("-Xlint:-options\n")
        f.write("-d\n" + str(CLASSES_DIR).replace("\\", "/") + "\n")
        f.write("-cp\n" + ";".join(p.replace("\\", "/") for p in cp) + "\n")
        for jf in java_files:
            f.write(jf.replace("\\", "/") + "\n")

    proc = subprocess.run([JAVAC, f"@{argfile}"], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if proc.stdout:
        print(proc.stdout)
    if proc.stderr:
        print(proc.stderr)
    if proc.returncode != 0:
        sys.exit(proc.returncode)

    # Package jar cleanly
    if OUT_JAR.exists():
        OUT_JAR.unlink()

    with zipfile.ZipFile(OUT_JAR, "w", compression=zipfile.ZIP_DEFLATED) as z:
        for res in sorted(SRC_RES.rglob("*")):
            if res.is_file():
                arc = res.relative_to(SRC_RES).as_posix()
                z.write(res, arc)
        for cls in sorted(CLASSES_DIR.rglob("*.class")):
            arc = cls.relative_to(CLASSES_DIR).as_posix()
            if not arc.startswith("com/exodus/cs2ui/"):
                continue
            z.write(cls, arc)

    # Verify zip & dedicated server safety
    with zipfile.ZipFile(OUT_JAR, "r") as z:
        bad = z.testzip()
        assert bad is None, f"Corrupt jar entry: {bad}"
        names = z.namelist()
        assert "META-INF/neoforge.mods.toml" in names
        assert "META-INF/MANIFEST.MF" in names
        assert "exodus_cs2_ui.mixins.json" in names

        foreign_classes = [n for n in names if n.endswith(".class") and not n.startswith("com/exodus/cs2ui/")]
        assert not foreign_classes, f"Foreign dependency classes leaked into jar (JPMS split-package risk): {foreign_classes}"

        server_classes = [n for n in names if n.startswith("com/exodus/cs2ui/") and "/client/" not in n and n.endswith(".class")]
        print(f"Checking {len(server_classes)} common/server classes for client leaks...")
        for sc in server_classes:
            raw = z.read(sc)
            for forbidden in [b"net/minecraft/client", b"mcpskins/client", b"Item3DPodiumWidget", b"SkinArmoryScreen"]:
                if forbidden in raw:
                    print(f"  NOTE: {sc} contains {forbidden.decode()} (verify guarded by dist.isClient()!)")
        print(f"JAR OK: {OUT_JAR} ({OUT_JAR.stat().st_size:,} bytes, {len(names)} entries)")


if __name__ == "__main__":
    main()
