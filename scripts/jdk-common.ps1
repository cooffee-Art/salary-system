# Resolve a usable JDK without relying on the broken Oracle javapath shim.
function Resolve-JdkHome {
    $candidates = New-Object System.Collections.Generic.List[string]

    if ($env:JAVA_HOME) {
        $candidates.Add($env:JAVA_HOME.Trim().Trim('"'))
    }

    try {
        Get-ChildItem 'HKLM:\SOFTWARE\JavaSoft\JDK' -ErrorAction SilentlyContinue | ForEach-Object {
            $home = (Get-ItemProperty -LiteralPath $_.PSPath -ErrorAction SilentlyContinue).JavaHome
            if ($home) {
                $candidates.Add($home)
            }
        }
    } catch {
        # Registry lookup is optional.
    }

    foreach ($root in @(
        'C:\Javas\Java',
        'C:\Java',
        'C:\Program Files\Java',
        'C:\Program Files\Eclipse Adoptium',
        (Join-Path $env:USERPROFILE '.jdks')
    )) {
        if ($root -and (Test-Path -LiteralPath $root)) {
            Get-ChildItem -LiteralPath $root -Directory -ErrorAction SilentlyContinue | ForEach-Object {
                $candidates.Add($_.FullName)
            }
        }
    }

    $valid = @($candidates |
        Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ 'bin\javac.exe')) } |
        Select-Object -Unique |
        Sort-Object -Descending)

    if ($valid.Count -gt 0) {
        return $valid[0]
    }
    return $null
}
