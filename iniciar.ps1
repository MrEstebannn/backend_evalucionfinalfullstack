param(
    [ValidateSet('todos','identidad','cuentas','categorias','productos','inventario','tienda','devoluciones','cupones','despachos','reportes','clases','membresias','inscripciones','carritos','publicaciones','gateway')]
    [string]$Servicio = 'todos'
)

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
$archivoClave = Join-Path $PSScriptRoot 'data\clave-servicios.txt'
if (!$env:HYPE_CLAVE_INTERNA) {
    if (!(Test-Path -LiteralPath $archivoClave)) {
        $generada = [Guid]::NewGuid().ToString('N') + [Guid]::NewGuid().ToString('N')
        try {
            $flujo = [IO.File]::Open($archivoClave, 'CreateNew', 'Write', 'None')
            try { $bytes = [Text.Encoding]::ASCII.GetBytes($generada); $flujo.Write($bytes, 0, $bytes.Length) }
            finally { $flujo.Dispose() }
        } catch [IO.IOException] {
            if (!(Test-Path -LiteralPath $archivoClave)) { throw }
        }
    }
    $env:HYPE_CLAVE_INTERNA = (Get-Content -Raw -LiteralPath $archivoClave).Trim()
}
$archivo = Join-Path $PSScriptRoot 'data\cuentas-locales.json'
if (-not (Test-Path $archivo)) {
    $iniciales = [ordered]@{
        administrador = [Guid]::NewGuid().ToString('N').Substring(0,10)
        vendedor = [Guid]::NewGuid().ToString('N').Substring(0,10)
    }
    $iniciales | ConvertTo-Json | Set-Content -Encoding utf8 -LiteralPath $archivo
}
$cuentas = Get-Content -Raw -LiteralPath $archivo | ConvertFrom-Json
if (-not $env:HYPE_ADMIN_PASSWORD) { $env:HYPE_ADMIN_PASSWORD = $cuentas.administrador }
if (-not $env:HYPE_SELLER_PASSWORD) { $env:HYPE_SELLER_PASSWORD = $cuentas.vendedor }
Write-Host "Claves iniciales locales en $archivo. Los correos son admin@duoc.cl y vendedor@duoc.cl."
$java = Join-Path $env:JAVA_HOME 'bin\java.exe'
$node = (Get-Command node -ErrorAction Stop).Source
$procesos = [System.Collections.Generic.List[System.Diagnostics.Process]]::new()
$puertos = [ordered]@{ cuentas=8083; identidad=8081; categorias=8084; productos=8085; inventario=8086; tienda=8082; devoluciones=8087; cupones=8088; despachos=8089; reportes=8090; clases=8091; membresias=8092; inscripciones=8093; carritos=8094; publicaciones=8095; gateway=8080 }
$seleccion = if ($Servicio -eq 'todos') { @($puertos.Keys) } else { @($Servicio) }
foreach ($nombre in $seleccion) {
    $puerto = $puertos[$nombre]
    if (Get-NetTCPConnection -LocalPort $puerto -State Listen -ErrorAction SilentlyContinue) {
        throw "El puerto $puerto de $nombre está ocupado."
    }
}
if ($Servicio -eq 'todos' -or ($Servicio -ne 'gateway' -and !(Test-Path 'target/tienda-1.0.0.jar'))) {
    & .\mvnw.cmd -q -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw 'Falló la compilación del backend.' }
}
function Iniciar-Servicio($perfil, $puerto) {
    $proceso = Start-Process -FilePath $java -ArgumentList @('-Xms32m','-Xmx192m','-XX:+UseSerialGC','-XX:ActiveProcessorCount=2','-Dh2.bindAddress=127.0.0.1','-jar','target/tienda-1.0.0.jar',"--spring.profiles.active=$perfil") -WorkingDirectory $PSScriptRoot -PassThru -WindowStyle Hidden -RedirectStandardOutput "data/$perfil.log" -RedirectStandardError "data/$perfil-error.log"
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
    foreach ($nombre in $seleccion) {
        if ($nombre -eq 'gateway') {
            $gateway = Start-Process -FilePath $node -ArgumentList 'gateway/servidor.mjs' -WorkingDirectory $PSScriptRoot -PassThru -WindowStyle Hidden -RedirectStandardOutput 'data/gateway.log' -RedirectStandardError 'data/gateway-error.log'
            $procesos.Add($gateway)
        } else {
            Iniciar-Servicio $nombre $puertos[$nombre]
            if ($nombre -eq 'cuentas') {
                $cuentas.administrador = $cuentas.administrador.Substring(0, [Math]::Min(10, $cuentas.administrador.Length))
                $cuentas.vendedor = $cuentas.vendedor.Substring(0, [Math]::Min(10, $cuentas.vendedor.Length))
                $cuentas | ConvertTo-Json | Set-Content -Encoding utf8 -LiteralPath $archivo
            }
        }
        Write-Host "$nombre en http://127.0.0.1:$($puertos[$nombre])"
    }
    Write-Host 'Ctrl+C para detener los procesos de esta terminal.'
    while ($procesos.Count -gt 0) {
        for ($i = $procesos.Count - 1; $i -ge 0; $i--) {
            if ($procesos[$i].HasExited) {
                Write-Warning "Proceso $($procesos[$i].Id) detenido. Revisa data/ y usa -Servicio para reiniciarlo."
                $procesos.RemoveAt($i)
            }
        }
        Start-Sleep -Seconds 1
    }
} finally {
    for ($i = $procesos.Count - 1; $i -ge 0; $i--) {
        if (!$procesos[$i].HasExited) { Stop-Process -Id $procesos[$i].Id }
    }
}
