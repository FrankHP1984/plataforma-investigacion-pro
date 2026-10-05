package com.research.experimentplatform.service.testing;

import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.TestScenario;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.ResponseRepository;
import com.research.experimentplatform.repository.UserRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Un caso por plantilla de testing/scenarios/*.json: materializa el escenario completo contra un
 * contexto Spring real y comprueba que el experimento resultante llega a FINISHED con respuestas
 * registradas.
 *
 * Postgres real (Testcontainers), no H2: AllocationService.lock() usa un bloqueo
 * "for no key update" que H2 no soporta. El esquema lo genera Hibernate directamente
 * (ddl-auto=create-drop, flyway.enabled=false) en vez de pasar por Flyway -- este test no
 * necesita ejercitar migraciones (eso ya lo cubre FlywayMigrationIntegrationTest), solo necesita
 * un motor SQL real para que la sintaxis especifica de Postgres funcione.
 */
@SpringBootTest
@Testcontainers
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "app.environment=local",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "supabase.url=https://placeholder.supabase.co",
        "supabase.anon-key=placeholder-anon-key",
        "cors.allowed-origins=http://localhost:3000"
})
class TestScenarioServiceTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private TestScenarioService testScenarioService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ResponseRepository responseRepository;

    @ParameterizedTest
    @ValueSource(strings = {
            "cross-sectional-habitos-sueno.json",
            "pretest-posttest-mindfulness.json",
            "between-subjects-feedback-motivacion.json",
            "within-subjects-stroop.json",
            "mixed-subjects-entrenamiento.json",
            "factorial-mensaje-ansiedad.json",
            "longitudinal-bienestar.json"
    })
    void materializaEscenarioCompleto(String templateFile) {
        User owner = userRepository.save(new User(
                "test-owner-" + UUID.randomUUID(), "tester-" + UUID.randomUUID() + "@banco-pruebas.local",
                UserRole.TESTER));

        TestScenario scenario = testScenarioService.materialize("classpath:testing/scenarios/" + templateFile, owner);

        assertThat(scenario.getExperiment().getStatus()).isEqualTo(ExperimentStatus.FINISHED);
        assertThat(responseRepository.findByExperimentId(scenario.getExperiment().getId())).isNotEmpty();
    }
}
