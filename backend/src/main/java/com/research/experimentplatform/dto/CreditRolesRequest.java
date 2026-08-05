package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.CreditRole;

import java.util.Set;

// Declaracion de roles CRediT de un colaborador (Fase E). Puede venir vacia: no declarar
// contribucion es una respuesta valida, y el software no debe exigirla ni interpretarla.
public record CreditRolesRequest(Set<CreditRole> creditRoles) {
}
