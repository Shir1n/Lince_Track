package cl.duoc.lince.backend.informe;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Envío de informes post-viaje vía Resend (API HTTPS, compatible con Cloud Run sin abrir puertos SMTP).
 *
 * Se activa solo cuando existen LINCE_RESEND_API_KEY y LINCE_CORREO_OPERACIONES.
 * Nunca escribe el relato del viaje en logs y nunca propaga errores de red al guardado del informe.
 */
@Component
public class EnviadorCorreoResend implements EnviadorCorreoInforme {

    private static final Logger log = LoggerFactory.getLogger(EnviadorCorreoResend.class);

    private final RestClient http;
    private final String apiKey;
    private final String remitente;
    private final String destino;

    public EnviadorCorreoResend(
            @Value("${lince.correo.resend-url:https://api.resend.com}") String baseUrl,
            @Value("${lince.correo.resend-api-key:}") String apiKey,
            @Value("${lince.correo.remitente:Lince Track <onboarding@resend.dev>}") String remitente,
            @Value("${lince.correo.destino-operaciones:}") String destino) {
        this.http = RestClient.builder().baseUrl(baseUrl).build();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.remitente = remitente == null ? "" : remitente.trim();
        this.destino = destino == null ? "" : destino.trim();
    }

    @Override
    public void notificarInforme(InformeViaje informe, String nombreServicio) {
        if (apiKey.isEmpty() || destino.isEmpty()) return;
        try {
            String asunto = "[Lince Track] Informe post-viaje (" + informe.getRol() + ") - "
                    + (nombreServicio != null && !nombreServicio.isBlank() ? nombreServicio : informe.getReferenciaReserva());
            String cuerpo = construirTexto(informe, nombreServicio);
            Map<String, Object> payload = Map.of(
                    "from", remitente,
                    "to", List.of(destino),
                    "subject", asunto,
                    "text", cuerpo
            );
            http.post()
                    .uri("/emails")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            log.info("Correo de informe enviado vía Resend: servicio {} rol {}", informe.getServicioId(), informe.getRol());
        } catch (Exception e) {
            log.warn("No se pudo enviar el correo de informe vía Resend (servicio {}): {}",
                    informe.getServicioId(), e.getClass().getSimpleName());
        }
    }

    static String construirTexto(InformeViaje informe, String nombreServicio) {
        StringBuilder sb = new StringBuilder();
        sb.append("Informe Post-Viaje — Lince Track / Southbound\n");
        sb.append("============================================\n");
        if (nombreServicio != null && !nombreServicio.isBlank()) {
            sb.append("Servicio: ").append(nombreServicio).append("\n");
        }
        sb.append("Reserva: ").append(informe.getReferenciaReserva()).append("\n");
        sb.append("Rol: ").append(informe.getRol()).append("\n");
        sb.append("Autor: ").append(informe.getAutorNombre()).append("\n");
        sb.append("Resultado: ").append(informe.getResultado()).append("\n");
        List<EtiquetaInforme> etiquetas = informe.listaEtiquetas();
        if (!etiquetas.isEmpty()) {
            sb.append("Etiquetas: ").append(etiquetas).append("\n");
        }
        sb.append("\nSucesos del viaje:\n").append(informe.getSucesos()).append("\n");
        if (informe.getObservaciones() != null && !informe.getObservaciones().isBlank()) {
            sb.append("\nObservaciones para coordinación:\n").append(informe.getObservaciones()).append("\n");
        }
        return sb.toString();
    }
}
