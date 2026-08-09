# Plantillas de escenario — Banco de Pruebas

Cada `*.json` en este directorio describe un estudio sintético completo que
`TestScenarioService` puede materializar: estructura (fases/grupos/preguntas) y el perfil
estadístico de las respuestas, para que el experimento resultante tenga estadísticas con sentido
en vez de ruido aleatorio. Ver `PLAN_BANCO_DE_PRUEBAS.md` en la raíz del repo.

## Esquema

```jsonc
{
  "templateId": "slug-unico",
  "templateVersion": "1.0",
  "designType": "PRETEST_POSTTEST",   // uno de los 7 valores de DesignType
  "title": "...",
  "description": "...",
  "consentText": "...",
  "debriefingText": "...",
  "participantCount": 40,

  // Solo para BETWEEN_SUBJECTS / MIXED_SUBJECTS. Ausente/null en el resto (para FACTORIAL los
  // grupos los genera FactorialDesignService automáticamente a partir de "factorial").
  "groups": ["Control", "Tratamiento"],

  "phases": [
    {
      "name": "Pretest",
      "phaseOrder": 1,
      // Offsets en dias respecto al momento de generar el escenario. Negativos = pasado, para
      // que las fases ya esten "cerradas" y el experimento se pueda finalizar de inmediato sin
      // mockear el reloj. Null = sin fecha (CROSS_SECTIONAL/BETWEEN_SUBJECTS simples).
      "startOffsetDays": -35,
      "endOffsetDays": -30,
      "questions": [
        {
          "text": "...",
          "type": "SCALE",           // TEXT | NUMBER | SCALE | MULTIPLE_CHOICE | BOOLEAN
          "minValue": 1, "maxValue": 7,
          "options": null,           // solo MULTIPLE_CHOICE
          "required": true,
          "questionOrder": 1,

          // Perfil de respuesta. Resolucion en cascada segun el diseno (ver
          // TestScenarioService#resolveProfile):
          //   1. profileByGroupAndCondition[grupo][condicion] -- solo MIXED_SUBJECTS
          //   2. profileByGroup[grupo]                        -- BETWEEN_SUBJECTS/FACTORIAL
          //      (para FACTORIAL el indice es el cellOrder-1 que asigna FactorialDesignService)
          //   3. profile                                      -- resto de disenos, sin variacion
          "profile": {"kind": "NORMAL", "mean": 5.1, "sd": 1.1},
          "profileByGroup": null,
          "profileByGroupAndCondition": null
        }
      ]
    }
  ],

  // Solo si designType=FACTORIAL. FactorialDesignService exige que el experimento NO tenga
  // grupos propios: el cruce de niveles los genera el genera automaticamente (2-4 factores,
  // 2-6 niveles cada uno).
  "factorial": {
    "factors": [
      {"name": "Tipo de mensaje", "levels": [{"name": "Amenaza", "code": "AMENAZA"}, {"name": "Ganancia", "code": "GANANCIA"}]},
      {"name": "Ansiedad basal", "levels": [{"name": "Alta", "code": "ALTA"}, {"name": "Baja", "code": "BAJA"}]}
    ]
  },

  // Solo si designType=MIXED_SUBJECTS. "groups" arriba es el factor entre-sujetos; esto anade
  // el factor intra-sujeto (condiciones repetidas dentro de cada fase).
  "mixed": {
    "betweenFactorName": "Tipo de entrenamiento",
    "withinFactorName": "Momento de medicion",
    "withinLevels": [{"name": "Antes", "code": "ANTES"}, {"name": "Despues", "code": "DESPUES"}],
    "sequenceMethod": "FIXED"
  }
}
```

Tipos de `profile.kind`:

- `NORMAL`: `mean`, `sd` — para `NUMBER`/`SCALE`, recortado a `[minValue, maxValue]`.
- `CATEGORICAL`: `weights` (alineado con `options`) — para `MULTIPLE_CHOICE`.
- `BOOLEAN`: `probabilityTrue` — para `BOOLEAN`.
- `TEXT`: `pool` (lista de respuestas de texto libre plausibles) — para `TEXT`.
