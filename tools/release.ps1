<#
.SYNOPSIS
  Saca una versión nueva de Flacker en GitHub: sube el número de versión, compila el APK y el zip de
  Windows, hace commit + tag y publica el release. Las apps instaladas (3.4 o más nueva) la detectan
  y se actualizan solas.

.DESCRIPTION
  Antes de correrlo:
    1. Todo lo de la versión ya con commit en main.
    2. En CHANGELOG.md, hasta arriba, la sección "- **vX.Y**:" con las novedades (son las notas del release).

  La llave para firmar el APK se queda en esta PC (la usa Gradle como siempre).

.EXAMPLE
  .\tools\release.ps1 3.5 "Calificaciones con estrellas"

.EXAMPLE
  .\tools\release.ps1 3.5 "Calificaciones con estrellas" -DryRun
  Compila y arma los archivos para revisarlos, sin commit, push ni release.
#>
param(
    [Parameter(Mandatory = $true)] [ValidatePattern('^\d+\.\d+(\.\d+)?$')] [string] $Version,
    [Parameter(Mandatory = $true)] [string] $Title,
    [switch] $DryRun
)
$ErrorActionPreference = 'Stop'
$repo = 'Mapka21/flacker'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root
$tag = "v$Version"

function Fail([string] $m) { Write-Host "ERROR: $m" -ForegroundColor Red; exit 1 }
function Step([string] $m) { Write-Host "`n== $m" -ForegroundColor Cyan }
function Read-Text([string] $p) { [IO.File]::ReadAllText((Join-Path $root $p)) }
function Write-Text([string] $p, [string] $t) { [IO.File]::WriteAllText((Join-Path $root $p), $t, (New-Object Text.UTF8Encoding $false)) }

# ------------------------------------------------------------------ 1. revisiones
Step "Revisando el repo"
if ((git branch --show-current) -ne 'main') { Fail 'Hay que estar en la rama main.' }
$dirty = @(git status --porcelain | Where-Object { $_ -notmatch '^\?\?' })
if ($dirty.Count -gt 0) { Fail ("Hay cambios sin commit:`n" + ($dirty -join "`n")) }
git fetch -q origin
if ([int](git rev-list --count HEAD..origin/main) -gt 0) { Fail 'GitHub tiene commits que no tienes: haz git pull primero.' }
if (git tag -l $tag) { Fail "El tag $tag ya existe." }
$ErrorActionPreference = 'Continue'   # gh escribe a stderr cuando no existe; eso no es un error aquí
gh release view $tag -R $repo *> $null
$exists = $LASTEXITCODE -eq 0
$ErrorActionPreference = 'Stop'
if ($exists) { Fail "El release $tag ya existe en GitHub." }

$changelog = Read-Text 'CHANGELOG.md'
$section = [regex]::Match($changelog, "(?ms)^- \*\*$([regex]::Escape($tag))\*\*:[ \t]*\r?\n(.*?)(?=^- \*\*v|\z)")
if (-not $section.Success) { Fail "Falta la sección '- **$tag**:' en CHANGELOG.md (son las notas del release)." }
$notes = (($section.Groups[1].Value -split "\r?\n") | ForEach-Object { $_ -replace '^  ', '' }) -join "`n"
$notes = $notes.Trim() + "`n`n**Descargas:** ``Flacker.apk`` (Android) · ``Flacker-Windows.zip`` (descomprime y abre ``Flacker.exe``). Desde la 3.4, Flacker avisa y se actualiza sola."

# ------------------------------------------------------------------ 2. número de versión (app, PC)
Step "Versión $Version"
$app = Read-Text 'app/build.gradle.kts'
$code = [int][regex]::Match($app, 'versionCode = (\d+)').Groups[1].Value
$currentName = [regex]::Match($app, 'versionName = "([^"]+)"').Groups[1].Value
$pkgVersion = if ($Version.Split('.').Count -eq 2) { "$Version.0" } else { $Version }
$bumped = $currentName -ne $Version
if ($bumped) {
    $app = $app -replace 'versionCode = \d+', "versionCode = $($code + 1)" -replace 'versionName = "[^"]+"', "versionName = `"$Version`""
    Write-Text 'app/build.gradle.kts' $app
    Write-Host "Android: $currentName ($code) -> $Version ($($code + 1))"
} else {
    Write-Host "Android ya está en $Version ($code)"
}
Write-Text 'desktop/build.gradle.kts' ((Read-Text 'desktop/build.gradle.kts') -replace 'packageVersion = "[^"]+"', "packageVersion = `"$pkgVersion`"")
$mainKt = 'desktop/src/main/kotlin/com/marco/audiopro/desktop/Main.kt'
Write-Text $mainKt ((Read-Text $mainKt) -replace 'override val versionName = "[^"]+"', "override val versionName = `"$Version`"")

# ------------------------------------------------------------------ 3. compilar
Step "Pruebas y compilación (unos minutos)"
if (-not $env:JAVA_HOME) {
    $jdk = Join-Path $env:LOCALAPPDATA 'Android\jdk17'
    if (Test-Path $jdk) { $env:JAVA_HOME = $jdk }
}
& .\gradlew.bat --console=plain --max-workers=2 :shared:desktopTest :desktop:createDistributable :app:assembleRelease
if ($LASTEXITCODE -ne 0) { Fail 'Falló la compilación o una prueba (los cambios de versión siguen sin commit).' }

# Dónde deja Gradle lo compilado (local.properties puede moverlo fuera del repo).
$buildRoot = $null
if (Test-Path 'local.properties') {
    $line = Get-Content 'local.properties' | Where-Object { $_ -match '^\s*marco\.buildRoot\s*=' } | Select-Object -First 1
    if ($line) { $buildRoot = ($line -replace '^[^=]*=\s*', '') -replace '\\:', ':' -replace '\\\\', '\' }
}
$winDir = if ($buildRoot) { Join-Path $buildRoot 'desktop\compose\binaries\main\app\Flacker' } else { Join-Path $root 'desktop\build\compose\binaries\main\app\Flacker' }
$apkSrc = if ($buildRoot) { Join-Path $buildRoot 'app\outputs\apk\release\app-release.apk' } else { Join-Path $root 'app\build\outputs\apk\release\app-release.apk' }
if (-not (Test-Path (Join-Path $winDir 'Flacker.exe'))) { Fail "No encontré Flacker.exe en $winDir" }
if (-not (Test-Path $apkSrc)) { Fail "No encontré el APK en $apkSrc" }

# ------------------------------------------------------------------ 4. archivos del release
Step "Armando Flacker.apk y Flacker-Windows.zip"
$out = Join-Path $env:TEMP "flacker-release\$tag"
if (Test-Path $out) { Remove-Item $out -Recurse -Force -Confirm:$false }
New-Item -ItemType Directory -Force $out | Out-Null
$apk = Join-Path $out 'Flacker.apk'
$zip = Join-Path $out 'Flacker-Windows.zip'
Copy-Item $apkSrc $apk

$signer = Get-ChildItem (Join-Path $env:LOCALAPPDATA 'Android\Sdk\build-tools') -Directory -ErrorAction SilentlyContinue |
    Sort-Object Name -Descending | ForEach-Object { Join-Path $_.FullName 'apksigner.bat' } | Where-Object { Test-Path $_ } | Select-Object -First 1
if ($signer) {
    & $signer verify $apk
    if ($LASTEXITCODE -ne 0) { Fail 'El APK no está bien firmado: no se podría instalar encima de la versión anterior.' }
    Write-Host 'APK firmado'
} else {
    Write-Host 'No encontré apksigner; no se revisó la firma del APK.' -ForegroundColor Yellow
}

# tar (de Windows) hace un zip normal con la carpeta Flacker\ adentro; la app busca Flacker.exe ahí.
tar.exe -a -c -f $zip -C (Split-Path $winDir -Parent) 'Flacker'
if ($LASTEXITCODE -ne 0) { Fail 'No se pudo hacer el zip.' }
if (-not (tar.exe -tf $zip | Where-Object { $_ -eq 'Flacker/Flacker.exe' })) { Fail 'El zip no trae Flacker/Flacker.exe' }
$notesFile = Join-Path $out 'notas.md'
[IO.File]::WriteAllText($notesFile, $notes, (New-Object Text.UTF8Encoding $false))
Get-ChildItem $out | ForEach-Object { '{0,-22} {1,8:N1} MB' -f $_.Name, ($_.Length / 1MB) }

if ($DryRun) {
    Write-Host "`nModo de prueba: nada se publicó. Archivos en $out" -ForegroundColor Yellow
    if ($bumped) { Write-Host 'Los cambios de versión quedaron sin commit (git checkout -- . para quitarlos).' -ForegroundColor Yellow }
    exit 0
}

# ------------------------------------------------------------------ 5. commit, tag y release
Step "Publicando $tag en GitHub"
# git y gh escriben su avance a stderr: no es error (se revisa $LASTEXITCODE).
$ErrorActionPreference = 'Continue'
git add app/build.gradle.kts desktop/build.gradle.kts $mainKt
git diff --cached --quiet
if ($LASTEXITCODE -ne 0) { git commit -q -m "chore: versión $Version" }
git tag -a $tag -m "$tag — $Title"
git push origin main
if ($LASTEXITCODE -ne 0) { Fail 'No se pudo hacer push de main.' }
git push origin $tag
if ($LASTEXITCODE -ne 0) { Fail 'No se pudo subir el tag.' }
gh release create $tag $apk $zip -R $repo --title "$tag — $Title" --notes-file $notesFile --latest
if ($LASTEXITCODE -ne 0) { Fail 'No se pudo crear el release (el tag ya está en GitHub: créalo a mano o bórralo y repite).' }
Write-Host "`nListo: https://github.com/$repo/releases/tag/$tag" -ForegroundColor Green
