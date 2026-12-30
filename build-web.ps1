# Builds the browser-playable AcornHop.jar (Java 17 bytecode) inside docs/ for GitHub Pages
$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$SrcDir = Join-Path $ProjectRoot "src"
$WebOutDir = Join-Path $ProjectRoot "out-web"
$DocsDir = Join-Path $ProjectRoot "docs"
$JarPath = Join-Path $DocsDir "AcornHop.jar"

if (Test-Path $WebOutDir) {
    Remove-Item -Recurse -Force $WebOutDir
}
New-Item -ItemType Directory -Path $WebOutDir | Out-Null
if (-not (Test-Path $DocsDir)) {
    New-Item -ItemType Directory -Path $DocsDir | Out-Null
}

$Javac = "javac"
$Jar = "jar"
if (Test-Path "C:\Program Files\Java\jdk-25.0.2\bin\javac.exe") {
    $Javac = "C:\Program Files\Java\jdk-25.0.2\bin\javac.exe"
    $Jar = "C:\Program Files\Java\jdk-25.0.2\bin\jar.exe"
}

$Sources = Get-ChildItem -Path $SrcDir -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
Write-Host "Compiling $($Sources.Count) Java source files for browser (Java 17)..." -ForegroundColor Cyan
& $Javac --release 17 -Xlint:all -d $WebOutDir $Sources

Write-Host "Packaging $JarPath..." -ForegroundColor Cyan
& $Jar --create --file $JarPath --main-class com.acornhop.Main -C $WebOutDir .

Remove-Item -Recurse -Force $WebOutDir
$SizeKb = [Math]::Round((Get-Item $JarPath).Length / 1KB, 1)
Write-Host "Ready! Built docs/AcornHop.jar ($SizeKb KB)" -ForegroundColor Green
