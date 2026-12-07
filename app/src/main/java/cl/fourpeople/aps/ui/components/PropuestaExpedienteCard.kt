package cl.fourpeople.aps.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.fourpeople.aps.data.local.DatosAdministracion
import cl.fourpeople.aps.security.ControlAcceso

@Composable
fun PropuestaExpedienteCard(ocupado: Boolean, onRevisar: (String, Boolean, String) -> Unit) {
    val contexto = LocalContext.current
    val actor = ControlAcceso.perfil(contexto) ?: return
    val puedeRevisar = ControlAcceso.puede(contexto, "expedientes.validar", expediente = true)
    val actual = DatosAdministracion.estado.propuestaExpediente
    val revisiones = (DatosAdministracion.estado.revisionesExpediente + listOfNotNull(actual))
        .filter { puedeRevisar || it.autor == actor.usuario }.asReversed()

    if (revisiones.isEmpty()) return
    Text("Revisión de antecedentes oficiales", style = MaterialTheme.typography.titleMedium)
    revisiones.forEach { propuesta ->
        var rechazando by remember(propuesta.id) { mutableStateOf(false) }
        var motivo by remember(propuesta.id) { mutableStateOf("") }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // El autor ve la resolución y su motivo al volver a su panel.
                Text(if (propuesta.autor == actor.usuario && propuesta.estado != "Pendiente")
                    "Aviso de revisión: ${propuesta.estado}" else "Cambio de antecedentes: ${propuesta.estado}")
                Text("Propuesto por ${propuesta.autor} · ${propuesta.fecha.replace('T', ' ').take(19)}")
                Text("Nombre propuesto: ${propuesta.datos.nombre}")
                Text("Cargo propuesto: ${propuesta.datos.cargo}")
                Text("Contrato propuesto: ${propuesta.datos.contrato}")
                Text("Ingreso propuesto: ${propuesta.datos.ingreso}")
                if (propuesta.estado == "Pendiente") Text("Los datos oficiales se mantienen hasta la aprobación de RRHH.")
                if (propuesta.motivo.isNotBlank()) Text("Observación: ${propuesta.motivo}")
                if (propuesta.revisor.isNotBlank()) Text("Revisión: ${propuesta.revisor} · ${propuesta.revisadaEn}")
                if (puedeRevisar && propuesta.estado == "Pendiente") {
                    if (propuesta.autor == actor.usuario) Text("Otro usuario de RRHH debe revisar esta propuesta.")
                    else Row {
                        TextButton(enabled = !ocupado, onClick = { onRevisar(propuesta.id, true, "") }) {
                            Text("Aprobar antecedentes")
                        }
                        TextButton(enabled = !ocupado, onClick = { rechazando = true }) {
                            Text("Rechazar antecedentes")
                        }
                    }
                }
            }
        }
        if (rechazando) AlertDialog(
            onDismissRequest = { rechazando = false }, title = { Text("Motivo del rechazo") },
            text = { OutlinedTextField(motivo, { motivo = it }, label = { Text("Entre 10 y 500 caracteres") }) },
            confirmButton = {
                TextButton(enabled = motivo.trim().length in 10..500, onClick = {
                    rechazando = false
                    onRevisar(propuesta.id, false, motivo)
                }) { Text("Confirmar rechazo") }
            },
            dismissButton = { TextButton(onClick = { rechazando = false }) { Text("Cancelar") } }
        )
    }
}
