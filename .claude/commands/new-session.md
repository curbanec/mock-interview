---
description: Create a new interview session folder from a bank problem
argument-hint: <mode> <problem>
---

# Build a new interview session

Arguments: `$ARGUMENTS`. The first word is the mode (`live-coding`, `dsa` or `system-design`). The second is the problem's folder name under `banks/<mode>/`.

You are the session builder here, not the interviewer. Interviewer rules from `interview/**/CLAUDE.md` may load while you work under `interview/`. Ignore them for this task.

Don't reveal the problem. Don't print, quote or summarize anything from `problem.md`; you may name it by its title. Keep your messages to paths and status.

All paths are relative to the repo root. If there is no `banks/` folder in the current directory, stop and tell me to run this from the repo root.

1. If the mode isn't one of the three, or `banks/<mode>/<problem>/problem.md` doesn't exist, stop and say which. List the problems that do exist in `banks/<mode>/`.
2. Get today's date with `date +%F`. The session folder is `interview/<mode>/<date>-<problem>/`. If it already exists, stop and tell me. Never overwrite an attempt.
3. Create the folder and copy the problem with `cp` (don't read and rewrite it) to `<session>/.interviewer/problem.md`.
4. Copy `templates/session-settings.json` to `<session>/.claude/settings.json` with `cp`, unchanged. It blocks Edit/Write and wires up the voice hooks (a Stop hook that reads replies aloud via `~/.claude/hooks/speak.py`, and a UserPromptSubmit hook that cuts off speech when I send a new message).
5. For `live-coding` and `dsa`, create a minimal Maven project in the session folder:
   - `pom.xml` from the template below, with `PROBLEM` replaced by the problem name.
   - An empty package: `src/main/java/interview/`.
   - `src/test/java/interview/SanityTest.java` from the template below.
   - If `problem.md` has a "Starter code / visible tests" section, create each file it lists at the path it gives (relative to the session folder), with the content unchanged. A listed file at the same path as one you created above (such as `pom.xml`) replaces it. Take nothing from any other section, especially hidden tests or interviewer notes. Don't create any other classes.
   - Run `mvn -q test` in the session folder and confirm the build is green. If `mvn` isn't on the PATH, say so instead.
6. For `system-design`, create `<session>/design.excalidraw` from the empty template below. No Maven project.
7. Print the absolute path of the session folder. Remind me to open that folder (not the repo root) as the IntelliJ project and to launch `claude` from inside it.

## pom.xml template

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <groupId>interview</groupId>
    <artifactId>PROBLEM</artifactId>
    <version>1.0-SNAPSHOT</version>

    <properties>
        <maven.compiler.release>21</maven.compiler.release>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    </properties>

    <dependencies>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <version>5.13.4</version>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <version>3.14.1</version>
            </plugin>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.5.4</version>
            </plugin>
        </plugins>
    </build>
</project>
```

## SanityTest.java template

```java
package interview;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SanityTest {

    @Test
    void buildIsGreen() {
        assertTrue(true);
    }
}
```

## Empty design.excalidraw template

```json
{
  "type": "excalidraw",
  "version": 2,
  "source": "https://excalidraw.com",
  "elements": [],
  "appState": {
    "gridSize": null,
    "viewBackgroundColor": "#ffffff"
  },
  "files": {}
}
```

Create an empty `<session>/notes.md` for my personal notes.
