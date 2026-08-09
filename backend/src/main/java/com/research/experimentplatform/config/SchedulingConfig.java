package com.research.experimentplatform.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// Habilita @Scheduled en toda la app -- hoy solo lo usa MockResponseDripService (Banco de
// Pruebas, Fase 3). No existia infraestructura de scheduling antes de esto.
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
