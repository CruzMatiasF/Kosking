package com.kosking.app.datos

interface ICuentaRepository {
    /** Borra el local y todos sus datos, desvincula a los empleados y borra el usuario. */
    suspend fun eliminarDatosDueno(uid: String, localId: String)

    /** Borra el vínculo del empleado con el local y su usuario. */
    suspend fun eliminarDatosEmpleado(uid: String, localId: String)

    /** Borra los datos de un usuario que no llegó a crear ni unirse a un local. */
    suspend fun eliminarDatosUsuario(uid: String)
}
