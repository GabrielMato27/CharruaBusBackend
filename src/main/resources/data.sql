-- src/main/resources/data.sql

-- 1) (Opcional) Creamos la extensión pgcrypto para usar crypt()
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 2) Insertamos el usuario ADMIN solo si no existe (evitamos duplicados)
INSERT INTO usuario (
    email,
    contrasena,
    email_verificado,
    nombre,
    apellido,
    fecha_nacimiento,
    tipo_documento,
    documento,
    rol,
    fecha_creacion,
    activo
) VALUES (
             'admin@admin.com',
             crypt('Admin123$', gen_salt('bf')),  -- bcrypt generado por PostgreSQL
             FALSE,
             'Admin',
             'Usuario',
             '1990-01-01',
             'CEDULA',
             '12345678',
             'ADMIN',
             CURRENT_TIMESTAMP,
             TRUE
         )
    ON CONFLICT (email) DO NOTHING;

-- 3) Insertamos en administrador solo si no había ya ese usuario
INSERT INTO administrador (usuario_id)
SELECT u.id
FROM usuario u
         LEFT JOIN administrador a ON a.usuario_id = u.id
WHERE u.email = 'admin@admin.com'
  AND a.usuario_id IS NULL;

-- 4) Insertamos en configuracion_sistema solo si no existe (evitamos duplicados)
INSERT INTO configuracion_sistema (
    nombre,
    valor_int
) VALUES (
             'descuento_estudiante',
             10
         )
    ON CONFLICT (nombre) DO NOTHING;

INSERT INTO configuracion_sistema (
    nombre,
    valor_int
) VALUES (
             'descuento_jubilado',
             15
         )
    ON CONFLICT (nombre) DO NOTHING;

INSERT INTO configuracion_sistema (
    nombre,
    valor_int
) VALUES (
             'limite_pasajes',
             5
         )
    ON CONFLICT (nombre) DO NOTHING;

INSERT INTO configuracion_sistema (
    nombre,
    valor_int
) VALUES (
             'horas_penalizacion',
             24
         )
    ON CONFLICT (nombre) DO NOTHING;

INSERT INTO configuracion_sistema (
    nombre,
    valor_int
) VALUES (
             'penalizacion_porcentaje',
             25
         )
    ON CONFLICT (nombre) DO NOTHING;

INSERT INTO configuracion_sistema (
    nombre,
    valor_int
) VALUES (
             'tiempo_cierre_ventas',
             10
         )
    ON CONFLICT (nombre) DO NOTHING;