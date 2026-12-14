# Gera o pacote portatil do e-SUS Backup: dist\eSUS-Backup-<versao>.zip
#
# Etapas: (1) compila o JAR com Maven, (2) monta o programa com Java embutido (jpackage),
# (3) compacta a pasta do programa e o LEIA-ME em um ZIP. Nao ha instalador: o usuario
# extrai a pasta e abre "eSUS Backup.exe".
#
# Uso (PowerShell, na pasta do projeto):
#   powershell -ExecutionPolicy Bypass -File .\build.ps1
#
# Requisitos: JDK 17+ (com jpackage) e Maven 3.8+.
# Os caminhos sao detectados automaticamente; para forcar, defina JAVA_HOME ou MAVEN_HOME.

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
Set-Location $root

function Find-Tool([string]$label, [string[]]$candidates) {
    foreach ($c in $candidates) {
        if ($c -and (Test-Path $c)) { return (Resolve-Path $c | Select-Object -First 1).Path }
    }
    throw "$label nao encontrado. Verifique a instalacao ou defina a variavel de ambiente correspondente."
}

$jdk = Find-Tool 'JDK 17 (jpackage)' @(
    $(if ($env:JAVA_HOME) { $env:JAVA_HOME }),
    "$env:LOCALAPPDATA\Programs\Temurin-17",
    "C:\Program Files\Eclipse Adoptium\jdk-17*"
)
if (-not (Test-Path "$jdk\bin\jpackage.exe")) { throw "jpackage.exe nao encontrado em $jdk\bin. Use um JDK 17 ou superior." }
$env:JAVA_HOME = $jdk

$mvn = Find-Tool 'Maven' @(
    $(if ($env:MAVEN_HOME) { "$env:MAVEN_HOME\bin\mvn.cmd" }),
    "$env:LOCALAPPDATA\Programs\Apache-Maven-3.10.3\bin\mvn.cmd",
    $((Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source)
)

# Versao lida do pom.xml (unica fonte).
$version = ([xml](Get-Content "$root\pom.xml" -Raw)).project.version
if ($version -notmatch '^\d+(\.\d+){0,3}$') { throw "Versao '$version' do pom.xml precisa ser numerica (ex.: 1.0.0)." }
Write-Host "==> e-SUS Backup $version" -ForegroundColor Cyan

# 1) JAR com dependencias. Usa o repositorio local em target\maven-repository quando existir (modo offline).
Write-Host "==> Compilando com Maven..." -ForegroundColor Cyan
$mvnArgs = @('-q', 'package')
if (Test-Path "$root\target\maven-repository") { $mvnArgs = @('-o', "-Dmaven.repo.local=$root\target\maven-repository") + $mvnArgs }
& $mvn @mvnArgs
if ($LASTEXITCODE -ne 0) { throw "Falha na compilacao Maven." }
$jar = "esus-backup-transfer-$version.jar"
if (-not (Test-Path "$root\target\$jar")) { throw "JAR nao encontrado: target\$jar" }

# 2) Programa com Java reduzido embutido.
$work = "$root\target\package"
if (Test-Path $work) { Remove-Item -Recurse -Force $work }
New-Item -ItemType Directory -Force "$work\input" | Out-Null
Copy-Item "$root\target\$jar" "$work\input\"

# Modulos: os indicados pelo jdeps + TLS moderno (Google Drive), charsets/idiomas e acessibilidade.
$modules = @(
    'java.base', 'java.compiler', 'java.desktop', 'java.logging', 'java.naming', 'java.prefs',
    'java.security.jgss', 'java.sql', 'jdk.httpserver', 'jdk.unsupported',
    'jdk.crypto.ec', 'jdk.charsets', 'jdk.localedata', 'jdk.accessibility', 'jdk.zipfs'
) -join ','

Write-Host "==> Montando o programa com Java embutido (jpackage)..." -ForegroundColor Cyan
& "$jdk\bin\jpackage.exe" `
    --type app-image `
    --name 'eSUS Backup' `
    --app-version $version `
    --vendor 'Junior Menezes' `
    --description 'Gera e envia backups do e-SUS' `
    --copyright 'Junior Menezes - Licenca MIT' `
    --icon "$root\backup-postgres.ico" `
    --input "$work\input" `
    --main-jar $jar `
    --main-class br.gov.esus.backup.Main `
    --add-modules $modules `
    --jlink-options '--strip-debug --no-man-pages --no-header-files --compress=2' `
    --java-options '-Dfile.encoding=UTF-8' `
    --dest "$work\image"
if ($LASTEXITCODE -ne 0) { throw "Falha no jpackage." }

# 3) ZIP com a pasta "eSUS Backup" (programa + LEIA-ME + licenca).
Write-Host "==> Gerando o ZIP..." -ForegroundColor Cyan
$appDir = "$work\image\eSUS Backup"
Copy-Item "$root\installer\LEIA-ME.txt" "$appDir\LEIA-ME.txt"
Copy-Item "$root\LICENSE" "$appDir\LICENSE.txt"

New-Item -ItemType Directory -Force "$root\dist" | Out-Null
$zip = "$root\dist\eSUS-Backup-$version.zip"
if (Test-Path $zip) { Remove-Item -Force $zip }
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
# Entradas com "/" (padrao ZIP) dentro da pasta "eSUS Backup". O ZipFile.CreateFromDirectory do
# Windows PowerShell 5.1 grava "\", que alguns descompactadores nao reconhecem como pastas.
$archive = [IO.Compression.ZipFile]::Open($zip, [IO.Compression.ZipArchiveMode]::Create)
try {
    $baseLength = (Resolve-Path $appDir).Path.Length + 1
    foreach ($file in Get-ChildItem $appDir -Recurse -File) {
        $entryName = 'eSUS Backup/' + $file.FullName.Substring($baseLength).Replace('\', '/')
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $file.FullName, $entryName,
            [IO.Compression.CompressionLevel]::Optimal) | Out-Null
    }
} finally {
    $archive.Dispose()
}

$item = Get-Item $zip
Write-Host ("==> Pronto: {0} ({1:N1} MB)" -f $item.FullName, ($item.Length / 1MB)) -ForegroundColor Green
