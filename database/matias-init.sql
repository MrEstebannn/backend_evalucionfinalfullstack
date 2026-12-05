-- MySQL 8.4. Las tablas de los módulos son distintas y cada una tiene un
-- único servicio escritor; pueden moverse a esquemas separados con *_DB_URL.
USE hype;

CREATE TABLE IF NOT EXISTS cupon (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  codigo VARCHAR(40) NOT NULL UNIQUE,
  descuento BIGINT NOT NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  vence DATE NULL
);
INSERT IGNORE INTO cupon(codigo,descuento,activo,vence) VALUES
 ('HYPE10',5000,TRUE,'2030-12-31'),
 ('DESCUENTO10',5000,TRUE,'2030-12-31'),
 ('SEPTIEMBRE10',5000,TRUE,'2030-12-31'),
 ('VENCIDO',5000,TRUE,'2020-01-01'),
 ('INACTIVO',5000,FALSE,'2030-12-31');

CREATE TABLE IF NOT EXISTS modalidad_despacho (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  codigo VARCHAR(255) NOT NULL UNIQUE,
  tarifa BIGINT NOT NULL,
  activa BOOLEAN NOT NULL DEFAULT TRUE
);
INSERT IGNORE INTO modalidad_despacho(codigo,tarifa,activa) VALUES
 ('retiro',0,TRUE),('domicilio',3990,TRUE),('express',6990,TRUE);
CREATE TABLE IF NOT EXISTS despacho (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  venta_id BIGINT NOT NULL UNIQUE,
  modalidad VARCHAR(255) NOT NULL,
  tarifa_historica BIGINT NOT NULL,
  direccion VARCHAR(255),
  estado VARCHAR(255) NOT NULL DEFAULT 'Pendiente'
);

CREATE TABLE IF NOT EXISTS devolucion (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  solicitud BINARY(16) NOT NULL UNIQUE,
  venta_id BIGINT NOT NULL,
  linea INT NOT NULL,
  cantidad INT NOT NULL,
  monto BIGINT NOT NULL,
  producto_id BIGINT NOT NULL,
  reserva_original BINARY(16) NOT NULL,
  cliente_run VARCHAR(255) NOT NULL,
  estado VARCHAR(255) NOT NULL,
  creada TIMESTAMP(6) NOT NULL
);

CREATE TABLE IF NOT EXISTS evento_reporte (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  venta_id BIGINT NOT NULL,
  tipo VARCHAR(255) NOT NULL,
  monto BIGINT NOT NULL,
  descuento BIGINT NOT NULL,
  creada TIMESTAMP(6) NOT NULL
);

-- Hibernate crea/actualiza las entidades al iniciar cada servicio. Ventas
-- conserva el esquema histórico TIENDA_DB_URL/DB_URL del proyecto base.
