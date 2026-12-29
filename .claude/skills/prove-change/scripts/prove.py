#!/usr/bin/env python3
"""Build fixed versions of the bot and play them against each other, each on an emulator of its own.

  prove.py build old --without bb9854b      the code in this folder with that commit taken out
  prove.py build new                        the code in this folder, uncommitted changes included
  prove.py build before --at 1a2b3c4        the code of a commit
  prove.py play stretch_7_13_13 old new --trials 20 --seed 1000 -- maxframes=6000

What comes after -- goes to the bot: maxframes=, hearts=, shield, boom=, analysis.
"""
import argparse
import json
import os
import re
import shutil
import statistics
import subprocess
import sys
import tempfile
import threading
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
ZELDA = ROOT.parent
OUTPUT = ZELDA / "botoutput" / "zexperiment"
RESULTS = OUTPUT / "experiments.jsonl"
VERSIONS = ZELDA / "botoutput" / "versions"
EMULATORS = ZELDA / "botoutput" / "emulators"
EMULATOR_DIST = ZELDA / "Nintaco_src_2020-05-01" / "dist"
STATES = ZELDA / "Nintaco_bin_2020-05-01" / "states"
ROM = ZELDA / "zelda.nes"
SET_PORT = Path(__file__).with_name("SetPort.java")
JAVA_20 = Path.home() / "Library/Java/JavaVirtualMachines/corretto-20.0.2.1/Contents/Home/bin/java"
JAVA = str(JAVA_20) if JAVA_20.exists() else "java"
PORTS = [9998, 9997, 9996]
CLASSPATH_TASK = """
allprojects { afterEvaluate { tasks.register("printRunClasspath") {
    dependsOn("jar")
    doLast { println("CLASSPATH=" + project.sourceSets.main.runtimeClasspath.asPath) }
} } }
"""


def run(*command, cwd=ROOT, **options):
    return subprocess.run(command, cwd=cwd, check=True, capture_output=True, text=True, **options).stdout


def wait_until(condition, seconds):
    deadline = time.time() + seconds
    while time.time() < deadline:
        if condition():
            return True
        time.sleep(1)
    return False


def in_use(port):
    return subprocess.run(["lsof", "-nP", "-t", f"-iTCP:{port}"], capture_output=True).returncode == 0


def copy_code(target, at):
    if at:
        archive = subprocess.run(["git", "archive", at, "paths"], cwd=ROOT, check=True, capture_output=True).stdout
        subprocess.run(["tar", "-x", "-C", str(target)], input=archive, check=True)
        return
    for name in run("git", "ls-files", "-z", "-co", "--exclude-standard", "paths").split("\0"):
        if name and (ROOT / name).is_file():
            (target / name).parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(ROOT / name, target / name)


def build(options):
    if RESULTS.exists() and f'"label":"{options.name}"' in RESULTS.read_text().replace('": "', '":"'):
        sys.exit(f"{options.name} already has results, which would be mixed with the new ones. Use another name.")
    VERSIONS.mkdir(parents=True, exist_ok=True)
    version = VERSIONS / options.name
    with tempfile.TemporaryDirectory(dir=VERSIONS, prefix="build-") as folder:
        code = Path(folder)
        copy_code(code, options.at)
        for commit in options.without:
            patch = run("git", "show", "--format=", "--binary", commit, "--", "paths/src/main")
            undone = subprocess.run(["git", "apply", "-R", "-"], cwd=code, input=patch, text=True, capture_output=True)
            if undone.returncode:
                sys.exit(f"can't take {commit} out, later changes depend on it:\n{undone.stderr}")
        (code / "classpath.gradle").write_text(CLASSPATH_TASK)
        gradle = subprocess.run(["./gradlew", "-q", "-I", str(code / "classpath.gradle"), "printRunClasspath"],
                                cwd=code / "paths", capture_output=True, text=True)
        if gradle.returncode:
            sys.exit(f"{options.name} doesn't compile:\n{gradle.stderr[-3000:]}")
        classpath = next(line for line in gradle.stdout.splitlines() if line.startswith("CLASSPATH="))
        jar = next((code / "paths/build/libs").glob("paths-*.jar"))
        shutil.rmtree(version, ignore_errors=True)
        (version / "libs").mkdir(parents=True)
        shutil.copy2(jar, version / "libs/bot.jar")
        parts = [str(version / "libs/bot.jar")]
        for part in classpath.removeprefix("CLASSPATH=").split(os.pathsep):
            path = Path(part)
            if code in path.parents:
                if path.is_file():
                    shutil.copy2(path, version / "libs" / path.name)
                    parts.append(str(version / "libs" / path.name))
            else:
                parts.append(part)
    (version / "classpath").write_text(os.pathsep.join(parts))
    source = options.at or run("git", "rev-parse", "--short", "HEAD").strip()
    if not options.at and run("git", "status", "--porcelain", "--", "paths/src"):
        source += " plus uncommitted changes"
    if options.without:
        source += " without " + " ".join(options.without)
    (version / "source").write_text(source)
    print(f"{options.name}: {source}")


def start_emulator(port):
    folder = EMULATORS / str(port)
    dist = folder / "dist"
    work = folder / STATES.parent.name
    dist.mkdir(parents=True, exist_ok=True)
    work.mkdir(exist_ok=True)
    if not (work / "states").exists():
        (work / "states").symlink_to(STATES)
    shutil.copy2(ROM, folder / ROM.name)
    shutil.copy2(EMULATOR_DIST / "Nintaco.jar", dist)
    shutil.copytree(EMULATOR_DIST / "lib", dist / "lib", dirs_exist_ok=True)
    if not (dist / "nintaco.preferences").exists():
        shutil.copy2(EMULATOR_DIST / "nintaco.preferences", dist)
    own_temp = f"-Djava.io.tmpdir={folder}"
    run(JAVA, own_temp, "-cp", str(dist / "Nintaco.jar"), str(SET_PORT), str(port), cwd=work)
    log = (folder / "emulator.log").open("w")
    process = subprocess.Popen([JAVA, own_temp, "-jar", str(dist / "Nintaco.jar"), f"../{ROM.name}"],
                               cwd=work, stdout=log, stderr=log, start_new_session=True)
    if not wait_until(lambda: in_use(port), 60):
        process.terminate()
        raise RuntimeError(f"the emulator did not open port {port}, see {log.name}")
    time.sleep(5)
    return process


def results(run_id):
    if not RESULTS.exists():
        return []
    rows = [json.loads(line) for line in RESULTS.read_text().splitlines() if f'"{run_id}"' in line]
    return [row for row in rows if row.get("runId") == run_id]


def newest_steps(version, experiment, since):
    without_loadout = re.match(r"stretch(_\d+){3}|room|.*", experiment).group()
    files = [f for f in OUTPUT.glob(f"{version}_{without_loadout}_*.csv") if f.stat().st_mtime >= since]
    return max(files, key=lambda f: f.stat().st_mtime, default=None)


def stop(process):
    process.terminate()
    try:
        process.wait(15)
    except subprocess.TimeoutExpired:
        process.kill()
        process.wait()


def play_batch(version, port, options, trials, seed, run_id):
    label = f"{version}-check" if options.check else version
    log = (VERSIONS / version / f"{options.experiment}.log").open("w")
    bot = subprocess.Popen(
        [JAVA, "-Dcompose.application.configure.swing.globals=true", "-Dfile.encoding=UTF-8",
         "-cp", (VERSIONS / version / "classpath").read_text(), "MainBKt",
         options.experiment, "dev", "noui", f"port={port}", f"label={label}", f"run={run_id}",
         f"trials={trials}", f"seed={seed}", *options.bot_args],
        cwd=ROOT / "paths", stdout=log, stderr=log, start_new_session=True)
    started = time.time()
    shown = 0
    try:
        while True:
            time.sleep(2)
            rows = results(run_id)
            for row in rows[shown:]:
                print(f"{version:>12} {row['result']:9}{row['elapsedFrames']:7} frames, ended {row['end']}", flush=True)
            shown = len(rows)
            if shown >= trials:
                return shown, None
            if bot.poll() is not None:
                return shown, f"the bot stopped, see {log.name}"
            steps = newest_steps(label, options.experiment, started)
            if steps is None and time.time() - started > 120:
                return shown, f"nothing started within 2 minutes, see {log.name}"
            if steps and time.time() - max(steps.stat().st_mtime, started) > options.stall_minutes * 60:
                return shown, f"stuck, see {steps}"
    finally:
        stop(bot)
        log.close()


def play_version(version, port, options, summary):
    rows, stuck = [], 0
    emulator = None
    try:
        emulator = start_emulator(port)
        while len(rows) + stuck < options.trials:
            done = len(rows) + stuck
            run_id = f"{version}-{int(time.time() * 1000)}"
            finished, problem = play_batch(version, port, options, options.trials - done, options.seed + done, run_id)
            rows += results(run_id)[:finished]
            if problem:
                print(f"{version:>12} {problem}", flush=True)
                if not problem.startswith("stuck"):
                    break
                stuck += 1
    except (RuntimeError, OSError, subprocess.CalledProcessError) as error:
        print(f"{version:>12} {error}", flush=True)
    finally:
        if emulator:
            stop(emulator)
        summary[version] = rows, stuck


def print_summary(options, summary):
    print(f"\n{options.experiment}, seed {options.seed}, {' '.join(options.bot_args)}")
    print(f"{'version':>12} {'tries':>6} {'finished':>9} {'died':>5} {'timeout':>8} {'stuck':>6} {'median':>8} {'hearts lost':>12}")
    for version in options.versions:
        rows, stuck = summary[version]
        done = [row["elapsedFrames"] for row in rows if row["result"] == "complete"]
        count = lambda result: sum(row["result"] == result for row in rows)
        lost = [row["netHeartsLost"] for row in rows if row.get("netHeartsLost") is not None]
        print(f"{version:>12} {len(rows) + stuck:6} {len(done):9} {count('dead'):5} {count('timeout'):8} {stuck:6} "
              f"{statistics.median(done) if done else '-':>8} {round(statistics.mean(lost), 2) if lost else '-':>12}")
    for version in options.versions:
        print(f"{version}: {(VERSIONS / version / 'source').read_text()}")


def play(options):
    for version in options.versions:
        if not (VERSIONS / version / "classpath").exists():
            sys.exit(f"build {version} first")
    if len(options.versions) > len(PORTS):
        sys.exit(f"at most {len(PORTS)} versions at a time")
    ports = [port for port in PORTS if not in_use(port)]
    if len(ports) < len(options.versions):
        sys.exit("not enough free ports, another test is still running")
    awake = subprocess.Popen(["caffeinate", "-i"])
    summary = {}
    try:
        threads = [threading.Thread(target=play_version, args=(version, port, options, summary))
                   for version, port in zip(options.versions, ports)]
        for thread in threads:
            thread.start()
        for thread in threads:
            thread.join()
    finally:
        awake.terminate()
    print_summary(options, summary)


parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
commands = parser.add_subparsers(required=True)
build_command = commands.add_parser("build")
build_command.add_argument("name")
build_command.add_argument("--at", metavar="commit")
build_command.add_argument("--without", metavar="commit", action="append", default=[])
build_command.set_defaults(action=build)
play_command = commands.add_parser("play")
play_command.add_argument("experiment")
play_command.add_argument("versions", nargs="+")
play_command.add_argument("--trials", type=int, default=20)
play_command.add_argument("--seed", type=int, default=1000)
play_command.add_argument("--check", action="store_true", help="a first look: keep the results apart from the real ones")
play_command.add_argument("--stall-minutes", type=float, default=5)
play_command.set_defaults(action=play)
own, bot_args = sys.argv[1:], []
if "--" in own:
    split = own.index("--")
    own, bot_args = own[:split], own[split + 1:]
arguments = parser.parse_args(own)
arguments.bot_args = bot_args
arguments.action(arguments)
