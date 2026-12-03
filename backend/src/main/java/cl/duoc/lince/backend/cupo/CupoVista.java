package cl.duoc.lince.backend.cupo;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * Un cupo de la bolsa tal como lo ve la app.
 *
 * @param cupoId        "3272" o, para el cupo del otro rol de una línea sin compañera, "3272-G" / "3272-C"
 * @param estado        LIBRE, RESERVADO, TOMADO o CERRADO
 * @param uid           quien lo tomó (null si no hay, o si lo confirmó la API y su cuenta no está vinculada)
 * @param nombre        nombre de quien lo tomó o lo tiene asignado
 * @param asignadoIdApi transportistaId o guiaId de quien lo tiene asignado por la API
 * @param asignadoUid   cuenta del reemplazo de Coordinación, si lo hay
 * @param plazo         hasta cuándo es solo de quien lo tiene asignado (null si no hay nadie asignado)
 */
public record CupoVista(
        @Schema(example = "3272-G") String cupoId,
        @Schema(example = "3272") long servicioId,
        @Schema(example = "guia") String rol,
        @Schema(example = "RESERVADO") String estado,
        String uid,
        String nombre,
        Long asignadoIdApi,
        String asignadoUid,
        Instant plazo
) {}
