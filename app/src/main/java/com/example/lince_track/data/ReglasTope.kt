package com.example.lince_track.data

/**
 * Tope de horario: una persona no puede tomar ni confirmar un servicio que se cruce con otro que ya aceptó ese día.
 * Son las mismas reglas de ReglasCupo.seCruzan en el backend.
 */
object ReglasTope {

    private const val FIN_DEL_DIA = 24 * 60

    /**
     * true si no se pueden hacer los dos. Los horarios que apenas se tocan (uno termina a las 11:30 y el otro empieza
     * a las 11:30) también son tope, y un tour de día completo choca con cualquier otro de ese día.
     */
    fun seCruzan(a: Servicio, b: Servicio): Boolean {
        if (a.fecha != b.fecha) return false
        if (a.diaCompleto || b.diaCompleto) return true
        return inicio(a) <= fin(b) && inicio(b) <= fin(a)
    }

    /** El servicio ya aceptado que impide tomar [servicio], o null si el horario está libre. */
    fun conQue(servicio: Servicio, propios: List<Servicio>): Servicio? =
        propios
            .filter { it.id != servicio.id && it.estado == EstadoServicio.ACEPTADO && !it.cancelado }
            .filter { seCruzan(servicio, it) }
            .minByOrNull { it.horaInicio }

    /** Marca en [Servicio.topeCon] lo pendiente (o disponible en la bolsa) que no se puede tomar. */
    fun marcar(servicios: List<Servicio>, propios: List<Servicio>): List<Servicio> =
        servicios.map {
            if (it.estado == EstadoServicio.PENDIENTE) it.copy(topeCon = conQue(it, propios)) else it
        }

    private fun inicio(s: Servicio) = s.horaInicio.hour * 60 + s.horaInicio.minute

    /** Un término "antes" del inicio es que pasó la medianoche: ocupa hasta el final del día. */
    private fun fin(s: Servicio) =
        if (s.horaFin.isBefore(s.horaInicio)) FIN_DEL_DIA else s.horaFin.hour * 60 + s.horaFin.minute
}
