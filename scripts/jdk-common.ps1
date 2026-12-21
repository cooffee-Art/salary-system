# Shared helper: find a usable JDK without relying on the broken javapath shim.
# Priority: JAVA_HOME -> registry JDK entries -> common install folders -> ~/.jdks.
# Only directories containing bin\javac.exe are returned; $null means fall back to PATH.
function Resolve-JdkHome {
    $candidates = New-Object System.Collections.Generic.List[string]

    # 1) Explicit JAVA_HOME (strip quotes for values such as "C:\...\jdk").
    if ($env:JAVA_HOME) {
        $candidates.Add($env:JAVA_HOME.Trim().Trim('"'))
    }

    # 2) Optional JavaSoft\JDK registry entries; skip this source if unavailable.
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

    # 3) Common JDK install roots; every child directory becomes a candidate.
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

    # 4) Keep valid JDKs, remove duplicates, then prefer the newest version.
    $valid = @($candidates |
        Where-Object { $_ -and (Test-Path -LiteralPath (Join-Path $_ 'bin\javac.exe')) } |
        Select-Object -Unique |
        Sort-Object -Descending)

    if ($valid.Count -gt 0) {
        return $valid[0]
    }
    return $null
}
