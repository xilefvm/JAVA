-- =====================================================================
-- Citavex · esquema de base de datos (SQLite; portable a PostgreSQL)
--
-- Convenciones:
--   * Fechas/horas como TEXT 'yyyy-MM-dd HH:mm' (orden lexicográfico = cronológico).
--   * Estados y tipos restringidos con CHECK (equivalen a los enums Java).
--   * Solapes de citas por recurso protegidos también por triggers.
--   * Versión 1: también adopta bases existentes creadas antes del versionado.
-- =====================================================================

CREATE TABLE IF NOT EXISTS configuracion (
    clave   TEXT PRIMARY KEY,
    valor   TEXT NOT NULL
);

INSERT OR IGNORE INTO configuracion (clave, valor) VALUES
    ('tipo_negocio', 'GENERAL'),
    ('etiqueta_dato_extra', 'Notas especiales');

CREATE TABLE IF NOT EXISTS clientes (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre      TEXT    NOT NULL CHECK (length(trim(nombre)) > 0),
    telefono    TEXT    CHECK (telefono IS NULL OR length(trim(telefono)) > 0),
    email       TEXT    CHECK (email IS NULL OR email LIKE '%@%'),
    notas       TEXT,
    dato_extra  TEXT,
    creado_en   TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M', 'now', 'localtime'))
);

CREATE INDEX IF NOT EXISTS idx_clientes_nombre ON clientes (nombre COLLATE NOCASE);
CREATE INDEX IF NOT EXISTS idx_clientes_telefono ON clientes (telefono);

CREATE TABLE IF NOT EXISTS servicios (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre          TEXT          NOT NULL CHECK (length(trim(nombre)) > 0),
    duracion_min    INTEGER       NOT NULL CHECK (duracion_min BETWEEN 5 AND 720),
    precio_base     NUMERIC(10,2) NOT NULL DEFAULT 0 CHECK (precio_base >= 0),
    categoria       TEXT          NOT NULL DEFAULT 'General',
    activo          INTEGER       NOT NULL DEFAULT 1 CHECK (activo IN (0, 1)),
    UNIQUE (nombre)
);

CREATE TABLE IF NOT EXISTS recursos (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre      TEXT    NOT NULL CHECK (length(trim(nombre)) > 0),
    tipo        TEXT    NOT NULL CHECK (tipo IN ('PROFESIONAL', 'BOX', 'SILLON')),
    activo      INTEGER NOT NULL DEFAULT 1 CHECK (activo IN (0, 1)),
    UNIQUE (nombre)
);

CREATE TABLE IF NOT EXISTS citas (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    cliente_id   INTEGER NOT NULL REFERENCES clientes (id) ON DELETE RESTRICT,
    servicio_id  INTEGER NOT NULL REFERENCES servicios (id) ON DELETE RESTRICT,
    recurso_id   INTEGER NOT NULL REFERENCES recursos (id) ON DELETE RESTRICT,
    inicio       TEXT    NOT NULL CHECK (inicio GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9] [0-9][0-9]:[0-9][0-9]'),
    fin          TEXT    NOT NULL CHECK (fin GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9] [0-9][0-9]:[0-9][0-9]'),
    estado       TEXT    NOT NULL DEFAULT 'PROGRAMADA'
                         CHECK (estado IN ('PROGRAMADA', 'CONFIRMADA', 'COMPLETADA', 'CANCELADA', 'NO_ASISTIO')),
    notas        TEXT,
    creado_en    TEXT    NOT NULL DEFAULT (strftime('%Y-%m-%d %H:%M', 'now', 'localtime')),
    CHECK (fin > inicio)
);

-- Búsquedas por agenda diaria, por profesional/box, por cliente y por estado
CREATE INDEX IF NOT EXISTS idx_citas_recurso_inicio ON citas (recurso_id, inicio);
CREATE INDEX IF NOT EXISTS idx_citas_inicio         ON citas (inicio);
CREATE INDEX IF NOT EXISTS idx_citas_cliente        ON citas (cliente_id, inicio);
CREATE INDEX IF NOT EXISTS idx_citas_estado         ON citas (estado, inicio);

-- Un recurso no puede tener dos citas que ocupen agenda y se solapen.
-- Intervalos semiabiertos [inicio, fin): tocarse en el límite NO es solape.
-- Solo PROGRAMADA, CONFIRMADA y COMPLETADA ocupan agenda; CANCELADA y NO_ASISTIO liberan el hueco.
CREATE TRIGGER IF NOT EXISTS trg_citas_sin_solape_insert
BEFORE INSERT ON citas
WHEN NEW.estado IN ('PROGRAMADA', 'CONFIRMADA', 'COMPLETADA')
 AND EXISTS (
        SELECT 1 FROM citas o
         WHERE o.recurso_id = NEW.recurso_id
           AND o.estado IN ('PROGRAMADA', 'CONFIRMADA', 'COMPLETADA')
           AND NEW.inicio < o.fin
           AND NEW.fin > o.inicio)
BEGIN
    SELECT RAISE(ABORT, 'Solape horario: el recurso ya tiene una cita en ese intervalo');
END;

CREATE TRIGGER IF NOT EXISTS trg_citas_sin_solape_update
BEFORE UPDATE OF recurso_id, inicio, fin, estado ON citas
WHEN NEW.estado IN ('PROGRAMADA', 'CONFIRMADA', 'COMPLETADA')
 AND EXISTS (
        SELECT 1 FROM citas o
         WHERE o.id <> NEW.id
           AND o.recurso_id = NEW.recurso_id
           AND o.estado IN ('PROGRAMADA', 'CONFIRMADA', 'COMPLETADA')
           AND NEW.inicio < o.fin
           AND NEW.fin > o.inicio)
BEGIN
    SELECT RAISE(ABORT, 'Solape horario: el recurso ya tiene una cita en ese intervalo');
END;
