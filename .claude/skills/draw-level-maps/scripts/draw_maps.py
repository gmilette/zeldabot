#!/usr/bin/env python3
"""Draw a map of each dungeon level as a PNG: room coordinates, doors, items, bosses, stairs and Link's route.

Rooms come from the game's ROM, the route from a recorded whole game.
usage: draw_maps.py [levels...] [--game LABEL] [--no-route] [--out DIR]
"""
import argparse
import csv
import json
import os
import shutil
import subprocess
import sys
import tempfile
import textwrap
from collections import defaultdict
from html import escape
from pathlib import Path

ZELDA = Path(__file__).resolve().parents[5]
CHROMES = ["/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
           "/Applications/Chromium.app/Contents/MacOS/Chromium",
           "/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge"]

NO_ITEM = 0x03
KEY = 0x19
ITEMS = {0x00: "Bombs", 0x01: "Wooden sword", 0x02: "White sword", 0x04: "Bait", 0x05: "Recorder",
         0x06: "Blue candle", 0x07: "Red candle", 0x08: "Arrow", 0x09: "Silver arrow", 0x0A: "Bow",
         0x0B: "Magic key", 0x0C: "Raft", 0x0D: "Ladder", 0x0E: "Triforce of Power", 0x0F: "5 rupees",
         0x10: "Magic rod", 0x11: "Book", 0x12: "Blue ring", 0x13: "Red ring", 0x14: "Bracelet",
         0x15: "Letter", 0x16: "Compass", 0x17: "Map", 0x18: "Rupee", KEY: "Key", 0x1A: "Heart container",
         0x1B: "Triforce", 0x1C: "Magic shield", 0x1D: "Boomerang", 0x1E: "Magic boomerang",
         0x1F: "Blue potion", 0x20: "Red potion", 0x22: "Heart", 0x23: "Fairy"}
MONSTERS = {0x31: "3 Dodongos", 0x32: "Dodongo", 0x33: "Gohma", 0x34: "Gohma", 0x36: "Hungry Goriya",
            0x37: "Zelda", 0x38: "Digdogger", 0x39: "Digdogger", 0x3A: "Lanmola", 0x3B: "Lanmola",
            0x3C: "Manhandla", 0x3D: "Aquamentus", 0x3E: "Ganon", 0x41: "Moldorm", 0x42: "Gleeok",
            0x43: "Gleeok", 0x44: "Gleeok", 0x45: "Gleeok", 0x47: "Patra", 0x48: "Patra",
            **{m: "Old man" for m in range(0x4B, 0x53)}}
CELLAR_LAYOUTS = (0x3E, 0x3F)
OPEN, WALL, HIDDEN, BOMB, LOCKED, SHUTTER = "open", "wall", "hidden", "bomb", "locked", "shutter"
DOORS = [OPEN, WALL, HIDDEN, HIDDEN, BOMB, LOCKED, LOCKED, SHUTTER]


class Level:
    def __init__(self, rom, number):
        base = 0x18710 if number < 7 else 0x18A10
        self.number = number
        self.attrs = [rom[base + i * 0x80:base + (i + 1) * 0x80] for i in range(6)]
        info = rom[0x19310 + number * 0xFC:0x19310 + (number + 1) * 0xFC]
        self.start = info[0x2F]
        self.items_below, self.tunnels = {}, {}
        # found by layout, because level 3's own cellar list is empty; levels in a block never share a room
        for cellar in (c for c in range(0x80) if self.attrs[3][c] & 0x3F in CELLAR_LAYOUTS):
            left, right = self.attrs[0][cellar] & 0x7F, self.attrs[1][cellar] & 0x7F
            if left == right:
                self.items_below[left] = ITEMS.get(self.attrs[4][cellar] & 0x1F, "?")
            else:
                self.tunnels[left], self.tunnels[right] = right, left
        self.rooms = self._reachable()

    def doors(self, room):
        a, b = self.attrs[0][room], self.attrs[1][room]
        return {-16: DOORS[a >> 5], 16: DOORS[(a >> 2) & 7], -1: DOORS[b >> 5], 1: DOORS[(b >> 2) & 7]}

    def _reachable(self):
        todo, seen = [self.start], set()
        while todo:
            room = todo.pop()
            if room in seen:
                continue
            seen.add(room)
            for step, door in self.doors(room).items():
                target = room + step
                if door != WALL and 0 <= target < 0x80 and abs(target % 16 - room % 16) <= 1:
                    todo.append(target)
            if room in self.tunnels:
                todo.append(self.tunnels[room])
        return sorted(seen)

    def item(self, room):
        item = self.attrs[4][room] & 0x1F
        return None if item == NO_ITEM else item

    def after_fight(self, room):
        return self.attrs[5][room] & 7 == 7

    def labels(self, room):
        out = []
        monster = (self.attrs[2][room] & 0x3F) + (0x40 if self.attrs[3][room] & 0x80 else 0)
        if room == self.start:
            out.append("Start")
        if monster in MONSTERS:
            out.append(MONSTERS[monster])
        if self.item(room) is not None:
            name = ITEMS.get(self.item(room), hex(self.item(room)))
            out.append(name + (", kill all" if self.after_fight(room) else ""))
        if room in self.items_below:
            out.append(self.items_below[room] + " below")
        if room in self.tunnels:
            out.append(f"Stairs to {self.tunnels[room]}")
        return out


def find_game(folder, label):
    games = [json.loads(line) for line in open(folder / "experiments.jsonl")]
    games = [g for g in games if g.get("experiment") == "all" and g.get("result") == "complete"
             and (folder / f"{g['file']}.csv").exists() and (label is None or g.get("label") == label)]
    return games[-1] if games else None


def read_visits(steps_file):
    """The rooms of each visit to each level, in the order Link walked them."""
    visits, last_level = defaultdict(list), None
    for row in csv.DictReader(open(steps_file)):
        if not (row["level"].isdigit() and row["mapLoc"].isdigit()):
            continue
        level, room = int(row["level"]), int(row["mapLoc"])
        if level != last_level:
            visits[level].append([])
        last_level = level
        if not visits[level][-1] or visits[level][-1][-1] != room:
            visits[level][-1].append(room)
    return visits


def clean_visit(level, visit):
    """The first row can still hold the overworld room, and can hide the entrance room."""
    rooms = visit if visit[0] == level.start else [level.start] + visit[1:]
    rooms = [r for r in rooms if r in level.rooms]
    return [r for i, r in enumerate(rooms) if i == 0 or rooms[i - 1] != r]


RW, RH, GAP, DOOR_X, DOOR_Y = 190, 128, 10, 142, 96
MARGIN, HEAD, LANE = 36, 150, 13
GROUND, ROOM, KEY_ROOM, EDGE, INK, SOFT, GOLD = "#04060f", "#1c3a9e", "#3d6bff", "#7f9fff", "#ffffff", "#aebbe6", "#ffd23f"
ROUTES = [("#ffffff", "white"), ("#ff8f6b", "orange"), ("#7dffb0", "green")]


def text(x, y, size, words, color=INK, weight=400, halo=None):
    outline = f' stroke="{halo}" stroke-width="5" stroke-linejoin="round" paint-order="stroke"' if halo else ""
    return f'<text x="{x}" y="{y}" font-size="{size}" font-weight="{weight}" fill="{color}"{outline}>{escape(words)}</text>'


def door_mark(kind, x, y, sideways):
    if kind == WALL:
        return ""
    block = lambda color: f'<rect x="-22" y="-6" width="44" height="12" fill="{color}"/>'
    zigzag = '<path d="M-22 4L-14 -5L-6 4L2 -5L10 4L20 -5" fill="none" stroke="{}" stroke-width="{}"/>'
    mark = {OPEN: block(GROUND),
            LOCKED: block(GOLD) + f'<circle r="3.5" fill="{GROUND}"/>',
            SHUTTER: block(GROUND) + "".join(f'<rect x="{i}" y="-6" width="5" height="12" fill="#fff"/>' for i in (-18, -7, 4, 15)),
            BOMB: zigzag.format(GROUND, 6) + zigzag.format("#fff", 1.8),
            HIDDEN: "".join(f'<circle cx="{i}" r="3" fill="#fff" stroke="{GROUND}" stroke-width="2"/>' for i in (-14, 0, 14))}[kind]
    return f'<g transform="translate({x} {y}){" rotate(90)" if sideways else ""}">{mark}</g>'


def draw(level, visits, source):
    columns, rows = [r % 16 for r in level.rooms], [r // 16 for r in level.rooms]
    col0, row0 = min(columns), min(rows)
    wide = (max(columns) - col0 + 1) * (RW + GAP) - GAP
    width = max(wide, 760) + 2 * MARGIN
    left = MARGIN + (width - 2 * MARGIN - wide) // 2
    corner = lambda r: (left + (r % 16 - col0) * (RW + GAP), HEAD + (r // 16 - row0) * (RH + GAP))
    bottom = HEAD + (max(rows) - row0 + 1) * (RH + GAP)
    warnings = []

    boxes, marks, lines, names = [], [], [], []
    for room in level.rooms:
        x, y = corner(room)
        fill = KEY_ROOM if level.item(room) == KEY else ROOM
        boxes.append(f'<rect x="{x + 3}" y="{y + 3}" width="{RW - 6}" height="{RH - 6}" fill="{fill}" stroke="{EDGE}" stroke-width="4"/>')
        doors = level.doors(room)
        marks += [door_mark(doors[-16], x + DOOR_X, y + 3, False), door_mark(doors[16], x + DOOR_X, y + RH - 3, False),
                  door_mark(doors[-1], x + 3, y + DOOR_Y, True), door_mark(doors[1], x + RW - 3, y + DOOR_Y, True)]
        names.append(text(x + 13, y + 31, 25, f"{level.number}:{room}", weight=700, halo=fill))
        names += [text(x + 13, y + 52 + i * 19, min(16.5, 350 / len(words)), words, halo=fill) for i, words in enumerate(level.labels(room))]

    for i, visit in enumerate(visits):
        color, shift = ROUTES[i % len(ROUTES)][0], i * LANE - LANE / 2
        spot = lambda r: (corner(r)[0] + DOOR_X + shift, corner(r)[1] + DOOR_Y + shift)
        for a, b in zip(visit, visit[1:]):
            (ax, ay), (bx, by) = spot(a), spot(b)
            if level.tunnels.get(a) == b:
                lines += [f'<rect x="{px - 9}" y="{py - 9}" width="18" height="18" fill="{color}"/>' for px, py in ((ax, ay), (bx, by))]
            elif b - a in (1, -1, 16, -16):
                lines.append(f'<path d="M{ax} {ay}L{bx} {by}" stroke="{color}" stroke-width="5" stroke-linecap="round"/>')
            else:
                warnings.append(f"level {level.number}: no door or stairs from {a} to {b} in visit {i + 1}")
                lines.append(f'<path d="M{ax} {ay}L{bx} {by}" stroke="{color}" stroke-width="3" stroke-dasharray="4 9"/>')
        for r in {visit[0], visit[-1]}:
            lines.append(f'<circle cx="{spot(r)[0]}" cy="{spot(r)[1]}" r="8" fill="{color}"/>')

    head = [text(MARGIN, 66, 46, f"Level {level.number}", weight=700),
            text(MARGIN + 200, 64, 18, "One room up is 16 less, one room right is 1 more. Bright rooms hold a key.", SOFT)]
    x = MARGIN + 28
    used = {door for room in level.rooms for door in level.doors(room).values()}
    for kind, words, step in ((OPEN, "Open", 126), (LOCKED, "Needs a key", 184), (SHUTTER, "Shutter", 146), (BOMB, "Needs a bomb", 198),
                              (HIDDEN, "Walk through wall", 0)):
        if kind not in used:
            continue
        head.append(f'<path d="M{x - 28} 108h56" stroke="{EDGE}" stroke-width="6"/>' + door_mark(kind, x, 108, False) + text(x + 36, 114, 18, words))
        x += step

    foot, y = [], bottom + 42
    for i, visit in enumerate(visits):
        color, name = ROUTES[i % len(ROUTES)]
        foot.append(text(MARGIN, y, 21, f"Visit {i + 1}, {name} line", color, 700))
        y += 26
        for line in textwrap.wrap(" → ".join(map(str, visit)), (width - 2 * MARGIN) // 9, break_on_hyphens=False):
            foot.append(text(MARGIN, y, 17, line))
            y += 24
        y += 16
    foot.append(text(MARGIN, y, 14, source, SOFT))
    height = y + 28

    body = "".join([f'<rect width="{width}" height="{height}" fill="{GROUND}"/>'] + head + boxes + marks + lines + names + foot)
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {width} {height}" width="{width}" height="{height}" '
           f'font-family="Helvetica Neue, Helvetica, Arial, sans-serif">{body}</svg>')
    return svg, width, height, warnings


def save_png(browser, svg, width, height, target):
    tmp = Path(tempfile.mkdtemp())
    try:
        page, picture = tmp / "map.html", tmp / "map.png"
        page.write_text(f'<!DOCTYPE html><meta charset="utf-8"><style>body{{margin:0;background:{GROUND}}}svg{{display:block}}</style>{svg}')
        subprocess.run([browser, "--headless=new", "--disable-gpu", "--hide-scrollbars", f"--user-data-dir={tmp}/profile",
                        "--force-device-scale-factor=1.5", f"--window-size={width},{height}", f"--screenshot={picture}",
                        page.as_uri()], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=60, check=True)
        target.write_bytes(picture.read_bytes())
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def main():
    args = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    args.add_argument("levels", nargs="*", type=int, help="1 to 9, default all")
    args.add_argument("--game", help="label of the recorded whole game to take the route from, default the last finished one")
    args.add_argument("--no-route", action="store_true")
    args.add_argument("--out", type=Path, default=ZELDA / "botoutput/plan")
    args = args.parse_args()
    if any(not 1 <= n <= 9 for n in args.levels):
        sys.exit("levels go from 1 to 9")

    browser = next((c for c in CHROMES if os.access(c, os.X_OK)), None)
    if not browser:
        sys.exit("needs Google Chrome, Chromium or Edge to make the pictures")
    rom = (ZELDA / "zelda.nes").read_bytes()
    visits, source = {}, "Rooms from the game's own data."
    if not args.no_route:
        folder = ZELDA / "botoutput/zexperiment"
        game = find_game(folder, args.game)
        if not game:
            sys.exit(f"no finished whole game found{f' with label {args.game}' if args.game else ''}; use --no-route to draw without one")
        visits = read_visits(folder / f"{game['file']}.csv")
        source += f" Route from the whole game {game.get('label') or game['file']}, {game['date'][:10].replace('_', '-')}."

    args.out.mkdir(parents=True, exist_ok=True)
    for number in args.levels or range(1, 10):
        level = Level(rom, number)
        routes = [route for route in (clean_visit(level, v) for v in visits.get(number, [])) if len(route) > 1]
        svg, width, height, warnings = draw(level, routes, source)
        target = args.out / f"level{number}.png"
        save_png(browser, svg, width, height, target)
        print(f"{target}  {len(level.rooms)} rooms, {len(routes)} visits")
        for warning in warnings:
            print("  check:", warning)
    print(source)


if __name__ == "__main__":
    main()
