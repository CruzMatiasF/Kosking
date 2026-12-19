package com.kosking.app.modelo

import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp

@Immutable
data class CategoriaLocal(
    val nombre: String = ""
)

@Immutable
data class Local(
    val id: String = "",
    val nombre: String = "",
    val duenoUid: String = "",
    val telefono: String = "",
    val direccion: String = "",
    val categorias: List<CategoriaLocal> = emptyList(),
    val planPago: Boolean = false,
    val purchaseToken: String = "",
    val trialVence: Timestamp? = null,
)

val Local?.tienePlan: Boolean get() = this?.planPago == true

val Local?.enTrial: Boolean
    get() {
        val vence = this?.trialVence ?: return false
        return vence.toDate().time > System.currentTimeMillis()
    }

val Local?.diasRestantesTrial: Int
    get() {
        val vence = this?.trialVence ?: return 0
        val diff = vence.toDate().time - System.currentTimeMillis()
        return (diff / (1000 * 60 * 60 * 24)).toInt().coerceAtLeast(0)
    }

val Local?.trialYaUsado: Boolean get() = this?.trialVence != null

// Features premium: clientes ilimitados, equipo.
val Local?.puedeUsarFeaturesPremium: Boolean get() = this.tienePlan || this.enTrial

/** Clientes activos (con fiado) que permite el plan gratis. */
const val LIMITE_CLIENTES_GRATIS = 5

