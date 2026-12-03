package cl.duoc.lince.backend.necesidad;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Hibernate crea la columna {@code tipo} con los valores de {@link TipoNecesidad} de ese momento (PostgreSQL: una
 * restricción CHECK; H2: una columna ENUM), y {@code ddl-auto: update} no la cambia después. Al agregar un tipo (SALUD)
 * la base lo rechazaría: por eso, al partir, la columna queda como texto sin esa lista. El tipo igual se valida en la
 * API (es un enum de Java).
 */
@Component
public class AjusteTipoNecesidad implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AjusteTipoNecesidad.class);

    private final JdbcTemplate jdbc;

    public AjusteTipoNecesidad(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            List<String> tipoColumna = jdbc.queryForList(
                    "SELECT data_type FROM information_schema.columns "
                            + "WHERE UPPER(table_name) = 'NECESIDADES_PASAJERO' AND UPPER(column_name) = 'TIPO'",
                    String.class);
            if (tipoColumna.stream().anyMatch("ENUM"::equalsIgnoreCase)) {
                jdbc.execute("ALTER TABLE necesidades_pasajero ALTER COLUMN tipo VARCHAR(30)");
                log.info("Columna tipo de necesidades_pasajero cambiada de ENUM a texto (admite tipos nuevos)");
            }
            List<String> restricciones = jdbc.queryForList(
                    "SELECT constraint_name FROM information_schema.table_constraints "
                            + "WHERE UPPER(table_name) = 'NECESIDADES_PASAJERO' AND constraint_type = 'CHECK'",
                    String.class);
            for (String nombre : restricciones) {
                // En PostgreSQL también aparecen las NOT NULL como CHECK con nombres internos: esas no se tocan.
                if (nombre.toLowerCase().endsWith("_not_null")) continue;
                jdbc.execute("ALTER TABLE necesidades_pasajero DROP CONSTRAINT \"" + nombre.replace("\"", "") + "\"");
                log.info("Restricción {} de necesidades_pasajero borrada (admite tipos nuevos)", nombre);
            }
        } catch (RuntimeException e) {
            log.warn("No se pudo revisar las restricciones de necesidades_pasajero: {}", e.getMessage());
        }
    }
}
