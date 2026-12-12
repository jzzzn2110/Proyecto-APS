package cl.fourpeople.aps.domain.model

import androidx.compose.material3.*
import androidx.compose.runtime.*
import java.time.LocalDateTime
import java.util.UUID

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
