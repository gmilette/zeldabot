#!/usr/bin/env python3
import argparse
import csv
import json
import subprocess
import sys
import time
from pathlib import Path

ZELDA = Path("/Users/gregm/dev/zelda")
OUTPUT = ZELDA / "botoutput" / "zexperiment"
RESULTS = OUTPUT / "experiments.jsonl"
EMULATOR_DIR = ZELDA / "Nintaco_bin_2020-05-01"
EMULATOR_JAR = ZELDA / "Nintaco_src_2020-05-01" / "dist" / "Nintaco.jar"
ROM = ZELDA / "zelda.nes"
JAVA_20 = Path.home() / "Library/Java/JavaVirtualMachines/corretto-20.0.2.1/Contents/Home/bin/java"
RANK = Path(__file__).with_name("rank_rooms.py")
PORT = 9999
POLL_SECONDS = 5
RESULT_GRACE_SECONDS = 15
MAY_NOT_RECORD_A_RESULT = {"level3plan", "level9plan"}

parser = argparse.ArgumentParser(description="Run ZeldaBot level plans one after another and record the results")
parser.add_argument("levels", nargs="*", type=int, metavar="level",
                    help="levels to run, default 3 4 5 9 1 2 6 7 8")
parser.add_argument("--trials", type=int, default=3)
parser.add_argument("--label", help="start of the label, default base-<commit>; -L<level> is added")
parser.add_argument("--checkout", type=Path, default=ZELDA / "zeldabot")
parser.add_argument("--stall-minutes", type=float, default=5, help="stop a trial with no new step for this long")
parser.add_argument("--trial-minutes", type=float, default=20, help="stop a trial that takes longer than this")
parser.add_argument("--dry-run", action="store_true")
args = parser.parse_args()
levels = args.levels or [3, 4, 5, 9, 1, 2, 6, 7, 8]
if not all(1 <= level <= 9 for level in levels):
    parser.error("levels must be 1 to 9")


def git(*command):
    return subprocess.run(["git", "-C", str(args.checkout), *command],
                          capture_output=True, text=True, check=True).stdout.strip()


def pids_on_port(state):
    result = subprocess.run(["lsof", "-nP", "-t", f"-iTCP:{PORT}", f"-sTCP:{state}"],
                            capture_output=True, text=True)
    return {int(pid) for pid in result.stdout.split()}


def bot_pids():
    return pids_on_port("ESTABLISHED") - pids_on_port("LISTEN")


def label_for(experiment):
    return f"{label}-L{experiment[5]}"


def results_for(experiment):
    if not RESULTS.exists():
        return []
    rows = [json.loads(line) for line in RESULTS.read_text().splitlines() if line.strip()]
    return [r for r in rows if r["label"] == label_for(experiment) and r["experiment"] == experiment]


def newest_steps(experiment):
    files = OUTPUT.glob(f"{label_for(experiment)}_{experiment}_*.csv")
    return max(((f.stat().st_mtime, f.name, f.stat().st_size) for f in files), default=None)


def frames_to_finish(path, level):
    with path.open() as handle:
        rows = [row for row in csv.DictReader(handle) if row.get("frame")]
    inside = False
    for row in rows:
        if row["level"] == level and row["action"] != "EndAction":
            inside = True
        elif inside:
            return int(row["frame"]) - int(rows[0]["frame"])
    return None


def finished_early(experiment):
    if experiment not in MAY_NOT_RECORD_A_RESULT:
        return []
    recorded = {row["file"] for row in results_for(experiment)}
    times = [frames_to_finish(path, experiment[5])
             for path in sorted(OUTPUT.glob(f"{label_for(experiment)}_{experiment}_*.csv"))
             if path.stem not in recorded]
    return [frames for frames in times if frames is not None]


def wait_until(condition, seconds):
    deadline = time.time() + seconds
    while time.time() < deadline:
        if condition():
            return True
        time.sleep(1)
    return False


def start_emulator():
    java = str(JAVA_20) if JAVA_20.exists() else "java"
    print("starting the emulator")
    process = subprocess.Popen([java, "-jar", str(EMULATOR_JAR), str(ROM)], cwd=EMULATOR_DIR,
                               stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, start_new_session=True)
    if not wait_until(lambda: pids_on_port("LISTEN"), 60):
        process.terminate()
        sys.exit("the emulator did not open port 9999 within 60 seconds")
    time.sleep(5)
    return process


def stop_bot(gradle, ours):
    for pid in bot_pids() & ours:
        subprocess.run(["kill", str(pid)])
    if not wait_until(lambda: not bot_pids() & ours, 15):
        for pid in bot_pids() & ours:
            subprocess.run(["kill", "-9", str(pid)])
        wait_until(lambda: not bot_pids() & ours, 10)
    try:
        gradle.wait(30)
    except subprocess.TimeoutExpired:
        gradle.terminate()
        gradle.wait()


def run_batch(experiment, trials, log):
    if bot_pids():
        raise RuntimeError("another bot connected to the emulator, stopping so its run is not disturbed")
    already = len(results_for(experiment))
    already_early = len(finished_early(experiment))
    command = ["./gradlew", "run", f"--args={experiment} dev label={label_for(experiment)} trials={trials}"]
    gradle = subprocess.Popen(command, cwd=args.checkout / "paths", stdout=log, stderr=log, start_new_session=True)
    ours = set()
    try:
        if not wait_until(lambda: bot_pids() or gradle.poll() is not None, 300) or gradle.poll() is not None:
            raise RuntimeError(f"the bot did not start, see {log.name}")
        ours = bot_pids()
        progress = newest_steps(experiment)
        progress_at = trial_at = time.time()
        finished = 0
        early_at = None
        while True:
            time.sleep(POLL_SECONDS)
            rows = results_for(experiment)[already:]
            for row in rows[finished:]:
                print(f"  {row['result']:9} {row['elapsedFrames']:6} frames, ended {row['end']}", flush=True)
                trial_at = time.time()
            finished = len(rows)
            early = finished_early(experiment)
            if len(early) <= already_early:
                early_at = None
            elif early_at is None:
                early_at = time.time()
            elif time.time() - early_at > RESULT_GRACE_SECONDS:
                print(f"  finished  {early[-1]:6} frames", flush=True)
                return finished + 1, None
            if finished >= trials:
                return finished, None
            if gradle.poll() is not None or not bot_pids() & ours:
                return finished, "bot exited"
            steps = newest_steps(experiment)
            if steps != progress:
                progress, progress_at = steps, time.time()
            if time.time() - progress_at > args.stall_minutes * 60:
                return finished, "stalled"
            if time.time() - trial_at > args.trial_minutes * 60:
                return finished, "too long"
    finally:
        stop_bot(gradle, ours)


label = args.label or "base-" + git("rev-parse", "--short=8", "HEAD")
if not args.label and git("status", "--porcelain", "--untracked-files=no"):
    label += "-dirty"
if any(c.isspace() for c in label):
    sys.exit("the label can't contain spaces")

print(f"levels {' '.join(map(str, levels))}, {args.trials} trials each, labels {label}-L<level>, code from {args.checkout}")
if bot_pids():
    sys.exit("a bot is already connected to the emulator. Stop it first, then run this again.")
if args.dry_run:
    sys.exit()

emulator = None if pids_on_port("LISTEN") else start_emulator()
caffeinate = subprocess.Popen(["caffeinate", "-i"])
log_path = OUTPUT / f"run_levels_{int(time.time())}.log"
failures = []
try:
    with log_path.open("w") as log:
        for level in levels:
            experiment = f"level{level}plan"
            remaining = args.trials - len(results_for(experiment)) - len(finished_early(experiment))
            print(f"\n{experiment}: {max(remaining, 0)} trials to run", flush=True)
            while remaining > 0:
                finished, problem = run_batch(experiment, remaining, log)
                remaining -= finished
                if problem:
                    steps = newest_steps(experiment)
                    where = steps[1] if steps else "no steps recorded"
                    print(f"  {problem}: {where}", flush=True)
                    failures.append(f"{experiment} {problem}: {where}")
                    remaining -= 1
except KeyboardInterrupt:
    print("\nstopped")
except RuntimeError as error:
    print(f"\n{error}")
finally:
    caffeinate.terminate()
    if emulator:
        emulator.terminate()

print(f"\nbot output: {log_path}")
if failures:
    print("trials with no result:\n  " + "\n  ".join(failures))
subprocess.run([sys.executable, str(RANK), *[f"{label}-L{level}_level{level}plan" for level in levels], "--top", "5"])
