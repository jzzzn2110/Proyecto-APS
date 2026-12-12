package cl.fourpeople.aps.ui.state

import cl.fourpeople.aps.domain.model.DocumentoRequerido

sealed interface EstadoCatalogo {
    data object Cargando:EstadoCatalogo
    data class Datos(val documentos:List<DocumentoRequerido>):EstadoCatalogo
    data class Error(val mensaje:String):EstadoCatalogo
}
