package com.example.mcmovilcare.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mcmovilcare.util.SkuCatalogo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuevoEquipoScreen(
    onAbrirEscaner: ((String) -> Unit) -> Unit,
    onGuardarEquipo: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var codigoEquipo by remember { mutableStateOf("") }
    var nombreEquipo by remember { mutableStateOf("") }
    var modeloEquipo by remember { mutableStateOf("") }

    var tocoCodigo by remember { mutableStateOf(false) }
    var tocoMarca by remember { mutableStateOf(false) }
    var tocoModelo by remember { mutableStateOf(false) }
    var detectadoPorSku by remember { mutableStateOf(false) }

    val errorCodigo = if (tocoCodigo && codigoEquipo.isBlank()) "El código o serie es obligatorio" else null
    val errorMarca = if (tocoMarca && nombreEquipo.isBlank()) "La marca es obligatoria" else null
    val errorModelo = if (tocoModelo && modeloEquipo.isBlank()) "El modelo es obligatorio" else null

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Registrar Nuevo Equipo",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        )

        OutlinedTextField(
            value = codigoEquipo,
            onValueChange = { nuevoCodigo ->
                tocoCodigo = true
                codigoEquipo = nuevoCodigo
                val match = SkuCatalogo.buscarPorCodigo(nuevoCodigo)
                if (match != null) {
                    nombreEquipo = match.first
                    modeloEquipo = match.second
                    detectadoPorSku = true
                } else {
                    detectadoPorSku = false
                }
            },
            label = { Text("Código / Serie del Equipo") },
            trailingIcon = {
                if (errorCodigo != null) Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            isError = errorCodigo != null,
            supportingText = errorCodigo?.let { { Text(it) } },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        AnimatedVisibility(visible = detectadoPorSku) {
            Text(
                text = "Equipo reconocido automáticamente por catálogo SKU",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Button(
            onClick = {
                onAbrirEscaner { codigoLeido ->
                    tocoCodigo = true
                    codigoEquipo = codigoLeido
                    val match = SkuCatalogo.buscarPorCodigo(codigoLeido)
                    if (match != null) {
                        nombreEquipo = match.first
                        modeloEquipo = match.second
                        detectadoPorSku = true
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Abrir Cámara / Escanear QR o SKU")
        }

        OutlinedTextField(
            value = nombreEquipo,
            onValueChange = {
                tocoMarca = true
                nombreEquipo = it
            },
            label = { Text("Marca del Equipo (Ej: Samsung)") },
            trailingIcon = {
                if (errorMarca != null) Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            isError = errorMarca != null,
            supportingText = errorMarca?.let { { Text(it) } },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        OutlinedTextField(
            value = modeloEquipo,
            onValueChange = {
                tocoModelo = true
                modeloEquipo = it
            },
            label = { Text("Modelo (Ej: Galaxy S22)") },
            trailingIcon = {
                if (errorModelo != null) Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            isError = errorModelo != null,
            supportingText = errorModelo?.let { { Text(it) } },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = {
                tocoCodigo = true
                tocoMarca = true
                tocoModelo = true
                if (codigoEquipo.isNotBlank() && nombreEquipo.isNotBlank() && modeloEquipo.isNotBlank()) {
                    onGuardarEquipo(codigoEquipo.trim(), nombreEquipo.trim(), modeloEquipo.trim())
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp),
            enabled = codigoEquipo.isNotBlank() && nombreEquipo.isNotBlank() && modeloEquipo.isNotBlank()
        ) {
            Text("Guardar Equipo")
        }
    }
}