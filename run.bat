@echo off
setlocal enabledelayedexpansion
set "ROOT=%~dp0"
if not exist "%ROOT%out" mkdir "%ROOT%out"

set "JAVAC=javac"
set "JAVA=java"
if exist "C:\Program Files\Java\jdk-25.0.2\bin\javac.exe" (
    set "JAVAC=C:\Program Files\Java\jdk-25.0.2\bin\javac.exe"
    set "JAVA=C:\Program Files\Java\jdk-25.0.2\bin\java.exe"
)

echo Compiling Acorn Hop...
dir /s /b "%ROOT%src\*.java" > "%ROOT%out\sources.txt"
"%JAVAC%" -d "%ROOT%out" @"%ROOT%out\sources.txt"
if errorlevel 1 exit /b 1

echo Launching Acorn Hop...
"%JAVA%" -cp "%ROOT%out" com.acornhop.Main
