-- Mismo problema que corrigio V25 con users_role_check, en otra tabla: la baseline pre-Flyway creo
-- "experiments_design_type_check" con los cinco disenos que existian entonces, y las migraciones
-- que anadieron MIXED_SUBJECTS (V7) y FACTORIAL (V8/V9) ampliaron el enum DesignType.java pero no
-- el constraint. Consecuencia: crear un experimento factorial o mixto reventaba con 23514 al
-- insertar, aunque toda la logica de la aplicacion los soportase.
--
-- Idempotente: en el entorno desplegado el constraint pudo corregirse a mano para desbloquear la
-- siembra del Banco de Pruebas.

alter table experiments drop constraint if exists experiments_design_type_check;

alter table experiments add constraint experiments_design_type_check
    check ((design_type)::text = any ((array[
        'PRETEST_POSTTEST',
        'BETWEEN_SUBJECTS',
        'WITHIN_SUBJECTS',
        'LONGITUDINAL',
        'CROSS_SECTIONAL',
        'MIXED_SUBJECTS',
        'FACTORIAL'
    ])::text[]));
