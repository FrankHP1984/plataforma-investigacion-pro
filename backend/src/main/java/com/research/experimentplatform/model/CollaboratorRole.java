package com.research.experimentplatform.model;

// Rol de un investigador dentro del equipo de un experimento (Fase B del plan de "equipos de
// investigadores y organizaciones"). Inspirado en los tres niveles de permiso de OSF
// (admin / read+write / read) y en la separacion de responsabilidades que ya usa la plataforma
// para las acciones irreversibles (activar y finalizar un experimento).
public enum CollaboratorRole {

    // Responsable ultimo del experimento: todo lo del colaborador, mas gestionar el equipo,
    // afiliar la organizacion y ejecutar las acciones irreversibles (activar/finalizar/borrar).
    // Debe haber exactamente uno activo por experimento.
    PRINCIPAL_INVESTIGATOR,

    // Puede editar el diseno (fases, preguntas, grupos) y consultar respuestas y estadisticas,
    // pero no gestionar el equipo ni causar danos irreversibles.
    COLLABORATOR,

    // Solo lectura: ve el diseno, las respuestas y las estadisticas. Cubre el caso del tutor de
    // TFG o el supervisor que sigue el progreso sin poder tocar nada.
    VIEWER
}
