package com.kosking.app

import com.kosking.app.datos.SesionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SesionStateTest {

    // ── nombre y localId ──────────────────────────────────────────────────

    @Test fun cargando_nombre_y_localId_son_vacios() {
        val s = SesionState.Cargando
        assertEquals("", s.nombre)
        assertEquals("", s.localId)
    }

    @Test fun sinCuenta_nombre_y_localId_son_vacios() {
        val s = SesionState.SinCuenta
        assertEquals("", s.nombre)
        assertEquals("", s.localId)
    }

    @Test fun sinRol_localId_es_vacio() {
        val s = SesionState.SinRol("Ana")
        assertEquals("Ana", s.nombre)
        assertEquals("", s.localId)
    }

    @Test fun empleado_expone_nombre_localId_y_puedeVerDeuda() {
        val s = SesionState.Empleado("Pedro", "local1", puedeVerDeuda = true)
        assertEquals("Pedro", s.nombre)
        assertEquals("local1", s.localId)
        assertTrue(s.puedeVerDeuda)
    }

    @Test fun dueno_expone_nombre_y_localId() {
        val s = SesionState.Dueno("María", "local2")
        assertEquals("María", s.nombre)
        assertEquals("local2", s.localId)
    }

    // ── estaLogueado ──────────────────────────────────────────────────────

    @Test fun cargando_no_esta_logueado() = assertFalse(SesionState.Cargando.estaLogueado)
    @Test fun sinCuenta_no_esta_logueado() = assertFalse(SesionState.SinCuenta.estaLogueado)
    @Test fun sinRol_esta_logueado() = assertTrue(SesionState.SinRol("x").estaLogueado)
    @Test fun empleado_esta_logueado() = assertTrue(SesionState.Empleado("x", "l", false).estaLogueado)
    @Test fun dueno_esta_logueado() = assertTrue(SesionState.Dueno("x", "l").estaLogueado)

    // ── esDueno ───────────────────────────────────────────────────────────

    @Test fun solo_dueno_es_dueno() {
        assertFalse(SesionState.Cargando.esDueno)
        assertFalse(SesionState.SinCuenta.esDueno)
        assertFalse(SesionState.SinRol("x").esDueno)
        assertFalse(SesionState.Empleado("x", "l", false).esDueno)
        assertTrue(SesionState.Dueno("x", "l").esDueno)
    }

    // ── esEmpleado ────────────────────────────────────────────────────────

    @Test fun solo_empleado_es_empleado() {
        assertFalse(SesionState.Cargando.esEmpleado)
        assertFalse(SesionState.SinCuenta.esEmpleado)
        assertFalse(SesionState.SinRol("x").esEmpleado)
        assertTrue(SesionState.Empleado("x", "l", false).esEmpleado)
        assertFalse(SesionState.Dueno("x", "l").esEmpleado)
    }

    // ── tienePanel ────────────────────────────────────────────────────────

    @Test fun tienePanel_es_true_solo_para_dueno_y_empleado() {
        assertFalse(SesionState.Cargando.tienePanel)
        assertFalse(SesionState.SinCuenta.tienePanel)
        assertFalse(SesionState.SinRol("x").tienePanel)
        assertTrue(SesionState.Empleado("x", "l", false).tienePanel)
        assertTrue(SesionState.Dueno("x", "l").tienePanel)
    }
}
