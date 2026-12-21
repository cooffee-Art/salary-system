<#
Purpose: compile every Java source file under src and start the console application.
Usage (from the project root):
  .\scripts\run-console.ps1
  .\scripts\run-console.ps1 -DatabaseProperties .\database-local.properties
Without -DatabaseProperties, DatabaseConfig discovers the local configuration file.
The out/ directory is created automatically; a compile failure stops before any old class runs.
#>
param([string]$DatabaseProperties)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $projectRoot
. (Join-Path $PSScriptRoot 'jdk-common.ps1')  # reuse JDK discovery and avoid the broken javapath
$jdkHome = Resolve-JdkHome
$java = if ($jdkHome) { Join-Path $jdkHome 'bin\java.exe' } else { 'java' }
$javac = if ($jdkHome) { Join-Path $jdkHome 'bin\javac.exe' } else { 'javac' }
New-Item -ItemType Directory -Force out | Out-Null  # create output directory on first run
$sources = @(Get-ChildItem -LiteralPath src -Recurse -Filter *.java | ForEach-Object FullName)
# Pin --release 17 so newer JDKs still produce Java 17 compatible bytecode.
& $javac -encoding UTF-8 --release 17 -cp 'lib/*' -d out $sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed. Use JDK 17 or later.' }
# Set all three encodings so Chinese and payslip borders survive Windows pipes/redirection.
$javaArguments = @('-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8')
if ($DatabaseProperties) { $javaArguments += "-Dsalary.db.config=$DatabaseProperties" }
& $java @javaArguments -cp 'out;resources;lib/*' com.salary.console.Main  # resources must be on classpath
if ($LASTEXITCODE -ne 0) { throw 'Console application exited with an error.' }
