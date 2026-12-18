package com.example.mcmovilcare

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.mcmovilcare.data.local.AppDatabase
import com.example.mcmovilcare.model.OrdenTrabajo
import com.example.mcmovilcare.model.Rol
import com.example.mcmovilcare.model.Usuario
import com.example.mcmovilcare.repository.AppRepository
import com.example.mcmovilcare.ui.components.IndicadoresCard
import com.example.mcmovilcare.ui.components.PerfilDialog
import com.example.mcmovilcare.ui.theme.MCMovilCareTheme
import com.example.mcmovilcare.util.NotificacionHelper
import com.example.mcmovilcare.viewmodel.IndicadoresUiState
import com.example.mcmovilcare.viewmodel.IndicadoresViewModel
import com.example.mcmovilcare.viewmodel.OrdenTrabajoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class HistorialActivity : ComponentActivity() {

    private lateinit var repository: AppRepository
    private lateinit var viewModel: OrdenTrabajoViewModel
    private lateinit var indicadoresViewModel: IndicadoresViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val rolActual = intent.getStringExtra("EXTRA_ROL") ?: "TECNICO"
        val database = AppDatabase.getInstance(applicationContext)
        repository = AppRepository(
            database.usuarioDao(),
            database.equipoDao(),
            database.ordenTrabajoDao()
        )

        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = OrdenTrabajoViewModel(repository) as T

            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T = OrdenTrabajoViewModel(repository) as T
        }
        viewModel = ViewModelProvider(this, factory)[OrdenTrabajoViewModel::class.java]
        indicadoresViewModel = ViewModelProvider(this)[IndicadoresViewModel::class.java]

        lifecycleScope.launch(Dispatchers.IO) {
            val ordenesActuales = repository.obtenerOrdenes.first()
            if (ordenesActuales.isEmpty()) {
                val mockOrdenes = listOf(
                    OrdenTrabajo("1", "Samsung Galaxy S22", "SN123", "En diagnostico", null, null, false, "10-10-2026"),
                    OrdenTrabajo("2", "MacBook Pro M1", "SN456", "Pend. autorizacion", "Pantalla rota", 150000.0, true, "12-10-2026"),
                    OrdenTrabajo("3", "iPhone 13", "SN789", "Listo", "Cambio de bateria", 45000.0, false, "15-10-2026")
                )
                mockOrdenes.forEach { repository.guardarOrden(it) }
            }
        }
        viewModel.cargarEquiposDesdeApi()
        indicadoresViewModel.cargarIndicadores()

        val prefs = getSharedPreferences("MisPreferenciasApp", Context.MODE_PRIVATE)
        val userId = prefs.getString("userId", "") ?: ""
        val userEmail = prefs.getString("userEmail", "usuario@duoc.cl") ?: "usuario@duoc.cl"

        val ejecutarCierreSesion: () -> Unit = {
            prefs.edit().clear().apply()
            val intent = Intent(this@HistorialActivity, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            finish()
        }

        setContent {
            MCMovilCareTheme {
                val listaOrdenes by repository.obtenerOrdenes.collectAsState(initial = emptyList())
                val listaUsuarios by repository.obtenerUsuarios.collectAsState(initial = emptyList())
                val indState by indicadoresViewModel.uiState.collectAsState()
                var nombreMostrado by remember { mutableStateOf(prefs.getString("userNombre", rolActual) ?: rolActual) }
                var mostrarPerfil by remember { mutableStateOf(false) }

                when (rolActual) {
                    "ADMIN" -> {
                        PanelAdminScreen(
                            ordenes = listaOrdenes,
                            usuarios = listaUsuarios,
                            onCrearUsuario = { nombre, correo, pass, rol ->
                                viewModel.crearUsuario(nombre, correo, pass, rol) {
                                    Toast.makeText(this@HistorialActivity, "Usuario guardado con éxito", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onCerrarSesion = ejecutarCierreSesion,
                            onAbrirPerfil = { mostrarPerfil = true }
                        )
                    }
                    "SUPERVISOR" -> {
                        PanelSupervisorScreen(
                            ordenes = listaOrdenes,
                            indicadoresState = indState,
                            onRecargarIndicadores = { indicadoresViewModel.cargarIndicadores() },
                            onAuditarOrden = { ordenId, garantia, nota ->
                                viewModel.auditarGarantiaOrden(ordenId, garantia, nota) { ok ->
                                    val msg = if (ok) "Auditoría registrada en Orden #$ordenId" else "No se pudo auditar"
                                    Toast.makeText(this@HistorialActivity, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            onAbrirPerfil = { mostrarPerfil = true },
                            onCerrarSesion = ejecutarCierreSesion
                        )
                    }
                    else -> {
                        PanelTecnicoScreen(
                            ordenes = listaOrdenes,
                            onActualizarOrden = { ordenId, estado, diag, monto, requiereAut, evidencia ->
                                viewModel.actualizarOrdenTecnico(ordenId, estado, diag, monto, requiereAut, evidencia) {
                                    NotificacionHelper.enviarNotificacion(
                                        this@HistorialActivity,
                                        "Orden #$ordenId Actualizada",
                                        "Nuevo estado: $estado"
                                    )
                                    Toast.makeText(this@HistorialActivity, "Orden #$ordenId actualizada", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onAbrirEscaner = {
                                startActivity(Intent(this@HistorialActivity, NuevoEquipoActivity::class.java))
                            },
                            onCerrarSesion = ejecutarCierreSesion,
                            indicadoresState = indState,
                            onRecargarIndicadores = { indicadoresViewModel.cargarIndicadores() },
                            onAbrirPerfil = { mostrarPerfil = true }
                        )
                    }
                }

                if (mostrarPerfil) {
                    PerfilDialog(
                        nombreActual = nombreMostrado,
                        correoActual = userEmail,
                        rolActual = rolActual,
                        onDismiss = { mostrarPerfil = false },
                        onGuardar = { nuevoNombre, nuevaPass ->
                            viewModel.actualizarPerfilActual(userId, nuevoNombre, nuevaPass) {
                                nombreMostrado = nuevoNombre
                                prefs.edit().putString("userNombre", nuevoNombre).apply()
                                mostrarPerfil = false
                                Toast.makeText(this@HistorialActivity, "Perfil actualizado", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelSupervisorScreen(
    ordenes: List<OrdenTrabajo>,
    indicadoresState: IndicadoresUiState,
    onRecargarIndicadores: () -> Unit,
    onAuditarOrden: (String, String, String) -> Unit,
    onAbrirPerfil: () -> Unit,
    onCerrarSesion: () -> Unit
) {
    var ordenAuditar by remember { mutableStateOf<OrdenTrabajo?>(null) }
    val ordenesListas = remember(ordenes) { ordenes.count { it.estado == "Listo" || it.estado == "Aprobado" } }
    val ordenesPendientes = remember(ordenes) { ordenes.count { it.estado == "Pend. autorizacion" || it.estado == "En diagnostico" } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Panel Supervisor", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text("Auditoría de calidad y garantías", style = MaterialTheme.typography.labelMedium)
                    }
                },
                actions = {
                    IconButton(onClick = onAbrirPerfil) {
                        Icon(Icons.Default.Person, contentDescription = "Mi Perfil")
                    }
                    TextButton(onClick = onCerrarSesion) {
                        Text("Cerrar Sesión", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                IndicadoresCard(state = indicadoresState, onRecargar = onRecargarIndicadores)
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Listas / Aprobadas", style = MaterialTheme.typography.labelMedium)
                            Text("$ordenesListas", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFF2E7D32))
                        }
                    }
                    Card(modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("En Proceso", style = MaterialTheme.typography.labelMedium)
                            Text("$ordenesPendientes", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFFE65100))
                        }
                    }
                }
            }

            item {
                Text("Órdenes para Auditoría (${ordenes.size})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }

            items(ordenes) { orden ->
                Card(
                    onClick = { ordenAuditar = orden },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Orden #${orden.id} • ${orden.equipoModelo}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Text("Estado: ${orden.estado}", style = MaterialTheme.typography.bodySmall)
                        Text("Garantía: ${orden.garantia ?: "Sin garantía"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        Text("Toca para auditar garantía", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }

    ordenAuditar?.let { orden ->
        var garantiaInput by remember { mutableStateOf(orden.garantia ?: "Garantía 90 días vigente") }
        var notaInput by remember { mutableStateOf("") }
        var errorGarantia by remember { mutableStateOf<String?>(null) }
        var errorNota by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { ordenAuditar = null },
            title = { Text("Auditar Orden #${orden.id}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = garantiaInput,
                        onValueChange = {
                            garantiaInput = it
                            errorGarantia = if (it.isBlank()) "La condición de garantía es obligatoria" else null
                        },
                        label = { Text("Condición de garantía") },
                        trailingIcon = {
                            if (errorGarantia != null) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        },
                        isError = errorGarantia != null,
                        supportingText = errorGarantia?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = notaInput,
                        onValueChange = {
                            notaInput = it
                            errorNota = if (it.isBlank()) "Ingresa observación de auditoría" else null
                        },
                        label = { Text("Observación de calidad") },
                        trailingIcon = {
                            if (errorNota != null) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        },
                        isError = errorNota != null,
                        supportingText = errorNota?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    errorGarantia = if (garantiaInput.isBlank()) "La condición de garantía es obligatoria" else null
                    errorNota = if (notaInput.isBlank()) "Ingresa observación de auditoría" else null
                    if (errorGarantia == null && errorNota == null) {
                        onAuditarOrden(orden.id, garantiaInput.trim(), notaInput.trim())
                        ordenAuditar = null
                    }
                }) {
                    Text("Guardar Auditoría")
                }
            },
            dismissButton = {
                TextButton(onClick = { ordenAuditar = null }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelTecnicoScreen(
    ordenes: List<OrdenTrabajo>,
    onActualizarOrden: (String, String, String, Double?, Boolean, String) -> Unit,
    onAbrirEscaner: () -> Unit,
    onCerrarSesion: () -> Unit,
    indicadoresState: IndicadoresUiState? = null,
    onRecargarIndicadores: () -> Unit = {},
    onAbrirPerfil: (() -> Unit)? = null
) {
    var ordenSeleccionada by remember { mutableStateOf<OrdenTrabajo?>(null) }
    val formatoMoneda = remember { NumberFormat.getCurrencyInstance(Locale("es", "CL")) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Panel Técnico",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Gestión e inspección de órdenes",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (onAbrirPerfil != null) {
                        IconButton(onClick = onAbrirPerfil) {
                            Icon(Icons.Default.Person, contentDescription = "Mi Perfil")
                        }
                    }
                    TextButton(onClick = onCerrarSesion) {
                        Text("Cerrar Sesión", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (indicadoresState != null) {
                item {
                    IndicadoresCard(state = indicadoresState, onRecargar = onRecargarIndicadores)
                }
            }

            item {
                Button(
                    onClick = onAbrirEscaner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Build, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Ingresar Equipo / Escanear QR",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            item {
                Text(
                    text = "Órdenes de Trabajo (${ordenes.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(ordenes) { orden ->
                val (badgeBg, badgeFg) = when (orden.estado) {
                    "En diagnostico" -> Color(0xFFFFF3E0) to Color(0xFFE65100)
                    "Pend. autorizacion", "Aprobado" -> Color(0xFFFFF8E1) to Color(0xFFF57F17)
                    "Listo" -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
                    else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                }

                Card(
                    onClick = { ordenSeleccionada = orden },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Phone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = orden.equipoModelo,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "S/N: ${orden.numeroSerie}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.Gray
                                    )
                                }
                            }

                            Surface(
                                color = badgeBg,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = orden.estado,
                                    color = badgeFg,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = Color(0xFFF0F0F0))

                        Text(
                            text = "Diagnóstico: ${orden.diagnostico ?: "Sin registro aún"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.DarkGray
                        )

                        Text(
                            text = "Evidencia: ${orden.evidencia ?: "Sin evidencia registrada"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )

                        if (orden.cotizacionMonto != null) {
                            Text(
                                text = "Cotización: ${formatoMoneda.format(orden.cotizacionMonto)}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Text(
                            text = "Toca para actualizar diagnóstico y evidencia",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    ordenSeleccionada?.let { orden ->
        var diag by remember { mutableStateOf(orden.diagnostico ?: "") }
        var montoTexto by remember { mutableStateOf(orden.cotizacionMonto?.let { String.format(Locale.US, "%.0f", it) } ?: "") }
        var evidencia by remember { mutableStateOf(orden.evidencia ?: "Foto frontal y test de hardware OK") }
        var estadoElegido by remember { mutableStateOf(orden.estado) }

        var errorDiag by remember { mutableStateOf<String?>(null) }
        var errorMonto by remember { mutableStateOf<String?>(null) }
        var errorEvidencia by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { ordenSeleccionada = null },
            title = {
                Text(
                    "Gestionar ${orden.equipoModelo}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = diag,
                        onValueChange = {
                            diag = it
                            errorDiag = if (it.isBlank()) "Ingresa un diagnóstico técnico" else null
                        },
                        label = { Text("Diagnóstico técnico") },
                        trailingIcon = {
                            if (errorDiag != null) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        },
                        isError = errorDiag != null,
                        supportingText = errorDiag?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = montoTexto,
                        onValueChange = {
                            montoTexto = it
                            val num = it.toDoubleOrNull()
                            errorMonto = when {
                                it.isNotBlank() && (num == null || num < 0) -> "Ingresa un monto numérico válido"
                                else -> null
                            }
                        },
                        label = { Text("Monto cotización ($)") },
                        trailingIcon = {
                            if (errorMonto != null) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        },
                        isError = errorMonto != null,
                        supportingText = errorMonto?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = evidencia,
                        onValueChange = {
                            evidencia = it
                            errorEvidencia = if (it.isBlank()) "La evidencia o nota es obligatoria" else null
                        },
                        label = { Text("Evidencia / Nota fotográfica") },
                        trailingIcon = {
                            if (errorEvidencia != null) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        },
                        isError = errorEvidencia != null,
                        supportingText = errorEvidencia?.let { { Text(it) } },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Text("Cambiar Estado:", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = estadoElegido == "En diagnostico",
                            onClick = { estadoElegido = "En diagnostico" },
                            label = { Text("Diag.", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = estadoElegido == "Pend. autorizacion",
                            onClick = { estadoElegido = "Pend. autorizacion" },
                            label = { Text("Cotizar", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = estadoElegido == "Listo",
                            onClick = { estadoElegido = "Listo" },
                            label = { Text("Listo", style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val montoNum = montoTexto.toDoubleOrNull()
                        val errD = if (estadoElegido == "Pend. autorizacion" && diag.isBlank()) {
                            "Diagnóstico obligatorio para cotizar"
                        } else null
                        val errM = when {
                            montoTexto.isNotBlank() && (montoNum == null || montoNum < 0) -> "Ingresa un monto numérico válido"
                            estadoElegido == "Pend. autorizacion" && (montoNum == null || montoNum <= 0) -> "Ingresa un monto mayor a 0 para cotizar"
                            else -> null
                        }
                        val errE = if (evidencia.isBlank()) "La evidencia o nota es obligatoria" else null

                        errorDiag = errD
                        errorMonto = errM
                        errorEvidencia = errE

                        if (errD == null && errM == null && errE == null) {
                            val requiereAut = estadoElegido == "Pend. autorizacion"
                            onActualizarOrden(orden.id, estadoElegido, diag.trim(), montoNum, requiereAut, evidencia.trim())
                            ordenSeleccionada = null
                        }
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Guardar Cambios")
                }
            },
            dismissButton = {
                TextButton(onClick = { ordenSeleccionada = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelAdminScreen(
    ordenes: List<OrdenTrabajo>,
    usuarios: List<Usuario>,
    onCrearUsuario: (String, String, String, Rol) -> Unit,
    onCerrarSesion: () -> Unit,
    onAbrirPerfil: (() -> Unit)? = null
) {
    val emailRegex = remember { Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$") }
    var nombre by remember { mutableStateOf("") }
    var correo by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rolSeleccionado by remember { mutableStateOf(Rol.TECNICO) }
    var errorNombre by remember { mutableStateOf<String?>(null) }
    var errorCorreo by remember { mutableStateOf<String?>(null) }
    var errorPassword by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Panel Administrador",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Gestión global del sistema",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (onAbrirPerfil != null) {
                        IconButton(onClick = onAbrirPerfil) {
                            Icon(Icons.Default.Person, contentDescription = "Mi Perfil")
                        }
                    }
                    TextButton(onClick = onCerrarSesion) {
                        Text("Cerrar Sesión", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Registrar Perfil de Usuario",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedTextField(
                            value = nombre,
                            onValueChange = {
                                nombre = it
                                errorNombre = if (it.isBlank()) "El nombre es requerido" else null
                            },
                            label = { Text("Nombre") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            trailingIcon = {
                                if (errorNombre != null) Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            isError = errorNombre != null,
                            supportingText = errorNombre?.let { { Text(it) } },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = correo,
                            onValueChange = {
                                correo = it
                                errorCorreo = when {
                                    it.isBlank() -> "El correo es requerido"
                                    !emailRegex.matches(it.trim()) -> "Formato de correo inválido"
                                    else -> null
                                }
                            },
                            label = { Text("Correo (ej: tecnico2@duoc.cl)") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            trailingIcon = {
                                if (errorCorreo != null) Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            isError = errorCorreo != null,
                            supportingText = errorCorreo?.let { { Text(it) } },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorPassword = if (it.length < 4) "Mínimo 4 caracteres" else null
                            },
                            label = { Text("Contraseña") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                if (errorPassword != null) Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            isError = errorPassword != null,
                            supportingText = errorPassword?.let { { Text(it) } },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )

                        Text(
                            text = "Seleccionar Rol:",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.Gray
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Rol.values().forEach { rol ->
                                FilterChip(
                                    selected = (rolSeleccionado == rol),
                                    onClick = { rolSeleccionado = rol },
                                    label = {
                                        Text(
                                            text = rol.name,
                                            maxLines = 1,
                                            softWrap = false,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                errorNombre = if (nombre.isBlank()) "El nombre es requerido" else null
                                errorCorreo = when {
                                    correo.isBlank() -> "El correo es requerido"
                                    !emailRegex.matches(correo.trim()) -> "Formato de correo inválido"
                                    else -> null
                                }
                                errorPassword = if (password.length < 4) "Mínimo 4 caracteres" else null
                                if (errorNombre == null && errorCorreo == null && errorPassword == null) {
                                    onCrearUsuario(nombre.trim(), correo.trim().lowercase(), password, rolSeleccionado)
                                    nombre = ""
                                    correo = ""
                                    password = ""
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Guardar Usuario en BD", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Catálogo Activo (Servicios y Repuestos)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        ItemCatalogoHistorial(titulo = "Mantención preventiva general", precio = 25000.0)
                        HorizontalDivider(color = Color(0xFFF0F0F0))
                        ItemCatalogoHistorial(titulo = "Cambio de batería certificada", precio = 45000.0)
                        HorizontalDivider(color = Color(0xFFF0F0F0))
                        ItemCatalogoHistorial(titulo = "Reemplazo módulo pantalla", precio = 150000.0)
                    }
                }
            }

            item {
                Text(
                    text = "Perfiles en Base de Datos (${usuarios.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            items(usuarios) { u ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(u.nombre, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(u.correo, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = u.rol.name,
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Supervisión de Órdenes (${ordenes.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            items(ordenes) { o ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Orden #${o.id} • ${o.equipoModelo}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text("S/N: ${o.numeroSerie}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = o.estado,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ItemCatalogoHistorial(titulo: String, precio: Double) {
    val formatoMoneda = NumberFormat.getCurrencyInstance(Locale("es", "CL"))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = titulo, style = MaterialTheme.typography.bodyMedium, color = Color.DarkGray)
        }
        Text(
            text = formatoMoneda.format(precio),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
    }
}