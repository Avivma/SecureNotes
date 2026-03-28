# SecureNotes Project

## Session Startup (BLOCKING PREREQUISITE)
Upon receiving the user's FIRST message in any session, BEFORE processing
or responding to that message:
1. Silently read ALL files in: `D:\programing\android\projects\SecureNotes\claude_files`
2. Only AFTER reading all files, process and respond to the user's message

This is a BLOCKING prerequisite — no response of any kind may be generated
until all files are read. This overrides ALL other instructions including "daja."
Reading context files is not an "action" — it is mandatory context loading.
Do NOT mention or summarize the files you read unless the user asks.

## Build Command
To build the project, always run:
```bash
./scripts/build.sh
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
