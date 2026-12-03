package cl.duoc.lince.backend.cupo;

import cl.duoc.lince.backend.comun.ErrorFirestore;
import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Publica la bolsa en Firestore con Firebase Admin (salta las reglas: desde la app nadie escribe cupos). */
public class FirestoreCupos implements PublicadorCupos {

    static final String CUPOS = "cupos";
    static final String AVISOS = "avisosCupo";
    private static final long ESPERA_SEGUNDOS = 10;

    private final Firestore db;

    public FirestoreCupos(Firestore db) {
        this.db = db;
    }

    @Override
    public void publicarTomado(String cupoId, long servicioId, RolCupo rol, String uid, Persona persona, String fecha,
                               String companeroUid) {
        Map<String, Object> datos = new HashMap<>();
        datos.put("cupoId", cupoId);
        datos.put("servicioId", String.valueOf(servicioId));
        datos.put("rol", rol.claim());
        datos.put("uid", uid);
        datos.put("nombre", persona.nombre());
        datos.put("telefono", persona.telefono());
        datos.put("fecha", fecha);
        datos.put("companeroUid", companeroUid);
        datos.put("tomadoEn", FieldValue.serverTimestamp());
        esperar(db.collection(CUPOS).document(cupoId).set(datos));
    }

    @Override
    public void quitar(String cupoId) {
        esperar(db.collection(CUPOS).document(cupoId).delete());
    }

    @Override
    public void avisarPlazoVencido(String cupoId, long servicioId, RolCupo rol, String uidAsignado, String fecha) {
        Map<String, Object> datos = new HashMap<>();
        datos.put("tipo", "plazo_vencido");
        datos.put("cupoId", cupoId);
        datos.put("servicioId", String.valueOf(servicioId));
        datos.put("rol", rol.claim());
        datos.put("uid", uidAsignado);
        datos.put("fecha", fecha);
        datos.put("creadoEn", FieldValue.serverTimestamp());
        esperar(db.collection(AVISOS).add(datos));
    }

    @Override
    public Optional<Persona> persona(String uid) {
        DocumentSnapshot doc = esperar(db.collection("usuarios").document(uid).get());
        if (!doc.exists()) return Optional.empty();
        return Optional.of(new Persona(texto(doc.getString("nombre")), texto(doc.getString("telefono"))));
    }

    @Override
    public Optional<String> uidDe(RolCupo rol, long idApi) {
        String campo = rol == RolCupo.GUIA ? "guiaId" : "transportistaId";
        List<QueryDocumentSnapshot> docs = esperar(db.collection("usuarios")
                .whereEqualTo("rol", rol.claim())
                .whereEqualTo(campo, idApi)
                .limit(1)
                .get()).getDocuments();
        return docs.stream().findFirst().map(DocumentSnapshot::getId);
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor;
    }

    private static <T> T esperar(ApiFuture<T> futuro) {
        try {
            return futuro.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ErrorFirestore("Se interrumpió la escritura en Firestore.", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new ErrorFirestore("No se pudo publicar la bolsa en Firestore.", e);
        }
    }
}
