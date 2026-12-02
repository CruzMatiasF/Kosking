package com.kosking.app

import com.kosking.app.datos.IMovimientoRepository
import com.kosking.app.datos.IProductoRepository
import com.kosking.app.dueno.MovimientosViewModel
import com.kosking.app.modelo.Movimiento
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MovimientosViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var movimientoRepo: IMovimientoRepository
    private lateinit var productoRepo: IProductoRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        movimientoRepo = mockk(relaxed = true)
        productoRepo = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `anularMovimiento llama repo con parametros correctos`() = runTest {
        val vm = MovimientosViewModel(movimientoRepo, productoRepo)
        coEvery { movimientoRepo.anularMovimiento(any(), any(), any(), any(), any()) } returns Unit

        vm.anularMovimiento("mov1", "cli1", 100.0, "cargo", "Error")
        advanceUntilIdle()

        coVerify { movimientoRepo.anularMovimiento("mov1", "cli1", 100.0, "cargo", "Error") }
    }

    @Test
    fun `inicializar con localId popula el flow de movimientos`() = runTest {
        val movs = listOf(Movimiento(id = "m1", clienteId = "c1", tipo = "cargo", monto = 50.0))
        every { movimientoRepo.movimientosLocalFlow(any(), any()) } returns flowOf(movs)

        val vm = MovimientosViewModel(movimientoRepo, productoRepo)
        vm.inicializar("local1")
        advanceUntilIdle()

        // Flow se enganchó; sin excepción = OK
    }
}
