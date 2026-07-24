package com.research.experimentplatform.controller;

import com.research.experimentplatform.controller.support.TestAuth;
import com.research.experimentplatform.controller.support.WebMvcTestSecurityConfig;
import com.research.experimentplatform.security.ApiKeyAuthenticationFilter;
import com.research.experimentplatform.security.SupabaseAuthenticationFilter;
import com.research.experimentplatform.service.QuestionService;
import com.research.experimentplatform.service.ResponseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = QuestionController.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = { SupabaseAuthenticationFilter.class, ApiKeyAuthenticationFilter.class }))
@Import(WebMvcTestSecurityConfig.class)
class QuestionControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private QuestionService questionService;
    @MockitoBean
    private ResponseService responseService;

    private static final String SUPA_ID = "supa-123";

    private static final String VALID_QUESTION =
            "{\"text\":\"¿Pregunta?\",\"type\":\"TEXT\",\"questionOrder\":1}";

    @Test
    void createQuestion_comoResearcher_conCuerpoValido_devuelve201() throws Exception {
        mockMvc.perform(post("/api/questions/phases/4")
                        .with(TestAuth.researcher(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content(VALID_QUESTION))
                .andExpect(status().isCreated());

        verify(questionService).createQuestion(eq(4L), any(), eq(SUPA_ID));
    }

    @Test
    void createQuestion_comoParticipant_devuelve403() throws Exception {
        mockMvc.perform(post("/api/questions/phases/4")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content(VALID_QUESTION))
                .andExpect(status().isForbidden());
    }

    @Test
    void createQuestion_textoEnBlanco_devuelve400() throws Exception {
        mockMvc.perform(post("/api/questions/phases/4")
                        .with(TestAuth.researcher(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"text\":\"\",\"type\":\"TEXT\",\"questionOrder\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getQuestion_esPublico_devuelve200() throws Exception {
        mockMvc.perform(get("/api/questions/9"))
                .andExpect(status().isOk());

        verify(questionService).getQuestion(9L);
    }

    @Test
    void deleteQuestion_comoResearcher_devuelve204() throws Exception {
        mockMvc.perform(delete("/api/questions/9").with(TestAuth.researcher(SUPA_ID)))
                .andExpect(status().isNoContent());

        verify(questionService).deleteQuestion(9L, SUPA_ID);
    }

    @Test
    void submitResponse_comoParticipant_conCuerpoValido_devuelve201() throws Exception {
        mockMvc.perform(post("/api/questions/enrollments/3/responses")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"questionId\":9,\"textValue\":\"respuesta\"}"))
                .andExpect(status().isCreated());

        verify(responseService).submitResponse(eq(3L), any());
    }

    @Test
    void submitResponse_sinQuestionId_devuelve400() throws Exception {
        mockMvc.perform(post("/api/questions/enrollments/3/responses")
                        .with(TestAuth.participant(SUPA_ID))
                        .contentType(APPLICATION_JSON)
                        .content("{\"textValue\":\"respuesta\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getResponsesByQuestion_comoParticipant_devuelve403() throws Exception {
        mockMvc.perform(get("/api/questions/9/responses").with(TestAuth.participant(SUPA_ID)))
                .andExpect(status().isForbidden());
    }
}
