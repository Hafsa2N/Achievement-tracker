# Builds a single self-contained AchievementTracker.jar (FlatLaf bundled inside).
# Requires JDK 17 or newer.   Usage:  .\build.ps1
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
$flatlaf = "lib\flatlaf-3.5.4.jar"
if (Test-Path out) { Remove-Item -Recurse -Force out }
$sources = Get-ChildItem -Recurse src -Filter *.java | ForEach-Object { $_.FullName }
javac --release 17 -encoding UTF-8 -cp $flatlaf -d out $sources
if ($LASTEXITCODE -ne 0) { exit 1 }

# Unpack FlatLaf into the output so the jar runs on its own.
Push-Location out
jar xf "..\$flatlaf"
if ($LASTEXITCODE -ne 0) { Pop-Location; exit 1 }
Remove-Item -Force -ErrorAction SilentlyContinue META-INF\MANIFEST.MF
Get-ChildItem -Recurse -Filter module-info.class | Remove-Item -Force
Pop-Location

"Main-Class: tracker.Main`nMulti-Release: true`nEnable-Native-Access: ALL-UNNAMED`n" | Set-Content -Encoding ascii out\manifest.txt
jar --create --file AchievementTracker.jar --manifest out\manifest.txt -C out .
if ($LASTEXITCODE -ne 0) { exit 1 }
Write-Host "Built AchievementTracker.jar  ->  run with:  java -jar AchievementTracker.jar"
