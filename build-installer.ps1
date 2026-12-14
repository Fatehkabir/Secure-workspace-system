<#
.SYNOPSIS
    Builds a standalone Windows application (Keystone.exe) and optional .exe installer
    using JDK 25 jpackage.
#>
param(
    [string]$JdkHome = "C:\Program Files\Java\jdk-25.0.5",
    [string]$MvnwPath = ".\mvnw.cmd"
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $ProjectRoot

if (-not (Test-Path "$JdkHome\bin\jpackage.exe")) {
    throw "JDK 25 with jpackage.exe was not found at '$JdkHome'. Pass -JdkHome <path>."
}

$env:JAVA_HOME = $JdkHome
$env:Path = "$JdkHome\bin;$env:Path"

# Fall back to the sibling workspace mvnw.cmd if local wrapper properties are absent
if (-not (Test-Path "$ProjectRoot\.mvn\wrapper\maven-wrapper.properties")) {
    $fallbackMvnw = "c:\Users\HP\Downloads\SEW1-updated\Secure-workspace-system-main\mvnw.cmd"
    if (Test-Path $fallbackMvnw) {
        $MvnwPath = $fallbackMvnw
    }
}

Write-Host "==> 1. Packaging application and copying runtime dependencies..." -ForegroundColor Cyan
& $MvnwPath package -DskipTests
if ($LASTEXITCODE -ne 0) {
    throw "Maven package failed with exit code $LASTEXITCODE."
}

$InputDir = Join-Path $ProjectRoot "target\installer-input"
$MainJar = Join-Path $ProjectRoot "target\exam-workspace-0.1.0.jar"
$DistDir = Join-Path $ProjectRoot "target\dist"

Copy-Item $MainJar -Destination $InputDir -Force

if (Test-Path $DistDir) {
    Remove-Item $DistDir -Recurse -Force
}
New-Item -ItemType Directory -Path $DistDir | Out-Null

$CommonArgs = @(
    "--name", "Keystone",
    "--app-version", "0.1.0",
    "--vendor", "Keystone Exam Workspace",
    "--description", "Secure Exam Workspace for Teachers and Students",
    "--icon", (Join-Path $ProjectRoot "keystone.ico"),
    "--input", $InputDir,
    "--main-jar", "exam-workspace-0.1.0.jar",
    "--main-class", "com.examworkspace.Launcher",
    "--dest", $DistDir,
    "--java-options", "--enable-native-access=javafx.graphics",
    "--java-options", "--enable-native-access=com.sun.jna",
    "--java-options", "-Xmx512m"
)

Write-Host "==> 2. Building standalone portable Windows app (Keystone.exe)..." -ForegroundColor Cyan
& "$JdkHome\bin\jpackage.exe" --type app-image @CommonArgs
if ($LASTEXITCODE -ne 0) {
    throw "jpackage app-image failed with exit code $LASTEXITCODE."
}

Write-Host "    Portable app created at: $DistDir\Keystone\Keystone.exe" -ForegroundColor Green

# Check for WiX Toolset (v3 candle.exe or v4/v5 wix.exe) to build a .exe installer
$hasWix = (Get-Command "wix.exe" -ErrorAction SilentlyContinue) -or (Get-Command "candle.exe" -ErrorAction SilentlyContinue)
if ($hasWix) {
    Write-Host "==> 3. WiX Toolset detected! Building Windows .exe installer..." -ForegroundColor Cyan
    & "$JdkHome\bin\jpackage.exe" --type exe @CommonArgs `
        --win-dir-chooser `
        --win-menu `
        --win-menu-group "Keystone" `
        --win-shortcut
    if ($LASTEXITCODE -ne 0) {
        throw "jpackage exe installer failed with exit code $LASTEXITCODE."
    }
    Write-Host "    Windows installer created in: $DistDir\Keystone-0.1.0.exe" -ForegroundColor Green
} else {
    Write-Host "==> 3. Skipping .exe installer (WiX Toolset not found on PATH)." -ForegroundColor Yellow
    Write-Host "    Portable Keystone.exe is ready! To also build Keystone-0.1.0.exe installer," -ForegroundColor Yellow
    Write-Host "    install WiX Toolset (see INSTALLATION_GUIDE.md) and re-run this script." -ForegroundColor Yellow
}
