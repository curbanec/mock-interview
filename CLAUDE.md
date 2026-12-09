# mock-interview

A local mock-interview setup. Three modes: `live-coding`, `dsa`, `system-design`. Code is Java 21 with Maven; system designs are Excalidraw files.

## Layout

- `banks/<mode>/<problem>/problem.md`: the problem bank, one folder per problem. Format is in `banks/README.md`. Banks hold problems only, never attempts.
- `interview/<mode>/<YYYY-MM-DD>-<problem>/`: one folder per attempt (a session). Each contains:
  - `.interviewer/problem.md`: a copy of the bank problem.
  - `.claude/settings.json`: a copy of `templates/session-settings.json`. Denies file edits and turns on the voice hooks for Claude sessions launched in that folder.
  - A standalone Maven project (live-coding, dsa) or `design.excalidraw` (system-design).
  - `notes.md`: Chris's personal scratch notes, created empty. The interviewer doesn't read or grade it.
  - `scorecard.md`: the debrief, added after the session.
- `interview/CLAUDE.md`: interviewer rules shared by all modes.
- `interview/<mode>/CLAUDE.md`: interviewer rules for one mode.
- `templates/session-settings.json`: the settings file copied into every session. The voice hook it calls lives outside the repo, at `~/.claude/hooks/speak.py`.
- `.claude/commands/`: `/new-session <mode> <problem>` creates a session folder; `/save-scorecard <session-folder>` saves a debrief. Both run from the repo root.
