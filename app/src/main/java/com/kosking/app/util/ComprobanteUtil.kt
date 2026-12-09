package com.kosking.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.kosking.app.modelo.ItemAnotado
import com.kosking.app.modelo.TipoMovimiento
import java.io.File
import java.io.FileOutputStream

object ComprobanteUtil {

    fun compartirImagen(context: Context, bitmap: Bitmap) {
        try {
            val dir = File(context.cacheDir, "tickets").apply { mkdirs() }
            val file = File(dir, "comprobante_kosking.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Compartir comprobante"))
        } catch (_: Exception) {}
    }

    fun generarBitmapTicket(
        nombreLocal: String,
        nombreCliente: String,
        tipo: TipoMovimiento,
        items: List<ItemAnotado>,
        fecha: String
    ): Bitmap {
        val W = 800
        val pad = 60f
        val textNormal = 36f
        val textSmall  = 28f
        val textTitle  = 42f
        val textTotal  = 52f
        val lineGap    = 14f

        val paintBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD; textSize = textNormal; color = Color.BLACK
        }
        val paintNormal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT; textSize = textNormal; color = Color.BLACK
        }
        val paintSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT; textSize = textSmall; color = Color.DKGRAY
        }
        val paintTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD; textSize = textTitle; color = Color.BLACK
        }
        val paintTotalLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD; textSize = textNormal; color = Color.BLACK
        }
        val paintRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT; textSize = textNormal; color = Color.BLACK
            textAlign = Paint.Align.RIGHT
        }
        val paintTotalRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD; textSize = textTotal; color = Color.rgb(220, 50, 50)
            textAlign = Paint.Align.RIGHT
        }
        val paintDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY; strokeWidth = 2f
        }
        val paintFooter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT; textSize = textSmall; color = Color.GRAY
            textAlign = Paint.Align.RIGHT
        }

        val tipoLabel = when (tipo) {
            TipoMovimiento.VENTA -> "Comprobante de venta"
            TipoMovimiento.PAGO  -> "Comprobante de pago"
            else                 -> "Comprobante de anotación"
        }
        val esCargo = tipo == TipoMovimiento.CARGO
        val total = items.sumOf { it.precio * it.cantidad }

        // Calcular altura
        val headerH   = textTitle + lineGap + textSmall + lineGap + textSmall + lineGap
        val div1H     = 32f
        val clienteH  = if (esCargo && nombreCliente.isNotBlank()) textNormal + lineGap else 0f
        val itemsH    = items.size * (textNormal + lineGap)
        val div2H     = 32f
        val totalH    = textTotal + lineGap
        val footerH   = textSmall + lineGap
        val height    = (pad + headerH + div1H + clienteH + itemsH + div2H + totalH + footerH + pad).toInt()

        val bitmap = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        var y = pad

        // Header
        canvas.drawText(nombreLocal.ifBlank { "Comprobante" }, pad, y + textTitle, paintTitle)
        y += textTitle + lineGap
        canvas.drawText(tipoLabel, pad, y + textSmall, paintSmall)
        y += textSmall + lineGap
        canvas.drawText(fecha, pad, y + textSmall, paintSmall)
        y += textSmall + lineGap + 10f

        // Divider 1
        canvas.drawLine(pad, y, W - pad, y, paintDivider)
        y += div1H

        // Cliente
        if (esCargo && nombreCliente.isNotBlank()) {
            canvas.drawText(nombreCliente, pad, y + textNormal, paintBold)
            y += textNormal + lineGap
        }

        // Items
        items.forEach { item ->
            val label = when {
                item.gramos > 0 -> "${item.nombre} (${item.gramos}g)"
                item.cantidad > 1 -> "${item.nombre} ×${item.cantidad}"
                else -> item.nombre
            }
            val precio = if (item.precio > 0) "\$${(item.precio * item.cantidad).toInt()}" else "s/p"
            canvas.drawText(label, pad, y + textNormal, paintNormal)
            canvas.drawText(precio, W - pad, y + textNormal, paintRight)
            y += textNormal + lineGap
        }

        // Divider 2
        canvas.drawLine(pad, y, W - pad, y, paintDivider)
        y += div2H

        // Total
        canvas.drawText("Total", pad, y + textTotal, paintTotalLabel)
        canvas.drawText("\$${total.toInt()}", W - pad, y + textTotal, paintTotalRight)
        y += textTotal + lineGap

        // Footer
        canvas.drawText("📱 Kosking", W - pad, y + textSmall, paintFooter)

        return bitmap
    }

}
