#!/bin/bash
# Usage: build.sh [gradle tasks...]   (default: assembleDebug)
cd "D:/programing/android/projects/SecureNotes" || exit 1
TASKS=("$@")
[ ${#TASKS[@]} -eq 0 ] && TASKS=(assembleDebug)
JAVA_HOME="D:/Apps/jdk/jdk-17.0.15.6-hotspot" ./gradlew "${TASKS[@]}" 2>&1 | tail -80
