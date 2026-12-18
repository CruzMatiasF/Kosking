package com.kosking.app

import app.cash.turbine.test
import com.kosking.app.datos.IClienteRepository
import com.kosking.app.datos.IMovimientoRepository
import com.kosking.app.datos.LocalIdRepository
import com.kosking.app.dueno.ClientesViewModel
import com.kosking.app.modelo.Cliente
import com.google.firebase.auth.FirebaseAuth
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.just
import io.mockk.Runs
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
class ClientesViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var clienteRepo: IClienteRepository
    private lateinit var movimientoRepo: IMovimientoRepository
    private lateinit var localIdRepo: LocalIdRepository
    private lateinit var vm: ClientesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        mockkStatic(FirebaseAuth::class)
        every { FirebaseAuth.getInstance() } returns mockk(relaxed = true)
        // Firebase Analytics y Crashlytics no existen en tests de JVM
        mockkObject(com.kosking.app.util.KoskingAnalytics, com.kosking.app.util.CrashLogger)
        every { com.kosking.app.util.KoskingAnalytics.clienteAgregado() } just Runs
        every { com.kosking.app.util.KoskingAnalytics.clientesElegidos() } just Runs
        every { com.kosking.app.util.CrashLogger.log(any(), any()) } just Runs
        clienteRepo = mockk(relaxed = true)
        movimientoRepo = mockk(relaxed = true)
        localIdRepo = LocalIdRepository()
        vm = ClientesViewModel(clienteRepo, movimientoRepo, localIdRepo)
    }

    @After
    fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    @Test
    fun `clientes expone lista del repo cuando se setea localId`() = runTest {
        val localId = "local456"
        val clientesList = listOf(Cliente(id = "c1", nombre = "Juan", localId = localId))
        every { clienteRepo.clientesFlow(localId) } returns flowOf(clientesList)

        vm.clientes.test {
            skipItems(1) // lista vacía inicial
            localIdRepo.set(localId)
            advanceUntilIdle()
            assertEquals(clientesList, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `agregarCliente llama repo con cliente nuevo`() = runTest {
        localIdRepo.set("local1")
        coEvery { clienteRepo.agregarCliente(any()) } returns "clienteNuevo"

        vm.agregarCliente("Juan", "1111", "", 0.0, 0.0) {}
        advanceUntilIdle()

        coVerify { clienteRepo.agregarCliente(any()) }
    }

    @Test
    fun `agregarCliente pasa limiteCredito al repo`() = runTest {
        localIdRepo.set("local1")
        val clienteCapturado = mutableListOf<Cliente>()
        coEvery { clienteRepo.agregarCliente(capture(clienteCapturado)) } returns "c1"

        vm.agregarCliente("María", "2222", "Av. Siempre Viva", limiteCredito = 500.0) {}
        advanceUntilIdle()

        assertEquals(500.0, clienteCapturado.first().limiteCredito, 0.001)
    }

    @Test
    fun `totalDeuda suma deudas de todos los clientes`() = runTest {
        val localId = "local1"
        val clientes = listOf(
            Cliente(id = "c1", localId = localId, deudaTotal = 100.0),
            Cliente(id = "c2", localId = localId, deudaTotal = 250.0),
        )
        every { clienteRepo.clientesFlow(localId) } returns flowOf(clientes)
        localIdRepo.set(localId)

        vm.totalDeuda.test {
            skipItems(1) // 0.0 inicial
            advanceUntilIdle()
            assertEquals(350.0, awaitItem(), 0.001)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `elegirClientesActivos pausa a los que no se eligieron`() = runTest {
        localIdRepo.set("local1")
        val lista = (1..7).map { Cliente(id = "c$it", nombre = "Cliente $it", localId = "local1") }
        every { clienteRepo.clientesFlow("local1") } returns flowOf(lista)
        val activas = vm.clientes.test {
            skipItems(1)
            advanceUntilIdle()
            awaitItem()
            val elegidos = setOf("c1", "c2", "c3", "c4", "c5")
            vm.elegirClientesActivos(elegidos)
            advanceUntilIdle()
            cancelAndIgnoreRemainingEvents()
            elegidos
        }

        coVerify { clienteRepo.establecerPausados(listOf("c6", "c7"), true) }
    }

    @Test
    fun `elegirClientesActivos rechaza mas de cinco`() = runTest {
        vm.elegirClientesActivos(setOf("c1", "c2", "c3", "c4", "c5", "c6"))
        advanceUntilIdle()

        coVerify(exactly = 0) { clienteRepo.establecerPausados(any(), any()) }
    }
}
