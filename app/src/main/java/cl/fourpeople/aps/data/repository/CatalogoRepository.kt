package cl.fourpeople.aps.data.repository

import cl.fourpeople.aps.data.remote.DocumentosApiService
import cl.fourpeople.aps.domain.model.DocumentoRequerido

class CatalogoRepository(private val api: DocumentosApiService) {
    suspend fun cargar(): List<DocumentoRequerido> = api.documentos().map { dto ->
        require(!dto.id.isNullOrBlank() && !dto.nombre.isNullOrBlank() && !dto.categoria.isNullOrBlank()) { "El servicio devolvió un documento inválido." }
        DocumentoRequerido(dto.id.trim(),dto.nombre.trim(),dto.categoria.trim(),dto.descripcion.orEmpty())
    }.also { lista -> require(lista.map { it.id }.distinct().size==lista.size) { "El servicio devolvió identificadores repetidos." } }
}
