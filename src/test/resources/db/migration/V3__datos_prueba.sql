-- V3 (SOLO TEST): usuarios de prueba para los tests de autenticación/autorización.
-- Este fichero vive en src/test/resources: Flyway lo ve únicamente en el classpath de tests.
-- Passwords de prueba (no reales): Organizador123 / Participante123 (guardadas como BCrypt).

INSERT INTO usuario (id, username, email, password, rol) VALUES
    (9001, 'organizador_demo', 'organizador_demo@test.local',
     '$2a$10$yORwXuUKdVdsu4sx.X0Q.eMIkp1B/lVbL732W3YiDHWtORNAmuIl.', 'ORGANIZADOR'),
    (9002, 'participante_demo', 'participante_demo@test.local',
     '$2a$10$PgYQsSgB7Vm6cP/F7bJ5vOkY/9LeyXSYUlIvRtswMzU3mY.B43P22', 'PARTICIPANTE');
