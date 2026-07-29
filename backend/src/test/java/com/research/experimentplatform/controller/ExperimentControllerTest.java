package com.research.experimentplatform.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.research.experimentplatform.controller.support.TestAuth;
import com.research.experimentplatform.controller.support.WebMvcTestSecurityConfig;
import com.research.experimentplatform.dto.CreateExperimentRequest;
import com.research.experimentplatform.dto.ExperimentDTO;
import com.research.experimentplatform.dto.UpdateExperimentRequest;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.service.EnrollmentService;
import com.research.experimentplatform.service.ExperimentService;
import com.research.experimentplatform.service.GroupService;
import com.research.experimentplatform.service.MeasurementScaleService;
import com.research.experimentplatform.service.PhaseService;
import com.research.experimentplatform.security.ApiKeyAuthenticationFilter;
import com.research.experimentplatform.security.SupabaseAuthenticationFilter;
import com.research.experimentplatform.service.ResponseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ExperimentController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = { SupabaseAuthenticationFilter.class, ApiKeyAuthenticationFilter.class }))
@Import(WebMvcTestSecurityConfig.class)
class ExperimentControllerTest {

    @Autowired
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private ExperimentService experimentService;
    @MockitoBean
    private GroupService groupService;
    @MockitoBean
    private PhaseService phaseService;
    @MockitoBean
    private EnrollmentService enrollmentService;
    @MockitoBean
    private ResponseService responseService;
    @MockitoBean
    private MeasurementScaleService measurementScaleService;

    private static final String SUPA_ID = "supa-123";

    private ExperimentDTO dto(Long id) {
        return new ExperimentDTO(id, "Mi experimento", "desc", DesignType.PRETEST_POSTTEST,
                null, null, ExperimentStatus.DRAFT, 1L, null, null);
    }

    // --- GET (públicos) ---

    @Test
    void getAllExperiments_devuelvePaginaSinNecesidadDeRol() throws Exception {
        Page<ExperimentDTO> page = new PageImpl<>(List.of(dto(1L)));
        when(experimentService.getAllExperiments(any())).thenReturn(page);

        mockMvc.perform(get("/api/experiments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Mi experimento"));
    }

    @Test
    void getExperiment_porId_devuelve200() throws Exception {
        when(experimentService.getExperiment(7L)).thenReturn(dto(7L));

        mockMvc.perform(get("/api/experiments/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7));
    }

    // --- POST create ---

    @Test
    void createExperiment_comoResearcher_devuelve201YPasaElSupabaseId() throws Exception {
        CreateExperimentRequest request = new CreateExperimentRequest(
                "Mi experimento", "desc", DesignType.PRETEST_POSTTEST, null, null, null, null);
        when(experimentService.createExperiment(any(), eq(SUPA_ID))).thenReturn(dto(1L));

        mockMvc.perform(post("/api/experiments")
                        .with(TestAuth.researcher(SUPA_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Mi experimento"));

        verify(experimentService).createExperiment(any(), eq(SUPA_ID));
    }

    @Test
    void createExperiment_comoParticipant_devuelve403() throws Exception {
        CreateExperimentRequest request = new CreateExperimentRequest(
                "Mi experimento", "desc", DesignType.PRETEST_POSTTEST, null, null, null, null);

        mockMvc.perform(post("/api/experiments")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void createExperiment_tituloEnBlanco_devuelve400() throws Exception {
        CreateExperimentRequest request = new CreateExperimentRequest(
                "", "desc", DesignType.PRETEST_POSTTEST, null, null, null, null);

        mockMvc.perform(post("/api/experiments")
                        .with(TestAuth.researcher(SUPA_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // --- PUT update ---

    @Test
    void updateExperiment_comoResearcher_devuelve200YPasaIdYSupabaseId() throws Exception {
        UpdateExperimentRequest request = new UpdateExperimentRequest(
                "Nuevo título", null, null, null, null, null, null, null);
        when(experimentService.updateExperiment(eq(5L), any(), eq(SUPA_ID))).thenReturn(dto(5L));

        mockMvc.perform(put("/api/experiments/5")
                        .with(TestAuth.researcher(SUPA_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(experimentService).updateExperiment(eq(5L), any(), eq(SUPA_ID));
    }

    // --- PATCH status ---

    @Test
    void patchStatus_traduceElCuerpoAUnUpdateRequest() throws Exception {
        when(experimentService.updateExperiment(eq(5L), any(), eq(SUPA_ID))).thenReturn(dto(5L));

        mockMvc.perform(patch("/api/experiments/5/status")
                        .with(TestAuth.researcher(SUPA_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk());

        verify(experimentService).updateExperiment(eq(5L), any(UpdateExperimentRequest.class), eq(SUPA_ID));
    }

    // --- POST finish ---

    @Test
    void finishExperiment_comoResearcher_devuelve200() throws Exception {
        when(experimentService.finishExperiment(eq(5L), eq(SUPA_ID))).thenReturn(dto(5L));

        mockMvc.perform(post("/api/experiments/5/finish")
                        .with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isOk());

        verify(experimentService).finishExperiment(5L, SUPA_ID);
    }

    // --- DELETE ---

    @Test
    void deleteExperiment_comoResearcher_devuelve204() throws Exception {
        mockMvc.perform(delete("/api/experiments/5")
                        .with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isNoContent());

        verify(experimentService).deleteExperiment(5L, SUPA_ID);
    }

    @Test
    void deleteExperiment_sinAutenticacion_noLlegaAlServicio() throws Exception {
        // Sin rol RESEARCHER/ADMIN, @PreAuthorize bloquea antes de tocar el servicio.
        mockMvc.perform(delete("/api/experiments/5")
                        .with(TestAuth.participant(SUPA_ID)))
                .andExpect(status().isForbidden());
    }
}
