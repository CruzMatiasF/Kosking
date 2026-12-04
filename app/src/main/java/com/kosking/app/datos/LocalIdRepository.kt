package com.kosking.app.datos

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalIdRepository @Inject constructor() {
    private val _localId = MutableStateFlow("")
    val localId: StateFlow<String> = _localId

    fun set(id: String) { if (id.isNotBlank()) _localId.value = id }
    fun clear() { _localId.value = "" }
}
