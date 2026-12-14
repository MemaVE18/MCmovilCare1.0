package com.example.mcmovilcare

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.mcmovilcare.data.local.AppDatabase
import com.example.mcmovilcare.model.Rol
import com.example.mcmovilcare.model.Usuario
import com.example.mcmovilcare.repository.AppRepository
import com.example.mcmovilcare.ui.theme.MCMovilCareTheme
import com.example.mcmovilcare.viewmodel.AuthViewModel
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private enum class AuthModo { LOGIN, REGISTRO, RECUPERAR }

class MainActivity : ComponentActivity() {

    private lateinit var db: AppDatabase
    private lateinit var repository: AppRepository
    private lateinit var authViewModel: AuthViewModel

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (!isGranted) {
                Toast.makeText(this, "Las notificaciones están deshabilitadas", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedPreferences = getSharedPreferences("MisPreferenciasApp", Context.MODE_PRIVATE)
        if (sharedPreferences.getBoolean("isLoggedIn", false)) {
            val rolGuardado = sharedPreferences.getString("rol", "CLIENTE") ?: "CLIENTE"
            ejecutarRedireccion(rolGuardado)
            return
        }

        enableEdgeToEdge()
        verificarYPedirPermisoNotificaciones()

        db = AppDatabase.getInstance(applicationContext)
        repository = AppRepository(db.usuarioDao(), db.equipoDao(), db.ordenTrabajoDao())

        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AuthViewModel(repository) as T

            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T = AuthViewModel(repository) as T
        }
        authViewModel = ViewModelProvider(this, factory)[AuthViewModel::class.java]

        mostrarPantallaAuth()
    }

    private fun mostrarPantallaAuth() {
        setContent {
            MCMovilCareTheme {
                val isDark = isSystemInDarkTheme()
                val uiState by authViewModel.uiState.collectAsState()

                LaunchedEffect(uiState.usuarioAutenticado) {
                    uiState.usuarioAutenticado?.let { usuario ->
                        guardarSesionYRedirigir(usuario)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (isDark) {
                        Image(
                            painter = painterResource(id = R.drawable.bg_dandadan),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.62f))
                        )
                    }
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = if (isDark) Color.Transparent else MaterialTheme.colorScheme.background
                    ) {
                        AuthScreenContent(
                            uiState = uiState,
                            onNombreChanged = authViewModel::onNombreChanged,
                            onCorreoChanged = authViewModel::onCorreoChanged,
                            onPasswordChanged = authViewModel::onPasswordChanged,
                            onNuevaPasswordChanged = authViewModel::onNuevaPasswordChanged,
                            onCambiarModo = { authViewModel.limpiarMensajes() },
                            onLoginClick = authViewModel::iniciarSesion,
                            onRegistroClick = authViewModel::registrarCliente,
                            onRecuperarClick = authViewModel::recuperarContrasena,
                            onGoogleLoginClick = { iniciarLoginConGoogle() }
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun AuthScreenContent(
        uiState: com.example.mcmovilcare.viewmodel.AuthUiState,
        onNombreChanged: (String) -> Unit,
        onCorreoChanged: (String) -> Unit,
        onPasswordChanged: (String) -> Unit,
        onNuevaPasswordChanged: (String) -> Unit,
        onCambiarModo: () -> Unit,
        onLoginClick: () -> Unit,
        onRegistroClick: () -> Unit,
        onRecuperarClick: () -> Unit,
        onGoogleLoginClick: () -> Unit
    ) {
        var modo by remember { mutableStateOf(AuthModo.LOGIN) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "MCMovilCare",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            AnimatedContent(targetState = modo, label = "TituloModoAuth") { target ->
                Text(
                    text = when (target) {
                        AuthModo.LOGIN -> "Inicia sesión en tu cuenta"
                        AuthModo.REGISTRO -> "Crear cuenta de Cliente"
                        AuthModo.RECUPERAR -> "Restablecer contraseña"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            AnimatedVisibility(visible = modo == AuthModo.REGISTRO) {
                Column {
                    OutlinedTextField(
                        value = uiState.nombre,
                        onValueChange = onNombreChanged,
                        label = { Text("Nombre completo") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.errorNombre != null) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        },
                        isError = uiState.errorNombre != null,
                        supportingText = uiState.errorNombre?.let { { Text(it) } },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            OutlinedTextField(
                value = uiState.correo,
                onValueChange = onCorreoChanged,
                label = { Text("Correo Electrónico") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                trailingIcon = {
                    if (uiState.errorCorreo != null) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    }
                },
                isError = uiState.errorCorreo != null,
                supportingText = uiState.errorCorreo?.let { { Text(it) } },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (modo == AuthModo.RECUPERAR) {
                OutlinedTextField(
                    value = uiState.nuevaPassword,
                    onValueChange = onNuevaPasswordChanged,
                    label = { Text("Nueva contraseña") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.errorPassword != null) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        }
                    },
                    isError = uiState.errorPassword != null,
                    supportingText = uiState.errorPassword?.let { { Text(it) } },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = uiState.password,
                    onValueChange = onPasswordChanged,
                    label = { Text("Contraseña") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.errorPassword != null) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        }
                    },
                    isError = uiState.errorPassword != null,
                    supportingText = uiState.errorPassword?.let { { Text(it) } },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            AnimatedVisibility(visible = uiState.errorGeneral != null) {
                Text(
                    text = uiState.errorGeneral.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            AnimatedVisibility(visible = uiState.mensajeExito != null) {
                Text(
                    text = uiState.mensajeExito.orEmpty(),
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (uiState.isLoading) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            } else {
                Button(
                    onClick = {
                        when (modo) {
                            AuthModo.LOGIN -> onLoginClick()
                            AuthModo.REGISTRO -> onRegistroClick()
                            AuthModo.RECUPERAR -> onRecuperarClick()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(
                        when (modo) {
                            AuthModo.LOGIN -> "Ingresar"
                            AuthModo.REGISTRO -> "Registrarme"
                            AuthModo.RECUPERAR -> "Actualizar contraseña"
                        }
                    )
                }

                if (modo == AuthModo.LOGIN) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onGoogleLoginClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Continuar con Google")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = {
                        onCambiarModo()
                        modo = if (modo == AuthModo.REGISTRO) AuthModo.LOGIN else AuthModo.REGISTRO
                    }) {
                        Text(if (modo == AuthModo.REGISTRO) "Ya tengo cuenta" else "Crear cuenta")
                    }

                    TextButton(onClick = {
                        onCambiarModo()
                        modo = if (modo == AuthModo.RECUPERAR) AuthModo.LOGIN else AuthModo.RECUPERAR
                    }) {
                        Text(if (modo == AuthModo.RECUPERAR) "Volver al login" else "¿Olvidaste tu clave?")
                    }
                }
            }
        }
    }

    private fun iniciarLoginConGoogle() {
        val webClientId = "369502010508-34n1qiagmda3k3naee4fcfg3733butbr.apps.googleusercontent.com"
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialManager = CredentialManager.create(this)
        lifecycleScope.launch {
            try {
                val result = credentialManager.getCredential(request = request, context = this@MainActivity)
                val credential = result.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                    val emailGoogle = googleCred.id.trim().lowercase()
                    val nombreGoogle = googleCred.displayName ?: emailGoogle.substringBefore("@")
                    procesarLoginGoogle(emailGoogle, nombreGoogle)
                }
            } catch (e: GetCredentialException) {
                Toast.makeText(this@MainActivity, "No se pudo iniciar con Google: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun procesarLoginGoogle(emailGoogle: String, nombreGoogle: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val usuarioDao = db.usuarioDao()
            try {
                val usuariosApi = RetrofitClient.apiService.obtenerUsuarios()
                for (u in usuariosApi) {
                    usuarioDao.insertarUsuario(u.copy(correo = u.correo.trim().lowercase()))
                }
            } catch (_: Exception) { }

            val existente = usuarioDao.obtenerPorEmail(emailGoogle)
            val usuarioFinal: Usuario = existente ?: run {
                val nuevoUsuario = Usuario(
                    id = UUID.randomUUID().toString().take(6),
                    nombre = nombreGoogle,
                    correo = emailGoogle,
                    rol = Rol.CLIENTE,
                    password = UUID.randomUUID().toString()
                )
                val creado = try {
                    RetrofitClient.apiService.crearUsuario(nuevoUsuario)
                } catch (_: Exception) {
                    nuevoUsuario
                }
                usuarioDao.insertarUsuario(creado)
                creado
            }

            withContext(Dispatchers.Main) {
                guardarSesionYRedirigir(usuarioFinal)
            }
        }
    }

    private fun verificarYPedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun guardarSesionYRedirigir(usuario: Usuario) {
        val sharedPreferences = getSharedPreferences("MisPreferenciasApp", Context.MODE_PRIVATE)
        sharedPreferences.edit().apply {
            putBoolean("isLoggedIn", true)
            putString("userId", usuario.id)
            putString("userNombre", usuario.nombre)
            putString("userEmail", usuario.correo)
            putString("rol", usuario.rol.name)
            apply()
        }
        ejecutarRedireccion(usuario.rol.name)
    }

    private fun ejecutarRedireccion(rolNombre: String) {
        val rolUpper = rolNombre.uppercase()
        val intent = when (rolUpper) {
            "ADMIN" -> {
                Toast.makeText(this, "Bienvenido Administrador", Toast.LENGTH_SHORT).show()
                Intent(this, HistorialActivity::class.java).apply { putExtra("EXTRA_ROL", "ADMIN") }
            }
            "TECNICO" -> {
                Toast.makeText(this, "Bienvenido Técnico", Toast.LENGTH_SHORT).show()
                Intent(this, HistorialActivity::class.java).apply { putExtra("EXTRA_ROL", "TECNICO") }
            }
            "SUPERVISOR" -> {
                Toast.makeText(this, "Bienvenido Supervisor", Toast.LENGTH_SHORT).show()
                Intent(this, HistorialActivity::class.java).apply { putExtra("EXTRA_ROL", "SUPERVISOR") }
            }
            else -> {
                Toast.makeText(this, "Bienvenido Cliente", Toast.LENGTH_SHORT).show()
                Intent(this, DashboardClienteActivity::class.java)
            }
        }

        startActivity(intent)
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
        finish()
    }
}