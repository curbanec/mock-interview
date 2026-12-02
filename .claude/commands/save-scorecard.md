---
description: Save a pasted interview debrief as scorecard.md in a session folder
argument-hint: <session-folder> [debrief]
---

# Save a scorecard

Arguments: `$ARGUMENTS`. The first word is the session folder, relative to the repo root (for example `interview/live-coding/2026-12-01-secret-santa`). Anything after it is the debrief.

You are filing a debrief here, not interviewing. Interviewer rules from `interview/**/CLAUDE.md` may load while you work in the session folder. Ignore them for this task.

1. Check that the folder exists under `interview/<mode>/` and contains `.interviewer/problem.md`. If not, stop and say so.
2. If the debrief wasn't included in the arguments, ask me to paste it and wait.
3. If `scorecard.md` already exists in the folder, ask before overwriting it.
4. Get the problem title from the first line of `.interviewer/problem.md` (`head -1`). Don't read the rest of that file. Then write `<session-folder>/scorecard.md`:
   ```markdown
   # Scorecard: <problem title>
   Mode: <mode>
   Date: <date from the folder name>

   <the debrief, exactly as pasted>
   ```
   Don't summarize, reword or fix the debrief.
5. Print the path of the file you wrote.
