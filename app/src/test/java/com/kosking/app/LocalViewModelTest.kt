package com.kosking.app

import app.cash.turbine.test
import com.kosking.app.datos.ILocalRepository
import com.kosking.app.datos.IProductoRepository
import com.kosking.app.datos.IUsuarioRepository
import com.kosking.app.datos.LocalIdRepository
import com.kosking.app.dueno.LocalViewModel
import com.google.firebase.auth.FirebaseAuth
import androidx.work.WorkManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class LocalViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private lateinit var localRepo: ILocalRepository
    private lateinit var productoRepo: IProductoRepository
    private lateinit var usuarioRepo: IUsuarioRepository
    private lateinit var localIdRepo: LocalIdRepository
    private lateinit var vm: LocalViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        mockkStatic(FirebaseAuth::class)
        every { FirebaseAuth.getInstance() } returns mockk(relaxed = true)
        mockkStatic(WorkManager::class)
        every { WorkManager.getInstance(any()) } returns mockk(relaxed = true)
        localRepo = mockk(relaxed = true)
        productoRepo = mockk(relaxed = true)
        usuarioRepo = mockk(relaxed = true)
        localIdRepo = LocalIdRepository()
        val ctx = mockk<android.content.Context>(relaxed = true)
        vm = LocalViewModel(ctx, localRepo, usuarioRepo, productoRepo, localIdRepo)
    }

    @After
    fun tearDown() {
        unmockkAll()
        Dispatchers.resetMain()
    }

    @Test
    fun `inicializarDesdeEmpleado setea localId`() = runTest {
        val localId = "local456"

        vm.localId.test {
            skipItems(1) // ""
            vm.inicializarDesdeEmpleado(localId)
            advanceUntilIdle()
            assertEquals(localId, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `cerrarSesion limpia localId`() = runTest {
        vm.inicializarDesdeEmpleado("local456")

        vm.localId.test {
            skipItems(1) // "local456"
            vm.cerrarSesion()
            advanceUntilIdle()
            assertEquals("", awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
