# Auto-updater for StaTech Industry 2: Exodus (Prism Launcher Pre-launch)
# Checks GitHub Releases (Arresok/Exodus) for a newer Exodus-client.zip.
# Safely updates modpack folders without touching saves/, options.txt, servers.dat, screenshots/, or journeymap/.
# If you want to keep personal client-only mods inside mods/, list their filenames (wildcards allowed)
# one per line in ".exodus-keep.txt" inside your minecraft/ folder.

param(
    [string]$GameDir = ""
)

$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

# Resolve minecraft/ directory
if (-not $GameDir) {
    if ($env:INST_MC_DIR -and (Test-Path $env:INST_MC_DIR)) {
        $GameDir = $env:INST_MC_DIR
    } else {
        $GameDir = $PSScriptRoot
    }
}
$GameDir = [System.IO.Path]::GetFullPath($GameDir)

$VersionFile = Join-Path $GameDir ".exodus-version"
$KeepFile    = Join-Path $GameDir ".exodus-keep.txt"
$ApiUrl      = "https://api.github.com/repos/Arresok/Exodus/releases/latest"

Write-Host "[Exodus Updater] Game dir: $GameDir" -ForegroundColor Cyan

# Check latest release on GitHub
try {
    $Headers = @{ "User-Agent" = "Exodus-Prism-Updater/1.0" }
    $Release = Invoke-RestMethod -Uri $ApiUrl -Headers $Headers -TimeoutSec 15
} catch {
    Write-Host "[Exodus Updater] Could not reach GitHub ($($_.Exception.Message)). Starting game as-is." -ForegroundColor Yellow
    exit 0
}

$LatestTag = $Release.tag_name
$Asset = $Release.assets | Where-Object { $_.name -eq "Exodus-client.zip" } | Select-Object -First 1

if (-not $LatestTag -or -not $Asset) {
    Write-Host "[Exodus Updater] No Exodus-client.zip found in latest release. Skipping update." -ForegroundColor Yellow
    exit 0
}

$CurrentTag = if (Test-Path $VersionFile) { (Get-Content $VersionFile -Raw).Trim() } else { "" }

if ($CurrentTag -eq $LatestTag) {
    Write-Host "[Exodus Updater] Up to date ($LatestTag)." -ForegroundColor Green
    exit 0
}

Write-Host "[Exodus Updater] Update found: $(if ($CurrentTag) { $CurrentTag } else { 'none' }) -> $LatestTag" -ForegroundColor Yellow
Write-Host "[Exodus Updater] Downloading Exodus-client.zip ($([math]::Round($Asset.size / 1MB, 1)) MB)..." -ForegroundColor Cyan

$TmpZip     = Join-Path $env:TEMP ("Exodus-client-$LatestTag.zip")
$TmpExtract = Join-Path $env:TEMP ("Exodus-extract-$LatestTag")

try {
    if (Test-Path $TmpExtract) { Remove-Item -Recurse -Force $TmpExtract }

    # Download with resume (-C -), connect timeout, and stall timeout so it never hangs forever
    $Curl = Get-Command curl.exe -ErrorAction SilentlyContinue
    if ($Curl) {
        & curl.exe -L -C - --fail --connect-timeout 20 --speed-limit 10240 --speed-time 30 --retry 3 --retry-delay 2 -o $TmpZip $Asset.browser_download_url
        if ($LASTEXITCODE -ne 0) { throw "curl.exe failed with exit code $LASTEXITCODE" }
    } else {
        Invoke-WebRequest -Uri $Asset.browser_download_url -OutFile $TmpZip -Headers $Headers -UseBasicParsing -TimeoutSec 600
    }

    Write-Host "[Exodus Updater] Extracting..." -ForegroundColor Cyan
    Expand-Archive -Path $TmpZip -DestinationPath $TmpExtract -Force

    # Load optional list of personal mods to preserve in mods/
    $KeepPatterns = @()
    if (Test-Path $KeepFile) {
        $KeepPatterns = Get-Content $KeepFile | ForEach-Object { $_.Trim() } | Where-Object { $_ -and -not $_.StartsWith("#") }
    }

    # Mirror mods/ (removes deleted/outdated mods, keeps patterns in .exodus-keep.txt)
    $ModsSrc = Join-Path $TmpExtract "mods"
    $ModsDst = Join-Path $GameDir "mods"
    if (Test-Path $ModsSrc) {
        Write-Host "[Exodus Updater] Syncing mods/..." -ForegroundColor Cyan
        $RoboArgs = @($ModsSrc, $ModsDst, "/MIR", "/NFL", "/NDL", "/NJH", "/NJS", "/NP", "/R:2", "/W:1")
        if ($KeepPatterns.Count -gt 0) {
            $RoboArgs += "/XF"
            $RoboArgs += $KeepPatterns
        }
        & robocopy @RoboArgs | Out-Null
        if ($LASTEXITCODE -ge 8) { throw "robocopy mods failed ($LASTEXITCODE)" }
    }

    # Sync kubejs/ and defaultconfigs/ cleanly (/MIR so removed scripts are cleaned up)
    foreach ($Folder in @("kubejs", "defaultconfigs")) {
        $Src = Join-Path $TmpExtract $Folder
        $Dst = Join-Path $GameDir $Folder
        if (Test-Path $Src) {
            Write-Host "[Exodus Updater] Syncing $Folder/..." -ForegroundColor Cyan
            & robocopy $Src $Dst /MIR /NFL /NDL /NJH /NJS /NP /R:2 /W:1 | Out-Null
            if ($LASTEXITCODE -ge 8) { throw "robocopy $Folder failed ($LASTEXITCODE)" }
        }
    }

    # Update config/, tacz/, shaderpacks/, resourcepacks/ without deleting personal additions (/E)
    foreach ($Folder in @("config", "tacz", "shaderpacks", "resourcepacks")) {
        $Src = Join-Path $TmpExtract $Folder
        $Dst = Join-Path $GameDir $Folder
        if (Test-Path $Src) {
            Write-Host "[Exodus Updater] Updating $Folder/..." -ForegroundColor Cyan
            & robocopy $Src $Dst /E /NFL /NDL /NJH /NJS /NP /R:2 /W:1 | Out-Null
            if ($LASTEXITCODE -ge 8) { throw "robocopy $Folder failed ($LASTEXITCODE)" }
        }
    }

    Set-Content -Path $VersionFile -Value $LatestTag -NoNewline -Encoding UTF8
    Write-Host "[Exodus Updater] Successfully updated to $LatestTag!" -ForegroundColor Green
} catch {
    Write-Host "[Exodus Updater] Update failed: $($_.Exception.Message)" -ForegroundColor Red
    Write-Host "[Exodus Updater] Starting game without applying partial changes." -ForegroundColor Yellow
} finally {
    if (Test-Path $TmpZip)     { Remove-Item -Force $TmpZip -ErrorAction SilentlyContinue }
    if (Test-Path $TmpExtract) { Remove-Item -Recurse -Force $TmpExtract -ErrorAction SilentlyContinue }
}

exit 0
