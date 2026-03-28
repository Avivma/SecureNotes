# SecureNotes Project

## Session Startup
At the beginning of every session, automatically read all files in:
`D:\programing\android\projects\SecureNotes\claude_files`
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
1. Create a `.md` file with a meaningful, descriptive name based on the current conversation topic (e.g., `fix-login-crash.md`, `refactor-encryption-module.md`)
2. Write a compact summary of the conversation: decisions made, problems solved, commands used, and any important context
3. Save it to: `D:\programing\android\projects\SecureNotes\claude_files`

### "/init"
When I run `/init`, read all files in `D:\programing\android\projects\SecureNotes\claude_files`, summarize the context loaded from previous sessions, and confirm you are ready to work on SecureNotes.
