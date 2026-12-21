<#
Purpose: verify ordinary-employee "My Profile / My Salary" self-service isolation.
Usage: .\scripts\test-self-service.ps1 -DatabaseProperties .\self-test.properties
Prerequisite: the test database has the latest sql/init.sql and its name starts with salary_console_test_.
The script reads the demo accounts and cleans up any temporary data it creates.
#>
param([Parameter(Mandatory = $true)][string]$DatabaseProperties)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)
. (Join-Path $PSScriptRoot 'jdk-common.ps1')
$jdkHome = Resolve-JdkHome
$java = if ($jdkHome) { Join-Path $jdkHome 'bin\java.exe' } else { 'java' }
$javac = if ($jdkHome) { Join-Path $jdkHome 'bin\javac.exe' } else { 'javac' }
New-Item -ItemType Directory -Force out | Out-Null
# Compile tests together with TestSupport and the production sources.
$sources = @(Get-ChildItem -Path src,tests -Recurse -Filter *.java | ForEach-Object FullName)
& $javac -encoding UTF-8 --release 17 -cp 'lib/*' -d out $sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed.' }
# Database-free validation first, then employee and salary self-service integration tests.
& $java -cp 'out;resources;lib/*' com.salary.console.ValidatorTestMain
if ($LASTEXITCODE -ne 0) { throw 'Validation tests failed.' }
& $java "-Dsalary.db.config=$DatabaseProperties" -cp 'out;resources;lib/*' com.salary.console.EmployeeSelfServiceTestMain
if ($LASTEXITCODE -ne 0) { throw 'Self-service tests failed.' }
& $java "-Dsalary.db.config=$DatabaseProperties" -cp 'out;resources;lib/*' com.salary.console.SalarySelfServiceTestMain
if ($LASTEXITCODE -ne 0) { throw 'Salary self-service tests failed.' }
