# Derruba a demonstracao criada pelo subir-demo.ps1: o sistema (porta 8124) e o banco descartavel.
# Nao mexe no seu banco de sempre (eduplanner-postgres-local).
#
#   .\parar-demo.ps1

$container  = 'eduplanner-demo-db'
$arquivoPid = Join-Path $PSScriptRoot 'target\demo-app.pid'

if (Test-Path $arquivoPid) {
    $antigo = Get-Content $arquivoPid -ErrorAction SilentlyContinue
    if ($antigo) { Stop-Process -Id ([int]$antigo) -Force -ErrorAction SilentlyContinue }
    Remove-Item $arquivoPid -Force -ErrorAction SilentlyContinue
    Write-Host 'Sistema da demonstracao parado.'
} else {
    Write-Host 'Nenhum sistema de demonstracao em andamento (nao achei o arquivo de controle).'
}

docker rm -f $container 2>$null | Out-Null
if ($LASTEXITCODE -eq 0) {
    Write-Host 'Banco descartavel removido.'
} else {
    Write-Host 'Nao havia banco de demonstracao para remover (ou o Docker esta desligado).'
}

Write-Host ''
Write-Host 'Lembrete: se voce abriu a porta 8124 no firewall para o celular, apague a regra'
Write-Host '(PowerShell de administrador):  Remove-NetFirewallRule -DisplayName "EduPlanner teste 8124"'
