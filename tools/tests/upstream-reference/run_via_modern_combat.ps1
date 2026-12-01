param(
    [string]$ClasspathFile,
    [string]$OracleJar,
    [string]$Javac = 'javac',
    [string[]]$JavaRuntimes = @('java'),
    [string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../..')).Path
if (-not $ClasspathFile) {
    $ClasspathFile = Join-Path $repoRoot 'work/hit-latency-20261127/kb-check-classpath.txt'
}
if (-not $OracleJar) {
    $OracleJar = Join-Path $env:APPDATA '.minecraft/versions/26.3/26.3.jar'
}
if (-not (Test-Path -LiteralPath $OracleJar)) { throw "Missing official 26.3 oracle jar: $OracleJar" }
if (-not $OutputDirectory) {
    $OutputDirectory = Join-Path $repoRoot 'work/hit-kb-20261128/combat-tests'
}
$classes = Join-Path $OutputDirectory 'classes'
New-Item -ItemType Directory -Force -Path $classes | Out-Null
$classpath = "$classes;" + (Get-Content -LiteralPath $ClasspathFile -Raw).Trim()
$sources = @(
    'src/main/java/xyz/daikirai/via/modern/ViaClient.java',
    'src/main/java/xyz/daikirai/via/modern/ViaModernVelocityProtocol.java',
    'src/main/java/xyz/daikirai/module/modules/network/KnockbackOptimization.java',
    'src/main/java/xyz/daikirai/utils/network/DeferredActionQueue.java',
    'src/main/java/xyz/daikirai/utils/network/ClientTaskCheckpoint.java',
    'src/main/java/xyz/daikirai/mixin/via/client/MixinNetHandlerPlayClient.java',
    'src/main/java/xyz/daikirai/mixin/via/entity/MixinEntityPlayerKeepSprint.java',
    'tools/tests/ViaModernCombatCheck.java',
    'tools/tests/ViaMovementOrderCheck.java'
) | ForEach-Object { Join-Path $repoRoot $_ }
$compileArgs = @('-proc:none', '-encoding', 'UTF-8', '-source', '8', '-target', '8',
    '-Xlint:-options', '-cp', $classpath, '-d', $classes) + $sources
$compileOutput = & $Javac @compileArgs 2>&1
$compileExit = $LASTEXITCODE
$compileOutput | Set-Content -LiteralPath (Join-Path $OutputDirectory 'compile.log') -Encoding UTF8
if ($compileExit -ne 0) { throw "Combat compilation failed: $compileOutput" }

$quietLog = Join-Path $OutputDirectory 'log4j-quiet.xml'
'<Configuration status="OFF"><Loggers><Root level="off"/></Loggers></Configuration>' |
    Set-Content -LiteralPath $quietLog -Encoding UTF8
for ($i = 0; $i -lt $JavaRuntimes.Count; $i++) {
    $java = $JavaRuntimes[$i]
    $log = Join-Path $OutputDirectory "runtime-$i.log"
    # Separate Via configuration for every runtime, away from the user's active profile.
    $fixtureConfig = Join-Path $OutputDirectory "config-runtime-$i"
    $runArgs = @('-Dfile.encoding=UTF-8',
        "-Dlog4j.configurationFile=$quietLog", '-cp', $classpath,
        'xyz.daikirai.via.modern.ViaModernCombatCheck', $OracleJar, $fixtureConfig)
    $versionLine = (& $java -version 2>&1 | Select-Object -First 1).ToString()
    if ($versionLine -notmatch 'version "1\.8[.\"]') {
        $runArgs = @('-Djava.security.manager=allow') + $runArgs
    }
    $runtimeOutput = & $java @runArgs 2>&1
    $runtimeExit = $LASTEXITCODE
    @("Runtime: $java") + $runtimeOutput | Set-Content -LiteralPath $log -Encoding UTF8
    $runtimeOutput | Where-Object { $_ -match '^PASS ViaModernCombatCheck' } | Write-Output
    if ($runtimeExit -ne 0) { throw "Modern combat regression failed for $java; see $log" }
}
Write-Output "Modern combat logs: $OutputDirectory"
