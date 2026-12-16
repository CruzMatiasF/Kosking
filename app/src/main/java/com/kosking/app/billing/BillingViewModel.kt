package com.kosking.app.billing

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BillingViewModel @Inject constructor(
    private val billingManager: BillingManager,
) : ViewModel() {

    val estado: StateFlow<BillingResult2> = billingManager.estado

    fun setOnPurchaseConfirmed(callback: suspend (purchaseToken: String) -> Unit) {
        billingManager.setOnPurchaseConfirmed(callback)
    }

    fun iniciarCompra(activity: Activity) {
        viewModelScope.launch {
            billingManager.iniciarCompra(activity)
        }
    }

    fun resetEstado() {
        billingManager.resetEstado()
    }
}
