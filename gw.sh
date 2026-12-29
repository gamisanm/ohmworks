#!/bin/bash
# Runs Gradle for the 1.20.1 port through an ASCII-only path.
# ForgeGradle 7 starts helper JVMs and passes paths on their command lines; the Java launcher on Windows
# turns Cyrillic in those paths into "?", so the user folder (C:\Users\<Cyrillic>) breaks the build.
# The parent folder is mapped to drive O: with subst, and Gradle's home lives under it.
# Usage: ./gw.sh <gradle args...>
HERE="$(cd "$(dirname "$0")" && pwd -W)"
PARENT="$(dirname "$HERE")"
if ! cmd //c "if exist O:\\ohmworks-1.20.1\\gw.sh (exit 0) else (exit 1)"; then
    # PowerShell takes the parent folder from its own working directory: a Cyrillic path passed as an argument
    # through cmd gets mangled by the code page.
    (cd "$PARENT" && powershell.exe -NoProfile -Command 'subst O: (Get-Location).ProviderPath') || exit 1
fi
export JAVA_HOME="C:/Program Files/Java/jdk-21.0.11"
export GRADLE_USER_HOME="O:\\gradle-home"
cd /o/ohmworks-1.20.1 || exit 1
exec ./gradlew "$@"
