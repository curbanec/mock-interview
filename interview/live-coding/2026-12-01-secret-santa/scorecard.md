# Scorecard: Secret Santa
Mode: live-coding
Date: 2026-12-01

# Debrief: Secret Santa (live coding, trial run)

  ## Outcome per part
  | Part | Outcome | Clock time |
  |---|---|---|
  | 1. Basic draw | **Partial.** Valid draws for 3 or more people, rejects null, empty and one person, two tests. No test for the normal case. A later change rejects valid 2-person families. | ~1h05m |
  | 2. No repeat within 3 years | **Partial.** Never repeats a pair, and impossible years fail clearly. It refuses draws that exist, the year is implicit, and there are no tests. | ~6.5h over 2 days, side discussions included |
  | 3. Immediate family | **Partial.** Relatives are blocked, and extended family stays allowed. Even year 1 refuses about 13% of draws that exist, the rule lives in the history class, and there are no tests. | ~1h50m |

  ## Hints used
  - **Part 1:** rung 2 on the `assertThrows` argument (passing a value instead of a lambda). Rung 2 on the test failing at line 18 (the call sat outside `assertThrows`).
  - **Part 2:**
    - History list loses the year: rungs 1 → 2 → **3**.
    - Check-then-act race: rungs 1 → 2. Unresolved; I later explained it in full at your request.
    - Calling the program year by year: rung 1.
    - History never stored: rungs 1 → 2.
    - `addPick` checks and inserts in one call: rung 2.
    - Retry loop that never stops: rungs 1 → 2.
    - Matching approach: rung 2 → **3** (I named backtracking).
  - **Part 3:** rung 1 that BFS wasn't needed. Rung 1 on list of lists vs map. Rung 1 trace that found the year-1 relationship bug.
  - **Not counted as hints:** many syntax and library answers (`instanceof` patterns, labeled `continue`, `put`, `Stream.generate`, `assertThrows`).

  ## Strengths
  - **Concrete traces work for you.** Given a specific input, you usually found the bug yourself: Alice drawing herself, the shuffle outside the retry loop, the relationship check skipped in year 1, records carried over from failed attempts.
  - **Good modeling instincts:**
    - Removed `gift` from Participant once you saw it changes every year.
    - Made identity name-only and knew `equals` and `hashCode` go together.
    - Modeled relationships as an undirected graph, saw that only direct neighbors matter, and picked a hash set with an O(1) reason.
  - **Good structural moves once prompted:** copying the input list, splitting check from record, writing history only after a full successful draw, one matcher per family, adding `synchronized`.
  - **Honest about what you didn't know.** You asked for hints instead of bluffing.

  ## Gaps
  - **Correctness:**
    - The `size() <= 2` check rejects valid 2-person draws, and its message says "too big."
    - The null check runs after `size()`, so it can never fire.
    - Off-by-one on the last retry: a success on the final attempt writes history, then throws. You waved this off twice.
    - The first `addPick` adds the pick twice. You didn't do that trace across three asks.
    - The single-cycle generator with a bounded retry refuses draws that exist, and with 4 people it never succeeds in year 3.
  - **Testing:** two tests across three parts. No invariant tests (everyone gives once, receives once, nobody draws themselves), no Part 2 or 3 tests, no handling of randomness. You checked correctness by running Main and eyeballing, then asked whether there were hidden tests.
  - **Design:**
    - No year in the API, so you can't make a draw idempotent or detect a rerun.
    - History is buried inside the matcher.
    - Rules are hard-coded in `SecretSantaHistory.canAdd`, and you skipped the "how would you add the next rule" question twice.
    - The public API uses concrete types (`ConcurrentHashMap`, `HashSet`).
  - **Code quality:**
    - A generic RuntimeException with the message as the contract.
    - Study notes and IntelliJ template comments in production code.
    - An unused `java.sql.Array` import.
    - The loop bound uses `participants.size()` but indexes into `copy`.
  - **Complexity:** you never stated the cost of the matcher, or why the retry approach degrades as constraints grow.
  - **Communication:** you often guessed instead of tracing: "only one valid draw," "zero valid draws," "returns an empty map," "should have 3." You said "close enough" on correctness questions twice. Frequent tooling detours broke your flow.

  ## What a strong candidate would have done
  - **Part 1:**
    - An immutable `record Participant(String name)`, which gets `equals` and `hashCode` for free.
    - `IllegalArgumentException` for bad input.
    - An injected `Random`, so tests are deterministic.
    - Tests that check the rules (everyone gives once, receives once, nobody draws themselves) over many seeds, not one specific output.
    - Raising the single-cycle limitation unprompted.
  - **Part 2:**
    - A `draw(year, participants)` API.
    - History behind a small repository interface, keyed by year, with a thread-safe implementation.
    - `putIfAbsent(year, draw)`, which handles both concurrency and idempotency.
    - The window rule as its own predicate.
    - Boundary tests: N+2 blocked, N+3 allowed.
  - **Part 3:**
    - A relationship graph built by an `addRelation(a, b)` method that stores both directions.
    - The matcher takes a `List` of rules, so a new rule never touches matching code.
    - Backtracking over allowed pairs in randomized order. It finds a draw whenever one exists and proves when none does.
    - Tests: relatives never drawn, grandparents allowed, an all-one-household family fails.

  ## Signal
  **No.** The core matching never became correct for constrained inputs, two central issues needed rung-3 hints, and the code has almost no tests. As a first trial run the trend is good: your bug-finding from concrete traces and your modeling instincts improved noticeably by Part 3.
