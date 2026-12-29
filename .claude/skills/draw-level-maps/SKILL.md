---
name: draw-level-maps
description: Draw maps of the dungeon levels as PNG pictures, with the room coordinates, doors, items, bosses, stairs and Link's route. Use when the user says "/draw-level-maps", "draw the map of level 3", "regenerate the maps", "make the level maps again", or wants to see where a dungeon room is. Dungeons only, not the overworld.
---

# Draw the level maps

Which levels: $ARGUMENTS (empty means all nine)

```
python3 .claude/skills/draw-level-maps/scripts/draw_maps.py            # all levels
python3 .claude/skills/draw-level-maps/scripts/draw_maps.py 2 9        # only these
```

It overwrites `level1.png` … `level9.png` in `/Users/gregm/dev/zelda/botoutput/plan`. All nine take under 10 seconds. It needs no emulator and doesn't touch a running bot.

| option | use |
|---|---|
| `--game LABEL` | take the route from that recorded whole game, for example `wood1-1e382d7`; without it, from the last finished one |
| `--no-route` | only the rooms |
| `--out DIR` | write somewhere else, for example to compare two routes |

- The rooms, doors and items are read from `zelda.nes`, so they never change. Only the route does: it is what Link walked in the recorded game, not what the plan files say now. After a plan change, the new route shows up once a whole game with it has finished.
- `check: no door or stairs from A to B` means the recording skips a room or Link was moved, for example by a hand in level 7. The jump is a dotted line. Tell the user, and don't draw over it.
- Look at the pictures of the levels the user asked about before you answer. Then give their full paths and say which game the route comes from.
