# Usage: . .\scripts\load-env.ps1
$envFile = Join-Path $PSScriptRoot "..\.env"

if (-not (Test-Path $envFile)) {
    throw ".env file not found. Copy .env.example to .env first."
}

Get-Content $envFile |
    Where-Object { $_ -match '^\s*[^#\s].*=' } |
    ForEach-Object {
        $key, $value = $_ -split '=', 2
        [Environment]::SetEnvironmentVariable(
            $key.Trim(),
            $value.Trim(),
            'Process'
        )
    }

Write-Host "Loaded .env into this PowerShell session."
