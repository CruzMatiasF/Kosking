package com.kosking.app

import app.cash.turbine.test
import com.kosking.app.datos.IClienteRepository
import com.kosking.app.datos.IMovimientoRepository
import com.kosking.app.datos.IProductoRepository
import com.kosking.app.datos.LocalIdRepository
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.modelo.Movimiento
import com.kosking.app.modelo.TipoMovimiento
import com.google.firebase.auth.FirebaseAuth
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MovimientosViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var movimientoRepo: IMovimientoRepository
    private lateinit var productoRepo: IProductoRepository
    private lateinit var clienteRepo: IClienteRepository
    private lateinit var localIdRepo: LocalIdRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        mockkStatic(FirebaseAuth::class)
        every { FirebaseAuth.getInstance() } returns mockk(relaxed = true)
        movimientoRepo = mockk(relaxed = true)
        productoRepo = mockk(relaxed = true)
        clienteRepo = mockk(relaxed = true)
        localIdRepo = LocalIdRepository()
    }

    @After
    fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    @Test
    fun `movimientosLocal emite lista cuando se setea localId`() = runTest {
        val localId = "local1"
        val movs = listOf(Movimiento(id = "m1", clienteId = "c1", tipo = "cargo", monto = 50.0))
        every { movimientoRepo.movimientosLocalFlow(localId) } returns flowOf(movs)

        val vm = MovimientosViewModel(movimientoRepo, productoRepo, localIdRepo, clienteRepo)

        vm.movimientosLocal.test {
            skipItems(1) // lista vacía inicial
            localIdRepo.set(localId)
            advanceUntilIdle()
            assertEquals(movs, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `anularMovimiento llama repo con parametros correctos`() = runTest {
        val vm = MovimientosViewModel(movimientoRepo, productoRepo, localIdRepo, clienteRepo)
        coEvery { movimientoRepo.anularMovimiento(any(), any(), any(), any(), any()) } returns Unit

        vm.anularMovimiento("mov1", "cli1", 100.0, TipoMovimiento.CARGO, "Error")
        advanceUntilIdle()

        coVerify { movimientoRepo.anularMovimiento("mov1", "cli1", 100.0, TipoMovimiento.CARGO, "Error") }
    }

    @Test
    fun `movimientosDetalle emite movimientos del cliente seleccionado`() = runTest {
        val clienteId = "c1"
        val movs = listOf(
            Movimiento(id = "m1", clienteId = clienteId, tipo = "cargo", monto = 100.0),
            Movimiento(id = "m2", clienteId = clienteId, tipo = "pago", monto = 50.0),
        )
        every { movimientoRepo.movimientosClienteFlow(any(), clienteId) } returns flowOf(movs)

        val vm = MovimientosViewModel(movimientoRepo, productoRepo, localIdRepo, clienteRepo)

        vm.movimientosDetalle.test {
            skipItems(1) // lista vacía inicial
            vm.seleccionarCliente(clienteId)
            advanceUntilIdle()
            val recibidos = awaitItem()
            assertEquals(2, recibidos.size)
            assertEquals("m1", recibidos[0].id)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `agregarMovimientos no anota fiado a un cliente en pausa`() = runTest {
        localIdRepo.set("local1")
        coEvery { clienteRepo.estaPausado("c1") } returns true
        val vm = MovimientosViewModel(movimientoRepo, productoRepo, localIdRepo, clienteRepo)
        var huboError = false

        vm.agregarMovimientos("c1", listOf(Triple("alfajor", 100.0, 1)), TipoMovimiento.CARGO.valor,
            emptyList(), onExito = {}, onError = { huboError = true })
        advanceUntilIdle()

        assertTrue(huboError)
        coVerify(exactly = 0) { movimientoRepo.agregarMovimientos(any()) }
    }

    @Test
    fun `agregarMovimientos permite cobrar a un cliente en pausa`() = runTest {
        localIdRepo.set("local1")
        coEvery { clienteRepo.estaPausado("c1") } returns true
        val vm = MovimientosViewModel(movimientoRepo, productoRepo, localIdRepo, clienteRepo)

        vm.agregarMovimientos("c1", listOf(Triple("Pago", 100.0, 1)), TipoMovimiento.PAGO.valor,
            emptyList(), onExito = {})
        advanceUntilIdle()

        coVerify(exactly = 1) { movimientoRepo.agregarMovimientos(any()) }
    }
}
