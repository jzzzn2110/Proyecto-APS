package cl.fourpeople.aps

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class RevisionOficial(
    val id: String = UUID.randomUUID().toString(),
    val autor: String,
    val creada: String = LocalDateTime.now().toString(),
    val expediente: ExpedienteLaboral? = null,
    val expedienteAnterior: ExpedienteLaboral? = null,
    val documento: DocumentoFuncionario? = null,
    val documentoAnterior: DocumentoFuncionario? = null,
    val estado: String = "Pendiente",
    val revisor: String = "",
    val fechaRevision: String = "",
    val motivo: String = ""
)

object RevisionesOficiales {
    private val bloqueo get() = DatosAdministracion.bloqueo
    suspend fun resolver(contexto: Context, id: String, aprobar: Boolean, motivo: String) = bloqueo.withLock {
        val actor = ControlAcceso.exigir(contexto, "documentos.revisar", expediente = true)
        require(actor.rol == RolUsuario.RRHH) { "Solo RRHH puede resolver cambios oficiales." }
        require(motivo.trim().length in 10..500) { "Escribe una observación de 10 a 500 caracteres." }
        val anterior = DatosAdministracion.estado
        val revision = anterior.revisiones.first { it.id == id }
        revision.documento?.let { require(ControlAcceso.puedeVerDocumento(contexto, it)) { "Sin permiso para este documento." } }
        require(revision.estado == "Pendiente") { "La propuesta ya fue resuelta." }
        require(revision.autor != actor.usuario) { "Otro usuario de RRHH debe revisar tu propuesta." }
        var documentos = DatosFuncionario.documentos.toList()
        if (aprobar) {
            revision.expedienteAnterior?.let { require(it == anterior.expediente) { "El expediente cambió. Rechaza y solicita una nueva propuesta." } }
            revision.documentoAnterior?.let { original ->
                require(documentos.firstOrNull { it.id == original.id } == original) { "El documento cambió. Rechaza y solicita una nueva propuesta." }
                documentos = documentos.map { if (it.id == original.id) requireNotNull(revision.documento).copy(estado = EstadoDocumento.APROBADO) else it }
            }
        }
        val resuelta = revision.copy(estado = if (aprobar) "Aprobada" else "Rechazada", revisor = actor.usuario,
            fechaRevision = LocalDateTime.now().toString(), motivo = motivo.trim())
        val siguiente = anterior.copy(
            expediente = if (aprobar) revision.expediente ?: anterior.expediente else anterior.expediente,
            revisiones = anterior.revisiones.map { if (it.id == id) resuelta else it }
        ).registrar(id, resuelta.estado, motivo.trim(), revision.toString(), resuelta.toString(), actor.usuario)
        PersistenciaDocumentos.guardar(contexto, documentos, siguiente)
        DatosAdministracion.estado = siguiente
        DatosFuncionario.documentos.clear()
        DatosFuncionario.documentos.addAll(documentos)
    }
}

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
