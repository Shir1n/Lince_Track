package cl.duoc.lince.backend.asignacion;

import cl.duoc.lince.backend.comun.ErrorFirestore;
import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Lee asignaciones/{servicioId} con Firebase Admin (cuenta de servicio, salta las reglas de Firestore). */
public class FirestoreAsignaciones implements AsignacionesClient {

    static final String COLECCION = "asignaciones";
    private static final long ESPERA_SEGUNDOS = 10;
    /** Las cuentas cambian poco: se vuelven a leer como mucho una vez por minuto. */
    private static final Duration VIGENCIA_CUENTAS = Duration.ofMinutes(1);

    private final Firestore db;
    private volatile CuentasApi cuentas;
    private volatile Instant cuentasLeidasEn = Instant.EPOCH;

    public FirestoreAsignaciones(Firestore db) {
        this.db = db;
    }

    @Override
    public Optional<Reemplazo> de(long servicioId) {
        DocumentSnapshot doc = esperar(db.collection(COLECCION).document(String.valueOf(servicioId)).get());
        return doc.exists() ? Optional.ofNullable(aReemplazo(doc)) : Optional.empty();
    }

    @Override
    public Optional<Reemplazo> deCupoExtra(String cupoId) {
        DocumentSnapshot doc = esperar(db.collection(COLECCION).document(cupoId).get());
        return doc.exists() ? Optional.ofNullable(aReemplazo(doc)) : Optional.empty();
    }

    @Override
    public List<Reemplazo> entre(LocalDate desde, LocalDate hasta) {
        return esperar(db.collection(COLECCION)
                .whereGreaterThanOrEqualTo("fecha", desde.toString())
                .whereLessThanOrEqualTo("fecha", hasta.toString())
                .get())
                .getDocuments().stream()
                .map(FirestoreAsignaciones::aReemplazo)
                .filter(r -> r != null)
                .toList();
    }

    @Override
    public List<Reemplazo> recibidos(String uid, LocalDate fecha) {
        return esperar(db.collection(COLECCION)
                .whereEqualTo("uid", uid)
                .whereEqualTo("fecha", fecha.toString())
                .get())
                .getDocuments().stream()
                .map(FirestoreAsignaciones::aReemplazo)
                .filter(r -> r != null)
                .toList();
    }

    @Override
    public Optional<CuentasApi> cuentas() {
        if (cuentas == null || Instant.now().isAfter(cuentasLeidasEn.plus(VIGENCIA_CUENTAS))) {
            Set<Long> transportistas = new HashSet<>();
            Set<Long> guias = new HashSet<>();
            for (DocumentSnapshot doc : esperar(db.collection("usuarios").get()).getDocuments()) {
                Long t = numero(doc.get("transportistaId"));
                Long g = numero(doc.get("guiaId"));
                if (t != null) transportistas.add(t);
                if (g != null) guias.add(g);
            }
            cuentas = new CuentasApi(transportistas, guias);
            cuentasLeidasEn = Instant.now();
        }
        return Optional.of(cuentas);
    }

    /** El ID se guarda como número, pero se tolera texto ("37"). */
    static Long numero(Object valor) {
        if (valor instanceof Number n) return n.longValue();
        if (valor instanceof String t && !t.isBlank()) {
            try {
                return Long.parseLong(t.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    @Override
    public boolean activo() {
        return true;
    }

    /** El id del documento es el del cupo ("3272" o "3272-G"); sin uid el documento no sirve. */
    static Reemplazo aReemplazo(DocumentSnapshot doc) {
        String uid = doc.getString("uid");
        if (uid == null || uid.isBlank()) return null;
        long servicioId;
        try {
            servicioId = Long.parseLong(doc.getId().replaceFirst("-[CG]$", ""));
        } catch (NumberFormatException e) {
            return null;
        }
        Timestamp asignadoEn = doc.getTimestamp("asignadoEn");
        return new Reemplazo(servicioId, uid, doc.getString("rol"), doc.getString("fecha"),
                asignadoEn == null ? null : asignadoEn.toDate().toInstant());
    }

    private static <T> T esperar(com.google.api.core.ApiFuture<T> futuro) {
        try {
            return futuro.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ErrorFirestore("Se interrumpió la lectura de Firestore.", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new ErrorFirestore("No se pudieron leer los reemplazos en Firestore.", e);
        }
    }
}
