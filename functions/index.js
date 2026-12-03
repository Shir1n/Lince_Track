// Cloud Functions de Lince Track: notificaciones con la app cerrada.
// Cada función escucha una colección de Firestore, decide el aviso con reglas.js y lo envía con
// Firebase Cloud Messaging al teléfono guardado en tokensFcm/{uid}. Requiere el plan Blaze.
import { initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { FieldValue, getFirestore } from 'firebase-admin/firestore';
import { getStorage } from 'firebase-admin/storage';
import { getMessaging } from 'firebase-admin/messaging';
import { logger, setGlobalOptions } from 'firebase-functions';
import { onDocumentCreated, onDocumentUpdated, onDocumentWritten } from 'firebase-functions/firestore';
import * as reglas from './reglas.js';
import { borrarDatosDe } from './privacidad.js';

initializeApp();
// Misma región que la base de datos (Santiago). Pocas instancias: el uso es bajo y así se limita el costo.
setGlobalOptions({ region: 'southamerica-west1', maxInstances: 3 });

const db = getFirestore();

async function administradores() {
  const consulta = await db.collection('usuarios').where('rol', '==', 'administrador').get();
  return consulta.docs.map((documento) => documento.id);
}

/** Envía [aviso] a cada uid que tenga teléfono registrado y borra los tokens que ya no sirven. */
async function enviar(uids, aviso) {
  if (!aviso || uids.length === 0) return;
  const documentos = await Promise.all(uids.map((uid) => db.doc(`tokensFcm/${uid}`).get()));
  const conToken = documentos.filter((documento) => documento.exists && documento.get('token'));
  if (conToken.length === 0) {
    logger.info('Sin teléfonos registrados', { tipo: aviso.tipo, servicioId: aviso.servicioId });
    return;
  }
  const resultado = await getMessaging().sendEach(conToken.map((d) => reglas.mensaje(d.get('token'), aviso)));
  await Promise.all(resultado.responses.map((respuesta, i) => {
    if (respuesta.success) return null;
    const codigo = respuesta.error?.code;
    logger.warn('No se pudo enviar el aviso', { uid: conToken[i].id, codigo });
    return reglas.tokenInvalido(codigo) ? conToken[i].ref.delete() : null;
  }));
  logger.info('Aviso enviado', {
    tipo: aviso.tipo,
    servicioId: aviso.servicioId,
    enviados: resultado.successCount,
    fallidos: resultado.failureCount,
  });
}

/** Coordinación eligió un reemplazo: avisa al conductor o guía nuevo. */
export const avisarAsignacion = onDocumentWritten('asignaciones/{servicioId}', async (evento) => {
  const despues = evento.data?.after?.data();
  const aviso = reglas.avisoAsignacion(evento.data?.before?.data(), despues);
  if (aviso) await enviar([despues.uid], aviso);
});

/** Un conductor o guía reportó una incidencia: avisa a los administradores. */
export const avisarIncidenciaNueva = onDocumentCreated('incidencias/{id}', async (evento) => {
  const aviso = reglas.avisoIncidenciaNueva(evento.data?.data());
  if (aviso) await enviar(await administradores(), aviso);
});

/** Coordinación respondió o resolvió una incidencia: avisa a quien la reportó. */
export const avisarIncidenciaAtendida = onDocumentUpdated('incidencias/{id}', async (evento) => {
  const despues = evento.data?.after?.data();
  const aviso = reglas.avisoIncidenciaAtendida(evento.data?.before?.data(), despues);
  if (aviso) await enviar([despues.uid], aviso);
});

/** Alguien rechazó un servicio: avisa a los administradores para que lo reasignen. */
export const avisarRechazo = onDocumentWritten('respuestas/{id}', async (evento) => {
  const despues = evento.data?.after?.data();
  if (!reglas.esRechazoNuevo(evento.data?.before?.data(), despues)) return;
  const persona = await db.doc(`usuarios/${despues.uid}`).get();
  await enviar(await administradores(), reglas.avisoRechazo(despues, persona.get('nombre')));
});

/** El backend entregó un cupo de la bolsa: avisa a la otra persona del tour. */
export const avisarCupoTomado = onDocumentCreated('cupos/{cupoId}', async (evento) => {
  const cupo = evento.data?.data();
  const aviso = reglas.avisoCupoTomado(cupo);
  if (aviso) await enviar([cupo.companeroUid], aviso);
});

/** Venció el plazo para aceptar: avisa a quien lo tenía asignado y a Coordinación. */
export const avisarPlazoVencido = onDocumentCreated('avisosCupo/{id}', async (evento) => {
  const aviso = evento.data?.data();
  const persona = reglas.avisoPlazoVencidoPersona(aviso);
  if (persona) await enviar([aviso.uid], persona);
  const coordinacion = reglas.avisoPlazoVencidoCoordinacion(aviso);
  if (coordinacion) await enviar(await administradores(), coordinacion);
});

/**
 * Solicitudes de eliminación de datos (Ley 21.719): avisa a Coordinación de una nueva, a la persona si se rechaza
 * y, al aprobarse, borra todo lo suyo en Firestore, Storage y Auth. Los hitos y bloqueos del backend los borra la app
 * de Coordinación antes de aprobar (DELETE /api/privacidad/{uid}).
 */
export const atenderSolicitudPrivacidad = onDocumentWritten('solicitudesPrivacidad/{uid}', async (evento) => {
  const antes = evento.data?.before?.data();
  const despues = evento.data?.after?.data();

  const nueva = reglas.avisoSolicitudPrivacidad(antes, despues);
  if (nueva) await enviar(await administradores(), nueva);

  const rechazo = reglas.avisoRechazoPrivacidad(antes, despues);
  if (rechazo) await enviar([despues.uid], rechazo);

  if (reglas.esAprobacionPrivacidad(antes, despues)) {
    const borrados = await borrarDatosDe(despues.uid, { db, auth: getAuth(), bucket: getStorage().bucket() });
    await evento.data.after.ref.set(reglas.registroCompletado(despues, borrados, FieldValue.serverTimestamp()));
    logger.info('Datos borrados por solicitud de privacidad', { borrados });
  }
});
