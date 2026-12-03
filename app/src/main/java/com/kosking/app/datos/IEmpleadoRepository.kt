package com.kosking.app.datos

import com.kosking.app.modelo.Empleado
import kotlinx.coroutines.flow.Flow

interface IEmpleadoRepository {
    fun empleadoFlowPorUid(uid: String, localId: String): Flow<Empleado?>
    fun empleadosFlow(localId: String): Flow<List<Empleado>>
    suspend fun eliminarEmpleado(empleadoId: String)
    suspend fun actualizarCampoEmpleado(empleadoId: String, campo: String, valor: Any)
    suspend fun verificarCodigoEmpleado(codigo: String): Triple<String, String, String>?
    suspend fun vincularEmpleado(uid: String, localId: String, codigoDocId: String, nombre: String, nombreLocal: String)
    suspend fun guardarCodigoEmpleado(localId: String, nombreLocal: String, codigo: String)
    suspend fun actualizarNombreEmpleadoPorUid(uid: String, localId: String, nombre: String)
    suspend fun desvincularEmpleado(empleado: com.kosking.app.modelo.Empleado)
    suspend fun eliminarEmpleadoPorUid(uid: String, localId: String)
}
