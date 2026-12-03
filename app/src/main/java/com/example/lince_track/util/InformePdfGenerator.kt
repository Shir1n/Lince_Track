package com.example.lince_track.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.lince_track.R
import com.example.lince_track.data.CheckinServicio
import com.example.lince_track.data.EtiquetaInforme
import com.example.lince_track.data.InformeAporte
import com.example.lince_track.data.InformesViaje
import com.example.lince_track.data.ReglasCheckin
import com.example.lince_track.data.ResultadoViaje
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.formatFechaCorta
import java.io.File
import java.io.FileOutputStream

/**
 * Genera un PDF limpio A4 con el Informe Final Post-Viaje (Conductor + Guía) usando el PdfDocument
 * nativo de Android (sin dependencias externas) y lo comparte por WhatsApp, correo u otra app vía FileProvider.
 */
object InformePdfGenerator {

    private const val ANCHO_A4 = 595
    private const val ALTO_A4 = 842
    private const val MARGEN = 42f
    private const val ANCHO_UTIL = ANCHO_A4 - 84f

    fun compartirPdf(
        context: Context,
        servicio: Servicio,
        informes: InformesViaje,
        checkin: CheckinServicio?
    ): Result<Unit> = runCatching {
        val archivo = generarArchivo(context, servicio, informes, checkin)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fotos", archivo)
        val asunto = context.getString(R.string.informe_compartir_asunto, servicio.titulo)
        val resumen = buildString {
            appendLine(asunto)
            appendLine(context.getString(R.string.informe_pdf_reserva, informes.referenciaReserva))
            appendLine(context.getString(R.string.informe_pdf_ruta, servicio.origen, servicio.destino))
        }.trim()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, asunto)
            putExtra(Intent.EXTRA_TEXT, resumen)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.informe_compartir_chooser)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /** Exporta a PDF A4 el historial completo de informes de un conductor o guía. */
    fun compartirHistorialPersonaPdf(
        context: Context,
        autorNombre: String,
        informes: List<InformeAporte>
    ): Result<Unit> = runCatching {
        val archivo = generarArchivoHistorial(context, autorNombre, informes)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fotos", archivo)
        val asunto = context.getString(R.string.admin_informes_pdf_asunto_persona, autorNombre)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, asunto)
            putExtra(Intent.EXTRA_TEXT, asunto)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.informe_compartir_chooser)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    internal fun generarArchivoHistorial(
        context: Context,
        autorNombre: String,
        informes: List<InformeAporte>
    ): File {
        val carpeta = File(context.cacheDir, "informes").apply { mkdirs() }
        val nombreSeguro = autorNombre.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "usuario" }
        val archivo = File(carpeta, "Historial_${nombreSeguro}.pdf")

        val doc = PdfDocument()
        val navy = Color.parseColor("#193653")
        val teal = Color.parseColor("#168C83")
        val gris = Color.parseColor("#475569")
        val oscuro = Color.parseColor("#0F172A")

        val pFondoHeader = Paint().apply { color = navy }
        val pHeaderTitulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pHeaderSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE4EA")
            textSize = 11f
        }
        val pSeccion = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = teal
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gris
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oscuro
            textSize = 10f
        }
        val pLinea = Paint().apply {
            color = Color.parseColor("#DCE4EA")
            strokeWidth = 1f
        }

        var numPagina = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(ANCHO_A4, ALTO_A4, numPagina).create())
        var canvas = page.canvas

        canvas.drawRect(0f, 0f, ANCHO_A4.toFloat(), 76f, pFondoHeader)
        canvas.drawText(context.getString(R.string.informe_pdf_cabecera), MARGEN, 34f, pHeaderTitulo)
        canvas.drawText(context.getString(R.string.admin_informes_pdf_historial_sub), MARGEN, 52f, pHeaderSub)
        canvas.drawText(autorNombre, MARGEN, 68f, pHeaderSub)

        var y = 100f
        for (item in informes) {
            if (y > ALTO_A4 - 140f) {
                doc.finishPage(page)
                numPagina++
                page = doc.startPage(PdfDocument.PageInfo.Builder(ANCHO_A4, ALTO_A4, numPagina).create())
                canvas = page.canvas
                y = 48f
            }
            val cabeceraItem = "${context.getString(R.string.informe_pdf_reserva, item.referenciaReserva)} · ${textoResultado(context, item.resultado)}"
            y = dibujarLineaEnvuelta(canvas, cabeceraItem, y, pSeccion)
            if (item.etiquetas.isNotEmpty()) {
                val tags = item.etiquetas.joinToString(", ") { textoEtiqueta(context, it) }
                y = dibujarLineaEnvuelta(canvas, context.getString(R.string.informe_pdf_etiquetas, tags), y, pLabel)
            }
            y = dibujarLineaEnvuelta(canvas, item.sucesos, y, pTexto)
            if (!item.observaciones.isNullOrBlank()) {
                y = dibujarLineaEnvuelta(canvas, "${context.getString(R.string.informe_pdf_observaciones)} ${item.observaciones}", y, pLabel)
            }
            y += 6f
            canvas.drawLine(MARGEN, y, ANCHO_A4 - MARGEN, y, pLinea)
            y += 16f
        }

        doc.finishPage(page)
        FileOutputStream(archivo).use { out -> doc.writeTo(out) }
        doc.close()
        return archivo
    }

    internal fun generarArchivo(
        context: Context,
        servicio: Servicio,
        informes: InformesViaje,
        checkin: CheckinServicio?
    ): File {
        val carpeta = File(context.cacheDir, "informes").apply { mkdirs() }
        val refSegura = informes.referenciaReserva.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { servicio.id }
        val archivo = File(carpeta, "Informe_${refSegura}.pdf")

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(ANCHO_A4, ALTO_A4, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val navy = Color.parseColor("#193653")
        val teal = Color.parseColor("#168C83")
        val gris = Color.parseColor("#475569")
        val oscuro = Color.parseColor("#0F172A")

        val pFondoHeader = Paint().apply { color = navy }
        val pHeaderTitulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pHeaderSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE4EA")
            textSize = 11f
        }
        val pSeccion = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = teal
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gris
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = oscuro
            textSize = 10.5f
        }
        val pLinea = Paint().apply {
            color = Color.parseColor("#DCE4EA")
            strokeWidth = 1f
        }

        // Cabecera corporativa Navy
        canvas.drawRect(0f, 0f, ANCHO_A4.toFloat(), 86f, pFondoHeader)
        canvas.drawText(context.getString(R.string.informe_pdf_cabecera), MARGEN, 38f, pHeaderTitulo)
        canvas.drawText(context.getString(R.string.informe_pdf_subtitulo), MARGEN, 58f, pHeaderSub)
        canvas.drawText(servicio.titulo, MARGEN, 74f, pHeaderSub)

        var y = 112f
        val locale = context.resources.configuration.locales[0]
        y = dibujarLineaEnvuelta(canvas, context.getString(R.string.informe_pdf_reserva, informes.referenciaReserva), y, pLabel)
        y = dibujarLineaEnvuelta(canvas, context.getString(R.string.informe_pdf_fecha, formatFechaCorta(servicio.fecha, locale)), y, pTexto)
        y = dibujarLineaEnvuelta(canvas, context.getString(R.string.informe_pdf_ruta, servicio.origen, servicio.destino), y, pTexto)
        if (checkin != null) {
            y = dibujarLineaEnvuelta(canvas, context.getString(R.string.informe_pdf_horario, ReglasCheckin.horario(checkin)), y, pTexto)
        }

        y += 8f
        canvas.drawLine(MARGEN, y, ANCHO_A4 - MARGEN, y, pLinea)
        y += 22f

        y = dibujarSeccionRol(
            context, canvas,
            context.getString(R.string.informe_seccion_conductor),
            informes.conductor, y, pSeccion, pLabel, pTexto
        )
        y += 10f
        canvas.drawLine(MARGEN, y, ANCHO_A4 - MARGEN, y, pLinea)
        y += 22f

        dibujarSeccionRol(
            context, canvas,
            context.getString(R.string.informe_seccion_guia),
            informes.guia, y, pSeccion, pLabel, pTexto
        )

        doc.finishPage(page)
        FileOutputStream(archivo).use { out -> doc.writeTo(out) }
        doc.close()
        return archivo
    }

    private fun dibujarSeccionRol(
        context: Context,
        canvas: android.graphics.Canvas,
        tituloSeccion: String,
        aporte: InformeAporte?,
        yInicial: Float,
        pSeccion: Paint,
        pLabel: Paint,
        pTexto: Paint
    ): Float {
        var y = yInicial
        canvas.drawText(tituloSeccion, MARGEN, y, pSeccion)
        y += 18f
        if (aporte == null) {
            return dibujarLineaEnvuelta(canvas, context.getString(R.string.informe_pendiente_rol), y, pTexto)
        }
        val autor = aporte.autorNombre.ifBlank { "-" }
        y = dibujarLineaEnvuelta(canvas, context.getString(R.string.informe_pdf_autor, autor), y, pLabel)
        y = dibujarLineaEnvuelta(
            canvas,
            context.getString(R.string.informe_pdf_estado, textoResultado(context, aporte.resultado)),
            y, pTexto
        )
        if (aporte.etiquetas.isNotEmpty()) {
            val tags = aporte.etiquetas.joinToString(", ") { textoEtiqueta(context, it) }
            y = dibujarLineaEnvuelta(canvas, context.getString(R.string.informe_pdf_etiquetas, tags), y, pTexto)
        }
        y += 4f
        y = dibujarLineaEnvuelta(canvas, context.getString(R.string.informe_pdf_sucesos), y, pLabel)
        y = dibujarLineaEnvuelta(canvas, aporte.sucesos, y, pTexto)
        if (!aporte.observaciones.isNullOrBlank()) {
            y += 4f
            y = dibujarLineaEnvuelta(canvas, context.getString(R.string.informe_pdf_observaciones), y, pLabel)
            y = dibujarLineaEnvuelta(canvas, aporte.observaciones, y, pTexto)
        }
        return y
    }

    private fun dibujarLineaEnvuelta(
        canvas: android.graphics.Canvas,
        texto: String,
        yInicial: Float,
        paint: Paint
    ): Float {
        var y = yInicial
        val altoLinea = paint.textSize + 5f
        for (parrafo in texto.split("\n")) {
            val palabras = parrafo.split(" ")
            var linea = ""
            for (palabra in palabras) {
                val candidata = if (linea.isEmpty()) palabra else "$linea $palabra"
                if (paint.measureText(candidata) <= ANCHO_UTIL) {
                    linea = candidata
                } else {
                    if (linea.isNotEmpty() && y < ALTO_A4 - MARGEN) {
                        canvas.drawText(linea, MARGEN, y, paint)
                        y += altoLinea
                    }
                    linea = palabra
                }
            }
            if (linea.isNotEmpty() && y < ALTO_A4 - MARGEN) {
                canvas.drawText(linea, MARGEN, y, paint)
                y += altoLinea
            }
        }
        return y
    }

    private fun textoResultado(context: Context, r: ResultadoViaje): String = when (r) {
        ResultadoViaje.SIN_NOVEDADES -> context.getString(R.string.informe_resultado_sin_novedades)
        ResultadoViaje.CON_OBSERVACIONES -> context.getString(R.string.informe_resultado_observaciones)
        ResultadoViaje.CON_INCIDENTES -> context.getString(R.string.informe_resultado_incidentes)
    }

    private fun textoEtiqueta(context: Context, e: EtiquetaInforme): String = when (e) {
        EtiquetaInforme.RETRASO_TRAFICO -> context.getString(R.string.informe_tag_retraso)
        EtiquetaInforme.CLIMA_ADVERSO -> context.getString(R.string.informe_tag_clima)
        EtiquetaInforme.CAMBIO_RUTA -> context.getString(R.string.informe_tag_ruta)
        EtiquetaInforme.ASISTENCIA_PASAJERO -> context.getString(R.string.informe_tag_pasajero)
        EtiquetaInforme.OBJETO_OLVIDADO -> context.getString(R.string.informe_tag_objeto)
        EtiquetaInforme.VEHICULO_MECANICA -> context.getString(R.string.informe_tag_vehiculo)
    }
}
