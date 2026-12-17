-- El id del perfil sigue identificando el historial. usuario_id representa el acceso vigente.
-- Primero se enlazan los perfiles existentes, antes de sustituir las dos FK de V1.
ALTER TABLE pacientes ADD COLUMN usuario_id bigint UNIQUE;
ALTER TABLE nutricionistas ADD COLUMN usuario_id bigint UNIQUE;
UPDATE pacientes SET usuario_id = id;
UPDATE nutricionistas SET usuario_id = id;

ALTER TABLE pacientes
  DROP FOREIGN KEY pacientes_ibfk_1,
  MODIFY fecha_nac date NULL, MODIFY genero varchar(20) NULL,
  ADD CONSTRAINT fk_paciente_cuenta FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE SET NULL;
ALTER TABLE nutricionistas
  DROP FOREIGN KEY nutricionistas_ibfk_1,
  MODIFY especialidad varchar(150) NULL,
  ADD CONSTRAINT fk_profesional_cuenta FOREIGN KEY (usuario_id) REFERENCES usuarios(id) ON DELETE SET NULL;
