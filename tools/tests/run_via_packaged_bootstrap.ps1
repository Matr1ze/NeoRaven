param(
    [string]$ArtifactJar,
    [string]$ClasspathFile,
    [string]$MinecraftJar,
    [string]$Javac = 'javac',
    [string[]]$JavaRuntimes = @('java'),
    [string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot '../..')).Path
if (-not $ArtifactJar) { $ArtifactJar = Join-Path $repoRoot 'build/libs/clickgui-1.0.0-dev.jar' }
$ArtifactJar = (Resolve-Path -LiteralPath $ArtifactJar).Path
if (-not $ClasspathFile) { $ClasspathFile = Join-Path $repoRoot '.gradle/loom-cache/remapClasspath.txt' }
if (-not $MinecraftJar) {
    $MinecraftJar = Get-ChildItem -LiteralPath (Join-Path $repoRoot '.gradle/loom-cache/minecraftMaven') -Recurse -File -Filter '*.jar' |
        Where-Object { $_.Name -notmatch '-sources\.jar$' } | Select-Object -First 1 -ExpandProperty FullName
}
if (-not $MinecraftJar) { throw 'No mapped Minecraft jar found; pass -MinecraftJar explicitly.' }
if (-not $OutputDirectory) { $OutputDirectory = Join-Path $repoRoot 'work/via-packaged-bootstrap' }
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
# A fresh directory guarantees a previous probe never supplies project/Via classes.
$classes = Join-Path $OutputDirectory ('classes-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $classes | Out-Null

Add-Type -AssemblyName System.IO.Compression.FileSystem
$candidates = @($MinecraftJar) + ((Get-Content -LiteralPath $ClasspathFile -Raw).Trim() -split ';')
$externalJars = foreach ($candidate in $candidates | Select-Object -Unique) {
    if (-not $candidate -or $candidate -eq $ArtifactJar -or -not (Test-Path -LiteralPath $candidate -PathType Leaf)) { continue }
    if ([IO.Path]::GetExtension($candidate) -ne '.jar') { continue }
    $zip = [IO.Compression.ZipFile]::OpenRead($candidate)
    try {
        # Existing diagnostic classpaths can include older Via jars that conceal missing classes.
        $containsBundledClasses = $zip.Entries | Where-Object {
            $_.FullName -match '^(com/viaversion/|net/raphimc/vialegacy/|xyz/daikirai/).+\.class$'
        } | Select-Object -First 1
        if (-not $containsBundledClasses) { $candidate }
    } finally { $zip.Dispose() }
}
$classpath = (@($classes, $ArtifactJar) + @($externalJars)) -join ';'
$classpath | Set-Content -LiteralPath (Join-Path $OutputDirectory 'classpath.txt') -Encoding UTF8
$source = Join-Path $PSScriptRoot 'ViaPackagedBootstrapCheck.java'
$compileOutput = & $Javac '-proc:none' '-encoding' 'UTF-8' '-source' '8' '-target' '8' '-Xlint:-options' '-cp' $classpath '-d' $classes $source 2>&1
$compileExit = $LASTEXITCODE
$compileOutput | Set-Content -LiteralPath (Join-Path $OutputDirectory 'compile.log') -Encoding UTF8
if ($compileExit -ne 0) { throw "Packaged Via probe compilation failed; see $OutputDirectory/compile.log" }

for ($i = 0; $i -lt $JavaRuntimes.Count; $i++) {
    $java = $JavaRuntimes[$i]
    $config = Join-Path $OutputDirectory ('config-' + [guid]::NewGuid().ToString('N'))
    $runArgs = @('-Dfile.encoding=UTF-8', '-cp', $classpath, 'xyz.daikirai.via.modern.ViaPackagedBootstrapCheck', $config, $ArtifactJar)
    $versionLine = (& $java -version 2>&1 | Select-Object -First 1).ToString()
    if ($versionLine -notmatch 'version "1\.8[.\"]') { $runArgs = @('-Djava.security.manager=allow') + $runArgs }
    $output = & $java @runArgs 2>&1
    $runtimeExit = $LASTEXITCODE
    $log = Join-Path $OutputDirectory "runtime-$i.log"
    @("Runtime: $java", "Artifact: $ArtifactJar") + $output | Set-Content -LiteralPath $log -Encoding UTF8
    $output | Where-Object { $_ -match '^PASS ViaPackagedBootstrapCheck' } | Write-Output
    if ($runtimeExit -ne 0) { throw "Packaged Via bootstrap failed for $java; see $log" }
}
Write-Output "Packaged Via bootstrap logs: $OutputDirectory"
