# Sobe uma DEMONSTRACAO do EduPlanner com um comando: banco descartavel + sistema + conta + dados de exemplo.
#
#   .\subir-demo.ps1                 (compila e sobe)
#   .\subir-demo.ps1 -SemCompilar    (pula a compilacao se o target\app.jar ja esta pronto)
#
# Nao toca no seu banco de sempre: usa um container PROPRIO (eduplanner-demo-db, porta 5498).
# O sistema fica em http://localhost:8124 . Para derrubar tudo: .\parar-demo.ps1
#
# Requisitos: Docker Desktop ligado e Java 25 (o mesmo que o projeto ja usa).

param(
    [switch]$SemCompilar
)

$container  = 'eduplanner-demo-db'
$portaBanco = 5498
$portaApp   = 8124
$url        = "http://localhost:$portaApp"
$email      = 'demo@exemplo.com'
$senha      = 'Senha@123'

Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force -Path 'target' | Out-Null
$arquivoPid = Join-Path $PSScriptRoot 'target\demo-app.pid'
$logApp     = Join-Path $PSScriptRoot 'target\demo-app.log'
$logErro    = Join-Path $PSScriptRoot 'target\demo-app.err.log'

function Falhar($mensagem) {
    Write-Host ''
    Write-Host "ERRO: $mensagem" -ForegroundColor Red
    exit 1
}

function Passo($texto) {
    Write-Host ''
    Write-Host "==> $texto" -ForegroundColor Cyan
}

# ---------------------------------------------------------------- 0. Docker
Passo 'Conferindo o Docker'
docker info 2>$null | Out-Null
if ($LASTEXITCODE -ne 0) {
    Falhar 'O Docker nao esta ligado. Abra o Docker Desktop, espere ele ficar pronto e rode de novo.'
}

# ----------------------------------------- 1. limpa uma demo anterior (se houver)
Passo 'Limpando uma demonstracao anterior (se existir)'
if (Test-Path $arquivoPid) {
    $antigo = Get-Content $arquivoPid -ErrorAction SilentlyContinue
    if ($antigo) { Stop-Process -Id ([int]$antigo) -Force -ErrorAction SilentlyContinue }
    Remove-Item $arquivoPid -Force -ErrorAction SilentlyContinue
}
docker rm -f $container 2>$null | Out-Null

# ------------------------------------------------------------------ 2. banco
Passo "Ligando um banco descartavel (porta $portaBanco)"
# "127.0.0.1:" na porta = so ESTE computador fala com o banco (a senha e fraca: edu/edu). So o sistema (porta
# $portaApp) fica aberto para a rede, e so porque voce precisa dele no celular.
docker run -d --name $container `
    -e POSTGRES_DB=eduplanner -e POSTGRES_USER=edu -e POSTGRES_PASSWORD=edu `
    -p "127.0.0.1:${portaBanco}:5432" postgres:16 | Out-Null
if ($LASTEXITCODE -ne 0) {
    Falhar "Nao consegui ligar o banco. A porta $portaBanco pode estar ocupada, ou o Docker nao baixou a imagem postgres:16."
}

# Pergunta pela rede (-h 127.0.0.1): durante a preparacao inicial o banco so atende por dentro,
# e o sistema nao conseguiria conectar ainda.
$pronto = $false
for ($i = 0; $i -lt 60; $i++) {
    docker exec $container pg_isready -h 127.0.0.1 -U edu -d eduplanner 2>$null | Out-Null
    if ($LASTEXITCODE -eq 0) { $pronto = $true; break }
    Start-Sleep -Seconds 2
}
if (-not $pronto) { Falhar "O banco nao ficou pronto a tempo. Veja: docker logs $container" }

# --------------------------------------------------------------- 3. compilar
if (-not $SemCompilar) {
    Passo 'Compilando o sistema (pode levar um minuto)'
    & .\mvnw.cmd -q package -DskipTests
    if ($LASTEXITCODE -ne 0) { Falhar 'A compilacao falhou. Veja a mensagem acima.' }
}
if (-not (Test-Path 'target\app.jar')) {
    Falhar 'Nao achei o target\app.jar. Rode sem -SemCompilar.'
}

# ------------------------------------------------------------------ 4. sistema
Passo "Subindo o sistema (porta $portaApp)"
$env:DB_URL      = "jdbc:postgresql://localhost:$portaBanco/eduplanner"
$env:DB_USER     = 'edu'
$env:DB_PASSWORD = 'edu'
$env:PORT        = "$portaApp"
$env:JWT_SECRET  = "$([guid]::NewGuid())-$([guid]::NewGuid())"

$java = 'java'
if ($env:JAVA_HOME) {
    $candidato = Join-Path $env:JAVA_HOME 'bin\java.exe'
    if (Test-Path $candidato) { $java = $candidato }
}

$processo = Start-Process -FilePath $java -ArgumentList '-jar', 'target\app.jar' `
    -PassThru -WindowStyle Hidden `
    -RedirectStandardOutput $logApp -RedirectStandardError $logErro
$processo.Id | Out-File $arquivoPid -Encoding ascii

$no_ar = $false
for ($i = 0; $i -lt 60; $i++) {
    if ($processo.HasExited) { break }
    try {
        $resposta = Invoke-WebRequest -UseBasicParsing -Uri "$url/login" -TimeoutSec 3
        if ($resposta.StatusCode -eq 200) { $no_ar = $true; break }
    } catch { }
    Start-Sleep -Seconds 2
}
if (-not $no_ar) {
    Write-Host ''
    Write-Host 'Ultimas linhas do log do sistema:' -ForegroundColor Yellow
    if (Test-Path $logApp)  { Get-Content $logApp  -Tail 15 }
    if (Test-Path $logErro) { Get-Content $logErro -Tail 15 }
    Falhar 'O sistema nao subiu. Confira se a porta 8124 esta livre e se o Java e o 25 (java -version).'
}

# ------------------------------------------------------------------- 5. conta
Passo "Criando a conta $email"
# O sistema responde ao cadastro com um redirecionamento (302), que aqui e o sinal de sucesso. Sem o
# "-ErrorAction Ignore", o PowerShell 5.1 pinta um erro vermelho por nao seguir o redirecionamento.
$codigo = 0
try {
    $cadastro = Invoke-WebRequest -UseBasicParsing -Uri "$url/cadastro" -Method Post `
        -Headers @{ Origin = $url } `
        -Body @{ nome = 'Conta Demo'; email = $email; senha = $senha } `
        -MaximumRedirection 0 -ErrorAction Ignore
    if ($cadastro) { $codigo = [int]$cadastro.StatusCode }
} catch {
    if ($_.Exception.Response) { $codigo = [int]$_.Exception.Response.StatusCode }
}
if ($codigo -ne 302) { Falhar "O cadastro da conta falhou (codigo $codigo)." }

# ------------------------------------------------------------------ 6. dados
Passo 'Carregando os dados de exemplo'
$utf8 = New-Object System.Text.UTF8Encoding($false)
$sql = [System.IO.File]::ReadAllText((Join-Path $PSScriptRoot 'dados-de-exemplo.sql'), $utf8)
$sql = $sql.Replace('COLOQUE_AQUI_O_E-MAIL_DA_CONTA', $email)
$temporario = Join-Path $env:TEMP 'eduplanner-demo-dados.sql'
[System.IO.File]::WriteAllText($temporario, $sql, $utf8)

# docker cp (e nao um "pipe"): o PowerShell 5.1 estraga os acentos ao mandar texto por pipe.
docker cp $temporario "${container}:/tmp/dados.sql" | Out-Null
docker exec $container psql -q -v ON_ERROR_STOP=1 -U edu -d eduplanner -f /tmp/dados.sql
if ($LASTEXITCODE -ne 0) { Falhar 'Nao consegui carregar os dados de exemplo. Veja a mensagem acima.' }
Remove-Item $temporario -Force -ErrorAction SilentlyContinue

# ------------------------------------------------------------------- pronto
Write-Host ''
Write-Host '=====================================================' -ForegroundColor Green
Write-Host ' Demonstracao pronta!' -ForegroundColor Green
Write-Host "   Endereco: $url"
Write-Host "   E-mail:   $email"
Write-Host "   Senha:    $senha"
Write-Host ''
Write-Host ' Para testar no celular (mesma rede Wi-Fi), libere a porta'
Write-Host " $portaApp no firewall e abra http://IP-DO-COMPUTADOR:$portaApp ."
Write-Host ' Para derrubar tudo: .\parar-demo.ps1'
Write-Host '=====================================================' -ForegroundColor Green
