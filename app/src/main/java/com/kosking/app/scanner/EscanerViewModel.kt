package com.kosking.app.scanner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.dueno.LocalViewModel
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.dueno.ProductosViewModel
import com.kosking.app.modelo.Cliente
import com.kosking.app.modelo.ItemAnotado
import com.kosking.app.modelo.Producto
import com.kosking.app.modelo.esPorPeso
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

internal const val PREFIJO_CLIENTE_QR = "ksk_c_"

/** Modo del escaner: vender con pago inmediato vs anotar en fiado. */
enum class ModoEscaner { VENTA, ANOTAR }

/** Estado inmutable de un carrito individual. */
data class CarritoState(
    val id: Int,
    val itemsAnotados: List<ItemAnotado> = emptyList(),
    val clienteSeleccionado: Cliente? = null,
    val busquedaCliente: String = "",
    val tipoMovimiento: ModoEscaner = ModoEscaner.VENTA
)

internal class EscanerViewModel(
    private val movimientosVm: MovimientosViewModel,
    private val productosVm: ProductosViewModel,
    private val localVm: LocalViewModel,
    private val clientesVm: ClientesViewModel
) : ViewModel() {

    // ── Multi-carrito ──────────────────────────────────────────────────────────
    var carritos by mutableStateOf(listOf(CarritoState(id = 1)))
    var carritoActivoIdx by mutableStateOf(0)

    val carritoActivo: CarritoState get() = carritos[carritoActivoIdx]

    private fun actualizarCarritoActivo(block: CarritoState.() -> CarritoState) {
        carritos = carritos.mapIndexed { i, c -> if (i == carritoActivoIdx) c.block() else c }
    }

    fun agregarCarrito() {
        if (carritos.size >= 2) return
        val newId = (carritos.maxOf { it.id }) + 1
        carritos = carritos + CarritoState(id = newId)
        carritoActivoIdx = carritos.size - 1
    }

    fun cerrarCarrito(idx: Int) {
        if (carritos.size <= 1) return
        carritos = carritos.filterIndexed { i, _ -> i != idx }
        carritoActivoIdx = minOf(carritoActivoIdx, carritos.size - 1)
    }

    fun seleccionarCarrito(idx: Int) {
        carritoActivoIdx = idx
    }

    // ── Propiedades delegadas al carrito activo ────────────────────────────────
    var itemsAnotados: List<ItemAnotado>
        get() = carritoActivo.itemsAnotados
        set(value) { actualizarCarritoActivo { copy(itemsAnotados = value) } }

    var clienteSeleccionado: Cliente?
        get() = carritoActivo.clienteSeleccionado
        set(value) { actualizarCarritoActivo { copy(clienteSeleccionado = value) } }

    var busquedaCliente: String
        get() = carritoActivo.busquedaCliente
        set(value) { actualizarCarritoActivo { copy(busquedaCliente = value) } }

    var tipoMovimiento: ModoEscaner
        get() = carritoActivo.tipoMovimiento
        set(value) { actualizarCarritoActivo { copy(tipoMovimiento = value) } }

    // ── Estado global ─────────────────────────────────────────────────────────
    var buscandoProducto by mutableStateOf(false)
    var cargandoAnotacion by mutableStateOf(false)
    var codigoDesconocido by mutableStateOf<String?>(null)
    var mostrarConfirmar by mutableStateOf(false)
    var anotacionExitosa by mutableStateOf<Triple<Cliente, List<ItemAnotado>, com.kosking.app.modelo.TipoMovimiento>?>(null)
    var ventaExitosa by mutableStateOf<Pair<List<ItemAnotado>, Double>?>(null)
    var escaneoExitoso by mutableStateOf(false)
    var irAInicio by mutableStateOf(false)

    val yaDetecto = AtomicBoolean(false)
    private var ultimoCodigo = ""
    private var ultimoCodigoTs = 0L

    // Producto por peso encontrado via scan de código — la UI muestra el dialog de gramos
    var productoEscaneadoPeso by mutableStateOf<Producto?>(null)

    fun resetear() {
        carritos = listOf(CarritoState(id = 1))
        carritoActivoIdx = 0
        mostrarConfirmar = false
        ventaExitosa = null
        anotacionExitosa = null
        irAInicio = false
        yaDetecto.set(false)
    }

    fun agregarALista(item: ItemAnotado) {
        val idx = itemsAnotados.indexOfFirst {
            if (it.productoId != null && item.productoId != null)
                it.productoId == item.productoId
            else
                it.nombre.lowercase() == item.nombre.lowercase()
        }
        itemsAnotados = if (idx >= 0)
            itemsAnotados.mapIndexed { i, it -> if (i == idx) it.copy(cantidad = it.cantidad + 1) else it }
        else itemsAnotados + item
    }

    fun confirmarAnotacion(cliente: Cliente) {
        val tipoEnum = com.kosking.app.modelo.TipoMovimiento.CARGO
        val tipo = tipoEnum.valor
        val itemsSnap = itemsAnotados.toList()
        cargandoAnotacion = true
        movimientosVm.agregarMovimientos(
            clienteId = cliente.id,
            items = itemsSnap.map { item ->
                val nombre = if (item.gramos > 0) "${item.nombre} ${item.gramos}g" else item.nombre
                Triple(nombre, item.precio * item.cantidad, item.cantidad)
            },
            tipo = tipo,
            productos = productosVm.productos.value,
            onError = { cargandoAnotacion = false },
            onExito = {
                cargandoAnotacion = false
                mostrarConfirmar = false
                anotacionExitosa = Triple(cliente, itemsSnap, tipoEnum)
                eliminarCarritoActivo()
                com.kosking.app.util.KoskingAnalytics.anotacionConfirmada(usoScanner = true)
            }
        )
    }

    fun registrarVenta() {
        val itemsSnap = itemsAnotados.toList()
        val total = itemsSnap.sumOf { it.precio * it.cantidad }
        // Sin local: modo calculadora — no guarda nada en Firestore
        if (localVm.localId.value.isBlank()) {
            mostrarConfirmar = false
            ventaExitosa = itemsSnap to total
            eliminarCarritoActivo()
            return
        }
        cargandoAnotacion = true
        movimientosVm.registrarVenta(
            items = itemsSnap,
            productos = productosVm.productos.value,
            onError = { cargandoAnotacion = false },
            onExito = {
                cargandoAnotacion = false
                mostrarConfirmar = false
                ventaExitosa = itemsSnap to total
                eliminarCarritoActivo()
                com.kosking.app.util.KoskingAnalytics.ventaConfirmada(usoScanner = true)
            }
        )
    }

    private fun eliminarCarritoActivo() {
        if (carritos.size > 1) {
            val idx = carritoActivoIdx
            carritos = carritos.filterIndexed { i, _ -> i != idx }
            carritoActivoIdx = minOf(idx, carritos.size - 1)
        } else {
            // Único carrito: limpiar y señalar que hay que volver a inicio
            carritos = listOf(CarritoState(id = carritos[0].id))
            irAInicio = true
        }
    }

    fun onCodigo(codigo: String) {
        val ahora = System.currentTimeMillis()
        if (codigo == ultimoCodigo && ahora - ultimoCodigoTs < 1500L) return
        if (yaDetecto.get()) return
        yaDetecto.set(true)
        ultimoCodigo = codigo
        ultimoCodigoTs = ahora

        // QR de cliente: asignar al carrito activo
        if (codigo.startsWith(PREFIJO_CLIENTE_QR)) {
            val clienteId = codigo.removePrefix(PREFIJO_CLIENTE_QR)
            val cliente = clientesVm.clientes.value.find { it.id == clienteId }
            if (cliente != null) {
                clienteSeleccionado = cliente
                busquedaCliente = ""
            }
            yaDetecto.set(false)
            return
        }

        buscandoProducto = true
        val productos = productosVm.productos.value
        viewModelScope.launch {
            try {
                val enLocal = productos.firstOrNull { it.codigoBarras == codigo }
                buscandoProducto = false
                if (enLocal != null) {
                    if (enLocal.esPorPeso) {
                        productoEscaneadoPeso = enLocal
                        yaDetecto.set(false)
                    } else {
                        agregarALista(ItemAnotado(enLocal.nombre, enLocal.ultimoPrecio, enLocal.id))
                        escaneoExitoso = true
                        delay(400)
                        escaneoExitoso = false
                        yaDetecto.set(false)
                    }
                } else {
                    codigoDesconocido = codigo
                    yaDetecto.set(false)
                }
            } catch (_: Exception) {
                buscandoProducto = false
                yaDetecto.set(false)
            }
        }
    }

    companion object {
        fun factory(movimientosVm: MovimientosViewModel, productosVm: ProductosViewModel, localVm: LocalViewModel, clientesVm: ClientesViewModel) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                EscanerViewModel(movimientosVm, productosVm, localVm, clientesVm) as T
        }
    }
}
