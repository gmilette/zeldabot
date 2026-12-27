# Cleanup backlog

Code-health items from an earlier review, moved unchanged from SKILL.md. The numbering starts at 9 because that is where the pasted text started.

These don't change level or game time, so they are not candidates for an autonomous improvement. Check each one against the current code before relying on it.

Planning and experiments

  9. PlanRunner (538 lines) mixes three jobs: stepping the plan, parsing room_8_62_m_b specs, and running trial batches (seeding, loadout, save-state paths).
     The room spec is also parsed twice, in roomsToTrial and again in runFrom. Extract a RoomSpec.parse() with a unit test and a separate TrialRunner.
  10. Save-state paths are built by hand in four places ("mapstate/mapstate_${level}_${mapLoc}.save"). Put one function in DirectoryConstants. Also make
      those paths absolute or configurable, since "must run from paths/" is a trap your own notes warn about.
  11. PlanBuilder has dozens of near-identical kill getters (kill, killAndLoot, killLongWait, killUntilGetBomb, …), each add(lastMapLoc, …); return this.
      killLongWait is now identical to kill. Collapse them to one kill(options) plus a few named presets.
  12. ZeldaPlan.kt keeps route history as commented-out lines. Git already holds the history; the commented alternatives make the live route hard to read.
  13. Boss files carry generic actions. KillGannon.kt contains TurnRight, WaitUntilArrowGone, SwordOrArrowAttack and its own rayFrom (a second copy of the
      one in AttackLongActionDecider). A bot.plan.action.boss package, with shared pieces pulled out, would shrink KillRhino (641 lines) too.

  Dead or misplaced code

  14. Likely removable: bot/HelloWorld.kt, JunkActions.kt, sequence/BradsPlan.kt (4 lines), helper/ZeldaHelperBot.kt, and most of sequence/findpaths (check
      OverworldRouter's use first). That's roughly 1,000 lines.
  15. Nine files sit in the default package: five main*.kt entry points, three test UIs and MapStatFileInterpreter. Move them under tools/ or app/;
      PlanBuilder currently does import KillHandsInLevel7 from the default package, which is fragile.
  16. Two BooleanExt.kt files (util and bot.plan.action) and two ui packages (ui and bot.ui). Merge each pair.

  Logging

  17. Log filtering is done by editing source. Lg.kt's deny list is in your uncommitted diff purely to toggle two classes. Read the allow/deny lists from an
      arg or a small file.
  18. callerPackage() walks the stack trace on every log call, across about 500 d { } sites, many inside per-frame and per-node loops. Cache by call site or
      pass a tag; this is probably measurable frame time when logging is on.

  Repo hygiene

  19. Both .gitignore files contain a pasted GitHub web page ("Skip to content / Product / Solutions / Sign in…"), duplicated twice. Replace with a short
      Kotlin/Gradle/IntelliJ ignore.
  20. 29 .idea files are tracked, including per-level run configurations. Keep the run configurations if you use them, and drop the rest (aws.xml,
      uiDesigner.xml, compiler.xml).
  21. Root clutter: META-INF/, sept.diff, the stale ROUTING_REVIEW.md, and train_move_predictor.py next to a checkpoints/ folder whose RL code only exists on
      the rl branch. A docs/ and a ml/ folder would sort these.
  22. Twenty local branches. Several look merged (october, moreImprovement, routeClean); prune them so the live line is obvious.
  23. Docs overlap: README.md, howtorun.md, paths/CLAUDE.md and testing-in-the-game.md each explain how to run. Make one the source and link from the others.
