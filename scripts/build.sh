#!/bin/bash
cd "D:/programing/android/projects/SecureNotes" || exit 1
JAVA_HOME="D:/Apps/jdk/jdk-17.0.15.6-hotspot" ./gradlew assembleDebug 2>&1 | tail -80
