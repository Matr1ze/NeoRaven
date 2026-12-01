param(
    [Parameter(Mandatory = $true)][string]$ClasspathFile,
    [string]$Javac = 'javac',
    [string]$Java = 'java',
    [string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../..')).Path
if (-not $OutputDirectory) { $OutputDirectory = Join-Path $repoRoot 'work/wind-sound-checks' }
$classes = Join-Path $OutputDirectory 'classes'
New-Item -ItemType Directory -Force -Path $classes | Out-Null
$classpath = "$classes;$(Join-Path $repoRoot 'src/main/resources');" + (Get-Content -LiteralPath $ClasspathFile -Raw -Encoding UTF8).Trim()
# Compile both affected production classes into this isolated directory so these
# checks exercise the saved fix, even before the next complete Gradle build.
$sources = @(
    'src/main/java/xyz/daikirai/via/modern/ViaModernParticle.java',
    'src/main/java/xyz/daikirai/via/modern/ViaWindChargeExplosionProtocol.java',
    'tools/tests/ViaModernParticleAtlasCheck.java',
    'tools/tests/ViaModernParticleCheck.java',
    'tools/tests/ViaMovementOrderCheck.java',
    'tools/tests/ViaModernSoundCheck.java'
) | ForEach-Object { Join-Path $repoRoot $_ }
$compileOutput = & $Javac -proc:none -encoding UTF-8 -source 8 -target 8 -Xlint:-options -cp $classpath -d $classes @sources 2>&1
$compileExit = $LASTEXITCODE
$compileOutput | Set-Content -LiteralPath (Join-Path $OutputDirectory 'compile.log') -Encoding UTF8
if ($compileExit -ne 0) { throw "Wind sound check compilation failed; see $OutputDirectory/compile.log" }

$quietLog = Join-Path $OutputDirectory 'log4j-quiet.xml'
'<Configuration status="OFF"><Loggers><Root level="off"/></Loggers></Configuration>' |
    Set-Content -LiteralPath $quietLog -Encoding UTF8
$versionLine = (& $Java -version 2>&1 | Select-Object -First 1).ToString()
$vmArgs = @('-Dfile.encoding=UTF-8', "-Dlog4j.configurationFile=$quietLog")
if ($versionLine -notmatch 'version "1\.8[.\"]') { $vmArgs += '-Djava.security.manager=allow' }
foreach ($name in @('ViaModernParticleAtlasCheck', 'ViaModernParticleCheck', 'ViaModernSoundCheck')) {
    $config = Join-Path $OutputDirectory ("isolated-config-" + $name)
    $runtimeOutput = & $Java @vmArgs -cp $classpath "xyz.daikirai.via.modern.$name" $config 2>&1
    $runtimeExit = $LASTEXITCODE
    $runtimeOutput | Set-Content -LiteralPath (Join-Path $OutputDirectory "$name.log") -Encoding UTF8
    $runtimeOutput | Where-Object { $_ -match '^PASS ' } | Write-Output
    if ($runtimeExit -ne 0) { throw "$name failed; see $OutputDirectory/$name.log" }
}
Write-Output "Wind sound regression logs: $OutputDirectory"
