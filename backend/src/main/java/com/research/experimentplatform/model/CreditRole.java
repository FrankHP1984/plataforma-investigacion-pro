package com.research.experimentplatform.model;

// Taxonomia CRediT (Contributor Roles Taxonomy), estandar ANSI/NISO Z39.104-2022, con sus 14
// roles. Fase E del plan.
//
// Distincion importante que el plan subraya: CRediT no decide QUIEN es autor -- eso lo definen
// los criterios ICMJE y es un juicio humano que el software no debe intentar verificar -- sino
// que describe QUE hizo cada persona. Por eso estos roles son opcionales, los declara cada
// investigador, y NO conceden ni retiran ningun permiso: son metadatos de contribucion, utiles
// de cara al informe exportable.
public enum CreditRole {

    CONCEPTUALIZATION,
    DATA_CURATION,
    FORMAL_ANALYSIS,
    FUNDING_ACQUISITION,
    INVESTIGATION,
    METHODOLOGY,
    PROJECT_ADMINISTRATION,
    RESOURCES,
    SOFTWARE,
    SUPERVISION,
    VALIDATION,
    VISUALIZATION,
    WRITING_ORIGINAL_DRAFT,
    WRITING_REVIEW_EDITING
}
