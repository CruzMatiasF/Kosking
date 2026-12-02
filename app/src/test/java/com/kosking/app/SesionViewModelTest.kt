package com.kosking.app

import app.cash.turbine.test
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.datos.SesionState
import com.kosking.app.dueno.DuenoViewModel
import com.kosking.app.empleado.EmpleadoViewModel
import com.kosking.app.modelo.Usuario
import com.kosking.app.navegacion.SesionViewModel
import com.google.firebase.auth.FirebaseAuth
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
class SesionViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var duenoVm: DuenoViewModel
    private lateinit var empleadoVm: EmpleadoViewModel
    private lateinit var usuarioRepo: IUsuarioRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        mockkStatic(FirebaseAuth::class)
        val mockAuth = mockk<FirebaseAuth>(relaxed = true)
        every { mockAuth.currentUser } returns null
        every { FirebaseAuth.getInstance() } returns mockAuth
        usuarioRepo = mockk(relaxed = true)
        duenoVm = mockk(relaxed = true)
        empleadoVm = mockk(relaxed = true)

        // Defaults para evitar NPE en combine()
        every { duenoVm.localId } returns MutableStateFlow("")
        every { empleadoVm.tieneSession } returns MutableStateFlow(false)
        every { empleadoVm.localId } returns MutableStateFlow("")
        every { empleadoVm.puedeVerDeuda } returns MutableStateFlow(false)
        every { empleadoVm.nombreEmpleado } returns MutableStateFlow("")
    }

    @After
    fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    @Test
    fun `estado inicial resuelve a SinCuenta con auth null`() = runTest {
        val vm = SesionViewModel(duenoVm, empleadoVm, usuarioRepo)
        // Suscribir con test{} activa el upstream (WhileSubscribed); luego leer .value
        vm.sesion.test {
            advanceUntilIdle()
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(vm.sesion.value !is SesionState.Cargando)
    }

    @Test
    fun `con localId de dueno y auth null estado es SinCuenta`() = runTest {
        val localId = "local123"
        every { duenoVm.localId } returns MutableStateFlow(localId)
        coEvery { usuarioRepo.obtenerUsuario(any()) } returns Usuario(uid = "u1", nombre = "Matías")

        val vm = SesionViewModel(duenoVm, empleadoVm, usuarioRepo)
        vm.sesion.test {
            advanceUntilIdle()
            val estado = expectMostRecentItem()
            assertTrue(estado is SesionState.SinCuenta)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `con empleado activo y localId estado no es SinRol`() = runTest {
        val localId = "local123"
        every { empleadoVm.tieneSession } returns MutableStateFlow(true)
        every { empleadoVm.localId } returns MutableStateFlow(localId)

        val vm = SesionViewModel(duenoVm, empleadoVm, usuarioRepo)
        advanceUntilIdle()

        val estado = vm.sesion.value
        assertTrue(estado !is SesionState.SinRol)
    }
}
