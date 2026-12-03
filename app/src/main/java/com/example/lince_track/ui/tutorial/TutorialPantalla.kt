package com.example.lince_track.ui.tutorial

import com.example.lince_track.data.Rol

/**
 * Pantallas que tienen un recorrido propio. La clave se guarda junto al rol para que cada
 * persona vea una sola vez el tutorial de cada pantalla.
 */
enum class TutorialPantalla(val clave: String) {
    SERVICIOS("servicios"),
    GUIA_ASIGNACIONES("guia_asignaciones"),
    ADMIN_PANEL("admin_panel"),
    CALENDARIO("calendario"),
    ALERTAS("alertas"),
    PERFIL("perfil"),
    ADMIN_RESUMEN("admin_resumen"),
    ADMIN_PERFIL("admin_perfil"),
    ADMIN_INFORMES("admin_informes"),
    TERMINADOS("terminados"),
    DETALLE("detalle"),
    RUTA("ruta"),
    AJUSTES("ajustes");

    companion object {
        /** Pantalla de inicio de cada rol, usada para el acceso rápido desde Ajustes. */
        fun principal(rol: Rol?): TutorialPantalla = when (rol) {
            Rol.ADMINISTRADOR -> ADMIN_PANEL
            Rol.GUIA -> GUIA_ASIGNACIONES
            else -> SERVICIOS
        }
    }
}
