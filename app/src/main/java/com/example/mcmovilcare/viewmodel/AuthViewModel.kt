package com.example.mcmovilcare.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mcmovilcare.model.Rol
import com.example.mcmovilcare.model.Usuario
import com.example.mcmovilcare.repository.AppRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class AuthUiState(
    val nombre: String = "",
    val correo: String = "",
    val password: String = "",
    val nuevaPassword: String = "",
    val errorNombre: String? = null,
    val errorCorreo: String? = null,
    val errorPassword: String? = null,
    val isLoading: Boolean = false,
    val errorGeneral: String? = null,
    val mensajeExito: String? = null,
    val usuarioAutenticado: Usuario? = null
)

class AuthViewModel(
    private val repository: AppRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun onNombreChanged(valor: String) {
        _uiState.update {
            it.copy(
                nombre = valor,
                errorNombre = if (valor.isBlank()) "El nombre es obligatorio" else null,
                errorGeneral = null
            )
        }
    }

    fun onCorreoChanged(valor: String) {
        _uiState.update {
            val error = when {
                valor.isBlank() -> "El correo es obligatorio"
                !emailRegex.matches(valor.trim()) -> "Formato de correo inválido"
                else -> null
            }
            it.copy(correo = valor, errorCorreo = error, errorGeneral = null)
        }
    }

    fun onPasswordChanged(valor: String) {
        _uiState.update {
            it.copy(
                password = valor,
                errorPassword = if (valor.length < 3) "Mínimo 3 caracteres" else null,
                errorGeneral = null
            )
        }
    }

    fun onNuevaPasswordChanged(valor: String) {
        _uiState.update {
            it.copy(
                nuevaPassword = valor,
                errorPassword = if (valor.length < 4) "Mínimo 4 caracteres" else null,
                errorGeneral = null
            )
        }
    }

    fun limpiarMensajes() {
        _uiState.update {
            it.copy(
                errorGeneral = null,
                mensajeExito = null,
                errorNombre = null,
                errorCorreo = null,
                errorPassword = null
            )
        }
    }

    fun iniciarSesion() {
        val s = _uiState.value
        onCorreoChanged(s.correo)
        onPasswordChanged(s.password)
        val actualizado = _uiState.value
        if (actualizado.errorCorreo != null || actualizado.errorPassword != null) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorGeneral = null) }
            val user = repository.autenticarUsuario(actualizado.correo, actualizado.password)
            if (user != null) {
                _uiState.update { it.copy(isLoading = false, usuarioAutenticado = user) }
            } else {
                _uiState.update {
                    it.copy(isLoading = false, errorGeneral = "Correo o contraseña incorrectos")
                }
            }
        }
    }

    fun registrarCliente() {
        val s = _uiState.value
        onNombreChanged(s.nombre)
        onCorreoChanged(s.correo)
        onPasswordChanged(s.password)
        val actualizado = _uiState.value
        if (actualizado.errorNombre != null || actualizado.errorCorreo != null || actualizado.errorPassword != null) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorGeneral = null) }
            val nuevo = Usuario(
                id = UUID.randomUUID().toString().take(6),
                nombre = actualizado.nombre.trim(),
                correo = actualizado.correo.trim().lowercase(),
                rol = Rol.CLIENTE,
                password = actualizado.password
            )
            val res = repository.registrarUsuario(nuevo)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    usuarioAutenticado = nuevo,
                    mensajeExito = if (res.isSuccess) "Cuenta creada correctamente" else "Cuenta creada en modo local"
                )
            }
        }
    }

    fun recuperarContrasena() {
        val s = _uiState.value
        onCorreoChanged(s.correo)
        onNuevaPasswordChanged(s.nuevaPassword)
        val actualizado = _uiState.value
        if (actualizado.errorCorreo != null || actualizado.errorPassword != null) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorGeneral = null) }
            val res = repository.recuperarContrasena(actualizado.correo, actualizado.nuevaPassword)
            if (res.isSuccess) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        mensajeExito = "Contraseña actualizada. Ya puedes iniciar sesión.",
                        password = "",
                        nuevaPassword = ""
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorGeneral = res.exceptionOrNull()?.message ?: "No se pudo restablecer la contraseña"
                    )
                }
            }
        }
    }
}