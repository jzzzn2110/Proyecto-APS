package cl.fourpeople.aps.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.fourpeople.aps.data.remote.ServicioLocal
import cl.fourpeople.aps.data.repository.CatalogoRepository
import cl.fourpeople.aps.ui.state.EstadoCatalogo
import cl.fourpeople.aps.ui.viewmodel.CatalogoViewModel

@Composable fun PantallaCatalogoRemoto(onVolver:()->Unit) {
    val vm:CatalogoViewModel=viewModel(factory=object:ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST") override fun <T:ViewModel> create(modelClass:Class<T>):T = CatalogoViewModel(CatalogoRepository(ServicioLocal.api)) as T
    })
    val estado by vm.estado.collectAsStateWithLifecycle()
    LaunchedEffect(vm){vm.cargar()}
    BackHandler {onVolver()}
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Documentos requeridos",style=MaterialTheme.typography.headlineMedium)
        Text("Consulta los antecedentes que puedes presentar y cómo se revisan.")
        OutlinedButton(onClick=onVolver){Text("Volver")}
        Crossfade(estado,label="Estado de la consulta") { actual ->
            when(actual) {
                EstadoCatalogo.Cargando -> Column(Modifier.testTag("api-cargando")) {CircularProgressIndicator();Text("Consultando documentos…")}
                is EstadoCatalogo.Error -> Column(Modifier.testTag("api-error"),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(actual.mensaje,color=MaterialTheme.colorScheme.error)
                    Button(onClick=vm::cargar){Text("Reintentar")}
                }
                is EstadoCatalogo.Datos -> Column(Modifier.testTag("api-datos"),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    if(actual.documentos.isEmpty())Text("No hay documentos requeridos en este momento.")
                    actual.documentos.forEach { d -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                        Text(d.nombre,style=MaterialTheme.typography.titleMedium);Text(d.categoria);Spacer(Modifier.height(8.dp));Text(d.descripcion)
                    } } }
                    TextButton(onClick=vm::cargar){Text("Actualizar consulta")}
                }
            }
        }
    }
}
