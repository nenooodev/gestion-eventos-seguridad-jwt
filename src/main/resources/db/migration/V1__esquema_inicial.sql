-- V1: esquema inicial de GestionEventos (organizadores, eventos y participantes).
-- Las secuencias reproducen las que Hibernate crea con GenerationType.SEQUENCE:
--   evento_seq / organizador_seq con allocationSize por defecto (50),
--   sequence_participante con allocationSize = 1 (@SequenceGenerator en la entidad).

CREATE SEQUENCE evento_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE organizador_seq START WITH 1 INCREMENT BY 50;
CREATE SEQUENCE sequence_participante START WITH 1 INCREMENT BY 1;

CREATE TABLE organizador (
    id     BIGINT NOT NULL PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL UNIQUE
);

CREATE TABLE evento (
    id             BIGINT NOT NULL PRIMARY KEY,
    nombre         VARCHAR(255) NOT NULL UNIQUE,
    descripcion    VARCHAR(255) NOT NULL,
    organizador_id BIGINT,
    tipo           VARCHAR(255) NOT NULL,
    fecha_inicio   TIMESTAMP,
    fecha_fin      TIMESTAMP,
    CONSTRAINT fk_evento_organizador FOREIGN KEY (organizador_id) REFERENCES organizador (id)
);

CREATE TABLE participante (
    id          BIGINT NOT NULL PRIMARY KEY,
    nombre      VARCHAR(255) NOT NULL,
    usuario     VARCHAR(255) NOT NULL UNIQUE,
    contrasenia VARCHAR(255) NOT NULL,
    evento_id   BIGINT NOT NULL,
    CONSTRAINT fk_participante_evento FOREIGN KEY (evento_id) REFERENCES evento (id)
);
