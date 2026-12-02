package com.kosking.app

import com.kosking.app.datos.IClienteRepository
import com.kosking.app.datos.IEmpleadoRepository
import com.kosking.app.datos.ILocalRepository
import com.kosking.app.datos.IMovimientoRepository
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.dueno.DuenoViewModel
import com.kosking.app.modelo.Local
import com.kosking.app.modelo.Usuario
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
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
    private lateinit var usuarioRepo: IUsuarioRepository
    private lateinit var vm: DuenoViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        clienteRepo = mockk(relaxed = true)
        empleadoRepo = mockk(relaxed = true)
        localRepo = mockk(relaxed = true)
        movimientoRepo = mockk(relaxed = true)
        usuarioRepo = mockk(relaxed = true)
        vm = DuenoViewModel(clienteRepo, empleadoRepo, localRepo, movimientoRepo, usuarioRepo)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `cargarDatosSiNecesario obtiene usuario y local`() = runTest {
        val uid = "uid123"
        val localId = "local456"
        val usuario = Usuario(uid = uid, nombre = "Matías", localId = localId)
        val local = Local(id = localId, nombre = "Kiosco Test", propietarioUid = uid)

        coEvery { usuarioRepo.obtenerUsuario(uid) } returns usuario
        coEvery { localRepo.obtenerLocal(localId) } returns local
        every { clienteRepo.clientesFlow(localId) } returns flowOf(emptyList())
        every { empleadoRepo.empleadosFlow(localId) } returns flowOf(emptyList())

        vm.cargarDatosSiNecesario(uid)
        advanceUntilIdle()

        coVerify { usuarioRepo.obtenerUsuario(uid) }
        coVerify { localRepo.obtenerLocal(localId) }
        assertEquals(localId, vm.localId.value)
    }

    @Test
    fun `agregarCliente llama repo con cliente nuevo`() = runTest {
        val localId = "local456"
        coEvery { clienteRepo.agregarCliente(any()) } returns "clienteNuevo"

        vm.agregarCliente("Juan", "1111", "", 0.0, 0.0) {}
        advanceUntilIdle()

        coVerify { clienteRepo.agregarCliente(any()) }
    }
}
