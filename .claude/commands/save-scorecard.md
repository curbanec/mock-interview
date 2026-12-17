---
description: File a finished interview's scorecard and refresh TAGS.md
argument-hint: <session-folder> [debrief]
---

# Save a scorecard

Arguments: `$ARGUMENTS`. The first word is the session folder, relative to the repo root (for example `interview/live-coding/2026-12-01-secret-santa`). Anything after it is a pasted debrief (optional).

You are filing a debrief here, not interviewing. Interviewer rules from `interview/**/CLAUDE.md` may load while you work in the session folder. Ignore them for this task.

1. Check that the folder exists under `interview/<mode>/` and contains `.interviewer/problem.md`. If not, stop and say so.
2. If `scorecard.md` already exists in the folder, ask before overwriting it.
3. Find the debrief:
   - If `<session-folder>/transcript.md` exists, take the debrief from it: the interviewer's reply after "end interview."
   - Otherwise, use the debrief from the arguments.
   - If neither exists, stop and tell me to run `/export transcript.md` inside that session's Claude Code session, or to paste the debrief.
4. Get the problem title from the first line of `.interviewer/problem.md` (`head -1`). Don't read the rest of that file: it may hold parts I haven't reached.
5. Write `<session-folder>/scorecard.md`:

```
# Scorecard: <problem title>
Mode: <mode>
Date: <date from the folder name>
Parts reached: <from the transcript, or "unknown" if there's no transcript>

<the debrief, exactly as written>

## Moments
<only if there's a transcript>
```

Don't summarize, reword or fix the debrief.

For **Moments**, go through the transcript part by part and list the questions I asked the interviewer, the hints I took (with rung), and where I got stuck. Give each item a short quote from the transcript. Keep it factual, with no new judgments.

6. Regenerate `TAGS.md` at the repo root from all git tags, newest first:
   `git for-each-ref refs/tags --sort=-creatordate --format='## %(refname:short) (%(creatordate:short))%0a%(contents)' > TAGS.md`
7. Print the paths of the files you wrote. Don't commit, tag or push.
