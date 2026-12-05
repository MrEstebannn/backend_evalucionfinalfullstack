param([switch]$Reintentar, [switch]$SoloPrincipal)
$ErrorActionPreference='Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$base='http://127.0.0.1:8080/api/v1'
$statePath=Join-Path (Get-Location) 'data/matias-caso.json'
$cuentas=Get-Content -Raw 'data/cuentas-locales.json'|ConvertFrom-Json
$admin=Invoke-RestMethod -Method Post -Uri "$base/sesion/login" -Headers @{'X-Hype-Sesion'='1'} -ContentType 'application/json' -Body (@{correo='admin@duocuc.cl';password=$cuentas.administrador}|ConvertTo-Json)
$adminHeaders=@{Authorization="Bearer $($admin.accessToken)"}
if($Reintentar){
  $state=Get-Content -Raw $statePath|ConvertFrom-Json
  $cliente=Invoke-RestMethod -Method Post -Uri "$base/sesion/login" -Headers @{'X-Hype-Sesion'='1'} -ContentType 'application/json' -Body (@{correo=$state.correo;password=$state.password}|ConvertTo-Json)
} else {
  $sufijo=Get-Date -Format 'yyyyMMddHHmmss'
  $ficha=@{codigo="MAT-$sufijo";nombre='Producto oficial Matías';categoria='Vestuario';precio=10000;precioOferta=$null;descuento=0;stock=5;stockCritico=1;imagen='/img/logo-promocional.png';desc='Prueba de ventas y devolución';tallas=@()}|ConvertTo-Json -Depth 5
  $producto=Invoke-RestMethod -Method Post -Uri "$base/articulos" -Headers $adminHeaders -ContentType 'application/json' -Body $ficha
  $run='21'+(Get-Random -Minimum 100000 -Maximum 999999)+'0'
  $state=[ordered]@{productoId=$producto.id;codigo=$producto.codigo;run=$run;correo="matias.$sufijo@example.cl";password='MatiasPrueba42';solicitud=[guid]::NewGuid().ToString();devolucion=[guid]::NewGuid().ToString();solicitudCupon=[guid]::NewGuid().ToString();devolucionCupon=[guid]::NewGuid().ToString();fecha=(Get-Date -Format 'yyyy-MM-dd')}
  $registro=@{run=$state.run;nombre='Matías';apellidos='Prueba';correo=$state.correo;password=$state.password;region='Región Metropolitana de Santiago';comuna='Santiago';direccion=''}|ConvertTo-Json
  Invoke-RestMethod -Method Post -Uri "$base/sesion/registro" -Headers @{'X-Hype-Sesion'='1'} -ContentType 'application/json' -Body $registro|Out-Null
  $state|ConvertTo-Json|Set-Content -Encoding utf8 $statePath
  $cliente=Invoke-RestMethod -Method Post -Uri "$base/sesion/login" -Headers @{'X-Hype-Sesion'='1'} -ContentType 'application/json' -Body (@{correo=$state.correo;password=$state.password}|ConvertTo-Json)
}
$clienteHeaders=@{Authorization="Bearer $($cliente.accessToken)"}
$compra=@{solicitud=$state.solicitud;entrega=@{nombre='Matías';apellidos='Prueba';correo=$state.correo;opcionEntrega='retiro';calle='';depto='';region='';comuna='';indicaciones=''};cupon=$null;items=@(@{idProducto=$state.productoId;nombre='Producto oficial Matías';cantidad=2})}|ConvertTo-Json -Depth 6
$venta=Invoke-RestMethod -Method Post -Uri "$base/ventas" -Headers $clienteHeaders -ContentType 'application/json' -Body $compra
$ventaRetry=Invoke-RestMethod -Method Post -Uri "$base/ventas" -Headers $clienteHeaders -ContentType 'application/json' -Body $compra
$stockCompra=Invoke-RestMethod -Uri "$base/existencias/$($state.productoId)" -Headers $adminHeaders
$stockEsperado=if($Reintentar -and $SoloPrincipal){4}else{3}
if($venta.total -ne 20000 -or $ventaRetry.id -ne $venta.id -or $stockCompra.stock -ne $stockEsperado){throw 'Falló el total, la idempotencia de compra o el stock esperado.'}
$bodyDevolucion=@{solicitudId=$state.devolucion;linea=0;cantidad=1}|ConvertTo-Json
$reembolso=Invoke-RestMethod -Method Post -Uri "$base/ventas/$($venta.id)/devoluciones" -Headers $adminHeaders -ContentType 'application/json' -Body $bodyDevolucion
$reembolsoRetry=Invoke-RestMethod -Method Post -Uri "$base/ventas/$($venta.id)/devoluciones" -Headers $adminHeaders -ContentType 'application/json' -Body $bodyDevolucion
$stockFinal=Invoke-RestMethod -Uri "$base/existencias/$($state.productoId)" -Headers $adminHeaders
$stockPostPrimaryEsperado=if($Reintentar -and !$SoloPrincipal){3}else{4}
if($reembolso.monto -ne 10000 -or $reembolsoRetry.id -ne $reembolso.id -or $stockFinal.stock -ne $stockPostPrimaryEsperado){throw 'Falló la idempotencia de devolución o el stock esperado del caso principal.'}
foreach($codigo in @('HYPE10','VENCIDO','INACTIVO')){$resultado=Invoke-RestMethod -Method Post -Uri "$base/cupones/validaciones" -ContentType 'application/json' -Body (@{codigo=$codigo;subtotal=20000}|ConvertTo-Json);Write-Host "Cupón ${codigo}: válido=$($resultado.valido) motivo=$($resultado.motivo)";if(($codigo -eq 'HYPE10') -ne $resultado.valido){throw "Resultado inesperado para el cupón $codigo."}}
$subtotalBajo=Invoke-RestMethod -Method Post -Uri "$base/cupones/validaciones" -ContentType 'application/json' -Body (@{codigo='HYPE10';subtotal=4999}|ConvertTo-Json)
$retiro=Invoke-RestMethod -Method Post -Uri "$base/despachos/validaciones" -ContentType 'application/json' -Body (@{modalidad='retiro';direccion=''}|ConvertTo-Json)
$sinDireccion=Invoke-RestMethod -Method Post -Uri "$base/despachos/validaciones" -ContentType 'application/json' -Body (@{modalidad='domicilio';direccion=''}|ConvertTo-Json)
if($subtotalBajo.valido -or !$retiro.valido -or $retiro.tarifa -ne 0 -or $sinDireccion.valido){throw 'Falló validación adicional de cupón o despacho.'}
$demasiado=@{solicitudId=[guid]::NewGuid().ToString();linea=0;cantidad=99}|ConvertTo-Json
try{Invoke-RestMethod -Method Post -Uri "$base/ventas/$($venta.id)/devoluciones" -Headers $adminHeaders -ContentType 'application/json' -Body $demasiado|Out-Null;throw 'Se aceptó una devolución excesiva.'}catch{if($_.Exception.Response.StatusCode.value__ -ne 409){throw}}
try{Invoke-RestMethod -Uri "$base/reportes?desde=$($state.fecha)&hasta=$($state.fecha)" -Headers $clienteHeaders|Out-Null;throw 'El Cliente pudo consultar reportes.'}catch{if($_.Exception.Response.StatusCode.value__ -ne 403){throw}}
$informe=Invoke-RestMethod -Uri "$base/reportes?desde=$($state.fecha)&hasta=$($state.fecha)" -Headers $adminHeaders
$brutoEsperado=if($Reintentar -and !$SoloPrincipal){35000}else{20000};$devueltoEsperado=if($Reintentar -and !$SoloPrincipal){17500}else{10000};$netoEsperado=if($Reintentar -and !$SoloPrincipal){17500}else{10000}
if($informe.ventasBrutas -ne $brutoEsperado -or $informe.montosDevueltos -ne $devueltoEsperado -or $informe.ventasNetas -ne $netoEsperado){throw 'Los importes agregados del período no coinciden con las compras de prueba. Usa un esquema de prueba limpio.'}
$csv=Invoke-WebRequest -Uri "$base/reportes/csv?desde=$($state.fecha)&hasta=$($state.fecha)" -Headers $adminHeaders
if($csv.Content -notmatch 'ventas_brutas, montos_devueltos' -and $csv.Content -notmatch 'ventas_brutas,montos_devueltos'){throw 'El CSV no incluye las columnas de ventas y devoluciones.'}
$historialCliente=Invoke-RestMethod -Uri "$base/devoluciones" -Headers $clienteHeaders
$propias=@($historialCliente|Where-Object{$_.solicitud -eq $state.devolucion});$ajenas=@($historialCliente|Where-Object{$_.clienteRun -ne $state.run})
if($propias.Count -eq 0 -or $ajenas.Count -gt 0){throw 'El Cliente no recibió exclusivamente su historial de devoluciones.'}
$cuentasLocales=Get-Content -Raw 'data/cuentas-locales.json'|ConvertFrom-Json
$vendedor=Invoke-RestMethod -Method Post -Uri "$base/sesion/login" -Headers @{'X-Hype-Sesion'='1'} -ContentType 'application/json' -Body (@{correo='vendedor@duocuc.cl';password=$cuentasLocales.vendedor}|ConvertTo-Json)
$historialVendedor=Invoke-RestMethod -Uri "$base/devoluciones" -Headers @{Authorization="Bearer $($vendedor.accessToken)"}
if(@($historialVendedor|Where-Object{$_.solicitud -eq $state.devolucion}).Count -eq 0){throw 'El Vendedor no pudo consultar el historial completo.'}
try{Invoke-RestMethod -Method Post -Uri "$base/ventas/$($venta.id)/devoluciones" -Headers $clienteHeaders -ContentType 'application/json' -Body (@{solicitudId=[guid]::NewGuid().ToString();linea=0;cantidad=1}|ConvertTo-Json)|Out-Null;throw 'El Cliente pudo registrar una devolución.'}catch{if($_.Exception.Response.StatusCode.value__ -ne 403){throw}}
try{Invoke-RestMethod -Method Post -Uri "$base/ventas/$($venta.id)/devoluciones" -Headers @{Authorization="Bearer $($vendedor.accessToken)"} -ContentType 'application/json' -Body (@{solicitudId=[guid]::NewGuid().ToString();linea=0;cantidad=1}|ConvertTo-Json)|Out-Null;throw 'El Vendedor pudo registrar una devolución.'}catch{if($_.Exception.Response.StatusCode.value__ -ne 403){throw}}
try{Invoke-RestMethod -Method Patch -Uri "$base/despachos/$($venta.id)/estado" -Headers @{Authorization="Bearer $($vendedor.accessToken)"} -ContentType 'application/json' -Body (@{estado='Preparando'}|ConvertTo-Json)|Out-Null;throw 'El Vendedor pudo cambiar el estado del despacho.'}catch{if($_.Exception.Response.StatusCode.value__ -ne 403){throw}}
if ($SoloPrincipal) {
  if ($csv.Content -notmatch ',20000,10000,10000,') { throw 'El CSV no coincide con el caso principal.' }
  Write-Host "Venta #$($venta.numero): stock $($stockFinal.stock), bruto $($venta.total), devolución $($reembolso.monto), neto $($informe.ventasNetas)."
  return
}
$compraConCupon=@{solicitud=$state.solicitudCupon;entrega=@{nombre='Matías';apellidos='Prueba';correo=$state.correo;opcionEntrega='retiro';calle='';depto='';region='';comuna='';indicaciones=''};cupon='HYPE10';items=@(@{idProducto=$state.productoId;nombre='Producto oficial Matías';cantidad=2})}|ConvertTo-Json -Depth 6
$ventaConCupon=Invoke-RestMethod -Method Post -Uri "$base/ventas" -Headers $clienteHeaders -ContentType 'application/json' -Body $compraConCupon
$ventaCuponRepetida=Invoke-RestMethod -Method Post -Uri "$base/ventas" -Headers $clienteHeaders -ContentType 'application/json' -Body $compraConCupon
if($ventaConCupon.subtotal -ne 20000 -or $ventaConCupon.descuento -ne 5000 -or $ventaConCupon.total -ne 15000 -or $ventaCuponRepetida.id -ne $ventaConCupon.id){throw 'Falló la compra con cupón o su reintento.'}
$devolucionConCupon=@{solicitudId=$state.devolucionCupon;linea=0;cantidad=1}|ConvertTo-Json
$montoCupon=Invoke-RestMethod -Method Post -Uri "$base/ventas/$($ventaConCupon.id)/devoluciones" -Headers $adminHeaders -ContentType 'application/json' -Body $devolucionConCupon
$montoCuponRepetido=Invoke-RestMethod -Method Post -Uri "$base/ventas/$($ventaConCupon.id)/devoluciones" -Headers $adminHeaders -ContentType 'application/json' -Body $devolucionConCupon
$stockConCupon=Invoke-RestMethod -Uri "$base/existencias/$($state.productoId)" -Headers $adminHeaders
if($montoCupon.monto -ne 7500 -or $montoCuponRepetido.id -ne $montoCupon.id -or $stockConCupon.stock -ne 3){throw 'Falló el prorrateo de cupón o la idempotencia del segundo reembolso.'}
Write-Host "Venta #$($venta.numero): bruto $($venta.total); devolución $($reembolso.monto); neto primario $($informe.ventasNetas). Cupón: reintegro $($montoCupon.monto); stock tras ambos casos $($stockConCupon.stock)."
Write-Host "Caso completado. Después de reiniciar todos los servicios, ejecuta .\docs\prueba-oficial.ps1 -Reintentar. UUID guardados en $statePath"
