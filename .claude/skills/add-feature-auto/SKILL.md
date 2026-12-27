---
name: add-feature-auto
description: Autonomously pick, build, measure and log improvements to ZeldaBot that make it finish levels and the whole game faster, without asking for input. Use when the user says "/add-feature-auto", "improve the bot on your own", or "pick something to improve and do it". If the user names the specific feature to build, use add-feature instead.
---

# Improve ZeldaBot autonomously

Focus: $ARGUMENTS

An empty focus means the whole game. A level, room or theme ("level 7", "bombs") limits the candidates to it.

Repeat this loop until a stop condition is met: measure, pick, build, prove, keep or drop, log. Invoking this skill is the user's request to edit bot code, which `paths/CLAUDE.md` otherwise asks you to wait for.

## Goal

1. How fast the bot completes the whole game (experiment `all`).
2. How fast it completes each level (`level1plan` … `level9plan`).

"Fast" means `elapsedFrames` in complete runs, not wall-clock time. A run that dies or gets stuck has no completion time, so finishing reliably comes before finishing faster.

These are not improvements, whatever they do to the numbers:

- skipping or removing an item objective from the plan
- adding or enlarging a cheat (`CheatActions.kt`, `Cheater`, `StateManipulator`)
- changing the start state, loadout, frame counting or trial harness
- raising the emulator speed

## Working without the user

Don't ask questions during the loop. Take the sensible default and write it in the log. Skip a candidate, and list it under "Needs the user", if its memory file says it is paused or leaves a decision to the user, or if it needs a redesign across several subsystems.

- **Work in a separate worktree.** The user edits and runs the bot from the main checkout, and recompiling there can break a run in progress.
  - Path: `/Users/gregm/dev/zelda/zeldabot-auto`. It must sit beside the main checkout, because the bot finds `botoutput` and the save states by relative path.
  - First use, from the main checkout: `git worktree add -b auto/<yyyy-mm-dd> /Users/gregm/dev/zelda/zeldabot-auto HEAD`. This starts from the user's current branch, without their uncommitted changes; note any that matter.
  - If it already exists, look at its status and log. Continue it if the user's branch has not moved on; otherwise start a new `auto/` branch from the user's branch there. Never discard uncommitted work you find.
- **Never write to memory.** Read `MEMORY.md` and the memory files for tasks and background, but don't edit, add or delete any of them. Record everything in the improvements log.
- **Commit each kept improvement** on that `auto/` branch, one commit each, with a short lowercase subject. Don't push, merge, or touch other branches.
- The improvements log is untracked and exists only in the main checkout, so read and write it there by absolute path.

## 1. Measure

Record the start time (`date -u +%Y-%m-%dT%H:%M:%SZ`) for the token count. Read `/Users/gregm/dev/zelda/zeldabot/improvements-made.md` if it exists, so you don't repeat something already tried.

```
python3 /Users/gregm/dev/zelda/zeldabot/.claude/skills/add-feature-auto/scripts/rank_rooms.py all level6plan level7plan
```

Options are `--last N` runs, `--days N` and `--top N`. For each room it prints:

| column | meaning |
|---|---|
| `slow` | average frames per run above that room's own fast (25th percentile) visits |
| `fail` | frames thrown away per run by deaths and timeouts that ended there |
| `lost/run` | the two added together |

How to read it:

- `abandoned` means the run has no result row and never finished its level: it got stuck, crashed, or the user closed it. It isn't counted in `fail`. Several ending in the same room suggest a stall, so look at the last rows of those CSVs.
- The runs span different commits. Check the run dates and `git log` before chasing something already fixed.
- `inside level N` is the time until Link leaves the level or the game ends. Use it for level speed, because several plans keep walking the overworld afterwards. `level finished` marks `level3plan` and `level9plan` runs from before December 23, 2026: they finished but have no result row, so `analyzeAb` can't use them.
- `slow` only shows variance. A room that is slow every time has a small `slow`, so also look at the largest `median` values for detours and waits that never vary.
- Use the runs already recorded before making new ones. If a level has fewer than 3 recent runs, collect them only when a candidate depends on that level. A level with no data is unknown, not fine.
- **Don't wait on full runs.** An `all` run takes about an hour. Do one at a time, only when recorded runs can't answer the question, and keep working on something else meanwhile. Stop a run once it has shown what you needed, such as where it gets stuck.

## 2. Pick one improvement

**List 5 to 8 candidates** from three places: the top rooms in the ranking, the memory tasks (`MEMORY.md`, then the files themselves), and "Follow-ups" in the improvements log. Merge a task and a room when they are the same problem. For each, find the cause in the step CSV and the logs in `botoutput/timing` before scoring it.

**Take a blocker first.** If recent `all` runs don't finish, the pick is the earliest place in the route that repeatedly ends them. Nothing after it can count toward the main goal. If the same blocker survives two attempts, drop to scoring.

**Otherwise score each candidate:**

```
score = frames saved per full game × confidence ÷ cost
```

- **Frames saved:** the room's `lost/run`, times the share of it this cause explains. Add up every room the cause affects, since a combat fix can pay off in twenty rooms. Count only rooms the current route visits.
- **Confidence:** 0.9 if logs or the disassembly confirm the cause; 0.5 if the evidence fits but isn't conclusive; 0.2 if it's a guess.
- **Cost:** 1 for a local change in one or two files; 2 for several files; 4 for shared routing, prediction or enemy classification, which every fight depends on.

**Then apply these rules in order:**

1. Drop anything you can't test with a unit test plus a room or level run.
2. Drop anything the log records as tried and rejected, unless you have new evidence.
3. If the best score rests on a guess, spend a short investigation on it and rescore before writing code.
4. If a high-priority item in `task-priorities.md` scores at least half the top score, take it instead. Those are the user's own priorities, but check the file's date and whether the item is already done.
5. On a near tie, take the smaller change.

Pure cleanup never qualifies, including `references/cleanup-backlog.md`. Do a piece of it only when the picked improvement can't be made without it.

Before coding, write the pick in the log: the candidate table with scores, why this one won, what Link does now, what he should do, and **the metric and rooms that will decide it**. Fixing the test in advance stops you from choosing a flattering one later.

## 3. Build

- Read `paths/CLAUDE.md` in the worktree first and follow its code rules. It may not be loaded by itself there.
- **Adapt before you build.** Name the existing mechanism closest to the job, such as `KillAll` for a fight or `StayInCurrentMapCell` for getting back to a room. Build an adapted version of it first and test that. Write a new algorithm only if the adapted one falls short, and then prove the new one against the adapted one, not just against the old code.
- Read the matching memory file. It may hold a diagnosis, a rejected approach or a dependency. Check that the code it names still exists.
- Trace from the caller to the code you will change. There are several routing and combat paths and some are dead; for combat, check `killRouting` in `KillAll.kt`.
- For enemy behaviour, hits, blocking or RAM addresses, grep `/Users/gregm/dev/zelda/zelda1-disassembly`. Don't guess.
- Make the smallest change that delivers the behaviour, and only one improvement at a time, or the measurement can't say which one worked.
- Put decision logic in pure functions over state (`FramePoint`, `Agent`, `MapLocationState`) so it can be tested without the emulator.
- Call `api.readCPU()` only within the `renderFinished()` callback. Each read is a socket round trip, so avoid adding many per frame.
- Watch for state that outlives its use: file-level or shared `Action` and criteria objects carry counters across rooms and trials.
- Put diagnostic logging in `util.log`, gated by `AnalysisLogs.enabled`.

Add unit tests under `paths/src/test/kotlin`, in the package of the code under test (JUnit 4 `@Test`, kotest `shouldBe`, backticked names). Cover the new behaviour and the nearest case that must not change. From the worktree's `paths/`:

```
./gradlew test --tests "bot.plan.action.SomeTest"
./gradlew test
```

Compare any failure in the full run with the unchanged code, and fix the ones you caused.

**Trim before you prove it.** Read the whole diff as a reviewer would:

- For each new class, parameter, field and constant, ask what breaks without it. If nothing does, remove it.
- Read the changed plan lines on their own. If they make no sense without the code behind them, move the complicated part into `PlanBuilder` or the action.
- Check the diff against `paths/CLAUDE.md`. `git diff | grep -E '^\+ *(//|/\*|\*)'` lists the comments you added; keep only constraints the code can't show.

## 4. Prove it in the game

Compare a baseline arm (code before the change) with a changed arm: same experiment, trials and seed. Run the baseline before you compile the change. Put the commit in the label, because the harness can't read the git sha inside a worktree: `base-1a2b3c4`, `rhino-1a2b3c4`.

| change affects | test | rough time per arm |
|---|---|---|
| fighting in one room | `room_<level>_<mapLoc>`, 30 trials | 10 min for a 1,000-frame room |
| shared combat, prediction or routing | that room test on 2 or 3 rooms with different enemies, plus one level | 30 min or more |
| a boss, item use, or moving between rooms | that level's plan, 10 trials | 5 min per 20,000-frame trial |
| the overworld or the order of the route | one `all` run of the changed code, compared with recorded runs over the same stretch of the route; no new baseline | up to an hour |
| something every step goes through, such as `StayInCurrentMapCell`, `MoveTo` or `PlanRunner` | the test above that fits, plus one `all` run that has to finish before you commit | up to an hour more |

A `room_` trial only runs `KillAll`, so it can't show an effect on routes, bosses or items. Its default loadout is also generous, so set the sword, ring, `hearts=`, `shield` and `boom=` to what Link has at that point in the real run.

```
./gradlew analyzeAb -Pargs="base-1a2b3c4 rhino-1a2b3c4 room=8_62"
```

For a level plan, use `experiment=level7plan` instead of `room=`. Put the level in the label as well (`base-1a2b3c4-L7`), so the arms of different levels stay apart.

How to read the output:

- Speed is the **Elapsed frames** row. **Decision frames** leaves out scrolling; if only one of the two moved, the change shifted time into or out of screen transitions.
- There are two confidence intervals with their own "sensitivity" lines. The first is damage per 1,000 frames, the second is elapsed frames.
- "YES" means p < 0.01, stricter than usual because the table tests several metrics. With 5 or fewer trials per arm, no metric can reach it.
- Warnings about mixed experiments, builds or configs mean the test is invalid: fix the cause and rerun it. A loadout warning is harmless when only the starting hearts (the last value) differ slightly, because Link can be hit before recording starts.

`/Users/gregm/dev/zelda/zeldabot/NOTES-ab-testing.md` says which fields to trust.

If the change has several parts, add an arm without each large one and drop the parts that don't help. In the level 7 hands room this showed that the separate fighting code wasn't needed, but avoiding the bombed hole was.

**Keep the change if** the unit tests pass, deaths, timeouts and stalls did not go up, cheat rows in `botoutput/zlog` did not go up, and one of these holds:

- **Faster:** the metric chosen in step 2 improved with p < 0.01, the bar `analyzeAb` uses.
- **Failure fixed:** a death or stall seen repeatedly in the baseline no longer happens over at least as many tries (test it with the room or level run, not repeated `all` runs), and the logs show the new behaviour is the reason.
- **Mechanism shown:** the effect is too small for the trial count to detect (30 per arm only finds changes of about 40%, at the usual spread), but a direct count of the wasted behaviour clearly fell and frames did not get worse. Log it as "speed not proven".

A single `all` run can't prove a speedup. If that is the only test available and the run shows the intended behaviour with no new failure, log the change as "speed not proven".

**Otherwise drop it.** You may adjust once if the logs show why it fell short. Don't keep adding trials until the result looks good, and don't switch metrics. Save the diff to `botoutput/rejected/<name>.diff`, revert only your own edits in the worktree, and log what you learned.

## 5. Log it

Add an entry to `/Users/gregm/dev/zelda/zeldabot/improvements-made.md`, creating it if needed. It lives in the main checkout so that it survives branch changes; don't commit it. Log dropped attempts too, so they aren't repeated.

```
## <n>. <name>: kept | kept, speed not proven | kept, untested in game | dropped
- Date, branch, commit:
- Problem: <room or situation, frames lost per run>
- Why picked: <candidate table with scores>
- Closest existing mechanism: <what it is, how the adapted version did, why a new one was needed if it was>
- Change: <file:line and what it does>
- Result: <baseline vs changed: frames, clear/death/timeout rates, n, p; arm labels>
- Tokens: <output of tokens_used.py>
- Follow-ups:
```

```
python3 /Users/gregm/dev/zelda/zeldabot/.claude/skills/add-feature-auto/scripts/tokens_used.py <start time from step 1>
```

If it can't find the transcript, write "unknown" instead of an estimate. If the work came from a memory task, name that task in the entry and say whether it is done, partly done, or what was learned.

Then start again from step 1. A kept change moves the bottleneck, so don't work down the old list.

## When to stop

Stop and report when any of these happens:

- 5 improvements kept in this session (dropped ones don't count)
- 3 attempts in a row dropped
- no candidate has evidence behind it
- the bot can't be run and one untested change is already waiting

The report gives a table of improvements (frames before and after, how proven, tokens), what was dropped and why, the branch to review, and "Needs the user". After 5 improvements, end by asking whether to continue.

## Running the bot

**Check the port first**, before every run:

```
lsof -nP -iTCP:9999
```

- **`LISTEN` and `ESTABLISHED`:** a bot is already running. If you didn't start it, it's the user's. Never connect a second bot, since it would load a save state into their game, and never kill their processes. Do work that doesn't need the game and check again later.
- **`LISTEN` only:** the emulator is free. Use it.
- **Nothing:** start the emulator in the background. This patched build opens the program server by itself when given a ROM. The working directory matters, because save states are found relative to it.

```
cd /Users/gregm/dev/zelda/Nintaco_bin_2020-05-01 && java -jar ../Nintaco_src_2020-05-01/dist/Nintaco.jar ../zelda.nes
```

Then start the bot in the background, from the worktree's `paths/`:

```
./gradlew run --args="level7plan dev label=base-1a2b3c4-L7 trials=10 seed=1000"
./gradlew run --args="room_8_62_m_b dev label=base-1a2b3c4 trials=30 seed=1000 hearts=12 shield"
```

- `dev` is required, or nothing is recorded. `<level>_<mapLoc>` without `room_` records no results, so use it only to watch.
- The bot prints `=== batch done` but does not exit. Wait for that line, then stop the bot process you started.
- `maxframes=` works only for `room_` runs. A stuck level run never ends, so watch it: if its step CSV in `botoutput/zexperiment` gets no new row for 5 minutes, or the trial passes 3 times the usual time, stop it and count it as a stall. `analyzeAb` can't see stalls, so add them to the failures yourself.
- Don't compile in the worktree while a run is using it.

If you can't run the bot, finish and commit at most one change, marked "untested in game". Then stop and give the user the exact commands for both arms, including the commit each one needs.
