# Problem banks

One folder per problem: `banks/<mode>/<problem>/problem.md`, where `<mode>` is `live-coding`, `dsa` or `system-design`. The folder name is the problem slug (lowercase, dashes) used in `/new-session <mode> <problem>`.

Banks hold problems only. Attempts live in `interview/`, so any problem can be redone from scratch.

## problem.md format

```markdown
# <Problem name>
Mode: live-coding | dsa | system-design
Source: <where it came from>

## Part 1
<statement as the interviewer would say it, with examples>
## Part 2
...
## Starter code / visible tests (optional)
## Hidden tests (dsa)
## Hidden spec (system-design): scope in/out, scale numbers
## Interviewer notes (never shown to the candidate)
- What a strong solution looks like
- Common mistakes
- Follow-up and deep-dive questions
```

## Conventions

- **Starter code / visible tests**: everything here is copied into the session when it's created, so include only what the candidate may see at the start of Part 1. Give each file as a `### <path>` heading (relative to the session folder, e.g. `### src/main/java/interview/Solution.java`) followed by one fenced code block with the full file. A `pom.xml` here replaces the default session pom, for problems that need extra dependencies (the marathon problems add Gson).
- **Hidden tests (dsa)**: one case per line, as a Java expression and its expected result, e.g. `new Solution().twoSum(new int[]{2, 7, 11, 15}, 9)` → `[0, 1]`. The interviewer can't write files in a session, so it runs these through `jshell` instead of a test class.
- **Hidden spec (system-design)**: what's in and out of scope, plus the scale numbers (users, QPS, read/write ratio, data size, latency targets) the interviewer gives out when asked.
