$ErrorActionPreference = 'Stop'

Set-Location -LiteralPath (Join-Path $PSScriptRoot 'frontend')
& (Get-Command npm.cmd).Source run dev -- --host 127.0.0.1 --port 5175
