---
name: prove-change
description: Prove in the emulator that a ZeldaBot change does what it should, by playing the bot with and without it and comparing. Use when the user says "/prove-change", "prove this works", "test this in the game", "does this commit help", or when another skill needs a game test. It answers proven, not proven or test invalid, and changes no bot code.
---

# Prove a change in the game

The change: $ARGUMENTS

That can be a commit, uncommitted work, or a description. If it is empty, take the uncommitted changes in `paths/src/main`, else the last commit that touches it. Say which one you took.

Run everything from the checkout that holds the change. Don't edit bot code, commit, or write to memory. If the change is broken, report that; fixing it is a separate request.

## 1. Say what is claimed

Read the diff. Write one sentence: what Link does now, what he should do instead, and where. Then pick the kind of claim, because it decides what counts as proof:

| claim | proven when |
|---|---|
| fixes a failure | the old version fails repeatedly, the new one never does over at least as many tries, and the logs show the change is the reason |
| faster | the elapsed frames are lower with p < 0.01 in `analyzeAb`, and failures (deaths, timeouts, stuck tries) are not clearly more frequent; if there were more at all, say so |
| changes nothing (cleanup) | nothing fails that did not fail before, and frames and hits show no difference; say how big a difference the test could have missed |

Write down the test and what will decide it **before** the first result. Don't change it afterwards.

## 2. Pick the smallest test that can show it

Look in `testing-in-the-game.md` first. It lists where each mechanic can be tested and what is normal there.

| change affects | experiment | tries per version |
|---|---|---|
| fighting in one room | `room_<level>_<room>`; it only runs `KillAll` | 30 |
| anything else the plan does in a few rooms: bosses, items, walls, cellars, walking | `stretch_<level>_<from>_<to>`, the real plan from entering the first room to leaving the last. Overworld is level 0 | 20 |
| shared combat, prediction or routing | 2 or 3 of the above with different enemies, plus one level | 20 |
| a whole level | `level<n>plan` | 10 |
| something every step goes through, such as `StayInCurrentMapCell`, `MoveTo` or `PlanRunner` | the test above that fits, plus one `all` game | 1 for `all` |

If the failure is rare, find a room where it happens often, or start from a save where it is about to happen. Playing whole games until it shows up takes hours. If no experiment can force it, say so instead of testing something else.

## 3. Build both versions

`P=.claude/skills/prove-change/scripts/prove.py`

```
python3 $P build hands-old --without bb9854b     this code with that commit taken out
python3 $P build hands-new                       this code, uncommitted changes included
python3 $P build hands-old --at 1a2b3c4          the code of a commit
```

- Prefer `--without`, so that the change is the only difference. For uncommitted work, the old version is `--at HEAD`.
- `--at` only works for commits that already have `stretch_` and `port=`.
- Use a new name for every build. Results are stored by name, and the script refuses one that has results.
- The builds are fixed copies, so you can go on editing and compiling while they play.

## 4. Check the test before trusting it

Play 2 or 3 tries of both versions first:

```
python3 $P play stretch_7_13_13 hands-old hands-new --check --trials 2 --seed 100 -- maxframes=6000
```

`--check` stores them under other names, so that `analyzeAb` doesn't count them with the real tries.

Then check all of this:

- **The steps are the right ones.** They are printed at the start of `botoutput/versions/<name>/<experiment>.log`, with what Link carries. A room can be visited more than once in the plan.
- **The situation really happens.** The step file in `botoutput/zexperiment/` shows the rooms, actions and frames. With `analysis` after `--`, `botoutput/timing/` gets the decision logs.
- **The old version shows the problem.** If it doesn't, the test can't prove a fix. Find another room or save.
- **Link carries what he has there in a real game.** Set it with `hearts=`, `shield`, `boom=` and the sword and ring at the end of the name (`stretch_9_98_97_m_b`).

If a check fails, fix the test, not the claim. Tries from a wrong test don't count.

## 5. Play it

```
python3 $P play stretch_7_13_13 hands-old hands-new --trials 20 --seed 1000 -- maxframes=6000
```

- Start it in the background. Each version gets its own emulator on port 9998, 9997 or 9996. Port 9999 belongs to the user and is never touched.
- At most 3 emulators at a time, counting other tests.
- `maxframes` should be about 4 times the normal length. A try with no new step for 5 minutes counts as stuck and the next one starts.
- Use other seeds than in the check.

Then compare, once per experiment:

```
cd paths && ./gradlew analyzeAb -Pargs="hands-old hands-new experiment=stretch_7_13_13"
```

`analyzeAb` doesn't know about stuck tries; add them to the failures from the script's table. Its number of tries has to match that table. Don't add tries until the result looks good. One repeat with new seeds is fine if you say so.

## 6. Report

Start with one of these:

- **Proven**: it met what step 1 asked for.
- **Not proven**: the test was right, but the numbers don't show it. Say whether it looks worse, equal, or too small to see with this many tries.
- **Test invalid**: the test never showed the situation, or something was wrong with it.

Then a small table (tries, finished, died, timeout or stuck, median frames, p), what was compared, and what the test does not cover. Give frames in seconds too if it helps: 60 frames are one second of play.

If the test is a new useful one, or you hit a new trap, add it to `testing-in-the-game.md` and say so.
