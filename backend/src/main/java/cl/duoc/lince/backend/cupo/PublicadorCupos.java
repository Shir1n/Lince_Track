package cl.duoc.lince.backend.cupo;

import java.util.Optional;

/**
 * Lo que la bolsa necesita de Firestore: publicar los cupos tomados (la app los escucha y todos ven el cambio al
 * instante), dejar los avisos que mandan las Cloud Functions y leer nombre y teléfono de las cuentas.
 * Es una interfaz para reemplazarla en los tests y para correr sin cuenta de servicio.
 */
public interface PublicadorCupos {

    record Persona(String nombre, String telefono) {}

    /** cupos/{cupoId}: alguien lo aceptó. [companeroUid] es quien tiene el otro cupo del tour (para avisarle). */
    void publicarTomado(String cupoId, long servicioId, RolCupo rol, String uid, Persona persona, String fecha,
                        String companeroUid);

    /** Borra cupos/{cupoId}: el cupo volvió a la bolsa. */
    void quitar(String cupoId);

    /** avisosCupo: venció el plazo de quien lo tenía asignado y el cupo pasó a la bolsa. */
    void avisarPlazoVencido(String cupoId, long servicioId, RolCupo rol, String uidAsignado, String fecha);

    /** Nombre y teléfono de usuarios/{uid}. */
    Optional<Persona> persona(String uid);

    /** uid de la cuenta con ese rol y ese transportistaId o guiaId. */
    Optional<String> uidDe(RolCupo rol, long idApi);

    /** Sin Firebase: no publica nada y no conoce las cuentas. */
    class Ninguno implements PublicadorCupos {
        @Override
        public void publicarTomado(String cupoId, long servicioId, RolCupo rol, String uid, Persona persona,
                                   String fecha, String companeroUid) {
        }

        @Override
        public void quitar(String cupoId) {
        }

        @Override
        public void avisarPlazoVencido(String cupoId, long servicioId, RolCupo rol, String uidAsignado, String fecha) {
        }

        @Override
        public Optional<Persona> persona(String uid) {
            return Optional.empty();
        }

        @Override
        public Optional<String> uidDe(RolCupo rol, long idApi) {
            return Optional.empty();
        }
    }
}
