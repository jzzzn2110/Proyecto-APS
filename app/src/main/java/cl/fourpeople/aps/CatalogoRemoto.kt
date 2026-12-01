package cl.fourpeople.aps

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

/** Servicio de prueba público: estos registros no son documentos de funcionarios. */
data class DocumentoRemoto(val id: Int, val title: String, val body: String)

/** Nombres de demostración de APS; no son traducciones de los títulos del servicio. */
fun DocumentoRemoto.nombreDemostracion(): String = when (id) {
    1 -> "Contrato laboral"
    2 -> "Certificado de capacitación"
    3 -> "Solicitud de permiso"
    else -> "Documento de ejemplo $id"
}

interface DocumentosApiService {
    @GET("posts")
    suspend fun listar(@Query("_limit") limite: Int = 3): List<DocumentoRemoto>
}

class CatalogoRepository(private val api: DocumentosApiService) {
    suspend fun listar() = api.listar()
}

sealed interface EstadoCatalogo {
    data object Cargando : EstadoCatalogo
    data class Datos(val documentos: List<DocumentoRemoto>) : EstadoCatalogo
    data object Error : EstadoCatalogo
}

class CatalogoViewModel : ViewModel() {
    private val repository = CatalogoRepository(Retrofit.Builder()
        .baseUrl("https://jsonplaceholder.typicode.com/")
        .addConverterFactory(GsonConverterFactory.create()).build()
        .create(DocumentosApiService::class.java))
    private val mutableEstado = MutableStateFlow<EstadoCatalogo>(EstadoCatalogo.Cargando)
    val estado = mutableEstado.asStateFlow()
    private var cargando = false
    init { cargar() }
    fun cargar() {
        if (cargando) return
        cargando = true
        viewModelScope.launch {
            mutableEstado.value = EstadoCatalogo.Cargando
            try { mutableEstado.value = EstadoCatalogo.Datos(repository.listar()) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutableEstado.value = EstadoCatalogo.Error }
            finally { cargando = false }
        }
    }
}

@Composable
fun CatalogoRemoto(vm: CatalogoViewModel = viewModel()) {
    val estado by vm.estado.collectAsState()
    Text("Documentos de ejemplo · API de prueba", style = MaterialTheme.typography.titleMedium)
    Text("Catálogo ficticio adaptado a APS, sin información personal del expediente.")
    when (val actual = estado) {
        EstadoCatalogo.Cargando -> CircularProgressIndicator()
        EstadoCatalogo.Error -> {
            Text("No se pudo consultar el catálogo. Comprueba tu conexión.")
            Button(onClick = vm::cargar) { Text("Reintentar") }
        }
        is EstadoCatalogo.Datos -> {
            if (actual.documentos.isEmpty()) Text("No hay documentos de ejemplo.")
            actual.documentos.forEach { Text("${it.id}. ${it.nombreDemostracion()}") }
            TextButton(onClick = vm::cargar) { Text("Actualizar catálogo") }
        }
    }
}
