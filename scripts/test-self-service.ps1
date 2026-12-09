param([Parameter(Mandatory = $true)][string]$DatabaseProperties)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }
$javac = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\javac.exe' } else { 'javac' }
New-Item -ItemType Directory -Force out | Out-Null
$sources = @(Get-ChildItem -Path src,tests -Recurse -Filter *.java | ForEach-Object FullName)
& $javac -encoding UTF-8 --release 17 -cp 'lib/*' -d out $sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed.' }
& $java -cp 'out;resources;lib/*' com.salary.console.ValidatorTestMain
if ($LASTEXITCODE -ne 0) { throw 'Validation tests failed.' }
& $java "-Dsalary.db.config=$DatabaseProperties" -cp 'out;resources;lib/*' com.salary.console.EmployeeSelfServiceTestMain
if ($LASTEXITCODE -ne 0) { throw 'Self-service tests failed.' }
& $java "-Dsalary.db.config=$DatabaseProperties" -cp 'out;resources;lib/*' com.salary.console.SalarySelfServiceTestMain
if ($LASTEXITCODE -ne 0) { throw 'Salary self-service tests failed.' }
