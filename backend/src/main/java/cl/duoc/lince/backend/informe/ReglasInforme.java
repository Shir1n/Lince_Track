package cl.duoc.lince.backend.informe;

import cl.duoc.lince.backend.cupo.RolCupo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Reglas puras de validación y normalización para los informes post-viaje. */
public final class ReglasInforme {

    public static final int MAX_SUCESOS = 1000;
    public static final int MAX_OBSERVACIONES = 500;
    public static final int MAX_AUTOR = 120;

    private ReglasInforme() {}

    public static String limpiar(String texto) {
        return texto == null ? "" : texto.trim();
    }

    public static boolean sucesosValidos(String sucesos) {
        String limpio = limpiar(sucesos);
        return !limpio.isEmpty() && limpio.length() <= MAX_SUCESOS;
    }

    public static boolean observacionesValidas(String observaciones) {
        String limpio = limpiar(observaciones);
        return limpio.length() <= MAX_OBSERVACIONES;
    }

    public static String limpiarAutor(String nombre, RolCupo rol) {
        String limpio = limpiar(nombre);
        if (limpio.isEmpty()) {
            return rol == RolCupo.GUIA ? "Guía" : "Conductor";
        }
        return limpio.length() <= MAX_AUTOR ? limpio : limpio.substring(0, MAX_AUTOR);
    }

    public static List<EtiquetaInforme> normalizarEtiquetas(List<EtiquetaInforme> etiquetas) {
        if (etiquetas == null || etiquetas.isEmpty()) return List.of();
        Set<EtiquetaInforme> unicas = new LinkedHashSet<>();
        for (EtiquetaInforme e : etiquetas) {
            if (e != null) unicas.add(e);
        }
        return new ArrayList<>(unicas);
    }
}
