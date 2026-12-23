#!/usr/bin/env python3
import argparse
import collections
import csv
import json
import re
import statistics
import time
from pathlib import Path

ROOT = Path("/Users/gregm/dev/zelda/botoutput/zexperiment")
IN_PROGRESS_SECONDS = 600

parser = argparse.ArgumentParser(description="Rank rooms by frames lost per run, from ZeldaBot step CSVs")
parser.add_argument("experiments", nargs="+", help="e.g. all level6plan level7plan, or <label>_level7plan")
parser.add_argument("--last", type=int, default=10, help="newest runs to use per experiment")
parser.add_argument("--days", type=float, default=14, help="ignore runs older than this")
parser.add_argument("--top", type=int, default=12)
args = parser.parse_args()

summaries = {}
for line in (ROOT / "experiments.jsonl").read_text().splitlines():
    if line.strip():
        row = json.loads(line)
        summaries[row["file"]] = row



def frames_until_level_left(rows, level):
    inside = [i for i, row in enumerate(rows) if row["level"] == level and row["action"] != "EndAction"]
    ending = next((i for i, row in enumerate(rows) if row["action"] == "EndAction"), None)
    end = ending if ending is not None else inside[-1] + 1 if inside else len(rows)
    if end >= len(rows):
        return None
    return int(rows[end]["frame"]) - int(rows[0]["frame"])


now = time.time()
for experiment in args.experiments:
    pattern = re.compile(re.escape(experiment) + r"_(\d{13})$")
    files = [(int(m[1]), f) for f in ROOT.glob("*.csv") if (m := pattern.match(f.stem))]
    files = sorted(x for x in files if now - x[0] / 1000 < args.days * 86400)[-args.last:]

    spent = collections.defaultdict(list)
    actions = collections.defaultdict(collections.Counter)
    hits = collections.Counter()
    failed_frames = collections.Counter()
    failures = collections.defaultdict(collections.Counter)
    results = collections.Counter()
    complete_frames = []
    level = re.search(r"level(\d)plan$", experiment)
    level_frames = []
    runs = 0

    for _, path in files:
        with path.open() as handle:
            rows = list(csv.DictReader(handle))
        if len(rows) < 2 or "frame" not in rows[0]:
            continue
        summary = summaries.get(path.stem)
        level_done = level and frames_until_level_left(rows, level[1]) is not None
        if summary is None and not level_done and now - path.stat().st_mtime < IN_PROGRESS_SECONDS:
            print(f"skipped, probably still running: {path.name}")
            continue
        runs += 1
        result = summary["result"] if summary else "level finished" if level_done else "abandoned"
        results[result] += 1
        if level and result != "dead":
            frames = frames_until_level_left(rows, level[1])
            if frames is not None:
                level_frames.append(frames)

        per_room = collections.Counter()
        elapsed = 0
        for before, after in zip(rows, rows[1:]):
            frames = int(after["frame"]) - int(before["frame"])
            if frames < 0:
                continue
            room = f'{before["level"]}_{before["mapLoc"]}'
            per_room[room] += frames
            elapsed += frames
            hits[room] += int(after["damagedEvents"])
            actions[room][re.sub(r"[\d(),.]+", "#", after["action"])[:44]] += frames
        for room, frames in per_room.items():
            spent[room].append(frames)
        if result == "level finished":
            continue
        if result == "complete":
            complete_frames.append(summary["elapsedFrames"])
        else:
            end = f'{rows[-1]["level"]}_{rows[-1]["mapLoc"]}'
            failures[end][result] += 1
            if result != "abandoned":
                failed_frames[end] += elapsed

    print(f"\n=== {experiment}: {runs} runs {dict(results)}")
    if not runs:
        continue
    if complete_frames:
        print(f"complete runs: median {statistics.median(complete_frames):.0f} frames")
    if level_frames:
        print(f"inside level {level[1]}: median {statistics.median(level_frames):.0f} frames, "
              f"range {min(level_frames)} to {max(level_frames)}, {len(level_frames)} runs that left the level")
    ranked = []
    for room in set(spent) | set(failures):
        values = sorted(spent[room]) or [0]
        fast = values[len(values) // 4]
        slow_loss = sum(v - fast for v in values if v > fast) / runs
        fail_loss = failed_frames[room] / runs
        ranked.append((slow_loss + fail_loss, slow_loss, fail_loss, room, values, fast))
    ranked.sort(reverse=True)
    print(f'{"room":8}{"lost/run":>9}{"slow":>7}{"fail":>8}{"visits":>7}{"fast":>7}{"median":>8}{"max":>7}{"hits/run":>9}  failures / costliest action')
    for lost, slow, fail, room, values, fast in ranked[:args.top]:
        ended = " ".join(f"{k}x{v}" for k, v in failures[room].items())
        action = actions[room].most_common(1)[0][0] if actions[room] else ""
        print(f"{room:8}{lost:9.0f}{slow:7.0f}{fail:8.0f}{len(values):7}{fast:7}{statistics.median(values):8.0f}{values[-1]:7}{hits[room] / runs:9.1f}  {ended + ' | ' if ended else ''}{action}")
