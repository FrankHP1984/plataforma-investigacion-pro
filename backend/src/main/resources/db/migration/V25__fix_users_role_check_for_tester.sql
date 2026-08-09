-- Corrige la suposicion equivocada de V22: alli se afirmo que la tabla "users" no tenia ningun
-- check constraint sobre la columna "role" y que bastaba con anadir el valor al enum UserRole.java.
-- Es falso: la baseline pre-Flyway creo "users_role_check" con solo RESEARCHER/PARTICIPANT/ADMIN,
-- asi que cualquier intento de asignar el rol TESTER fallaba con 23514 y el Banco de Pruebas era
-- inalcanzable (sus herramientas MCP exigen role = TESTER; ver TestScenarioTools.requireTester).
--
-- Idempotente a proposito: en el entorno desplegado el constraint ya se corrigio a mano para
-- desbloquear la cuenta TESTER, de modo que esta migracion debe poder aplicarse sobre una base
-- que ya tenga la version correcta sin romperse.

alter table users drop constraint if exists users_role_check;

alter table users add constraint users_role_check
    check ((role)::text = any ((array[
        'RESEARCHER',
        'PARTICIPANT',
        'ADMIN',
        'TESTER'
    ])::text[]));
