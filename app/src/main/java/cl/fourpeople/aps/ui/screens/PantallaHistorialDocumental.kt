package cl.fourpeople.aps.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.fourpeople.aps.MainActivity
import cl.fourpeople.aps.data.local.DatosFuncionario
import cl.fourpeople.aps.data.local.HistorialDocumental
import cl.fourpeople.aps.security.ControlAcceso
import cl.fourpeople.aps.ui.components.AccesoDenegado

fun puedeConsultarHistorial(contexto: android.content.Context): Boolean =
    ControlAcceso.puede(contexto, "documentos.propios", propio = true) ||
        ControlAcceso.puede(contexto, "documentos.historial", expediente = true)

@Composable
fun PantallaHistorialDocumental(onVolver: () -> Unit) {
    val contexto = LocalContext.current
    if (!puedeConsultarHistorial(contexto)) {
        AccesoDenegado(onVolver)
        return
    }
    BackHandler { onVolver() }
    var busqueda by rememberSaveable { mutableStateOf("") }
    var abierto by rememberSaveable { mutableStateOf<String?>(null) }

    // Cada registro hereda la protección del documento, incluidas las versiones sensibles.
    val visibles = HistorialDocumental.cambios.filter { cambio ->
        val documento = DatosFuncionario.documentos.firstOrNull { it.id == cambio.documentoId }
        documento != null && ControlAcceso.puedeVerDocumento(contexto, documento)
    }.filter { cambio ->
        listOf(cambio.documentoId, cambio.nombre, cambio.autor, cambio.accion, cambio.fecha)
            .any { it.contains(busqueda.trim(), ignoreCase = true) }
    }.sortedByDescending { it.fecha }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Historial de cambios documentales", style = MaterialTheme.typography.headlineSmall)
        Text("Consulta modificaciones, versiones y resultados de revisión de documentos autorizados.")
        OutlinedButton(onClick = onVolver) { Text("Volver") }
        OutlinedTextField(busqueda, { busqueda = it },
            label = { Text("Buscar documento, autor o acción") }, modifier = Modifier.fillMaxWidth())
        if (visibles.isEmpty()) Text("No hay cambios documentales para esta búsqueda.")

        visibles.forEach { cambio ->
            Card(Modifier.fillMaxWidth().animateContentSize().testTag("cambio-${cambio.documentoId}")) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(cambio.nombre, fontWeight = FontWeight.Bold)
                    Text("${cambio.accion} · ${cambio.documentoId}")
                    Text("${cambio.autor} · ${cambio.rol}")
                    Text(cambio.fecha.replace('T', ' ').take(19))
                    Text("${cambio.versionAnterior?.let { "v$it" } ?: "Sin versión"} → v${cambio.versionNueva}")
                    Text("Motivo: ${cambio.motivo}")
                    TextButton(onClick = { abierto = if (abierto == cambio.id) null else cambio.id }) {
                        Text(if (abierto == cambio.id) "Ocultar diferencias" else "Ver diferencias")
                    }
                    AnimatedVisibility(abierto == cambio.id) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            cambio.diferencias.forEach { diferencia ->
                                Text("${diferencia.campo}\nAntes: ${diferencia.antes.ifBlank { "Sin valor" }}" +
                                    "\nDespués: ${diferencia.despues.ifBlank { "Sin valor" }}")
                            }
                        }
                    }
                }
            }
        }
    }
}

// Lucas puede conectar estos callbacks desde MainActivity en el siguiente bloque.
@Composable
fun MenuProyecto(onHistorial: () -> Unit, onCatalogo: () -> Unit) {
    val contexto = LocalContext.current
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (puedeConsultarHistorial(contexto)) {
            TextButton(onClick = onHistorial, modifier = Modifier.testTag("abrir-historial")) {
                Text("Historial documental")
            }
        }
        TextButton(onClick = onCatalogo, modifier = Modifier.testTag("abrir-api")) {
            Text("Documentos requeridos")
        }
    }
}
