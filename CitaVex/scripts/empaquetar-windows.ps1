param(
    [string]$Maven = 'mvn.cmd',
    [switch]$SinPruebas,
    [switch]$SoloImagen,
    [switch]$SinConexion
)

$ErrorActionPreference = 'Stop'
$proyecto = Split-Path -Parent $PSScriptRoot

if ([Environment]::OSVersion.Platform -ne [PlatformID]::Win32NT) {
    throw 'El instalador de Windows debe generarse en Windows.'
}
if (-not $env:JAVA_HOME) {
    throw 'Configura JAVA_HOME con la ruta del JDK 27.'
}
$jpackage = Join-Path $env:JAVA_HOME 'bin/jpackage.exe'
if (-not (Test-Path -LiteralPath $jpackage -PathType Leaf)) {
    throw "No se encontró jpackage en $jpackage."
}
if (-not $SoloImagen -and -not (Get-Command wix.exe -ErrorAction SilentlyContinue) -and
    (-not (Get-Command candle.exe -ErrorAction SilentlyContinue) -or
     -not (Get-Command light.exe -ErrorAction SilentlyContinue))) {
    throw 'Añade WiX al PATH para generar el MSI. Usa -SoloImagen para generar la aplicación portátil.'
}

$distribucion = Join-Path $proyecto 'target/distribucion'
$trabajo = Join-Path $distribucion ('compilacion-' + [guid]::NewGuid().ToString('N'))
$entrada = Join-Path $trabajo 'jars'
$imagenes = Join-Path $trabajo 'imagen'
[void](New-Item -ItemType Directory -Path $entrada)

Push-Location $proyecto
try {
    [xml]$pom = Get-Content -LiteralPath 'pom.xml' -Raw
    $jar = "$($pom.project.artifactId)-$($pom.project.version).jar"
    $version = $pom.project.version -replace '-.*$', ''
    $opcionesMaven = @('package', 'org.apache.maven.plugins:maven-dependency-plugin:3.11.0:copy-dependencies',
        '-DincludeScope=runtime', "-DoutputDirectory=$entrada")
    if ($SinPruebas) { $opcionesMaven += '-DskipTests' }
    if ($SinConexion) { $opcionesMaven += '-o' }
    & $Maven @opcionesMaven
    if ($LASTEXITCODE -ne 0) { throw "Maven terminó con código $LASTEXITCODE." }
    Copy-Item -LiteralPath (Join-Path 'target' $jar) -Destination $entrada

    $identidad = @('--name', 'CitaVex', '--app-version', $version, '--vendor', 'CitaVex',
        '--description', 'Agenda de citas para pequenios negocios')
    $opcionesImagen = @('--type', 'app-image', '--input', $entrada, '--dest', $imagenes,
        '--main-jar', $jar, '--main-class', 'com.citavex.Launcher',
        '--add-modules', 'java.desktop,java.sql,java.naming,java.management,java.scripting,jdk.unsupported',
        '--java-options', '--enable-native-access=ALL-UNNAMED')
    & $jpackage @identidad @opcionesImagen
    if ($LASTEXITCODE -ne 0) { throw "jpackage no pudo crear la imagen. Código $LASTEXITCODE." }
    $imagen = Join-Path $imagenes 'CitaVex'
    Write-Output "Aplicación portátil: $imagen"

    if (-not $SoloImagen) {
        $opcionesMsi = @('--type', 'msi', '--app-image', $imagen, '--dest', $distribucion,
            '--win-per-user-install', '--win-menu', '--win-shortcut',
            '--win-upgrade-uuid', '9d4dbfbf-1ba3-4f4f-b645-eb680af93ce8')
        & $jpackage @identidad @opcionesMsi
        if ($LASTEXITCODE -ne 0) { throw "jpackage no pudo crear el MSI. Código $LASTEXITCODE." }
        Write-Output "Instalador: $(Join-Path $distribucion "CitaVex-$version.msi")"
    }
} finally {
    Pop-Location
}
