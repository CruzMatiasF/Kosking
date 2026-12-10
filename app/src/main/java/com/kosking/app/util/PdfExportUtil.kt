package com.kosking.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.Movimiento
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExportUtil {

    private val localeAR = Locale.forLanguageTag("es-AR")
    private val moneda = NumberFormat.getCurrencyInstance(localeAR).apply {
        maximumFractionDigits = 0
    }
    private val fmtFechaHora = SimpleDateFormat("dd/MM HH:mm", localeAR)
    private val fmtFecha = SimpleDateFormat("dd/MM/yyyy", localeAR)
    private val fmtHora = SimpleDateFormat("HH:mm", localeAR)

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val LINE_H = 18f

    // â"€â"€ Pinceles â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€

    private val paintTitulo = Paint().apply {
        textSize = 18f; isFakeBoldText = true; color = Color.BLACK
    }
    private val paintSubtitulo = Paint().apply {
        textSize = 13f; isFakeBoldText = true; color = Color.BLACK
    }
    private val paintNormal = Paint().apply {
        textSize = 11f; color = Color.BLACK
    }
    private val paintGris = Paint().apply {
        textSize = 10f; color = Color.GRAY
    }
    private fun paintMonto(cargo: Boolean) = Paint().apply {
        textSize = 11f; isFakeBoldText = true
        color = if (cargo) Color.rgb(180, 30, 30) else Color.rgb(30, 130, 30)
    }
    private val paintLinea = Paint().apply {
        color = Color.LTGRAY; strokeWidth = 1f
    }

    // â"€â"€ Helpers â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€

    private fun Canvas.drawTextRight(text: String, x: Float, y: Float, paint: Paint) {
        val w = paint.measureText(text)
        drawText(text, x - w, y, paint)
    }

    private fun nuevaPagina(doc: PdfDocument, num: Int): Pair<PdfDocument.Page, Canvas> {
        val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, num).create()
        val page = doc.startPage(info)
        return page to page.canvas
    }

    data class Pagina(
        val doc: PdfDocument,
        var page: PdfDocument.Page,
        var canvas: Canvas,
        var y: Float,
        var num: Int
    ) {
        fun avanzar(delta: Float = LINE_H): Float { y += delta; return y }

        fun saltoPaginaSiNecesario(espacio: Float = 60f) {
            if (y + espacio > PAGE_HEIGHT - MARGIN) {
                doc.finishPage(page)
                num++
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, num).create()
                page = doc.startPage(info)
                canvas = page.canvas
                y = MARGIN + 10f
            }
        }
    }

    // â"€â"€ Cabecera del documento â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€

    private fun Pagina.cabecera(titulo: String, subtitulo: String) {
        canvas.drawText(titulo, MARGIN, y, paintTitulo)
        avanzar(20f)
        canvas.drawText(subtitulo, MARGIN, y, paintGris)
        avanzar(LINE_H + 4f)
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, paintLinea)
        avanzar(LINE_H)
    }

    // â"€â"€ Reporte del día â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€

    fun generarResumenDia(
        context: Context,
        localNombre: String,
        movimientos: List<Movimiento>,
        clientes: List<Cliente>
    ): Intent {
        val doc = PdfDocument()
        val (page, canvas) = nuevaPagina(doc, 1)
        val p = Pagina(doc, page, canvas, MARGIN + 10f, 1)

        val hoy = Date()
        p.cabecera(
            "Resumen del día — $localNombre",
            "Generado el ${fmtFecha.format(hoy)}"
        )

        val clientesMap = clientes.associateBy { it.id }

        // Agrupar por clienteId, solo movimientos de hoy no anulados
        val cal = java.util.Calendar.getInstance()
        val hoyMedNoche = cal.apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
        }.time

        val movHoy = movimientos
            .filter { !it.anulado && it.fecha.toDate() >= hoyMedNoche }
            .sortedBy { it.fecha }

        if (movHoy.isEmpty()) {
            p.canvas.drawText("Sin movimientos registrados hoy.", MARGIN, p.y, paintGris)
            p.avanzar()
        } else {
            val porCliente = movHoy.groupBy { it.clienteId }
            var totalDiaCargo = 0.0
            var totalDiaPago = 0.0

            porCliente.forEach { (clienteId, movs) ->
                p.saltoPaginaSiNecesario(80f)
                val nombreCliente = clientesMap[clienteId]?.nombre ?: "Cliente desconocido"
                val deudaActual = clientesMap[clienteId]?.deudaTotal ?: 0.0

                // Encabezado cliente
                p.canvas.drawRect(MARGIN, p.y - 13f, PAGE_WIDTH - MARGIN, p.y + 4f,
                    Paint().apply { color = Color.rgb(240, 240, 240) })
                p.canvas.drawText(nombreCliente, MARGIN + 4f, p.y, paintSubtitulo)
                p.avanzar(LINE_H + 2f)

                // Movimientos del cliente
                movs.forEach { mov ->
                    p.saltoPaginaSiNecesario(50f)
                    val esCargo = mov.tipoEnum == com.kosking.app.modelo.TipoMovimiento.CARGO
                    val hora = fmtHora.format(mov.fecha.toDate())
                    val tipoLabel = if (esCargo) "Cargo" else "Pago"
                    p.canvas.drawText("$hora · $tipoLabel", MARGIN + 8f, p.y, paintGris)
                    p.avanzar(LINE_H)

                    if (esCargo && mov.producto.isNotBlank()) {
                        p.saltoPaginaSiNecesario()
                        val linea = if (mov.cantidad > 1) "${mov.cantidad}× ${mov.producto}" else mov.producto
                        p.canvas.drawText("  · $linea", MARGIN + 16f, p.y, paintNormal)
                        p.avanzar(LINE_H)
                    }

                    val montoStr = (if (esCargo) "+ " else "- ") + moneda.format(mov.monto)
                    p.canvas.drawTextRight(montoStr, PAGE_WIDTH - MARGIN, p.y - LINE_H / 2,
                        paintMonto(esCargo))

                    if (esCargo) totalDiaCargo += mov.monto else totalDiaPago += mov.monto
                }

                // Deuda actual del cliente
                p.canvas.drawText(
                    "Deuda actual: ${moneda.format(deudaActual)}",
                    MARGIN + 8f, p.y, paintGris
                )
                p.avanzar(LINE_H)
                p.canvas.drawLine(MARGIN, p.y, PAGE_WIDTH - MARGIN, p.y, paintLinea)
                p.avanzar(LINE_H + 4f)
            }

            // Totales del día
            p.saltoPaginaSiNecesario(60f)
            p.avanzar(4f)
            p.canvas.drawLine(MARGIN, p.y, PAGE_WIDTH - MARGIN, p.y,
                Paint().apply { color = Color.BLACK; strokeWidth = 1.5f })
            p.avanzar(LINE_H + 2f)
            p.canvas.drawText("TOTALES DEL DÍA", MARGIN, p.y, paintSubtitulo)
            p.avanzar(LINE_H + 2f)
            p.canvas.drawText("Total cargado:", MARGIN + 8f, p.y, paintNormal)
            p.canvas.drawTextRight(moneda.format(totalDiaCargo), PAGE_WIDTH - MARGIN, p.y, paintMonto(true))
            p.avanzar(LINE_H)
            p.canvas.drawText("Total cobrado:", MARGIN + 8f, p.y, paintNormal)
            p.canvas.drawTextRight(moneda.format(totalDiaPago), PAGE_WIDTH - MARGIN, p.y, paintMonto(false))
            p.avanzar(LINE_H)
            val neto = totalDiaCargo - totalDiaPago
            p.canvas.drawText("Neto del día:", MARGIN + 8f, p.y, paintSubtitulo)
            p.canvas.drawTextRight(moneda.format(neto), PAGE_WIDTH - MARGIN, p.y, paintMonto(neto > 0))
        }

        doc.finishPage(p.page)
        return compartirPdf(context, doc, "resumen_dia_${System.currentTimeMillis()}.pdf")
    }

    // â"€â"€ Historial de un cliente â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€

    fun generarHistorialCliente(
        context: Context,
        localNombre: String,
        cliente: Cliente,
        movimientos: List<Movimiento>
    ): Intent {
        val doc = PdfDocument()
        val (page, canvas) = nuevaPagina(doc, 1)
        val p = Pagina(doc, page, canvas, MARGIN + 10f, 1)

        val LH = 12f
        val PAD = 4f
        val colGap = 5f
        val cols = 3
        val colW = (PAGE_WIDTH - MARGIN * 2 - colGap * (cols - 1)) / cols
        val fmtDiaMes = SimpleDateFormat("dd/MM", Locale.getDefault())
        val paintBorde = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.5f; style = Paint.Style.STROKE }
        val paintFondo = Paint().apply { color = Color.rgb(249, 250, 251) }
        val paintFondoAlt = Paint().apply { color = Color.rgb(250, 250, 250) }
        val paintRojo = Paint().apply { textSize = 8f; isFakeBoldText = true; color = Color.rgb(185, 28, 28) }
        val paintNaranja = Paint().apply { textSize = 8f; color = Color.rgb(146, 64, 14) }
        val paintPeq = Paint().apply { textSize = 8f; color = Color.rgb(68, 68, 68) }
        val paintPeqGris = Paint().apply { textSize = 8f; color = Color.GRAY }

        // ── Cabecera ──────────────────────────────────────────────────────
        p.canvas.drawText(cliente.nombre, MARGIN, p.y, paintTitulo)
        p.avanzar(16f)
        p.canvas.drawText("$localNombre · Generado el ${fmtFecha.format(Date())}", MARGIN, p.y, paintGris)

        // Badge deuda arriba derecha
        val deudaStr = moneda.format(cliente.deudaTotal)
        val deudaW = paintRojo.apply { textSize = 13f }.measureText(deudaStr) + 24f
        val badgeX = PAGE_WIDTH - MARGIN - deudaW
        p.canvas.drawRect(badgeX, p.y - 22f, PAGE_WIDTH - MARGIN, p.y + 4f,
            Paint().apply { color = Color.rgb(254, 242, 242) })
        p.canvas.drawRect(badgeX, p.y - 22f, PAGE_WIDTH - MARGIN, p.y + 4f, paintBorde)
        p.canvas.drawText("Deuda total", badgeX + 6f, p.y - 10f,
            Paint().apply { textSize = 8f; color = Color.rgb(153, 27, 27) })
        p.canvas.drawText(deudaStr, badgeX + 6f, p.y + 2f, paintRojo.apply { textSize = 13f })

        p.avanzar(10f)
        p.canvas.drawLine(MARGIN, p.y, PAGE_WIDTH - MARGIN, p.y,
            Paint().apply { color = Color.BLACK; strokeWidth = 1.5f })
        p.avanzar(LH + 2f)

        val movActivos = movimientos.filter { !it.anulado }.sortedByDescending { it.fecha.toDate().time }

        if (movActivos.isEmpty()) {
            p.canvas.drawText("Sin movimientos registrados.", MARGIN, p.y, paintGris)
        } else {
            // Último pago
            val ultimoPago = movActivos.firstOrNull { it.tipoEnum == com.kosking.app.modelo.TipoMovimiento.PAGO }
            val ultimoPagoFecha = ultimoPago?.fecha?.toDate()

            // Cargos desde el último pago (o todos si nunca pagó)
            val fmtKey = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault())
            val cargosDesdeUltimoPago = movActivos
                .filter { it.tipoEnum == com.kosking.app.modelo.TipoMovimiento.CARGO }
                .filter { ultimoPagoFecha == null || it.fecha.toDate().after(ultimoPagoFecha) }

            val visitas = cargosDesdeUltimoPago
                .groupBy { it.grupoId.ifBlank { fmtKey.format(it.fecha.toDate()) } }
                .entries
                .sortedBy { (_, movs) -> movs.first().fecha.toDate().time }

            val totalNuevo = cargosDesdeUltimoPago.sumOf { it.monto }
            val saldoAnterior = cliente.deudaTotal - totalNuevo

            // ── Saldo anterior (si quedó algo del último pago) ────────────
            if (ultimoPagoFecha != null && saldoAnterior > 0.01) {
                val saldoStr = moneda.format(saldoAnterior)
                val fechaPagoStr = fmtFecha.format(ultimoPagoFecha)
                p.canvas.drawRect(MARGIN, p.y - LH, PAGE_WIDTH - MARGIN, p.y + 4f,
                    Paint().apply { color = Color.rgb(255, 247, 237) })
                p.canvas.drawRect(MARGIN, p.y - LH, PAGE_WIDTH - MARGIN, p.y + 4f,
                    Paint().apply { color = Color.rgb(254, 215, 170); strokeWidth = 0.5f; style = Paint.Style.STROKE })
                p.canvas.drawText("Saldo anterior (quedó del pago del $fechaPagoStr)", MARGIN + 6f, p.y, paintNaranja)
                val saldoW = paintNaranja.apply { isFakeBoldText = true }.measureText(saldoStr)
                p.canvas.drawText(saldoStr, PAGE_WIDTH - MARGIN - saldoW - 6f, p.y, paintNaranja.apply { isFakeBoldText = true })
                p.avanzar(LH + 6f)
            }

            // ── Compras en 3 columnas verticales (newspaper-style) ───────
            if (visitas.isNotEmpty()) {
                p.canvas.drawText(
                    if (ultimoPagoFecha != null) "ANOTADO DESPUÉS DEL ÚLTIMO PAGO" else "ANOTADO",
                    MARGIN, p.y, paintPeqGris
                )
                p.avanzar(LH)

                fun alturaVisita(movs: List<Movimiento>): Float =
                    LH + 3f + movs.filter { it.producto.isNotBlank() }.size * LH + PAD

                // Distribuir visitas en 3 columnas por cantidad (tercio por columna)
                val itemsPorCol = Math.ceil(visitas.size / cols.toDouble()).toInt().coerceAtLeast(1)
                val columnas = Array(cols) { ci ->
                    visitas.subList(
                        (ci * itemsPorCol).coerceAtMost(visitas.size),
                        ((ci + 1) * itemsPorCol).coerceAtMost(visitas.size)
                    )
                }

                fun dibujarVisita(canvas: Canvas, x: Float, y: Float, movs: List<Movimiento>): Float {
                    val x2 = x + colW
                    val alt = alturaVisita(movs)
                    canvas.drawRect(x, y, x2, y + alt, paintFondo)
                    canvas.drawRect(x, y, x2, y + alt, paintBorde)
                    val fecha = "${fmtDiaMes.format(movs.first().fecha.toDate())} · ${fmtHora.format(movs.first().fecha.toDate())}"
                    val total = movs.sumOf { it.monto }
                    canvas.drawText(fecha, x + PAD, y + LH, paintPeqGris.apply { color = Color.rgb(55, 65, 81) })
                    val totStr = "-${moneda.format(total)}"
                    val totW = paintRojo.apply { textSize = 8f }.measureText(totStr)
                    canvas.drawText(totStr, x2 - PAD - totW, y + LH, paintRojo.apply { textSize = 8f })
                    canvas.drawLine(x, y + LH + 3f, x2, y + LH + 3f, paintLinea)
                    var py = y + LH + 3f + LH
                    movs.filter { it.producto.isNotBlank() }.forEachIndexed { pi, mov ->
                        if (pi % 2 == 1) canvas.drawRect(x, py - LH + 2f, x2, py + 2f, paintFondoAlt)
                        val desc = if (mov.cantidad > 1) "${mov.producto} ×${mov.cantidad}" else mov.producto
                        canvas.drawText(desc, x + PAD, py, paintPeq)
                        val pStr = moneda.format(mov.monto)
                        val pW = paintPeqGris.apply { color = Color.GRAY }.measureText(pStr)
                        canvas.drawText(pStr, x2 - PAD - pW, py, paintPeqGris.apply { color = Color.GRAY })
                        py += LH
                    }
                    return alt
                }

                // Dibujar columna por columna
                val colYStart = p.y
                var yMax = colYStart
                columnas.forEachIndexed { ci, entradas ->
                    val x = MARGIN + ci * (colW + colGap)
                    var cy = colYStart
                    entradas.forEach { (_, movs) ->
                        // Salto de página si no entra
                        if (cy + alturaVisita(movs) > PAGE_HEIGHT - MARGIN - 50f) {
                            doc.finishPage(p.page)
                            p.num++
                            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, p.num).create()
                            p.page = doc.startPage(info)
                            p.canvas = p.page.canvas
                            cy = MARGIN + 10f
                        }
                        cy += dibujarVisita(p.canvas, x, cy, movs) + 5f
                    }
                    if (cy > yMax) yMax = cy
                }
                p.y = yMax
            } else if (saldoAnterior <= 0.01) {
                p.canvas.drawText("Sin deuda pendiente.", MARGIN, p.y, paintGris)
                p.avanzar(LH)
            }

            // ── Total DEBE ────────────────────────────────────────────────
            if (p.y + 30f > PAGE_HEIGHT - MARGIN) {
                doc.finishPage(p.page)
                p.num++
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, p.num).create()
                p.page = doc.startPage(info)
                p.canvas = p.page.canvas
                p.y = MARGIN + 10f
            }
            p.avanzar(6f)
            p.canvas.drawLine(MARGIN, p.y, PAGE_WIDTH - MARGIN, p.y,
                Paint().apply { color = Color.BLACK; strokeWidth = 1.5f })
            p.avanzar(LH + 4f)
            p.canvas.drawText("DEBE", MARGIN, p.y, paintSubtitulo.apply { textSize = 13f })
            p.canvas.drawTextRight(moneda.format(cliente.deudaTotal), PAGE_WIDTH - MARGIN, p.y,
                paintRojo.apply { textSize = 13f; isFakeBoldText = true })
        }

        doc.finishPage(p.page)
        return compartirPdf(context, doc, "deuda_${cliente.nombre.replace(" ", "_")}_${System.currentTimeMillis()}.pdf")
    }

    // â"€â"€ Guardar y compartir â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€â"€

    // ── Cuaderno de un día ──────────────────────────────────────────────

    fun generarCuadernoDia(
        context: Context,
        localNombre: String,
        tituloDia: String,
        movimientos: List<Movimiento>,
        clientes: List<Cliente>
    ): Intent {
        val doc = PdfDocument()
        val (page, canvas) = nuevaPagina(doc, 1)
        val p = Pagina(doc, page, canvas, MARGIN + 10f, 1)

        p.cabecera(
            "Cuaderno — $tituloDia",
            "$localNombre · Generado el ${fmtFecha.format(Date())}"
        )

        val clientesMap = clientes.associateBy { it.id }
        val movActivos = movimientos.filter { !it.anulado && it.tipoEnum == com.kosking.app.modelo.TipoMovimiento.CARGO }

        if (movActivos.isEmpty()) {
            p.canvas.drawText("Sin anotaciones este día.", MARGIN, p.y, paintGris)
        } else {
            data class Visita(val nombre: String, val movs: List<Movimiento>, val total: Double, val hora: String, val anotadoPor: String?)

            val visitas = movActivos
                .groupBy { it.grupoId.ifBlank { it.id } }
                .values
                .map { grupo ->
                    val sorted = grupo.sortedBy { it.producto }
                    Visita(
                        nombre = clientesMap[grupo.first().clienteId]?.nombre ?: "Cliente",
                        movs = sorted,
                        total = grupo.sumOf { it.monto },
                        hora = fmtHora.format(Date(grupo.maxOf { it.fecha.seconds } * 1000)),
                        anotadoPor = grupo.first().anotadoPorNombre.takeIf { it.isNotBlank() }
                    )
                }
                .sortedBy { v -> movActivos.first { it.grupoId.ifBlank { it.id } == v.movs.first().grupoId.ifBlank { v.movs.first().id } }.fecha.seconds }

            // Layout: 2 columnas tipo tabla, newspaper (col izq = primera mitad, col der = segunda)
            val colGap = 14f
            val divX = MARGIN + (PAGE_WIDTH - MARGIN * 2) / 2f  // línea divisora central
            val colW = divX - MARGIN - colGap / 2f
            val LH = 12f
            val PAD = 4f
            val paintLinDiv = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.5f }
            val paintSep = Paint().apply { color = Color.rgb(229, 231, 235); strokeWidth = 0.5f }
            val paintNegrita = Paint().apply { textSize = 9f; isFakeBoldText = true; color = Color.BLACK }
            val paintPeq = Paint().apply { textSize = 8.5f; color = Color.rgb(68, 68, 68) }
            val paintPeqGris = Paint().apply { textSize = 8f; color = Color.GRAY }
            val paintHora = Paint().apply { textSize = 9f; isFakeBoldText = true; color = Color.rgb(55, 65, 81) }
            val paintSubt = Paint().apply { textSize = 9f; isFakeBoldText = true; color = Color.rgb(185, 28, 28) }

            var totalDia = 0.0

            // altura de una visita: encabezado + productos + subtotal + padding
            fun alturaVisita(v: Visita): Float = LH + v.movs.size * LH + LH + PAD

            // primera mitad del día → col izq, segunda → col der
            val itemsPorCol = Math.ceil(visitas.size / 2.0).toInt().coerceAtLeast(1)
            val columnas = Array(2) { ci ->
                visitas.subList(
                    (ci * itemsPorCol).coerceAtMost(visitas.size),
                    ((ci + 1) * itemsPorCol).coerceAtMost(visitas.size)
                )
            }

            fun dibujarVisita(canvas: Canvas, v: Visita, x: Float, x2: Float, y: Float): Float {
                // línea separadora superior
                canvas.drawLine(x, y, x2, y, paintSep)
                var cy = y + LH

                // hora + nombre
                canvas.drawText(v.hora, x, cy, paintHora)
                val horaW = paintHora.measureText(v.hora) + 6f
                canvas.drawText(v.nombre, x + horaW, cy, paintNegrita.apply { textSize = 9f })
                if (v.anotadoPor != null) {
                    val anotW = paintPeqGris.measureText("· ${v.anotadoPor}")
                    canvas.drawText("· ${v.anotadoPor}", x2 - anotW - 2f, cy,
                        paintPeqGris.apply { textSize = 8f; color = Color.LTGRAY })
                }
                cy += LH

                // productos con precio
                v.movs.forEach { mov ->
                    val desc = buildString {
                        if (mov.producto.isNotBlank()) append(mov.producto) else append("Cargo")
                        if (mov.cantidad > 1) append(" ×${mov.cantidad}")
                    }
                    canvas.drawText(desc, x + 6f, cy, paintPeq)
                    val pStr = moneda.format(mov.monto)
                    val pW = paintPeqGris.apply { textSize = 8.5f; color = Color.rgb(100, 100, 100) }.measureText(pStr)
                    canvas.drawText(pStr, x2 - pW, cy, paintPeqGris)
                    cy += LH
                }

                // subtotal al final, alineado a la derecha en rojo
                val totStr = moneda.format(v.total)
                val totW = paintSubt.measureText(totStr)
                canvas.drawText(totStr, x2 - totW, cy, paintSubt)

                totalDia += v.total
                return cy - y + PAD
            }

            val colYStart = p.y
            var yMax = colYStart

            // Dibujamos las dos columnas
            columnas.forEachIndexed { ci, col ->
                val x = if (ci == 0) MARGIN else divX + colGap / 2f
                val x2 = if (ci == 0) divX - colGap / 2f else PAGE_WIDTH - MARGIN
                var cy = colYStart
                col.forEach { v ->
                    if (cy + alturaVisita(v) + PAD > PAGE_HEIGHT - MARGIN - 40f) {
                        if (ci == 0) {
                            // línea divisora vertical para esta página antes de saltar
                            p.canvas.drawLine(divX, colYStart, divX, cy, paintLinDiv)
                        }
                        doc.finishPage(p.page)
                        p.num++
                        val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, p.num).create()
                        p.page = doc.startPage(info)
                        p.canvas = p.page.canvas
                        cy = MARGIN + 10f
                        if (ci == 0) p.y = cy
                    }
                    cy += dibujarVisita(p.canvas, v, x, x2, cy)
                }
                if (cy > yMax) yMax = cy
            }

            // Línea divisora vertical
            p.canvas.drawLine(divX, colYStart, divX, yMax, paintLinDiv)
            p.y = yMax

            // Total del día
            if (p.y + 30f > PAGE_HEIGHT - MARGIN) {
                doc.finishPage(p.page)
                p.num++
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, p.num).create()
                p.page = doc.startPage(info)
                p.canvas = p.page.canvas
                p.y = MARGIN + 10f
            }
            p.avanzar(6f)
            p.canvas.drawLine(MARGIN, p.y, PAGE_WIDTH - MARGIN, p.y,
                Paint().apply { color = Color.BLACK; strokeWidth = 1.5f })
            p.avanzar(LH + 2f)
            p.canvas.drawText("${visitas.size} clientes", MARGIN, p.y, paintGris)
            p.canvas.drawText("TOTAL ANOTADO", MARGIN + 90f, p.y, paintSubtitulo)
            p.canvas.drawTextRight(moneda.format(totalDia), PAGE_WIDTH - MARGIN, p.y, paintMonto(true))
        }

        doc.finishPage(p.page)
        return compartirPdf(context, doc, "cuaderno_${tituloDia.replace(" ", "_")}_${System.currentTimeMillis()}.pdf")
    }

    // ── Estado de deudas ────────────────────────────────────────────────

    fun generarEstadoDeudas(
        context: Context,
        localNombre: String,
        clientes: List<Cliente>
    ): Intent {
        val doc = PdfDocument()
        val (page, canvas) = nuevaPagina(doc, 1)
        val p = Pagina(doc, page, canvas, MARGIN + 10f, 1)

        p.cabecera(
            "Estado de deudas — $localNombre",
            "Generado el ${fmtFecha.format(Date())}"
        )

        val conDeuda = clientes.filter { it.deudaTotal > 0 }.sortedByDescending { it.deudaTotal }

        if (conDeuda.isEmpty()) {
            p.canvas.drawText("No hay clientes con deuda pendiente.", MARGIN, p.y, paintGris)
        } else {
            var totalGeneral = 0.0

            conDeuda.forEachIndexed { i, cliente ->
                p.saltoPaginaSiNecesario(30f)
                val fondo = if (i % 2 == 0) Color.rgb(248, 248, 248) else Color.WHITE
                p.canvas.drawRect(MARGIN, p.y - 13f, PAGE_WIDTH - MARGIN, p.y + 4f,
                    Paint().apply { color = fondo })
                p.canvas.drawText(cliente.nombre, MARGIN + 4f, p.y, paintNormal)
                p.canvas.drawTextRight(moneda.format(cliente.deudaTotal), PAGE_WIDTH - MARGIN, p.y, paintMonto(true))
                p.avanzar(LINE_H + 2f)
                totalGeneral += cliente.deudaTotal
            }

            p.saltoPaginaSiNecesario(50f)
            p.avanzar(4f)
            p.canvas.drawLine(MARGIN, p.y, PAGE_WIDTH - MARGIN, p.y,
                Paint().apply { color = Color.BLACK; strokeWidth = 1.5f })
            p.avanzar(LINE_H + 2f)
            p.canvas.drawText("Total adeudado:", MARGIN + 4f, p.y, paintSubtitulo)
            p.canvas.drawTextRight(moneda.format(totalGeneral), PAGE_WIDTH - MARGIN, p.y, paintMonto(true))
            p.avanzar(LINE_H)
            p.canvas.drawText("${conDeuda.size} clientes con deuda", MARGIN + 4f, p.y, paintGris)
        }

        doc.finishPage(p.page)
        return compartirPdf(context, doc, "estado_deudas_${System.currentTimeMillis()}.pdf")
    }

    private fun compartirPdf(context: Context, doc: PdfDocument, nombre: String): Intent {
        val dir = File(context.cacheDir, "pdfs").also { it.mkdirs() }
        val file = File(dir, nombre)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}

