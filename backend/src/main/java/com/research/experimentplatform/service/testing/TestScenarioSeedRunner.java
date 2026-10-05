package com.research.experimentplatform.service.testing;

import com.research.experimentplatform.config.AppEnvironment;
import com.research.experimentplatform.model.User;
import com.research.experimentplatform.model.UserRole;
import com.research.experimentplatform.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;

/**
 * Materializa los 7 escenarios iniciales del Banco de Pruebas (ver PLAN_BANCO_DE_PRUEBAS.md) al
 * arrancar la aplicación, en vez de depender de 7 rondas de conversación MCP la primera vez que
 * se monta todo. Solo se activa con el perfil "seed-banco-pruebas" (nunca en un arranque normal):
 *
 *   ./mvnw spring-boot:run -Dspring-boot.run.profiles=seed-banco-pruebas
 *
 * Las plantillas viajan DENTRO del jar (backend/src/main/resources/testing/scenarios/) y se leen
 * del classpath, no del sistema de archivos: en un despliegue real solo se sube el jar, así que
 * una ruta relativa al repo no existiría y el Banco de Pruebas quedaría inservible en remoto.
 * La ruta es configurable con testing.scenarios.path si se quieren plantillas externas.
 */
@Component
@Profile("seed-banco-pruebas")
public class TestScenarioSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TestScenarioSeedRunner.class);
    private static final String TESTER_EMAIL = "banco-de-pruebas@investigacion.local";

    private final TestScenarioService testScenarioService;
    private final UserRepository userRepository;
    private final AppEnvironment appEnvironment;

    @Value("${testing.scenarios.path:classpath:testing/scenarios}")
    private String scenariosPath;

    public TestScenarioSeedRunner(TestScenarioService testScenarioService, UserRepository userRepository,
                                  AppEnvironment appEnvironment) {
        this.testScenarioService = testScenarioService;
        this.userRepository = userRepository;
        this.appEnvironment = appEnvironment;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!appEnvironment.isTestBenchEnabled()) {
            log.error("El perfil seed-banco-pruebas se ha activado en produccion: no se siembra nada. "
                    + "El Banco de Pruebas solo existe en staging y en local (APP_ENVIRONMENT).");
            return;
        }
        User owner = userRepository.findByEmail(TESTER_EMAIL).orElseGet(this::createTesterOwner);

        Resource[] files;
        try {
            files = new PathMatchingResourcePatternResolver().getResources(scenariosPath + "/*.json");
        } catch (IOException e) {
            log.error("No se pudieron listar las plantillas en {}: {}", scenariosPath, e.getMessage());
            return;
        }
        if (files.length == 0) {
            log.warn("No se encontraron plantillas de escenario en {}", scenariosPath);
            return;
        }
        Arrays.sort(files, Comparator.comparing(r -> String.valueOf(r.getFilename())));

        for (Resource file : files) {
            try {
                var scenario = testScenarioService.materialize(scenariosPath + "/" + file.getFilename(), owner);
                log.info("Escenario materializado: {} -> experimento {}",
                        scenario.getTemplateId(), scenario.getExperiment().getId());
            } catch (Exception e) {
                log.error("No se pudo materializar la plantilla {}: {}", file.getFilename(), e.getMessage(), e);
            }
        }
    }

    private User createTesterOwner() {
        User owner = new User("test-owner-" + UUID.randomUUID(), TESTER_EMAIL, UserRole.TESTER);
        owner.setFirstName("Banco de");
        owner.setLastName("Pruebas");
        owner.setSynthetic(true);
        return userRepository.save(owner);
    }
}
