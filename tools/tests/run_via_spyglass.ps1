param(
    [Parameter(Mandatory = $true)][string]$ClasspathFile,
    [string]$Javac = 'javac',
    [string]$Java = 'java',
    [string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../..')).Path
if (-not $OutputDirectory) { $OutputDirectory = Join-Path $repoRoot 'work/spyglass-checks' }
$classes = Join-Path $OutputDirectory 'classes'
New-Item -ItemType Directory -Force -Path $classes | Out-Null
# Build the project first. The supplied classpath must include mapped Minecraft/Forge
# and the project's compiled main classes, as in the other offline Via checks.
$classpath = "$classes;$(Join-Path $repoRoot 'src/main/resources');" + (Get-Content -LiteralPath $ClasspathFile -Raw -Encoding UTF8).Trim()
$sources = @('tools/tests/ViaCosmeticSwordCheck.java', 'tools/tests/ViaModernItemUseCheck.java', 'tools/tests/ViaSpyglassVisualCheck.java') |
    ForEach-Object { Join-Path $repoRoot $_ }
$compileOutput = & $Javac -proc:none -encoding UTF-8 -source 8 -target 8 -Xlint:-options -cp $classpath -d $classes @sources 2>&1
$compileExit = $LASTEXITCODE
$compileOutput | Set-Content -LiteralPath (Join-Path $OutputDirectory 'compile.log') -Encoding UTF8
if ($compileExit -ne 0) { throw "Spyglass check compilation failed; see $OutputDirectory/compile.log" }

$quietLog = Join-Path $OutputDirectory 'log4j-quiet.xml'
'<Configuration status="OFF"><Loggers><Root level="off"/></Loggers></Configuration>' |
    Set-Content -LiteralPath $quietLog -Encoding UTF8
$versionLine = (& $Java -version 2>&1 | Select-Object -First 1).ToString()
$vmArgs = @('-Dfile.encoding=UTF-8', "-Dlog4j.configurationFile=$quietLog")
if ($versionLine -notmatch 'version "1\.8[.\"]') { $vmArgs += '-Djava.security.manager=allow' }
$checks = @(
    @('ViaModernItemUseCheck', (Join-Path $OutputDirectory 'isolated-via-config')),
    @('ViaSpyglassVisualCheck', $repoRoot)
)
foreach ($check in $checks) {
    $name = $check[0]
    $runtimeOutput = & $Java @vmArgs -cp $classpath "xyz.daikirai.via.modern.$name" $check[1] 2>&1
    $runtimeExit = $LASTEXITCODE
    $runtimeOutput | Set-Content -LiteralPath (Join-Path $OutputDirectory "$name.log") -Encoding UTF8
    $runtimeOutput | Where-Object { $_ -match '^PASS ' } | Write-Output
    if ($runtimeExit -ne 0) { throw "$name failed; see $OutputDirectory/$name.log" }
}
Write-Output "Spyglass regression logs: $OutputDirectory"
