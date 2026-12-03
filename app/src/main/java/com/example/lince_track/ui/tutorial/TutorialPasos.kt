package com.example.lince_track.ui.tutorial

import androidx.annotation.StringRes
import com.example.lince_track.R
import com.example.lince_track.data.Rol

data class PasoTutorial(
    val id: String,
    @param:StringRes val titulo: Int,
    @param:StringRes val texto: Int
)

/** Recorridos cortos y específicos para cada pantalla de la app. */
object TutorialPasos {
    // Barra inferior compartida por las pantallas principales.
    const val NAV = "tutorial_nav"

    // Conductor.
    const val SERVICIOS_TOP_BAR = "tutorial_servicios_top_bar"
    const val SERVICIOS_RESUMEN = "tutorial_servicios_resumen"
    const val SERVICIOS_TERMINADOS = "tutorial_servicios_terminados"
    const val SERVICIOS_HOY = "tutorial_servicios_hoy"
    const val SERVICIOS_ACCIONES = "tutorial_servicios_acciones"

    // Guía.
    const val GUIA_TOP_BAR = "tutorial_guia_top_bar"
    const val GUIA_RESUMEN = "tutorial_guia_resumen"
    const val GUIA_TERMINADOS = "tutorial_guia_terminados"
    const val GUIA_HOY = "tutorial_guia_hoy"
    const val GUIA_ACCIONES = "tutorial_guia_acciones"

    // Administrador.
    const val ADMIN_TOP_BAR = "tutorial_admin_top_bar"
    const val ADMIN_FECHA = "tutorial_admin_fecha"
    const val ADMIN_TOTALES = "tutorial_admin_totales"
    const val ADMIN_INFORMES_CARD = "tutorial_admin_informes_card"
    const val ADMIN_FILTROS = "tutorial_admin_filtros"

    // Bandeja de informes (Administrador).
    const val ADMIN_INFORMES_TOP_BAR = "tutorial_admin_informes_top_bar"
    const val ADMIN_INFORMES_TABS = "tutorial_admin_informes_tabs"
    const val ADMIN_INFORMES_LISTA = "tutorial_admin_informes_lista"

    // Calendario.
    const val CALENDARIO_TOP_BAR = "tutorial_calendario_top_bar"
    const val CALENDARIO_GRILLA = "tutorial_calendario_grilla"
    const val CALENDARIO_DIA = "tutorial_calendario_dia"

    // Alertas.
    const val ALERTAS_TOP_BAR = "tutorial_alertas_top_bar"
    const val ALERTAS_LISTA = "tutorial_alertas_lista"

    // Perfil del conductor y del guía.
    const val PERFIL_TOP_BAR = "tutorial_perfil_top_bar"
    const val PERFIL_CABECERA = "tutorial_perfil_cabecera"
    const val PERFIL_AJUSTES = "tutorial_perfil_ajustes"
    const val PERFIL_CERRAR = "tutorial_perfil_cerrar"

    // Resumen del administrador.
    const val ADMIN_RESUMEN_TOP_BAR = "tutorial_admin_resumen_top_bar"
    const val ADMIN_RESUMEN_PERIODO = "tutorial_admin_resumen_periodo"
    const val ADMIN_RESUMEN_TARJETAS = "tutorial_admin_resumen_tarjetas"

    // Perfil del administrador.
    const val ADMIN_PERFIL_TOP_BAR = "tutorial_admin_perfil_top_bar"
    const val ADMIN_PERFIL_CABECERA = "tutorial_admin_perfil_cabecera"
    const val ADMIN_PERFIL_OPERACION = "tutorial_admin_perfil_operacion"
    const val ADMIN_PERFIL_AJUSTES = "tutorial_admin_perfil_ajustes"

    // Historial.
    const val TERMINADOS_TOP_BAR = "tutorial_terminados_top_bar"
    const val TERMINADOS_LISTA = "tutorial_terminados_lista"

    // Detalle del servicio.
    const val DETALLE_TOP_BAR = "tutorial_detalle_top_bar"
    const val DETALLE_CABECERA = "tutorial_detalle_cabecera"
    const val DETALLE_HORARIO = "tutorial_detalle_horario"
    const val DETALLE_PASAJEROS = "tutorial_detalle_pasajeros"
    const val DETALLE_INFORME = "tutorial_detalle_informe"
    const val DETALLE_ACCIONES = "tutorial_detalle_acciones"

    // Ruta y check-in.
    const val RUTA_TOP_BAR = "tutorial_ruta_top_bar"
    const val RUTA_CABECERA = "tutorial_ruta_cabecera"
    const val RUTA_MAPA = "tutorial_ruta_mapa"
    const val RUTA_ACCIONES = "tutorial_ruta_acciones"

    // Ajustes.
    const val AJUSTES_TOP_BAR = "tutorial_ajustes_top_bar"
    const val AJUSTES_APARIENCIA = "tutorial_ajustes_apariencia"
    const val AJUSTES_IDIOMA = "tutorial_ajustes_idioma"
    const val AJUSTES_AYUDA = "tutorial_ajustes_ayuda"
    const val AJUSTES_PRIVACIDAD = "tutorial_ajustes_privacidad"

    /** Compatibilidad: recorrido de la pantalla principal del rol. */
    fun para(rol: Rol?): List<PasoTutorial> = para(rol, TutorialPantalla.principal(rol))

    fun para(rol: Rol?, pantalla: TutorialPantalla): List<PasoTutorial> = when (pantalla) {
        TutorialPantalla.SERVICIOS -> listOf(
            PasoTutorial(SERVICIOS_TOP_BAR, R.string.tutorial_inicio_titulo, R.string.tutorial_inicio_texto),
            PasoTutorial(SERVICIOS_RESUMEN, R.string.tutorial_resumen_titulo, R.string.tutorial_resumen_texto),
            PasoTutorial(SERVICIOS_TERMINADOS, R.string.tutorial_terminados_titulo, R.string.tutorial_terminados_texto),
            PasoTutorial(SERVICIOS_HOY, R.string.tutorial_hoy_titulo, R.string.tutorial_hoy_texto),
            PasoTutorial(SERVICIOS_ACCIONES, R.string.tutorial_acciones_titulo, R.string.tutorial_acciones_texto),
            PasoTutorial(NAV, R.string.tutorial_nav_titulo, R.string.tutorial_nav_conductor)
        )

        TutorialPantalla.GUIA_ASIGNACIONES -> listOf(
            PasoTutorial(GUIA_TOP_BAR, R.string.tutorial_inicio_guia_titulo, R.string.tutorial_inicio_guia_texto),
            PasoTutorial(GUIA_RESUMEN, R.string.tutorial_resumen_titulo, R.string.tutorial_resumen_texto),
            PasoTutorial(GUIA_TERMINADOS, R.string.tutorial_terminados_titulo, R.string.tutorial_terminados_texto),
            PasoTutorial(GUIA_HOY, R.string.tutorial_hoy_guia_titulo, R.string.tutorial_hoy_guia_texto),
            PasoTutorial(GUIA_ACCIONES, R.string.tutorial_acciones_titulo, R.string.tutorial_acciones_texto),
            PasoTutorial(NAV, R.string.tutorial_nav_titulo, R.string.tutorial_nav_guia)
        )

        TutorialPantalla.ADMIN_PANEL -> listOf(
            PasoTutorial(ADMIN_TOP_BAR, R.string.tutorial_inicio_admin_titulo, R.string.tutorial_inicio_admin_texto),
            PasoTutorial(ADMIN_FECHA, R.string.tutorial_fecha_titulo, R.string.tutorial_fecha_texto),
            PasoTutorial(ADMIN_TOTALES, R.string.tutorial_totales_titulo, R.string.tutorial_totales_texto),
            PasoTutorial(ADMIN_INFORMES_CARD, R.string.tutorial_admin_informes_card_titulo, R.string.tutorial_admin_informes_card_texto),
            PasoTutorial(ADMIN_FILTROS, R.string.tutorial_filtros_titulo, R.string.tutorial_filtros_texto),
            PasoTutorial(NAV, R.string.tutorial_nav_titulo, R.string.tutorial_nav_admin)
        )

        TutorialPantalla.ADMIN_INFORMES -> listOf(
            PasoTutorial(ADMIN_INFORMES_TOP_BAR, R.string.admin_informes_titulo, R.string.tutorial_admin_informes_texto),
            PasoTutorial(ADMIN_INFORMES_TABS, R.string.tutorial_admin_informes_tabs_titulo, R.string.tutorial_admin_informes_tabs_texto),
            PasoTutorial(ADMIN_INFORMES_LISTA, R.string.tutorial_admin_informes_lista_titulo, R.string.tutorial_admin_informes_lista_texto)
        )

        TutorialPantalla.CALENDARIO -> listOf(
            PasoTutorial(CALENDARIO_TOP_BAR, R.string.tutorial_calendario_titulo, R.string.tutorial_calendario_texto),
            PasoTutorial(CALENDARIO_GRILLA, R.string.agenda_titulo, R.string.tutorial_calendario_mes_texto),
            PasoTutorial(
                CALENDARIO_DIA,
                R.string.tutorial_calendario_dia_titulo,
                R.string.tutorial_calendario_dia_texto
            )
        )

        TutorialPantalla.ALERTAS -> listOf(
            PasoTutorial(ALERTAS_TOP_BAR, R.string.alertas_titulo, R.string.tutorial_alertas_texto),
            PasoTutorial(
                ALERTAS_LISTA,
                R.string.tutorial_alertas_lista_titulo,
                R.string.tutorial_alertas_lista_texto
            )
        )

        TutorialPantalla.PERFIL -> listOf(
            PasoTutorial(PERFIL_TOP_BAR, R.string.perfil_mi_perfil, R.string.tutorial_perfil_texto),
            PasoTutorial(
                PERFIL_CABECERA,
                R.string.perfil_datos_personales,
                R.string.tutorial_perfil_cabecera_texto
            ),
            PasoTutorial(
                PERFIL_AJUSTES,
                R.string.perfil_ajustes_soporte,
                R.string.tutorial_perfil_ajustes_texto
            ),
            PasoTutorial(PERFIL_CERRAR, R.string.perfil_cerrar_sesion, R.string.tutorial_perfil_cerrar_texto)
        )

        TutorialPantalla.ADMIN_RESUMEN -> listOf(
            PasoTutorial(
                ADMIN_RESUMEN_TOP_BAR,
                R.string.admin_resumen_titulo,
                R.string.tutorial_resumen_admin_texto
            ),
            PasoTutorial(
                ADMIN_RESUMEN_PERIODO,
                R.string.tutorial_resumen_periodo_titulo,
                R.string.tutorial_resumen_periodo_texto
            ),
            PasoTutorial(
                ADMIN_RESUMEN_TARJETAS,
                R.string.tutorial_resumen_tarjetas_titulo,
                R.string.tutorial_resumen_tarjetas_texto
            )
        )

        TutorialPantalla.ADMIN_PERFIL -> listOf(
            PasoTutorial(
                ADMIN_PERFIL_TOP_BAR,
                R.string.tutorial_admin_perfil_titulo,
                R.string.tutorial_admin_perfil_texto
            ),
            PasoTutorial(
                ADMIN_PERFIL_CABECERA,
                R.string.perfil_datos_personales,
                R.string.tutorial_admin_perfil_cabecera_texto
            ),
            PasoTutorial(
                ADMIN_PERFIL_OPERACION,
                R.string.admin_perfil_operacion_hoy,
                R.string.tutorial_admin_perfil_operacion_texto
            ),
            PasoTutorial(
                ADMIN_PERFIL_AJUSTES,
                R.string.perfil_ajustes_soporte,
                R.string.tutorial_admin_perfil_ajustes_texto
            )
        )

        TutorialPantalla.TERMINADOS -> listOf(
            PasoTutorial(TERMINADOS_TOP_BAR, R.string.terminados_titulo, R.string.tutorial_terminados_pantalla_texto),
            PasoTutorial(
                TERMINADOS_LISTA,
                R.string.tutorial_terminados_lista_titulo,
                R.string.tutorial_terminados_lista_texto
            )
        )

        TutorialPantalla.DETALLE -> listOf(
            PasoTutorial(DETALLE_TOP_BAR, R.string.detalle_titulo, R.string.tutorial_detalle_texto),
            PasoTutorial(
                DETALLE_CABECERA,
                R.string.tutorial_detalle_cabecera_titulo,
                R.string.tutorial_detalle_cabecera_texto
            ),
            PasoTutorial(
                DETALLE_HORARIO,
                R.string.tutorial_detalle_horario_titulo,
                R.string.tutorial_detalle_horario_texto
            ),
            PasoTutorial(
                DETALLE_PASAJEROS,
                R.string.tutorial_detalle_pasajeros_titulo,
                R.string.tutorial_detalle_pasajeros_texto
            ),
            PasoTutorial(
                DETALLE_INFORME,
                R.string.tutorial_detalle_informe_titulo,
                R.string.tutorial_detalle_informe_texto
            ),
            PasoTutorial(
                DETALLE_ACCIONES,
                R.string.tutorial_detalle_acciones_titulo,
                R.string.tutorial_detalle_acciones_texto
            )
        )

        TutorialPantalla.RUTA -> listOf(
            PasoTutorial(RUTA_TOP_BAR, R.string.ruta_titulo_operativo, R.string.tutorial_ruta_texto),
            PasoTutorial(
                RUTA_CABECERA,
                R.string.tutorial_ruta_cabecera_titulo,
                R.string.tutorial_ruta_cabecera_texto
            ),
            PasoTutorial(RUTA_MAPA, R.string.tutorial_ruta_mapa_titulo, R.string.tutorial_ruta_mapa_texto),
            PasoTutorial(
                RUTA_ACCIONES,
                R.string.tutorial_ruta_acciones_titulo,
                R.string.tutorial_ruta_acciones_texto
            )
        )

        TutorialPantalla.AJUSTES -> listOf(
            PasoTutorial(AJUSTES_TOP_BAR, R.string.ajustes_titulo, R.string.tutorial_ajustes_texto),
            PasoTutorial(
                AJUSTES_APARIENCIA,
                R.string.tutorial_ajustes_apariencia_titulo,
                R.string.tutorial_ajustes_apariencia_texto
            ),
            PasoTutorial(AJUSTES_IDIOMA, R.string.idioma_titulo, R.string.tutorial_ajustes_idioma_texto),
            PasoTutorial(AJUSTES_AYUDA, R.string.tutorial_ayuda_titulo, R.string.tutorial_ayuda_desc),
            PasoTutorial(
                AJUSTES_PRIVACIDAD,
                R.string.ajustes_privacidad,
                R.string.tutorial_ajustes_privacidad_texto
            )
        )
    }
}
