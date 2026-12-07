package cl.fourpeople.aps.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.fourpeople.aps.data.local.DatosAdministracion
import java.time.LocalDate

@Composable
fun PantallaLogAdministrativo(onVolver: () -> Unit) {
    BackHandler(onBack = onVolver)
    var desde by rememberSaveable { mutableStateOf("") }
    var hasta by rememberSaveable { mutableStateOf("") }
    var consulta by rememberSaveable { mutableStateOf("") }
    val inicio = runCatching { LocalDate.parse(desde) }.getOrNull()
    val fin = runCatching { LocalDate.parse(hasta) }.getOrNull()
    val invalido = (desde.isNotBlank() && inicio == null) || (hasta.isNotBlank() && fin == null) ||
        (inicio != null && fin != null && inicio > fin)
    val eventos = DatosAdministracion.estado.cambios.asReversed().filter {
        val fecha = runCatching { LocalDate.parse(it.fecha.take(10)) }.getOrNull()
        !invalido && (inicio == null || (fecha != null && fecha >= inicio)) &&
            (fin == null || (fecha != null && fecha <= fin)) &&
            listOf(it.accion, it.responsable, it.entidad, it.motivo).any { valor -> valor.contains(consulta.trim(), true) }
    }
    Scaffold { espacio ->
        LazyColumn(Modifier.fillMaxSize().padding(espacio).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                TextButton(onClick = onVolver) { Text("Volver a gestión") }
                Text("Historial administrativo", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(consulta, { consulta = it }, label = { Text("Acción, responsable, documento o motivo") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(desde, { desde = it }, label = { Text("Desde (AAAA-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(hasta, { hasta = it }, label = { Text("Hasta (AAAA-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { desde = ""; hasta = ""; consulta = "" }) { Text("Limpiar filtros") }
                if (invalido) Text("Revisa las fechas y el orden del intervalo.", color = MaterialTheme.colorScheme.error)
                Text("${eventos.size} registros")
            }
            items(eventos, key = { it.id }) { evento ->
                var detalle by rememberSaveable(evento.id) { mutableStateOf(false) }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(evento.accion.replace('_', ' '), style = MaterialTheme.typography.titleMedium)
                        Text("${evento.fecha.take(19).replace('T', ' ')} · ${evento.responsable}")
                        Text("Referencia: ${evento.entidad}")
                        Text(evento.motivo)
                        TextButton(onClick = { detalle = !detalle }) { Text(if (detalle) "Ocultar detalle" else "Ver antes y después") }
                        if (detalle) { Text("Antes: ${evento.antes}"); Text("Después: ${evento.despues}") }
                    }
                }
            }
        }
    }
}
