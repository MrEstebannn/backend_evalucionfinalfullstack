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
& .\mvnw.cmd spring-boot:run
exit $LASTEXITCODE
