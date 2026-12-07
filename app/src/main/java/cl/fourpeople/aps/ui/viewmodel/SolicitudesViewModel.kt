package cl.fourpeople.aps.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import cl.fourpeople.aps.data.local.DatosSolicitudes
import cl.fourpeople.aps.data.repository.SolicitudesRepository
import cl.fourpeople.aps.domain.rules.SolicitudFuncionario
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * Expone el estado de Room a Compose y delega las escrituras en el Repository.
 * NonCancellable permite terminar una escritura iniciada si se abandona la pantalla;
 * evita interrumpirla entre la actualización de Room y la publicación del JSON.
 */
class SolicitudesViewModel(private val contexto:Context,private val repository:SolicitudesRepository):ViewModel() {
    val solicitudes:StateFlow<List<SolicitudFuncionario>> = repository.observar().stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),DatosSolicitudes.estado.solicitudes)
    suspend fun enviar(solicitud:SolicitudFuncionario)=withContext(NonCancellable){repository.enviar(contexto,solicitud)}
    suspend fun editar(solicitud:SolicitudFuncionario)=withContext(NonCancellable){repository.editar(contexto,solicitud)}
    suspend fun eliminar(id:String)=withContext(NonCancellable){repository.eliminarPendiente(contexto,id)}
    suspend fun resolver(perfil:String,id:String,aprobar:Boolean,respuesta:String)=withContext(NonCancellable){repository.resolver(contexto,perfil,id,aprobar,respuesta)}
}
