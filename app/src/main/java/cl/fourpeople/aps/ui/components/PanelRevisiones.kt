package cl.fourpeople.aps.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import cl.fourpeople.aps.data.local.DatosAdministracion
import cl.fourpeople.aps.data.local.RevisionesOficiales
import cl.fourpeople.aps.domain.model.RolUsuario
import cl.fourpeople.aps.security.ControlAcceso
import kotlinx.coroutines.launch

@Composable
fun PanelRevisiones() {
    val contexto = LocalContext.current
    val actor = ControlAcceso.perfil(contexto)
    val alcance = rememberCoroutineScope()
    var error by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    Text("Revisión de cambios oficiales")
    Text("Los datos vigentes se mantienen hasta la aprobación. Los rechazos permiten enviar una nueva propuesta.")
    DatosAdministracion.estado.revisiones.filter { actor?.rol == RolUsuario.RRHH || it.autor == actor?.usuario }.forEach { revision ->
        Text("${revision.documento?.nombre ?: "Expediente"} · ${revision.estado} · ${revision.autor}")
        Text(revision.documento?.let { "${it.nombre} · ${it.categoria} · ${it.fecha}" }
            ?: revision.expediente.toString())
        if (revision.motivo.isNotBlank()) Text("Respuesta de ${revision.revisor}: ${revision.motivo}")
        if (actor?.rol == RolUsuario.RRHH && revision.estado == "Pendiente" && revision.autor != actor.usuario) {
            var motivo by remember(revision.id) { mutableStateOf("") }
            OutlinedTextField(motivo, { motivo = it }, label = { Text("Observación de revisión") })
            fun resolver(aprobar: Boolean) {
                ocupado = true
                alcance.launch {
                    try { RevisionesOficiales.resolver(contexto, revision.id, aprobar, motivo); error = "" }
                    catch (e: Exception) { error = e.message ?: "No se pudo resolver" }
                    finally { ocupado = false }
                }
            }
            Button(onClick = { resolver(true) }, enabled = !ocupado) { Text("Aprobar cambio") }
            OutlinedButton(onClick = { resolver(false) }, enabled = !ocupado) { Text("Rechazar cambio") }
        }
    }
    if (error.isNotBlank()) Text(error)
}
