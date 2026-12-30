$ErrorActionPreference = 'Stop'
$docs = Split-Path -Parent $MyInvocation.MyCommand.Path
$source = Join-Path (Split-Path -Parent $docs) 'src\main\java'

$jdk = @($env:JAVA_HOME, 'C:\Program Files\Android\Android Studio\jbr') + @(
    Get-ChildItem 'C:\Program Files\Eclipse Adoptium', 'C:\Program Files\Java', 'C:\Program Files\Microsoft' -Directory -ErrorAction SilentlyContinue |
    Sort-Object Name | ForEach-Object { $_.FullName }
) | Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ 'bin\javadoc.exe')) -and (Test-Path -LiteralPath (Join-Path $_ 'release')) } |
    Where-Object {
        $version = [regex]::Match((Get-Content -LiteralPath (Join-Path $_ 'release') -Raw), 'JAVA_VERSION="(\d+)')
        $version.Success -and [int]$version.Groups[1].Value -ge 17
    } | Select-Object -First 1
if (-not $jdk) { Write-Host 'No JDK 17 or newer was found, so the documentation was not built.'; exit 1 }

$log = Join-Path $env:TEMP 'ftclib-docs.log'
$classes = Join-Path $env:TEMP 'ftclib-docs-builder'
New-Item -ItemType Directory -Force $classes | Out-Null
function Invoke-Tool($name, $list) {
    $run = Start-Process -FilePath (Join-Path $jdk "bin\$name.exe") -ArgumentList $list -NoNewWindow -Wait -PassThru -RedirectStandardError $log -RedirectStandardOutput "$log.out"
    return $run.ExitCode
}
$code = Invoke-Tool 'javac' @('-encoding', 'UTF-8', '--add-modules', 'jdk.javadoc', '-d', ('"' + $classes + '"'), ('"' + (Join-Path $docs 'site\Site.java') + '"'))
if ($code -eq 0) {
    $code = Invoke-Tool 'javadoc' @(('"-J-Ddocs=' + ($docs -replace '\\', '/') + '"'), '-quiet', '-locale', 'en', '-encoding', 'UTF-8', '--ignore-source-errors', '-protected',
        '-doclet', 'Site', '-docletpath', ('"' + $classes + '"'), '-sourcepath', ('"' + $source + '"'), '-subpackages', 'org.kodikas.ftclib')
}
Get-Content -LiteralPath "$log.out" | Where-Object { $_ -match 'pages,' } | Write-Host
if ($code -ne 0) {
    Get-Content -LiteralPath $log | Where-Object { $_ -match 'PROBLEM|Site.java|^error|Exception|^\s+at Site' } | Select-Object -First 40 | Write-Host
    Write-Host "The documentation is not complete. Details: $log"
    exit 1
}
Write-Host "Done. Open $(Join-Path $docs 'index.html')"
