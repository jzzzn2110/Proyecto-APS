package cl.fourpeople.aps
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

/** DTO del microservicio local, cuyos datos son exclusivamente sintéticos. */
data class DocumentoRemotoDto(val id: String?=null,val nombre: String?=null,val categoria: String?=null,val descripcion: String?=null)
data class DocumentoRequerido(val id:String,val nombre:String,val categoria:String,val descripcion:String)
interface DocumentosApiService { @GET("documentos") suspend fun documentos(): List<DocumentoRemotoDto> }
class CatalogoRepository(private val api: DocumentosApiService) {
    suspend fun cargar(): List<DocumentoRequerido> = api.documentos().map { dto ->
        require(!dto.id.isNullOrBlank() && !dto.nombre.isNullOrBlank() && !dto.categoria.isNullOrBlank()) { "El servicio devolvió un documento inválido." }
        DocumentoRequerido(dto.id.trim(),dto.nombre.trim(),dto.categoria.trim(),dto.descripcion.orEmpty())
    }.also { lista -> require(lista.map { it.id }.distinct().size==lista.size) { "El servicio devolvió identificadores repetidos." } }
}
object ServicioLocal {
    // adb reverse conecta este puerto del emulador con el servidor local del PC.
    const val BASE_URL="http://127.0.0.1:8765/"
    val api:DocumentosApiService by lazy {
        Retrofit.Builder().baseUrl(BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(DocumentosApiService::class.java)
    }
}
sealed interface EstadoCatalogo {
    data object Cargando:EstadoCatalogo
    data class Datos(val documentos:List<DocumentoRequerido>):EstadoCatalogo
    data class Error(val mensaje:String):EstadoCatalogo
}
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
