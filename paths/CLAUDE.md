- do not edit code unless I ask you to

- when you generate code do not add comments

  This means no KDoc, no header blocks, no section banners, no restating what the
  next line does. Name things well instead. The same applies to text the code
  generates: reports, console output and HTML show numbers, no essays about
  methodology. Rationale that a reader genuinely needs goes in a markdown file, not
  inline.

  The only comment worth writing is one recording something the code cannot show:
  a non-obvious constraint, or why an obvious-looking alternative was rejected.

- reuse before you build: find the closest existing action, helper or constant
  (`KillAll`, `MoveTo`, `StayInCurrentMapCell`, `MapConstants`) and adapt it.
  Write a new one only if the adapted one fails a test, and say what failed

- keep the plan simple to read: a plan line names destinations and items
  (`Dest.level(3)`), not room numbers or routing details. `PlanBuilder` works
  those out

- naming
  - camelCase for addresses and game state values: `shopkeeperSells`
  - enum values like the existing ones: `Open`, not `OPEN`
  - names say exactly what is true: `boomerangWouldStunOrKill`, not `boomerangHelps`

- Kotlin style
  - `by lazy` only for properties that read the api, plain getters for the rest,
    and no `Lazy` or lambda parameters to put off a read
  - a small data class instead of `Pair`
  - braces on multi-line if/else, one step per line in long chains
