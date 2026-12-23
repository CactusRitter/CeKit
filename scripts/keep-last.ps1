<#
  Deja en una carpeta solo las últimas versiones del APK de una app (César, 2026-12-23: las cinco últimas en Drive).
  Lo llama release.ps1 al terminar; también se puede usar suelto:
    powershell -NoProfile -ExecutionPolicy Bypass -File CeKit\scripts\keep-last.ps1 -App Cemail [-Keep 5] [-DryRun]

  Solo mira archivos «<App>-<x.y.z>.apk» de esa carpeta, nunca subcarpetas ni nada con otro nombre. Lo borrado en G:
  va a la papelera de Drive (30 días). Con -Repo, no borra las versiones que no estén en los releases de GitHub.
#>
param(
    [Parameter(Mandatory)][string]$App,
    [string]$Folder = "G:\Mi unidad\Ce Apps\$App",
    [ValidateRange(1, 1000)][int]$Keep = 5,
    [string]$Repo = '',
    [switch]$DryRun
)
$ErrorActionPreference = 'Stop'
$pattern = "^$([regex]::Escape($App))-(\d+\.\d+\.\d+)\.apk$"
$all = @(Get-ChildItem -LiteralPath $Folder -File | Where-Object { $_.Name -match $pattern } |
    ForEach-Object { [pscustomobject]@{ File = $_; Version = [version]($_.Name -replace $pattern, '$1') } } |
    Sort-Object Version -Descending)
$old = @($all | Select-Object -Skip $Keep)
if ($Repo -and $old.Count) {
    $tags = @(gh release list -R $Repo --limit 1000 --json tagName --jq '.[].tagName')
    if ($LASTEXITCODE -ne 0) { Write-Error "No se pudo leer la lista de releases de $Repo."; exit 1 }
    $missing = @($old | Where-Object { $tags -notcontains "v$($_.Version)" })
    foreach ($m in $missing) { Write-Host "  se queda $($m.File.Name): no está en GitHub" -ForegroundColor Yellow }
    $old = @($old | Where-Object { $tags -contains "v$($_.Version)" })
}
foreach ($o in $old) {
    if ($DryRun) { Write-Host "  se borraría $($o.File.Name)" }
    else { Remove-Item -LiteralPath $o.File.FullName -Confirm:$false; Write-Host "  borrada $($o.File.Name)" }
}
Write-Host "  $($all.Count - $(if ($DryRun) { 0 } else { $old.Count })) versiones de $App en $Folder"
