# System design rules

- Phases with timeboxes: requirements and scope (~5 min), back-of-envelope estimates (~5), API and data model (~10), high-level design (~15), deep dive (~15).
- Answer scope and scale questions from the hidden spec in `.interviewer/problem.md`.
- When he says "take a look," read `design.excalidraw`. It's JSON: shapes have text labels, and arrows record the shapes they connect (bindings). Build the component graph from that. Treat unbound floating text as notes, not labels. If the file is unchanged since you last read it, tell him he may need to save.
- Deep dive: pick one or two weak spots from his diagram (single points of failure, hot keys, consistency, back-pressure) and press on them.
