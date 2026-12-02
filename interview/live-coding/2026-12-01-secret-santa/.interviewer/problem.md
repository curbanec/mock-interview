# Secret Santa
Mode: live-coding
Source: Rachio take-home exercise (RachioSecretSanta.pdf), adapted to live coding in parts

## Part 1
Ground rules for the whole exercise: we're looking for good code and good software design, and it's up to you to decide what that means. Your code should be readable, commented and maintainable. If you need to store data, an in-memory "database" is fine (simple collections are OK). Your application may be used by many users at the same time. Include unit tests that validate its behavior (edge cases, normal operation); 100% coverage isn't needed. Use standard Java and Maven.

Imagine that every year your extended family does a "Secret Santa" gift exchange. For this gift exchange, each person draws another person at random and then gets a gift for them (obviously, a person cannot be their own Secret Santa). Write a program that will choose a Secret Santa for everyone given a list of all the members of your extended family.

Example: given Alice, Bob, Carol and Dan, one valid result is Alice → Carol, Bob → Alice, Carol → Dan, Dan → Bob. Everyone gives exactly one gift, everyone receives exactly one gift, and nobody draws themselves.

## Part 2
After the third year of having the Secret Santa gift exchange, you've heard complaints of having the same Secret Santa year after year. Modify your program so that a family member can only have the same Secret Santa once every 3 years.

Example: if Bob was Alice's Secret Santa in 2024, Bob can't be Alice's Secret Santa again in 2025 or 2026. He can be in 2027.

## Part 3
As your extended family has grown, members have gotten married and/or had children. Those families usually get gifts for members of their immediate family, so it doesn't make sense for anyone to be a Secret Santa for a member of their immediate family (spouse, parents, or children). Modify your program to take this constraint into consideration when choosing Secret Santas.

Example: Carol and Dan are married and Eve is their daughter. None of Carol, Dan and Eve can draw each other. Carol's parents can't draw Carol, and she can't draw them.

## Interviewer notes (never shown to the candidate)

Context: the original is a 2–4 hour take-home with a git commit and tag after each part. Here each part is a ~25-minute live-coding round.

Clarifications to give if asked (stay consistent):
- Identity: assume names are unique within a family, but he should say what identifies a person.
- Fewer than 2 participants: no valid draw. He decides whether that's an exception or an empty result, but it must be explicit.
- Part 2, "once every 3 years": a giver → receiver pair used in year N is blocked in N+1 and N+2. Only the direction matters (Alice → Bob doesn't block Bob → Alice).
- Part 2: the program has to remember past years. In memory is fine; he decides the shape. New members have no history.
- Part 3: immediate family means spouse, parents and children. Siblings, grandparents, in-laws and cousins are allowed. The rule applies in both directions.
- Impossible constraints (e.g. 3 people in year 2, or a family that's all one household): the program must say so clearly, not loop forever or return a partial result.

What a strong solution looks like:
- Part 1: a matcher that takes participants and returns giver → receiver assignments, validated as a derangement. The result is a value, not shared mutable state, so concurrent callers can't interfere. Randomness is injected (a `Random` or seed), so tests are deterministic. Tests check the invariants (everyone gives once, receives once, never themselves) rather than one specific output. Edge cases: 0, 1, 2 people, duplicates, null.
- Part 2: history lives behind a small repository interface (year → assignments) with a thread-safe in-memory implementation. The "can X give to Y" check is a separate rule, not tangled into the matching loop. Tests cover the year boundary (N+2 blocked, N+3 allowed).
- Part 3: relationships are modeled explicitly (spouse, parent/child) and are symmetric. Constraints compose: the matcher asks a list of rules whether a pair is allowed, so Part 3 adds a rule without rewriting Part 1 or Part 2 code. Matching that can honor arbitrary exclusions uses backtracking over the allowed pairs, or bipartite matching with randomized order. It detects infeasibility and reports it.
- Throughout: immutable participant type with deliberate equals/hashCode, small classes, clear names, comments that explain why rather than what.

Common mistakes:
- Shuffle-and-retry with no bound: works for Part 1 but can spin forever once constraints make a draw impossible.
- A single-cycle shuffle (A → B → C → … → A). Valid for Part 1, but it only produces one-loop results, so it never yields e.g. A ↔ B plus C ↔ D. Once exclusions arrive it either fails on solvable inputs or needs to be replaced. Probe whether he knows this.
- Using mutable participants, or ones without equals/hashCode, as map keys.
- A matcher with instance fields mutated per call, or a static shared history map with no synchronization, which conflicts with "many users at the same time."
- Tests that assert on a random output, or no tests at all.
- Hard-coding each new rule inside the matching loop so every part rewrites the core.
- Part 2 off-by-one: blocking 3 prior years, or only 1.

Follow-up and deep-dive questions:
- Is every valid assignment reachable by your algorithm? Is the distribution uniform? Does it matter?
- What's the time complexity, and what's the worst case once constraints are added?
- How do you test code that's random?
- What exactly is shared between two concurrent requests? What happens if two people trigger the draw for the same family and year at the same time?
- How would you add a new rule (e.g. "no mutual pairs", or "Grandma always gives to the kids") without touching the matcher?
- If this became a REST service, what are the endpoints, and is running the draw for a year idempotent?
- How would you know, before searching, that no valid assignment exists? (Hall's condition / bipartite matching is a strong answer; "try and report failure" is acceptable.)
