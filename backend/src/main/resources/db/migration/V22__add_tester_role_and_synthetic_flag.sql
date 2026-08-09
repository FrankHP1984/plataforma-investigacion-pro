-- Banco de Pruebas: primera pieza del subsistema de testing permanente (ver
-- PLAN_BANCO_DE_PRUEBAS.md). El rol TESTER en si mismo no necesita SQL -- la tabla "users" no
-- tiene ningun check constraint sobre la columna "role" (es una tabla baseline pre-Flyway, ver
-- V21), asi que anadir un valor al enum UserRole.java es suficiente.
--
-- Lo que si necesita columna nueva es poder identificar sin ambiguedad que una fila de "users"
-- es sintetica: la cuenta TESTER y cada participante mock que ella cree. Ver la seccion
-- "Identificacion de usuarios falsos" del plan tecnico -- is_synthetic es la fuente de verdad,
-- no un patron de email ni "pertenece a tal cuenta".

alter table users add column is_synthetic boolean not null default false;
