package cl.fourpeople.aps.domain.model

import androidx.compose.runtime.*
import java.time.LocalDateTime
import java.util.UUID

data class ExpedienteLaboral(
    val nombre: String = "Camila Rojas Soto",
    val run: String = "DEMO-CAMILA",
    val centro: String = "CESFAM Norte",
    val cargo: String = "Técnico de enfermería",
    val contrato: String = "Plazo fijo",
    val ingreso: String = "15/03/2021",
    val usuario: String = "c.rojas"
)

// Reúne los datos administrativos que se guardan juntos.
data class CambioAdministrativo(
    val id: String, val responsable: String, val fecha: String,
    val entidad: String, val accion: String, val motivo: String,
    val antes: String, val despues: String
)
// Guarda qué documento se dio de baja, quién lo hizo y el motivo.
data class BajaDocumental(
    val documentoId: String,
    val responsable: String,
    val fecha: String,
    val motivo: String
)

data class PropuestaExpediente(
    val datos: ExpedienteLaboral,
    val autor: String,
    val fecha: String,
    val estado: String = "Pendiente",
    val revisor: String = "",
    val revisadaEn: String = "",
    val motivo: String = "",
    val id: String = UUID.randomUUID().toString(),
    val anterior: ExpedienteLaboral? = null
)

data class EstadoAdministracion(
    val revisiones: List<RevisionOficial> = emptyList(),
    val expediente: ExpedienteLaboral = ExpedienteLaboral(),
    val cambios: List<CambioAdministrativo> = emptyList(),
    // Conserva el registro de los documentos dados de baja.
    val bajas: List<BajaDocumental> = emptyList(),
    val propuestaExpediente: PropuestaExpediente? = null,
    val revisionesExpediente: List<PropuestaExpediente> = emptyList()
) {
    fun registrar(entidad: String, accion: String, motivo: String, antes: String, despues: String, responsable: String) =
        copy(cambios = cambios + CambioAdministrativo(UUID.randomUUID().toString(),
            responsable, LocalDateTime.now().toString(), entidad, accion, motivo, antes, despues))
}

// Comparte el mismo expediente entre las pantallas.
