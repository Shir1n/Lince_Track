package cl.duoc.lince.backend.pasajero;

import cl.duoc.lince.backend.lince.ServicioLince;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Cupos de la reserva y la copia de la lista de la API. Sin Spring, para probarla sola. */
public final class ReglasPasajeros {

    private ReglasPasajeros() {
    }

    /**
     * Si cabe otro pasajero de ese tipo según lo que dice la API. Si adultos y niños suman el total, se respeta cada
     * uno; si no, solo el total. Sin cantidad (0 o sin dato), no hay límite.
     */
    public static boolean hayCupo(ServicioLince.Pax pax, TipoPasajero tipo, Collection<TipoPasajero> cargados) {
        if (pax == null || pax.total() <= 0) return true;
        if (cargados.size() >= pax.total()) return false;
        if (pax.adultos() + pax.ninos() != pax.total()) return true;
        long delTipo = cargados.stream().filter(t -> t == tipo).count();
        int maximo = tipo == TipoPasajero.NINO ? pax.ninos() : pax.adultos();
        return delTipo < maximo;
    }

    /** Fecha y hora del pickup: el conductor y el guía de un tour comparten el tramo. */
    public static String tramo(ServicioLince servicio) {
        return servicio.fecha() + "T" + servicio.horaPickup();
    }

    /** Lo que hay que crear, cambiar o borrar para que lo guardado quede igual a la lista de la API. */
    public record Cambios(List<PasajeroApi> nuevos, List<Pasajero> actualizados, List<Pasajero> sobran) {}

    public static Cambios copiar(List<PasajeroApi> api, List<Pasajero> guardados) {
        Map<String, Pasajero> porId = guardados.stream()
                .filter(Pasajero::esDeLaApi)
                .collect(Collectors.toMap(Pasajero::getIdExterno, Function.identity(), (a, b) -> a));
        List<PasajeroApi> nuevos = new ArrayList<>();
        List<Pasajero> actualizados = new ArrayList<>();
        for (PasajeroApi p : api) {
            Pasajero guardado = porId.remove(p.idExterno());
            if (guardado == null) {
                nuevos.add(p);
            } else if (!Objects.equals(guardado.getNombre(), p.nombre()) || guardado.getTipo() != p.tipo()) {
                guardado.setNombre(p.nombre());
                guardado.setTipo(p.tipo());
                actualizados.add(guardado);
            }
        }
        // Lo cargado a mano antes de que llegara la lista de la API también sobra.
        List<Pasajero> sobran = new ArrayList<>(porId.values());
        guardados.stream().filter(p -> !p.esDeLaApi()).forEach(sobran::add);
        return new Cambios(nuevos, actualizados, sobran);
    }

    /** Quita espacios de los extremos y junta los repetidos. */
    public static String limpiar(String texto) {
        return texto == null ? "" : texto.trim().replaceAll("\s+", " ");
    }
}
