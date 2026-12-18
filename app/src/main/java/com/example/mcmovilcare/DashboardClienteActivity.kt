package com.example.mcmovilcare

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.mcmovilcare.data.local.AppDatabase
import com.example.mcmovilcare.model.OrdenTrabajo
import com.example.mcmovilcare.repository.AppRepository
import com.example.mcmovilcare.ui.components.IndicadoresCard
import com.example.mcmovilcare.ui.components.PerfilDialog
import com.example.mcmovilcare.ui.theme.MCMovilCareTheme
import com.example.mcmovilcare.viewmodel.IndicadoresUiState
import com.example.mcmovilcare.viewmodel.IndicadoresViewModel
import com.example.mcmovilcare.viewmodel.OrdenTrabajoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class DashboardClienteActivity : ComponentActivity() {

    private lateinit var repository: AppRepository
    private lateinit var viewModel: OrdenTrabajoViewModel
    private lateinit var indicadoresViewModel: IndicadoresViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getInstance(applicationContext)

        repository = AppRepository(
            database.usuarioDao(),
            database.equipoDao(),
            database.ordenTrabajoDao()
        )

        lifecycleScope.launch(Dispatchers.IO) {
            val actuales = repository.obtenerOrdenes.first()
            if (actuales.isEmpty()) {
                val mockOrdenes = listOf(
                    OrdenTrabajo("1", "Samsung Galaxy S22", "SN123", "En diagnostico", null, null, false, "10-10-2026"),
                    OrdenTrabajo("2", "MacBook Pro M1", "SN456", "Pend. autorizacion", "Pantalla rota", 150000.0, true, "12-10-2026"),
                    OrdenTrabajo("3", "iPhone 13", "SN789", "Listo", "Cambio de bateria", 45000.0, false, "15-10-2026")
                )
                mockOrdenes.forEach { repository.guardarOrden(it) }
            }
        }

        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = OrdenTrabajoViewModel(repository) as T

            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T = OrdenTrabajoViewModel(repository) as T
        }
        viewModel = ViewModelProvider(this, factory)[OrdenTrabajoViewModel::class.java]
        indicadoresViewModel = ViewModelProvider(this)[IndicadoresViewModel::class.java]

        viewModel.cargarEquiposDesdeApi()
        indicadoresViewModel.cargarIndicadores()

        val prefs = getSharedPreferences("MisPreferenciasApp", Context.MODE_PRIVATE)
        val userId = prefs.getString("userId", "") ?: ""
        val userEmail = prefs.getString("userEmail", "cliente@duoc.cl") ?: "cliente@duoc.cl"

        setContent {
            MCMovilCareTheme {
                val listaOrdenes by repository.obtenerOrdenes.collectAsState(initial = emptyList())
                val indState by indicadoresViewModel.uiState.collectAsState()
                var nombreMostrado by remember { mutableStateOf(prefs.getString("userNombre", "Cliente") ?: "Cliente") }
                var mostrarPerfil by remember { mutableStateOf(false) }

                DashboardClienteScreenContent(
                    ordenes = listaOrdenes,
                    onOrdenClick = { orden -> abrirDetalleOrden(orden) },
                    onEscanearQR = { startActivity(Intent(this, NuevoEquipoActivity::class.java)) },
                    onCerrarSesion = { cerrarSesion() },
                    nombreUsuario = nombreMostrado,
                    indicadoresState = indState,
                    onRecargarIndicadores = { indicadoresViewModel.cargarIndicadores() },
                    onAbrirPerfil = { mostrarPerfil = true }
                )

                if (mostrarPerfil) {
                    PerfilDialog(
                        nombreActual = nombreMostrado,
                        correoActual = userEmail,
                        rolActual = "CLIENTE",
                        onDismiss = { mostrarPerfil = false },
                        onGuardar = { nuevoNombre, nuevaPass ->
                            viewModel.actualizarPerfilActual(userId, nuevoNombre, nuevaPass) { actualizado ->
                                nombreMostrado = nuevoNombre
                                prefs.edit().putString("userNombre", nuevoNombre).apply()
                                mostrarPerfil = false
                                val msg = if (actualizado != null) "Perfil actualizado" else "Nombre actualizado en sesión"
                                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::viewModel.isInitialized) {
            viewModel.cargarEquiposDesdeApi()
        }
    }

    private fun abrirDetalleOrden(orden: OrdenTrabajo) {
        val intent = Intent(this, DetalleOrdenActivity::class.java).apply {
            putExtra("EXTRA_ID", orden.id)
            putExtra("EXTRA_EQUIPO", orden.equipoModelo)
            putExtra("EXTRA_SERIE", orden.numeroSerie)
            putExtra("EXTRA_ESTADO", orden.estado)
            putExtra("EXTRA_DIAGNOSTICO", orden.diagnostico ?: "Sin diagnostico registrado aun")
            putExtra("EXTRA_FECHA", orden.fechaIngreso)
            if (orden.cotizacionMonto != null) {
                putExtra("EXTRA_MONTO", orden.cotizacionMonto)
            }
            putExtra("EXTRA_AUTORIZADO", orden.requiereAutorizacion)
            putExtra("EXTRA_GARANTIA", orden.garantia ?: "Sin garantia activa")
            putExtra("EXTRA_MANTENCION", orden.proximaMantencion ?: "No programada")
            putExtra("EXTRA_EVIDENCIA", orden.evidencia ?: "Sin evidencias adjuntas")
        }
        startActivity(intent)
    }

    private fun cerrarSesion() {
        val sharedPreferences = getSharedPreferences("MisPreferenciasApp", Context.MODE_PRIVATE)
        sharedPreferences.edit().clear().apply()

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardClienteScreenContent(
    ordenes: List<OrdenTrabajo>,
    onOrdenClick: (OrdenTrabajo) -> Unit,
    onEscanearQR: () -> Unit,
    onCerrarSesion: () -> Unit,
    nombreUsuario: String = "Cliente",
    indicadoresState: IndicadoresUiState? = null,
    onRecargarIndicadores: () -> Unit = {},
    onAbrirPerfil: (() -> Unit)? = null
) {
    val isDark = isSystemInDarkTheme()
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
        Scaffold(
            containerColor = if (isDark) Color.Transparent else MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Hola, $nombreUsuario",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "MCMovilCare Services",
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
                        Button(
                            onClick = onEscanearQR,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Escanear QR",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Escanear QR")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isDark) Color.Transparent else MaterialTheme.colorScheme.background
                    )
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp)
            ) {
                if (indicadoresState != null) {
                    IndicadoresCard(
                        state = indicadoresState,
                        onRecargar = onRecargarIndicadores,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tus Órdenes de Trabajo",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    TextButton(onClick = onCerrarSesion) {
                        Text("Cerrar sesión", color = MaterialTheme.colorScheme.error)
                    }
                }

                if (ordenes.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Aún no tienes órdenes de trabajo registradas.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(ordenes) { orden ->
                            TarjetaOrdenItem(
                                orden = orden,
                                onClick = { onOrdenClick(orden) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TarjetaOrdenItem(
    orden: OrdenTrabajo,
    onClick: () -> Unit
) {
    val formatoMoneda = NumberFormat.getCurrencyInstance(Locale("es", "CL"))

    val (badgeBg, badgeFg) = when (orden.estado) {
        "En diagnostico" -> Color(0xFFFFF3E0) to Color(0xFFE65100)
        "Pend. autorizacion" -> Color(0xFFFFF8E1) to Color(0xFFF57F17)
        "Listo", "Aprobado" -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
        else -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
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
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = orden.equipoModelo,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "S/N: ${orden.numeroSerie}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = orden.diagnostico ?: "Sin diagnóstico registrado aún",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )

                if (orden.cotizacionMonto != null && orden.cotizacionMonto > 0) {
                    Text(
                        text = formatoMoneda.format(orden.cotizacionMonto),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    )
                }
            }
        }
    }
}