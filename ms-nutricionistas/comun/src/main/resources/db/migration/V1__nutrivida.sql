CREATE TABLE usuarios (
  id bigint AUTO_INCREMENT PRIMARY KEY,
  nombre varchar(150) NOT NULL, correo varchar(254) UNIQUE NOT NULL,
  rut varchar(9) UNIQUE NOT NULL, telefono varchar(20) NOT NULL,
  rol varchar(20) NOT NULL CHECK (rol IN ('admin','nutricionista','paciente')),
  activo boolean NOT NULL DEFAULT true,
  clave_hash varchar(100) NOT NULL,
  fecha_creacion datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  fecha_actualizacion datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE pacientes (
  id bigint PRIMARY KEY,
  fecha_nac date NOT NULL, genero varchar(20) NOT NULL,
  FOREIGN KEY (id) REFERENCES usuarios(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE nutricionistas (
  id bigint PRIMARY KEY,
  especialidad varchar(150) NOT NULL, imagen varchar(255),
  FOREIGN KEY (id) REFERENCES usuarios(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE sesiones (
  sid char(36) PRIMARY KEY, usuario_id bigint NOT NULL,
  huella char(64) UNIQUE NOT NULL, vence datetime(3) NOT NULL,
  FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX sesiones_usuario ON sesiones(usuario_id);
CREATE TABLE citas (
  id bigint AUTO_INCREMENT PRIMARY KEY,
  paciente_id bigint NOT NULL,
  nutricionista_id bigint NOT NULL,
  inicio datetime NOT NULL, propuesta datetime,
  motivo varchar(500) NOT NULL, asistencia_confirmada boolean NOT NULL DEFAULT false,
  estado varchar(40) NOT NULL DEFAULT 'Pendiente'
    CHECK (estado IN ('Pendiente','Confirmada','Reprogramación solicitada','Cancelada','Completada','Inasistencia')),
  fecha_solicitud datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  turno datetime AS (IF(estado='Cancelada',NULL,inicio)) PERSISTENT,
  FOREIGN KEY (paciente_id) REFERENCES pacientes(id),
  FOREIGN KEY (nutricionista_id) REFERENCES nutricionistas(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
-- Los turnos son de 45 minutos y solo comienzan a la hora en punto.
CREATE UNIQUE INDEX turno_profesional ON citas(nutricionista_id,turno);
CREATE UNIQUE INDEX turno_paciente ON citas(paciente_id,turno);
CREATE TABLE fichas (
  id bigint AUTO_INCREMENT PRIMARY KEY,
  paciente_id bigint NOT NULL, nutricionista_id bigint NOT NULL,
  fecha date NOT NULL, peso_kg numeric(6,2) NOT NULL CHECK (peso_kg>0),
  talla_cm numeric(5,2) NOT NULL CHECK (talla_cm>0),
  cintura_cm numeric(5,2) CHECK (cintura_cm>0),
  plan_alimenticio varchar(4000) NOT NULL, observaciones varchar(2000),
  FOREIGN KEY (paciente_id) REFERENCES pacientes(id),
  FOREIGN KEY (nutricionista_id) REFERENCES nutricionistas(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX historial ON fichas(paciente_id,fecha DESC);
CREATE TABLE permisos (
  id bigint AUTO_INCREMENT PRIMARY KEY,
  nutricionista_id bigint NOT NULL,
  fecha_inicio date NOT NULL, fecha_fin date NOT NULL CHECK (fecha_fin >= fecha_inicio),
  justificativo varchar(2000) NOT NULL, fecha_solicitud datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  estado varchar(20) NOT NULL DEFAULT 'Pendiente' CHECK (estado IN ('Pendiente','Aprobado','Rechazado')),
  fecha_resolucion datetime(3),
  FOREIGN KEY (nutricionista_id) REFERENCES nutricionistas(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE faltas (
  id bigint AUTO_INCREMENT PRIMARY KEY,
  nutricionista_id bigint NOT NULL,
  fecha date NOT NULL, tipo varchar(50) NOT NULL, motivo varchar(2000) NOT NULL,
  fecha_registro datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), UNIQUE(nutricionista_id,fecha),
  FOREIGN KEY (nutricionista_id) REFERENCES nutricionistas(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
