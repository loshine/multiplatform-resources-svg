"""Build the same benchmark harness against Git revisions without modifying the checkout."""

import argparse
import csv
import os
import re
import shutil
import subprocess as sp
import tempfile
import time
from concurrent.futures import ThreadPoolExecutor
from contextlib import ExitStack
from pathlib import Path
from statistics import median

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
PACKAGE = "io.github.loshine.mrsvg"
SOURCE = Path("kotlin/io/github/loshine/mrsvg")
TEST = ROOT / "svg/src/androidHostTest"
HARNESS = ("BenchmarkRunner.kt", "PainterBenchmark.kt", "SvgBenchmarkCases.kt")


def command(*args, timeout=120):
    return sp.check_output(args, cwd=ROOT, text=True, timeout=timeout).strip()


def build(tree, package, out):
    # Only this temporary copy compiles the cases alongside the library's internal classes.
    with tempfile.TemporaryDirectory() as tmp:
        tmp = Path(tmp)
        paths = ["gradle", "gradlew", "gradle.properties", "settings.gradle.kts",
                 "build.gradle.kts", "composeApp", "svg"]
        with sp.Popen(["git", "archive", tree, *paths], cwd=ROOT, stdout=sp.PIPE) as archive:
            sp.run(["tar", "-x", "-C", tmp], stdin=archive.stdout, check=True)
            if archive.wait():
                raise RuntimeError(f"Cannot export {tree}")
        app = tmp / "androidApp"
        shutil.copytree(HERE / "app", app)
        assets = app / "src/main/assets"
        icon = Path("composeResources/test_module_a/drawable/icon.svg")
        (assets / icon).parent.mkdir(parents=True)
        shutil.copyfile(TEST / "resources" / icon, assets / icon)
        shutil.copyfile(ROOT / "composeApp/src/commonMain/composeResources/drawable/compose-multiplatform.svg",
                        assets / "example.svg")
        dest = tmp / "svg/src/androidMain" / SOURCE
        for name in HARNESS:
            shutil.copy(TEST / SOURCE / name, dest)
        shutil.copy(HERE / "AndroidBenchmark.kt", dest)
        if not (dest / "internal/androidsvg/utils/SvgValueParser.kt").exists():
            shutil.copy(HERE / "LegacyLength.kt", dest)
        with (out / "build.log").open("w") as log:
            sp.run(["./gradlew", ":androidApp:assembleRelease", f"-PbenchmarkId={package}",
                    "--console=plain"], cwd=tmp, stdout=log, stderr=sp.STDOUT, check=True)
        shutil.copyfile(app / "build/outputs/apk/release/androidApp-release.apk", out / "bench.apk")


def adb(*args):
    return command("adb", *args)


def install(package, apk, cleanup):
    if f"package:{package}" in adb("shell", "pm", "list", "packages", package).splitlines():
        raise RuntimeError(f"Already installed: {package}")
    print(adb("install", "--user", "0", "-t", str(apk)), flush=True)
    cleanup.callback(adb, "uninstall", package)
    if "Success" not in adb("shell", "cmd", "package", "compile", "-f", "-m", "speed", package):
        raise RuntimeError("ART speed compilation failed")


def launch(device, package, apk, path):
    print(device, path.name, flush=True)
    if device == "pixel7":
        for _ in range(60):
            if "Thermal Status: 0" in adb("shell", "dumpsys", "thermalservice").splitlines():
                break
            time.sleep(5)
        else:
            raise RuntimeError("Device did not cool down")
        log = adb("shell", "am", "instrument", "-w", package + "/" + PACKAGE + ".BenchmarkInstrumentation")
        path.write_text(log)
        if log.count("NATIVE ") != 2:
            raise ValueError(f"Missing native heap samples in {path}")
    else:
        with path.open("w") as output:
            sp.run(["apksim", "--no-defaults", "--headless", "--no-network",
                    "--no-relaunch-on-exit", "--device", "phone", "--jvm",
                    "-XX:TieredStopAtLevel=1", "--timeout", "60", str(apk)],
                   env={**os.environ, "APKSIM_LOGCAT": "1"}, stdout=output,
                   stderr=sp.STDOUT, timeout=90, check=True)
        log = path.read_text()
        if not 0 <= log.find("first-frame") < log.find("BENCH_START"):
            raise RuntimeError(f"Missing first frame before measurement: {path}")
    return log


def parse(log):
    if "BENCH_DONE" not in log or "BENCH_ERROR" in log:
        raise ValueError("Benchmark did not finish")
    timings = {name: (float(ns), float(size)) for name, size, ns in re.findall(
        r"MRSVG (\S+) ([\d.]+) B/op ([\d.]+) ns/op", log)}
    pixels = re.findall(r"PIXELS (\S+) (\d+) (-?\d+)", log)
    bitmaps = re.findall(r"BITMAP (painter-\S+) (.+)", log)
    if (len(timings), len(pixels), len(bitmaps)) != (39, 29, 9):
        raise ValueError("Incomplete benchmark output")
    if any(ns <= 0 or size < 0 for ns, size in timings.values()):
        raise ValueError("Invalid measurement")
    return timings, (pixels, bitmaps)


def summarize(rounds, path):
    with path.open("w", newline="") as f:
        writer = csv.writer(f)
        writer.writerow(["case", "base_us", "candidate_us", "change_pct", "paired_pct",
                         "faster_rounds", "base_B", "candidate_B"])
        for case in rounds[0][0]:
            a, b = [[row[i][case][0] for row in rounds] for i in (0, 1)]
            x, y = median(a), median(b)
            ratios = [v / u - 1 for u, v in zip(a, b)]
            sizes = [median(row[i][case][1] for row in rounds) for i in (0, 1)]
            writer.writerow([case, round(x / 1000, 4), round(y / 1000, 4),
                             round((y / x - 1) * 100, 2), round(median(ratios) * 100, 2),
                             sum(r < 0 for r in ratios), *sizes])
    print(path, flush=True)


def measure(device, builds, out, count):
    reference = None
    rounds = []
    for i in range(count + 1):
        samples = {}
        for label in (["base", "candidate"] if i % 2 else ["candidate", "base"]):
            path = out / f"{device}-{i}-{label}.log"
            log = launch(device, *builds[label], path)
            samples[label], checks = parse(log)
            if reference is None:
                reference = checks
            if checks != reference:
                raise ValueError(f"Pixel or bitmap mismatch in {path}")
        if samples["base"].keys() != samples["candidate"].keys():
            raise ValueError("Different workloads")
        if i:  # Exclude the warm-up launch of each APK.
            rounds.append((samples["base"], samples["candidate"]))
    summarize(rounds, out / f"{device}.csv")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("base")
    parser.add_argument("candidate")
    parser.add_argument("--device", choices=["apksim", "pixel7", "both"], default="apksim")
    parser.add_argument("--rounds", type=int, default=6)
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()
    if args.rounds < 1:
        parser.error("--rounds must be positive")
    devices = ["apksim", "pixel7"] if args.device == "both" else [args.device]
    if "pixel7" in devices:
        if adb("shell", "getprop", "ro.product.model") != "Pixel 7" or adb("shell", "am", "get-current-user") != "0":
            parser.error("Select a Pixel 7 with ANDROID_SERIAL and the primary user")
    out = args.out or ROOT / "build/benchmark" / time.strftime("%Y%m%d-%H%M%S")
    out = out.resolve()
    out.mkdir(parents=True)
    print(out, flush=True)
    builds = {}
    for label, ref in [("base", args.base), ("candidate", args.candidate)]:
        tree = command("git", "rev-parse", "--verify", "--end-of-options", ref + "^{tree}")
        package = f"{PACKAGE}.bench.{label}.r{tree[:12]}"
        folder = out / label
        folder.mkdir()
        (folder / "revision.txt").write_text(f"{ref} {tree}\n")
        build(tree, package, folder)
        builds[label] = package, folder / "bench.apk"

    with ExitStack() as cleanup:
        if "pixel7" in devices:
            for package, apk in builds.values():
                install(package, apk, cleanup)
        with ThreadPoolExecutor(max_workers=len(devices)) as pool:
            tasks = [pool.submit(measure, d, builds, out, args.rounds) for d in devices]
            for task in tasks:
                task.result()


if __name__ == "__main__":
    main()
