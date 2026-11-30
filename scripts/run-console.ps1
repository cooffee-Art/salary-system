param([string]$DatabaseProperties)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $projectRoot
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
$javac = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\javac.exe' } else { 'javac' }
New-Item -ItemType Directory -Force out | Out-Null
$sources = @(Get-ChildItem -LiteralPath src -Recurse -Filter *.java | ForEach-Object FullName)
& $javac -encoding UTF-8 --release 17 -cp 'lib/*' -d out $sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed. Use JDK 17 or later.' }
$javaArguments = @('-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8')
if ($DatabaseProperties) { $javaArguments += "-Dsalary.db.config=$DatabaseProperties" }
& $java @javaArguments -cp 'out;resources;lib/*' com.salary.console.Main
if ($LASTEXITCODE -ne 0) { throw 'Console application exited with an error.' }
