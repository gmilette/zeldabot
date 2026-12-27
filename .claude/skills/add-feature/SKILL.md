---
name: add-feature
description: Add a feature or behaviour change to ZeldaBot, from finding the live code path through tests and a room-trial check. Use when the user says "add a feature", "/add-feature", "make Link do X", "implement <task>", or picks a task from memory to build. Not for questions, diagnosis only, or log analysis.
---

# Add a feature to ZeldaBot

The feature: $ARGUMENTS

If that is empty and the conversation doesn't say what to build, ask.

## 1. Pin down the behaviour

- Look for a matching memory file. Many tasks already have a diagnosis, a rejected approach or a dependency recorded. Check that the code it names still exists.
- State in one or two sentences what Link does now, what he should do, and in which situation (room, enemy, item).
- Ask only if different answers would lead to different code. Otherwise state the assumption and go on.

## 2. Find the code that actually runs

There are several routing and combat paths, and some are dead or used only in certain modes. Trace from the caller to the code you plan to change before editing it.

- For anything about enemy behaviour, hits, blocking or RAM addresses, grep the disassembly at `/Users/gregm/dev/zelda/zelda1-disassembly`. Don't guess.
- Read `paths/CLAUDE.md` now. Its reuse rule decides where the change goes: start from the closest existing action, helper or decider.

For a small change, go straight to step 3. If it touches several subsystems or has real design alternatives, give a short plan with a recommendation and wait for approval.

## 3. Implement

- Follow the code rules in `paths/CLAUDE.md`, and check the diff against them before you report.
- Make the smallest change that delivers the behaviour. Leave unrelated cleanup out and mention it at the end.
- Put decision logic in pure functions over state (`FramePoint`, `Agent`, `MapLocationState`) so it can be tested without the emulator.
- Call `api.readCPU()` only within the `renderFinished()` frame callback. Each read is a socket round trip, so avoid adding many per frame.
- Watch for state that outlives its use: file-level or shared `Action` and criteria objects carry counters across rooms and trials.
- Put diagnostic logging in `util.log`, gated by `AnalysisLogs.enabled`, with one-line call sites in bot code.

## 4. Test

Add unit tests under `paths/src/test/kotlin`, in the package of the code under test (JUnit 4 `@Test`, kotest `shouldBe`, backticked names). Cover the new behaviour and the nearest case that must not change.

```
cd /Users/gregm/dev/zelda/zeldabot/paths
./gradlew test --tests "bot.plan.action.SomeTest"
./gradlew test
```

If the full run has failures, find out whether they predate the change before reporting them. Don't stash or discard the user's uncommitted work to do so.

## 5. Check it in the game

Unit tests don't show that Link behaves better. This step needs Nintaco running with its program server on port 9999. If it isn't, give the user the command and say the change is untested in the game.

- **See it work:** `./gradlew run --args="room_<level>_<mapLoc> dev label=<name> trials=3"`, run from `paths/`.
- **Combat or routing changes that could cost health or time:** offer an A/B run. Use the same room, seed and trial count for both arms, about 30 trials each, with the baseline arm run on the code before the change. Compare with `./gradlew analyzeAb -Pargs="armA armB"`. `NOTES-ab-testing.md` has the arguments and which fields to trust. At n=30, differences under roughly a third are noise.

## 6. Wrap up

- Report what changed (`file:line`), what was tested and how, what wasn't, and any follow-ups.
- If the work came from a memory task, update that file and its line in `MEMORY.md`: done, partly done, or what was learned.
- Commit only when asked. Stage the files you changed by name, because the repo root holds untracked notes and diffs that don't belong in commits. Match the log's style: a short, lowercase, one-line subject.
