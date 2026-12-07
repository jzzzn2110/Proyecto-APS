package cl.fourpeople.aps.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.fourpeople.aps.data.repository.CatalogoRepository
import cl.fourpeople.aps.ui.state.EstadoCatalogo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CatalogoViewModel(private val repository:CatalogoRepository):ViewModel() {
    private val mutable=MutableStateFlow<EstadoCatalogo>(EstadoCatalogo.Cargando)
    val estado:StateFlow<EstadoCatalogo> = mutable.asStateFlow()
    private var trabajo:Job?=null
    // Al reintentar, cancelamos la consulta previa para evitar resultados atrasados.
    fun cargar() {
        trabajo?.cancel()
        trabajo=viewModelScope.launch {
            mutable.value=EstadoCatalogo.Cargando
            try { mutable.value=EstadoCatalogo.Datos(repository.cargar()) }
            catch(e:CancellationException){throw e}
            catch(e:Exception){mutable.value=EstadoCatalogo.Error("No se pudieron consultar los documentos requeridos. Comprueba que el servicio local esté iniciado y vuelve a intentar.")}
        }
    }
}
