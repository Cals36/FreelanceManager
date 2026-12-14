@echo off
rem Run "Clean and Build" in NetBeans first. Needs WiX Toolset 3 installed.
cd /d "%~dp0"
if not exist target\app (
  echo target\app not found. Build the project first.
  exit /b 1
)
set JPACKAGE=jpackage
if defined JAVA_HOME set JPACKAGE="%JAVA_HOME%\bin\jpackage"
%JPACKAGE% --type exe --name FreelanceManager --app-version 1.0.0 --vendor Callon ^
  --input target\app --main-jar FreelanceManager-1.0-SNAPSHOT.jar ^
  --main-class com.mycompany.freelancemanager.App --dest installer ^
  --java-options --enable-native-access=ALL-UNNAMED ^
  --win-menu --win-shortcut --win-per-user-install
