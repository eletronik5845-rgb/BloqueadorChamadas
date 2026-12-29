@echo off
rem Compila, roda os testes e gera o APK de debug em APKs\
if exist "%USERPROFILE%\android-sdk\jdk21" set JAVA_HOME=%USERPROFILE%\android-sdk\jdk21
cd /d "%~dp0"
set GRADLE=gradlew.bat
if exist ferramentas\gradle-8.11.1\bin\gradle.bat set GRADLE=ferramentas\gradle-8.11.1\bin\gradle.bat
call %GRADLE% --no-daemon :app:testDebugUnitTest :app:assembleDebug || exit /b 1
if not exist APKs mkdir APKs
copy /y app\build\outputs\apk\debug\app-debug.apk APKs\BloqueadorChamadas-v1.2.0-debug.apk
