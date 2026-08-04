package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.repository.PhaseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PhaseValidatorTest {

    @Mock
    private PhaseRepository phaseRepository;

    private PhaseValidator phaseValidator;

    @BeforeEach
    void setUp() {
        phaseValidator = new PhaseValidator(phaseRepository, new DateRangeValidator());
    }

    @Test
    void validatePhaseDates_finAntesDeInicio_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                phaseValidator.validatePhaseDates(LocalDateTime.now(), LocalDateTime.now().minusDays(1)));
    }

    @Test
    void validatePhaseWithinExperimentRange_inicioAnteriorAlExperimento_lanzaBadRequest() {
        Experiment experiment = new Experiment();
        experiment.setStartDate(LocalDateTime.now());
        experiment.setEndDate(LocalDateTime.now().plusDays(30));

        assertThrows(BadRequestException.class, () ->
                phaseValidator.validatePhaseWithinExperimentRange(
                        experiment, LocalDateTime.now().minusDays(1), null));
    }

    @Test
    void validatePhaseWithinExperimentRange_finPosteriorAlExperimento_lanzaBadRequest() {
        Experiment experiment = new Experiment();
        experiment.setStartDate(LocalDateTime.now());
        experiment.setEndDate(LocalDateTime.now().plusDays(30));

        assertThrows(BadRequestException.class, () ->
                phaseValidator.validatePhaseWithinExperimentRange(
                        experiment, null, LocalDateTime.now().plusDays(31)));
    }

    @Test
    void validatePhaseWithinExperimentRange_dentroDelRango_noLanza() {
        Experiment experiment = new Experiment();
        experiment.setStartDate(LocalDateTime.now());
        experiment.setEndDate(LocalDateTime.now().plusDays(30));

        assertDoesNotThrow(() -> phaseValidator.validatePhaseWithinExperimentRange(
                experiment, LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(10)));
    }

    @Test
    void validatePhaseOrderUnique_ordenDuplicado_lanzaBadRequest() {
        Phase existente = new Phase();
        existente.setId(1L);
        existente.setPhaseOrder(2);
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(existente));

        assertThrows(BadRequestException.class, () ->
                phaseValidator.validatePhaseOrderUnique(10L, 2, null));
    }

    @Test
    void validatePhaseOrderUnique_excluyendoSuPropiaFase_noLanza() {
        Phase existente = new Phase();
        existente.setId(1L);
        existente.setPhaseOrder(2);
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(existente));

        assertDoesNotThrow(() -> phaseValidator.validatePhaseOrderUnique(10L, 2, 1L));
    }

    @Test
    void validatePhaseOrderUnique_mismoOrdenEnBrazosDistintos_noLanza() {
        Experiment experiment = new Experiment();
        experiment.setId(10L);
        Group control = new Group();
        control.setId(1L);
        control.setExperiment(experiment);
        Group intervention = new Group();
        intervention.setId(2L);
        intervention.setExperiment(experiment);
        Phase existing = new Phase();
        existing.setId(1L);
        existing.setPhaseOrder(2);
        existing.setGroup(control);
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(existing));

        assertDoesNotThrow(() -> phaseValidator.validatePhaseOrderUnique(10L, 2, null, intervention));
    }

    @Test
    void validatePhaseOrderUnique_mismoOrdenEnMismoBrazo_lanzaBadRequest() {
        Experiment experiment = new Experiment();
        experiment.setId(10L);
        Group control = new Group();
        control.setId(1L);
        control.setExperiment(experiment);
        Phase existing = new Phase();
        existing.setId(1L);
        existing.setPhaseOrder(2);
        existing.setGroup(control);
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(existing));

        assertThrows(BadRequestException.class,
                () -> phaseValidator.validatePhaseOrderUnique(10L, 2, null, control));
    }

    @Test
    void validateNoOverlap_fasesSolapadas_lanzaBadRequest() {
        Phase existente = new Phase();
        existente.setId(1L);
        existente.setName("Fase existente");
        existente.setStartDate(LocalDateTime.now());
        existente.setEndDate(LocalDateTime.now().plusDays(10));
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(existente));

        assertThrows(BadRequestException.class, () ->
                phaseValidator.validateNoOverlap(10L,
                        LocalDateTime.now().plusDays(5), LocalDateTime.now().plusDays(15), null, null, null, false));
    }

    @Test
    void validateNoOverlap_fasesSinSolapar_noLanza() {
        Phase existente = new Phase();
        existente.setId(1L);
        existente.setName("Fase existente");
        existente.setStartDate(LocalDateTime.now());
        existente.setEndDate(LocalDateTime.now().plusDays(10));
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(existente));

        assertDoesNotThrow(() -> phaseValidator.validateNoOverlap(10L,
                LocalDateTime.now().plusDays(11), LocalDateTime.now().plusDays(20), null, null, null, false));
    }

    @Test
    void validateNoOverlap_faseExistenteAbiertaSinEndDate_seConsideraIndefinidaYLanza() {
        // Antes este caso no se detectaba en absoluto: una fase sin endDate se ignoraba.
        Phase existente = new Phase();
        existente.setId(1L);
        existente.setName("Ola 2 (abierta)");
        existente.setStartDate(LocalDateTime.now());
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(existente));

        assertThrows(BadRequestException.class, () ->
                phaseValidator.validateNoOverlap(10L,
                        LocalDateTime.now().plusDays(5), LocalDateTime.now().plusDays(15), null, null, null, false));
    }

    @Test
    void validateNoOverlap_nuevaFaseAbiertaQueEmpiezaAntesDeQueTermineLaExistente_lanza() {
        Phase existente = new Phase();
        existente.setId(1L);
        existente.setName("Fase existente");
        existente.setStartDate(LocalDateTime.now());
        existente.setEndDate(LocalDateTime.now().plusDays(10));
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(existente));

        assertThrows(BadRequestException.class, () ->
                phaseValidator.validateNoOverlap(10L,
                        LocalDateTime.now().plusDays(5), null, null, null, null, false));
    }

    @Test
    void validateNoOverlap_ambasAbiertasSinEndDate_lanza() {
        Phase existente = new Phase();
        existente.setId(1L);
        existente.setName("Fase existente abierta");
        existente.setStartDate(LocalDateTime.now());
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(existente));

        assertThrows(BadRequestException.class, () ->
                phaseValidator.validateNoOverlap(10L, LocalDateTime.now().plusDays(1), null, null, null, null, false));
    }

    @Test
    void validateNoOverlap_gruposDistintos_seIgnoranEntreSi_noLanza() {
        // BETWEEN_SUBJECTS: las fases de distintos grupos son pistas paralelas, no un solapamiento real.
        Group grupoA = new Group(); grupoA.setId(1L);
        Group grupoB = new Group(); grupoB.setId(2L);

        Phase faseGrupoA = new Phase();
        faseGrupoA.setId(1L);
        faseGrupoA.setName("Tratamiento A");
        faseGrupoA.setStartDate(LocalDateTime.now());
        faseGrupoA.setEndDate(LocalDateTime.now().plusDays(10));
        faseGrupoA.setGroup(grupoA);
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(faseGrupoA));

        assertDoesNotThrow(() -> phaseValidator.validateNoOverlap(10L,
                LocalDateTime.now(), LocalDateTime.now().plusDays(10), null, grupoB, null, false));
    }

    @Test
    void validateNoOverlap_mismoGrupo_siSeComparan_lanza() {
        Group grupoA = new Group(); grupoA.setId(1L);

        Phase faseGrupoA = new Phase();
        faseGrupoA.setId(1L);
        faseGrupoA.setName("Tratamiento A - sesión 1");
        faseGrupoA.setStartDate(LocalDateTime.now());
        faseGrupoA.setEndDate(LocalDateTime.now().plusDays(10));
        faseGrupoA.setGroup(grupoA);
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(faseGrupoA));

        assertThrows(BadRequestException.class, () -> phaseValidator.validateNoOverlap(10L,
                LocalDateTime.now().plusDays(5), LocalDateTime.now().plusDays(15), null, grupoA, null, false));
    }

    // --- validateChronologicalOrder ---
    // Regresión del hallazgo: se podía crear una fase con orden mayor pero fecha anterior a
    // una fase con orden menor (p. ej. una oleada longitudinal "2" fechada antes que la "1"),
    // y no se detectaba hasta el intento de activación del experimento.

    @Test
    void validateChronologicalOrder_ordenMayorConFechaAnterior_lanzaBadRequest() {
        Phase ola1 = new Phase();
        ola1.setId(1L);
        ola1.setName("Ola 1");
        ola1.setPhaseOrder(1);
        ola1.setStartDate(LocalDateTime.now());
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(ola1));

        assertThrows(BadRequestException.class, () ->
                phaseValidator.validateChronologicalOrder(10L, "Ola 2", 2,
                        LocalDateTime.now().minusDays(1), null, null, true));
    }

    @Test
    void validateChronologicalOrder_ordenCoherente_noLanza() {
        Phase ola1 = new Phase();
        ola1.setId(1L);
        ola1.setName("Ola 1");
        ola1.setPhaseOrder(1);
        ola1.setStartDate(LocalDateTime.now());
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(ola1));

        assertDoesNotThrow(() ->
                phaseValidator.validateChronologicalOrder(10L, "Ola 2", 2,
                        LocalDateTime.now().plusDays(30), null, null, true));
    }

    @Test
    void validateChronologicalOrder_disenoSinLineaTemporalUnica_noSeAplica() {
        // usesSingleTimeline=false (p.ej. BETWEEN_SUBJECTS): no se exige orden cronológico,
        // ni siquiera se consulta el repositorio.
        assertDoesNotThrow(() ->
                phaseValidator.validateChronologicalOrder(10L, "Ola 2", 2,
                        LocalDateTime.now().minusDays(1), null, null, false));
    }

    // --- validateOpenEndedOnlyIfLast / regresión: fase abierta en LONGITUDINAL bloqueando fases posteriores ---
    // Hallazgo real: en LONGITUDINAL no se exige fecha de fin (a diferencia de Pretest-Postest),
    // pero una fase sin fecha de fin se trataba como abierta indefinidamente en validateNoOverlap,
    // bloqueando cualquier fase posterior de la secuencia. Ahora solo se permite dejar abierta la
    // última fase de la secuencia (mayor phaseOrder).

    @Test
    void validateOpenEndedOnlyIfLast_hayFaseConOrdenMayor_lanzaBadRequest() {
        Phase ola2 = new Phase();
        ola2.setId(2L);
        ola2.setPhaseOrder(2);
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(ola2));

        assertThrows(BadRequestException.class, () ->
                phaseValidator.validateOpenEndedOnlyIfLast(10L, 1, null, null, true));
    }

    @Test
    void validateOpenEndedOnlyIfLast_esLaUltima_noLanza() {
        Phase ola1 = new Phase();
        ola1.setId(1L);
        ola1.setPhaseOrder(1);
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(ola1));

        assertDoesNotThrow(() ->
                phaseValidator.validateOpenEndedOnlyIfLast(10L, 2, null, null, true));
    }

    @Test
    void validateOpenEndedOnlyIfLast_tieneFechaDeFin_noSeAplicaAunqueNoSeaLaUltima() {
        // Con endDate presente, el método no necesita consultar el repositorio: no hay nada que validar.
        assertDoesNotThrow(() ->
                phaseValidator.validateOpenEndedOnlyIfLast(10L, 1, LocalDateTime.now().plusDays(10), null, true));
    }

    @Test
    void validateNoOverlap_faseAbiertaAnteriorEnLineaTemporalUnica_noBloqueaLaSiguiente() {
        // Antes del fix: esta fase (Ola 1, sin endDate, phaseOrder=1) hacía que crear la Ola 2
        // (phaseOrder=2, posterior) fallara por "solapamiento", ya que se trataba como abierta
        // para siempre. Ahora, al ser anterior por orden en una línea temporal única, no bloquea.
        Phase ola1 = new Phase();
        ola1.setId(1L);
        ola1.setName("Ola 1 (abierta)");
        ola1.setPhaseOrder(1);
        ola1.setStartDate(LocalDateTime.now());
        when(phaseRepository.findByExperimentId(10L)).thenReturn(List.of(ola1));

        assertDoesNotThrow(() -> phaseValidator.validateNoOverlap(10L,
                LocalDateTime.now().plusDays(30), LocalDateTime.now().plusDays(40),
                null, null, 2, true));
    }
}
