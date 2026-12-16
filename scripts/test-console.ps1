param([string]$DatabaseProperties)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $projectRoot
. (Join-Path $PSScriptRoot 'jdk-common.ps1')
$jdkHome = Resolve-JdkHome
$java = if ($jdkHome) { Join-Path $jdkHome 'bin\java.exe' } else { 'java' }
$javac = if ($jdkHome) { Join-Path $jdkHome 'bin\javac.exe' } else { 'javac' }
New-Item -ItemType Directory -Force out | Out-Null
$sources = @(Get-ChildItem -Path src,tests -Recurse -Filter *.java | ForEach-Object FullName)
& $javac -encoding UTF-8 --release 17 -cp 'lib/*' -d out $sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed. Use JDK 17 or later.' }
& $java -cp 'out;resources;lib/*' com.salary.console.ValidatorTestMain
if ($LASTEXITCODE -ne 0) { throw 'Validation/localization tests failed.' }
& $java -cp 'out;resources;lib/*' com.salary.console.BilingualStartupTestMain
if ($LASTEXITCODE -ne 0) { throw 'Bilingual startup tests failed.' }
if ($DatabaseProperties) {
    # SalaryDao 测试必须先跑：EmployeeJdbcTestMain 结尾会 DROP sys_salary
    & $java "-Dsalary.db.config=$DatabaseProperties" -cp 'out;resources;lib/*' com.salary.console.SalaryJdbcTestMain
    if ($LASTEXITCODE -ne 0) { throw 'Salary JDBC tests failed.' }
    & $java "-Dsalary.db.config=$DatabaseProperties" -cp 'out;resources;lib/*' com.salary.console.EmployeeJdbcTestMain
    if ($LASTEXITCODE -ne 0) { throw 'JDBC integration tests failed.' }
} else { Write-Output 'JDBC tests skipped: supply a dedicated test database properties file.' }
