package com.example.mcmovilcare.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mcmovilcare.data.remote.ExternalApiService
import com.example.mcmovilcare.data.remote.ExternalRetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IndicadoresUiState(
    val ufValor: Double? = null,
    val dolarValor: Double? = null,
    val cargando: Boolean = false,
    val error: String? = null
)

class IndicadoresViewModel(
    private val externalService: ExternalApiService = ExternalRetrofitClient.service
) : ViewModel() {

    private val _uiState = MutableStateFlow(IndicadoresUiState())
    val uiState: StateFlow<IndicadoresUiState> = _uiState.asStateFlow()

    fun cargarIndicadores() {
        viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            try {
                val res = externalService.obtenerIndicadores()
                _uiState.update {
                    it.copy(
                        ufValor = res.uf?.valor,
                        dolarValor = res.dolar?.valor,
                        cargando = false,
                        error = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        error = "No se pudieron obtener indicadores externos"
                    )
                }
            }
        }
    }
}