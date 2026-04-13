# SecureNotes Project

## Session Startup
At the beginning of every session, automatically read all files in:
`D:\programing\android\projects\SecureNotes\.claude\mds`
This gives you context from previous sessions before doing anything else.

You can also run `/init` manually at any time to reload context from previous sessions.

## Build Command
To build the project, always run:
```bash
./.claude/scripts/build.sh
```
Never use gradlew directly. The build script handles the correct JAVA_HOME and Windows path setup.

- **JAVA_HOME:** `D:/Apps/jdk/jdk-17.0.15.6-hotspot`
- **Project path:** `D:/programing/android/projects/SecureNotes`
- **Build system:** Gradle (wrapped via `build.sh`)

## Custom Commands

### "create md file"
When I write **"create md file"**, do the following:
1. Base folder: `D:\programing\android\projects\SecureNotes\.claude\mds`
2. Create a parent folder named after the current git branch, with `/` replaced by `-` and no spaces (e.g., branch `v3/3.4-rich_editor` → folder `v3-3.4-rich_editor`). Create it if it doesn't exist.
3. Create a `.md` file inside that folder. File name format: `(i)<branch-sanitized>--<topic>.md` — no spaces anywhere in the name. `i` is the 1-based index of md files already in the folder + 1. Topic is a meaningful, descriptive slug based on the conversation (e.g., `fix-login-crash`).
   - Example: `(1)v3-3.4-rich_editor--fix-toolbar-bug.md`
4. The first line of the file must be a pretty timestamp in 24-hour format:
   `Created at: D/M/YYYY DDD HH:mm` (e.g., `Created at: 12/3/2026 Thurs 4:55`)
5. Then write a compact summary of the conversation: decisions made, problems solved, commands used, and important context.

### "update md file '<name>'"
When I write **"update md file '<name>'"**, do the following:
1. If no file name is provided, **stop and ask** for one.
2. Locate the file in the current branch's folder under `.claude\mds`.
3. Do NOT erase existing content — smartly append new content (new section with the new info from the current conversation).
4. Add a new modify line directly under the existing `Created at:` / `Modify(i) at:` lines, using format:
   `Modify(i) at: D/M/YYYY DDD HH:mm`
   where `i` is the next modification index (1-based). Each subsequent update adds another `Modify(i) at:` line — never overwrite previous ones.
   Example header after two modifications:
   ```
   Created at: 10/4/2026 Fri 18:30
   Modify(1) at: 11/4/2026 Sat 9:15
   Modify(2) at: 12/4/2026 Sun 14:02
   ```

### "write plan"
When writing an implementation plan, do the following:
1. Base folder: `D:\programing\android\projects\SecureNotes\.claude\plans`
2. Create a parent folder named after the current git branch, with `/` replaced by `-` and no spaces (same convention as md files).
3. Create a `.md` file inside that folder. File name format: `(i)<branch-sanitized>--<topic>.md` — no spaces anywhere in the name. `i` is the 1-based index of plan files already in the folder + 1.
   - Example: `(1)v3-3.4-rich_editor--refactor-toolbar.md`
4. The first line of the file must be a pretty timestamp in 24-hour format:
   `Created at: D/M/YYYY DDD HH:mm` (e.g., `Created at: 12/3/2026 Thurs 4:55`)
5. Then write the plan content.

## Timezone
All timestamps in md files and plan files must use **Jerusalem time** (Asia/Jerusalem, IDT UTC+3 / IST UTC+2).

### "/init"
When I run `/init`, read all files in `D:\programing\android\projects\SecureNotes\.claude\mds`, summarize the context loaded from previous sessions, and confirm you are ready to work on SecureNotes.
