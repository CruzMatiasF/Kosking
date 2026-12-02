package com.kosking.app

import app.cash.turbine.test
import com.kosking.app.datos.IClienteRepository
import com.kosking.app.datos.IEmpleadoRepository
import com.kosking.app.datos.ILocalRepository
import com.kosking.app.datos.IMovimientoRepository
import com.kosking.app.datos.IProductoRepository
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.dueno.DuenoViewModel
import com.kosking.app.modelo.Cliente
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DuenoViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var clienteRepo: IClienteRepository
    private lateinit var empleadoRepo: IEmpleadoRepository
    private lateinit var localRepo: ILocalRepository
    private lateinit var movimientoRepo: IMovimientoRepository
    private lateinit var productoRepo: IProductoRepository
    private lateinit var usuarioRepo: IUsuarioRepository
    private lateinit var vm: DuenoViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        mockkStatic(FirebaseAuth::class)
        every { FirebaseAuth.getInstance() } returns mockk(relaxed = true)
        clienteRepo = mockk(relaxed = true)
        empleadoRepo = mockk(relaxed = true)
        localRepo = mockk(relaxed = true)
        movimientoRepo = mockk(relaxed = true)
        productoRepo = mockk(relaxed = true)
        usuarioRepo = mockk(relaxed = true)
        vm = DuenoViewModel(clienteRepo, empleadoRepo, localRepo, movimientoRepo, usuarioRepo, productoRepo)
    }

    @After
    fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    @Test
    fun `inicializarDesdeEmpleado setea localId`() = runTest {
        val localId = "local456"
        every { clienteRepo.clientesFlow(localId) } returns flowOf(emptyList())
        every { empleadoRepo.empleadosFlow(localId) } returns flowOf(emptyList())

        vm.localId.test {
            skipItems(1) // ""
            vm.inicializarDesdeEmpleado(localId)
            advanceUntilIdle()
            assertEquals(localId, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `clientes expone lista del repo cuando se setea localId`() = runTest {
        val localId = "local456"
        val clientesList = listOf(Cliente(id = "c1", nombre = "Juan", localId = localId))

        every { clienteRepo.clientesFlow(localId) } returns flowOf(clientesList)
        every { empleadoRepo.empleadosFlow(localId) } returns flowOf(emptyList())

        vm.clientes.test {
            skipItems(1) // lista vacía inicial
            vm.inicializarDesdeEmpleado(localId)
            advanceUntilIdle()
            assertEquals(clientesList, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `agregarCliente llama repo con cliente nuevo`() = runTest {
        coEvery { clienteRepo.agregarCliente(any()) } returns "clienteNuevo"

        vm.agregarCliente("Juan", "1111", "", 0.0, 0.0) {}
        advanceUntilIdle()

        coVerify { clienteRepo.agregarCliente(any()) }
    }

    @Test
    fun `agregarCliente pasa limiteCredito al repo`() = runTest {
        val clienteCapturado = mutableListOf<com.kosking.app.modelo.Cliente>()
        coEvery { clienteRepo.agregarCliente(capture(clienteCapturado)) } returns "c1"

        vm.agregarCliente("María", "2222", "Av. Siempre Viva", limiteCredito = 500.0) {}
        advanceUntilIdle()

        assertEquals(500.0, clienteCapturado.first().limiteCredito, 0.001)
    }
}
