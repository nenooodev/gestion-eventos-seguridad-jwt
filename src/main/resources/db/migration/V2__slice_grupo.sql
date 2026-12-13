-- V2 (slice del grupo): usuarios de la API con autenticación JWT y roles.
-- La columna password guarda siempre el hash BCrypt, nunca texto plano.

CREATE SEQUENCE usuario_seq START WITH 1 INCREMENT BY 50;

CREATE TABLE usuario (
    id       BIGINT NOT NULL PRIMARY KEY,
    username VARCHAR(255) NOT NULL UNIQUE,
    email    VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    rol      VARCHAR(255) NOT NULL
);
