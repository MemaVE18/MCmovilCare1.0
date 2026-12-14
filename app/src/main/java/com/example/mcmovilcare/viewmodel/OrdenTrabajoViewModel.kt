package com.example.mcmovilcare.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mcmovilcare.ApiService
import com.example.mcmovilcare.RetrofitClient
import com.example.mcmovilcare.model.AccionOrden
import com.example.mcmovilcare.model.AprobarPresupuestoAccion
import com.example.mcmovilcare.model.AuditarGarantiaAccion
import com.example.mcmovilcare.model.RechazarPresupuestoAccion
import com.example.mcmovilcare.model.Rol
import com.example.mcmovilcare.model.Usuario
import com.example.mcmovilcare.repository.AppRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

class OrdenTrabajoViewModel(
    private val repository: AppRepository,
    private val apiService: ApiService = RetrofitClient.apiService
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMensaje = MutableStateFlow<String?>(null)
    val errorMensaje: StateFlow<String?> = _errorMensaje.asStateFlow()

    private val _ultimaSincronizacionCount = MutableStateFlow(0)
    val ultimaSincronizacionCount: StateFlow<Int> = _ultimaSincronizacionCount.asStateFlow()

    fun cargarEquiposDesdeApi() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMensaje.value = null
            try {
                val ordenesApi = apiService.obtenerOrdenes()
                for (o in ordenesApi) {
                    repository.guardarOrden(o)
                }
                _ultimaSincronizacionCount.value = ordenesApi.size
                Log.d("API_REST", "Ordenes sincronizadas desde la API: ${ordenesApi.size}")
            } catch (e: Exception) {
                _errorMensaje.value = e.message ?: "Error de red al sincronizar órdenes"
                Log.e("API_REST", "Error de red: ${e.message}")
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun aprobarOrden(ordenId: String) {
        ejecutarAccionPolimorfica(ordenId, AprobarPresupuestoAccion(), "Aprobado")
    }

    fun rechazarOrden(ordenId: String) {
        ejecutarAccionPolimorfica(ordenId, RechazarPresupuestoAccion(), "Rechazado")
    }

    fun auditarGarantiaOrden(
        ordenId: String,
        nuevaGarantia: String,
        notaAuditoria: String,
        onResultado: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.aplicarAccionOrden(
                ordenId,
                AuditarGarantiaAccion(nuevaGarantia, notaAuditoria)
            )
            onResultado(res.isSuccess)
        }
    }

    fun actualizarOrdenTecnico(
        ordenId: String,
        estado: String,
        diagnostico: String,
        monto: Double?,
        requiereAut: Boolean,
        evidencia: String,
        onCompletado: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.actualizarOrdenTecnico(
                ordenId = ordenId,
                nuevoEstado = estado,
                nuevoDiagnostico = diagnostico,
                nuevoMonto = monto,
                requiereAut = requiereAut,
                nuevaEvidencia = evidencia
            )
            onCompletado()
        }
    }

    fun crearUsuario(
        nombre: String,
        correo: String,
        password: String,
        rol: Rol,
        onCompletado: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val nuevo = Usuario(
                id = UUID.randomUUID().toString().take(5),
                nombre = nombre.trim(),
                correo = correo.trim().lowercase(),
                rol = rol,
                password = password.ifBlank { "1234" }
            )
            repository.registrarUsuario(nuevo)
            onCompletado()
        }
    }

    fun actualizarPerfilActual(
        userId: String,
        nuevoNombre: String,
        nuevaPassword: String,
        onCompletado: (Usuario?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val actual = repository.obtenerUsuario(userId).first()
            if (actual != null) {
                val actualizado = actual.copy(
                    nombre = nuevoNombre.trim(),
                    password = if (nuevaPassword.isNotBlank()) nuevaPassword else actual.password
                )
                repository.actualizarPerfilUsuario(actualizado)
                onCompletado(actualizado)
            } else {
                onCompletado(null)
            }
        }
    }

    private fun ejecutarAccionPolimorfica(
        ordenId: String,
        accion: AccionOrden,
        estadoFallback: String
    ) {
        viewModelScope.launch {
            _errorMensaje.value = null
            repository.aplicarAccionOrden(ordenId, accion)
            repository.cambiarEstadoOrden(ordenId, estadoFallback)
            try {
                val ordenActual = repository.obtenerOrdenes.first().find { it.id == ordenId }
                if (ordenActual != null) {
                    val ordenActualizada = accion.ejecutar(ordenActual)
                    apiService.actualizarOrden(ordenId, ordenActualizada)
                    repository.guardarOrden(ordenActualizada)
                }
            } catch (e: Exception) {
                _errorMensaje.value = e.message ?: "No se pudo sincronizar estado con API"
                Log.e("API_REST", "No se pudo sincronizar estado con API: ${e.message}")
            }
        }
    }
}