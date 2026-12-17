# mock-interview

A local setup for practicing technical interviews, with Claude Code as the interviewer. There are three modes: `live-coding`, `dsa` and `system-design`. Code is Java 21 with Maven, and system designs are Excalidraw files.

`CLAUDE.md` has the full folder layout. This file covers how to run a session and how the repo uses git.

## Running a session

1. From the repo root, run `/new-session <mode> <problem>`. It creates `interview/<mode>/<YYYY-MM-DD>-<problem>/` with a copy of the problem, a Maven project (or an empty Excalidraw file), and an empty `notes.md`.
2. Open that session folder, not the repo root, as the IntelliJ project, and launch `claude` from inside it. The interviewer rules in `interview/CLAUDE.md` and `interview/<mode>/CLAUDE.md` load automatically. The session's `.claude/settings.json` stops Claude from editing files and turns on the voice hooks.
3. During the session, say "pause interview" to step out of character, "resume" to go back in, and "end interview" to get the debrief.
4. From the repo root, run `/save-scorecard <session-folder>`. It files the debrief as `scorecard.md` and regenerates `TAGS.md`.
5. Commit the session on `main` and tag it (see below).

`notes.md` in each session is a personal scratchpad. The interviewer doesn't read or grade it.

## Building

Each live-coding or dsa session is a standalone Maven project. Run `mvn test` from the session folder.

If Maven runs on a JDK newer than 21 and Lombok fails with an `EndPosTable` error, point Maven at a Java 21 JDK for that run:

```
JAVA_HOME=<path to a JDK 21> mvn test
```

## Git: one branch, tags for milestones

### How it was decided

On 2026-12-08, the Secret Santa trial run (`interview/live-coding/2026-12-01-secret-santa`) ended with a debrief that suggested a refactor: each constraint becomes its own rule class (the strategy pattern), and draw history is keyed by year. The goal was to practice that refactor in the same session folder, while still being able to get back to the code exactly as it was when the interview ended.

Branches were the obvious tool, and they were ruled out. Every session is a folder in one repo, and keeping a branch per problem or per attempt in sync would get messy quickly. The decision:

- All work is committed on `main`. No other branches.
- Tags mark milestones, like bookmarks in `main`'s history.

The first tag was `secret-santa/interview-end`, on commit `b2f245e`.

### Why tags

- **A tag never moves.** `secret-santa/interview-end` will always point at the code as submitted, however much practice comes after it.
- **No upkeep.** There's nothing to merge, rebase or switch between, and the working folder never changes underneath you.
- **Tags group by problem.** With a `<problem>/` prefix, `git tag -l 'secret-santa/*'` lists one problem's history.
- **Annotated tags (`-a`) carry a message and a date.** `TAGS.md` is built from those messages, and `git push --follow-tags` pushes only annotated tags.

### Naming

```
<problem>/<milestone>
```

- `<problem>/interview-end`: the code as it stood at "end interview".
- `<problem>/practice-<what>`: a practice milestone after the interview, such as `secret-santa/practice-rules` or `secret-santa/practice-backtracking`.
- If a problem is attempted again, put the new session's date in its tags so attempts don't collide, such as `secret-santa/2027-01-15-interview-end`.

### Commands

Commit before tagging, because a tag points at a commit and uncommitted work isn't in it.

```
git tag -a secret-santa/interview-end -m "Secret Santa as submitted at the end of the mock interview"
git push --follow-tags          # tags aren't pushed by default
git tag -l 'secret-santa/*'     # one problem's tags
```

Every session lives on `main`, so a tag captures the whole repo. Add the session folder as a path to keep output to one problem:

```
# What changed since the interview ended
git diff secret-santa/interview-end HEAD -- interview/live-coding/2026-12-01-secret-santa

# One file as it was at a tag, without touching the working copy
git show secret-santa/interview-end:interview/live-coding/2026-12-01-secret-santa/src/main/java/main/SecretSantaMatcher.java
```

### TAGS.md

`/save-scorecard` regenerates `TAGS.md` at the repo root from every tag, newest first, so the tag messages double as a log of milestones. Write messages that will still make sense months later.

## Discussing work on claude.ai

`.claudeignore` lists what to leave out when the repo is synced to a claude.ai Project, for discussing sessions away from the computer:

- **Interviewer rules (`CLAUDE.md` files, `.claude/`):** otherwise Claude there starts acting as the strict interviewer.
- **`banks/` and `.interviewer/` folders:** these hold unattempted problems and hidden parts.
- **Build output and IDE files.**