#!/usr/bin/env python3
import json
import os
import sys
from datetime import datetime
from pathlib import Path

if len(sys.argv) != 2:
    sys.exit("usage: tokens_used.py <start, e.g. 2026-12-23T17:43:18Z>")
start = datetime.fromisoformat(sys.argv[1].replace("Z", "+00:00"))
session = os.environ.get("CLAUDE_CODE_SESSION_ID")
if not session:
    sys.exit("CLAUDE_CODE_SESSION_ID is not set, token use unknown")
projects = Path.home() / ".claude" / "projects"
files = list(projects.glob(f"*/{session}.jsonl")) + list(projects.glob(f"*/{session}/**/*.jsonl"))
if not files:
    sys.exit("no transcript found, token use unknown")

usage = {}
for path in files:
    for line in path.read_text().splitlines():
        try:
            entry = json.loads(line)
        except json.JSONDecodeError:
            continue
        if entry.get("type") != "assistant" or "usage" not in entry.get("message", {}):
            continue
        if datetime.fromisoformat(entry["timestamp"].replace("Z", "+00:00")) >= start:
            usage[entry["message"]["id"]] = entry["message"]["usage"]

total = lambda key: sum(u.get(key) or 0 for u in usage.values())
fresh = total("input_tokens") + total("cache_creation_input_tokens")
print(f"output {total('output_tokens'):,} | new input {fresh:,} | cached input {total('cache_read_input_tokens'):,} | requests {len(usage)}")
