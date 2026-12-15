# Compiles and launches Acorn Hop using your installed JDK
$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$SrcDir = Join-Path $ProjectRoot "src"
$OutDir = Join-Path $ProjectRoot "out"

if (-not (Test-Path $OutDir)) {
    New-Item -ItemType Directory -Path $OutDir | Out-Null
}

# Prefer JDK 25 if installed, otherwise fall back to PATH javac/java
$Javac = "javac"
$Java = "java"
if (Test-Path "C:\Program Files\Java\jdk-25.0.2\bin\javac.exe") {
    $Javac = "C:\Program Files\Java\jdk-25.0.2\bin\javac.exe"
    $Java = "C:\Program Files\Java\jdk-25.0.2\bin\java.exe"
}

$Sources = Get-ChildItem -Path $SrcDir -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
Write-Host "Compiling $($Sources.Count) Java source files..." -ForegroundColor Cyan
& $Javac -d $OutDir $Sources

Write-Host "Launching Acorn Hop..." -ForegroundColor Green
& $Java -cp $OutDir com.acornhop.Main
