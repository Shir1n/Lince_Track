package cl.duoc.lince.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Tareas programadas (@Scheduled): por ahora, borrar las necesidades especiales vencidas. */
@Configuration
@EnableScheduling
public class TareasConfig {
}
