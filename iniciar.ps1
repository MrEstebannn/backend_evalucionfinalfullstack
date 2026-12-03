$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (-not $env:JAVA_HOME) {
    $android = Join-Path $env:ProgramFiles 'Android\Android Studio\jbr'
    $javac = Get-Command javac -ErrorAction SilentlyContinue
    if ($javac) { $env:JAVA_HOME = Split-Path (Split-Path $javac.Source) }
    elseif (Test-Path "$android\bin\javac.exe") { $env:JAVA_HOME = $android }
    else { throw 'Instala un JDK 21 o superior y configura JAVA_HOME.' }
}
New-Item -ItemType Directory -Force data | Out-Null
$configLocal = Join-Path $PSScriptRoot 'data\mysql-local.json'
if (-not $env:DB_URL -and (Test-Path -LiteralPath $configLocal)) {
    $mysql = Get-Content -Raw -LiteralPath $configLocal | ConvertFrom-Json
    $env:DB_URL = 'jdbc:mysql://127.0.0.1:3307/hype?allowPublicKeyRetrieval=true&sslMode=PREFERRED'
    $env:DB_USER = 'hype'
    $env:DB_PASSWORD = $mysql.clave
    if (-not (Get-NetTCPConnection -State Listen -LocalPort 3307 -ErrorAction SilentlyContinue)) {
        Start-Process -FilePath $mysql.servidor -ArgumentList ('--defaults-file="' + $mysql.configuracion + '"') -WindowStyle Hidden
        for ($i = 0; $i -lt 30; $i++) {
            Start-Sleep -Seconds 1
            if (Get-NetTCPConnection -State Listen -LocalPort 3307 -ErrorAction SilentlyContinue) { break }
        }
    }
}
$archivo = Join-Path $PSScriptRoot 'data\cuentas-locales.json'
if (-not (Test-Path $archivo)) {
    $iniciales = [ordered]@{
        administrador = [Guid]::NewGuid().ToString('N')
        vendedor = [Guid]::NewGuid().ToString('N')
    }
    $iniciales | ConvertTo-Json | Set-Content -Encoding utf8 -LiteralPath $archivo
}
$cuentas = Get-Content -Raw -LiteralPath $archivo | ConvertFrom-Json
if (-not $env:HYPE_ADMIN_PASSWORD) { $env:HYPE_ADMIN_PASSWORD = $cuentas.administrador }
if (-not $env:HYPE_SELLER_PASSWORD) { $env:HYPE_SELLER_PASSWORD = $cuentas.vendedor }
Write-Host "Claves iniciales locales en $archivo. Los correos son admin@duocuc.cl y vendedor@duocuc.cl."
$java = Join-Path $env:JAVA_HOME 'bin\java.exe'
$node = (Get-Command node -ErrorAction Stop).Source
$procesos = [System.Collections.Generic.List[System.Diagnostics.Process]]::new()
foreach ($puerto in 8080,8081,8082) {
    if (Get-NetTCPConnection -LocalPort $puerto -State Listen -ErrorAction SilentlyContinue) {
        throw "El puerto $puerto está ocupado."
    }
}
& .\mvnw.cmd -q -DskipTests package
if ($LASTEXITCODE -ne 0) { throw 'Falló la compilación del backend.' }
function Iniciar-Servicio($perfil, $puerto) {
    $proceso = Start-Process -FilePath $java -ArgumentList @('-jar','target/tienda-1.0.0.jar',"--spring.profiles.active=$perfil") -WorkingDirectory $PSScriptRoot -PassThru -WindowStyle Hidden -RedirectStandardOutput "data/$perfil.log" -RedirectStandardError "data/$perfil-error.log"
    $procesos.Add($proceso)
    $limite = (Get-Date).AddMinutes(3)
    do {
        if ($proceso.HasExited) { throw "Falló $perfil. Revisa data/$perfil.log." }
        try {
            $null = Invoke-RestMethod -Uri "http://127.0.0.1:$puerto/v3/api-docs" -TimeoutSec 3
            return
        } catch {
            Start-Sleep -Seconds 1
        }
    } while ((Get-Date) -lt $limite)
    throw "Se agotó el tiempo de inicio de $perfil."
}
try {
    Iniciar-Servicio 'identidad' 8081
    Iniciar-Servicio 'tienda' 8082
    $gateway = Start-Process -FilePath $node -ArgumentList 'gateway/servidor.mjs' -WorkingDirectory $PSScriptRoot -PassThru -WindowStyle Hidden -RedirectStandardOutput 'data/gateway.log' -RedirectStandardError 'data/gateway-error.log'
    $procesos.Add($gateway)
    Write-Host 'Gateway en http://127.0.0.1:8080. Ctrl+C para detener los tres procesos.'
    while ($true) {
        foreach ($proceso in $procesos) {
            if ($proceso.HasExited) { throw 'Un servicio se detuvo. Revisa los registros de data/.' }
        }
        Start-Sleep -Seconds 1
    }
} finally {
    foreach ($proceso in $procesos) {
        if (!$proceso.HasExited) { Stop-Process -Id $proceso.Id }
    }
}
