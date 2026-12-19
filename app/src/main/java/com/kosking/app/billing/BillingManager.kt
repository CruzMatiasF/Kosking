package com.kosking.app.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.*
import com.kosking.app.util.CrashLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

const val PRODUCT_ID_PLAN = "kosking_plan_mensual"

sealed class BillingResult2 {
    object Idle : BillingResult2()
    object Cargando : BillingResult2()
    object CompraExitosa : BillingResult2()
    data class Error(val mensaje: String) : BillingResult2()
}

@Singleton
class BillingManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _estado = MutableStateFlow<BillingResult2>(BillingResult2.Idle)
    val estado: StateFlow<BillingResult2> = _estado

    private var onPurchaseConfirmed: (suspend (purchaseToken: String) -> Unit)? = null

    private val purchasesUpdatedListener = PurchasesUpdatedListener { result, purchases ->
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { purchase ->
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        scope.launch { handlePurchase(purchase) }
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> _estado.value = BillingResult2.Idle
            else -> {
                CrashLogger.log(Exception("Billing error: ${result.debugMessage}"), "BillingManager")
                _estado.value = BillingResult2.Error("No se pudo completar la compra. Intentá de nuevo.")
            }
        }
    }

    private val billingClient = BillingClient.newBuilder(context)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    fun setOnPurchaseConfirmed(callback: suspend (purchaseToken: String) -> Unit) {
        onPurchaseConfirmed = callback
    }

    private suspend fun conectar(): Boolean {
        if (billingClient.isReady) return true
        return suspendCancellableCoroutine { cont ->
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: com.android.billingclient.api.BillingResult) {
                    cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
                }
                override fun onBillingServiceDisconnected() {
                    if (cont.isActive) cont.resume(false)
                }
            })
        }
    }

    suspend fun iniciarCompra(activity: Activity) {
        _estado.value = BillingResult2.Cargando
        if (!conectar()) {
            _estado.value = BillingResult2.Error("No se pudo conectar con Google Play. Revisá tu internet.")
            return
        }

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_ID_PLAN)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            ).build()

        val (billingResult, productDetailsList) = billingClient.queryProductDetails(params)

        if (billingResult.responseCode != BillingClient.BillingResponseCode.OK || productDetailsList.isNullOrEmpty()) {
            _estado.value = BillingResult2.Error("El plan no está disponible en este momento.")
            return
        }

        val productDetails = productDetailsList[0]
        val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: run {
            _estado.value = BillingResult2.Error("No se encontró la oferta de suscripción.")
            return
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(productDetails)
                        .setOfferToken(offerToken)
                        .build()
                )
            ).build()

        val flowResult = billingClient.launchBillingFlow(activity, flowParams)
        if (flowResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _estado.value = BillingResult2.Error("No se pudo abrir la pantalla de pago.")
        }
    }

    /** true/false si Google Play respondió; null si no se pudo consultar (sin conexión, etc.). */
    suspend fun suscripcionActiva(): Boolean? {
        if (!conectar()) return null
        val result = billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        )
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) return null
        return result.purchasesList.any {
            it.purchaseState == Purchase.PurchaseState.PURCHASED && PRODUCT_ID_PLAN in it.products
        }
    }

    private suspend fun handlePurchase(purchase: Purchase) {
        if (!purchase.isAcknowledged) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            val ackResult = billingClient.acknowledgePurchase(ackParams)
            if (ackResult.responseCode != BillingClient.BillingResponseCode.OK) {
                _estado.value = BillingResult2.Error("Error al confirmar la compra. Contactá soporte.")
                return
            }
        }
        try {
            // TODO (Blaze): reemplazar esta llamada por una Cloud Function que valide
            // el token contra la Google Play Developer API antes de activar el plan.
            // Ver functions/index.js → exports.validarCompra
            // Ejemplo con Firebase Functions SDK:
            //   val fn = Firebase.functions.getHttpsCallable("validarCompra")
            //   fn.call(mapOf("purchaseToken" to purchase.purchaseToken,
            //                 "productId"     to purchase.products.first(),
            //                 "localId"       to <localId>))
            // Mientras tanto, el cliente escribe directamente en Firestore (menos seguro).
            onPurchaseConfirmed?.invoke(purchase.purchaseToken)
            _estado.value = BillingResult2.CompraExitosa
        } catch (e: Exception) {
            CrashLogger.log(e, "handlePurchase - activarPlan")
            _estado.value = BillingResult2.Error("La compra se procesó pero no pudimos activar el plan. Contactá soporte con el token: ${purchase.purchaseToken.take(20)}…")
        }
    }

    fun resetEstado() {
        _estado.value = BillingResult2.Idle
    }
}
