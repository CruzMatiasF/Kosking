package com.kosking.app.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "productos_locales")
data class ProductoLocal(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nombre: String,
    val precio: Double,
    val codigoBarras: String = "",
    val detalle: String = "",
    val creadoEn: Long = System.currentTimeMillis()
)
