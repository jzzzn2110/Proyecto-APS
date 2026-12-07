package cl.fourpeople.aps.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.dp
import cl.fourpeople.aps.domain.rules.EstadoSolicitud
import cl.fourpeople.aps.domain.rules.SolicitudFuncionario
import cl.fourpeople.aps.ui.screens.fechaSolicitud
import cl.fourpeople.aps.ui.viewmodel.SolicitudesViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable fun AccionesSolicitud(s:SolicitudFuncionario,vm:SolicitudesViewModel,onActualizada:()->Unit) {
    // La UI ofrece estas acciones solo mientras está pendiente de revisión.
    // El Repository vuelve a comprobar el estado antes de escribir en la base.
    if(s.estado!=EstadoSolicitud.EN_REVISION)return
    var editar by rememberSaveable(s.id){mutableStateOf(false)}
    var eliminar by rememberSaveable(s.id){mutableStateOf(false)}
    var motivo by rememberSaveable(s.id){mutableStateOf(s.motivo)}
    var desde by rememberSaveable(s.id){mutableStateOf(fechaSolicitud(s.desde))}
    var hasta by rememberSaveable(s.id){mutableStateOf(fechaSolicitud(s.hasta))}
    var ocupado by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf<String?>(null)}
    val alcance=rememberCoroutineScope()
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        TextButton(onClick={error=null;editar=true}){Text("Editar solicitud")}
        TextButton(onClick={error=null;eliminar=true}){Text("Eliminar solicitud")}
    }
    if(editar || eliminar) AlertDialog(onDismissRequest={if(!ocupado){editar=false;eliminar=false}},
        title={Text(if(editar)"Editar solicitud" else "Eliminar solicitud")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if(editar){
                OutlinedTextField(desde,{desde=it},label={Text("Desde DD/MM/AAAA")},enabled=!ocupado)
                OutlinedTextField(hasta,{hasta=it},label={Text("Hasta DD/MM/AAAA")},enabled=!ocupado)
                OutlinedTextField(motivo,{motivo=it},label={Text("Motivo")},enabled=!ocupado)
            }else Text("Se eliminará esta solicitud en revisión. La acción quedará en la auditoría.")
            error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
        }},confirmButton={Button(enabled=!ocupado,onClick={ocupado=true;error=null;alcance.launch {
            try {
                if(editar){val f=DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT)
                    vm.editar(s.copy(desde=LocalDate.parse(desde.trim(),f).toString(),hasta=LocalDate.parse(hasta.trim(),f).toString(),motivo=motivo.trim()))
                }else vm.eliminar(s.id)
                editar=false;eliminar=false;onActualizada()
            }catch(e:CancellationException){throw e}catch(e:Exception){error=e.message?:"No se pudo completar la operación."}finally{ocupado=false}
        }}){Text(if(editar)"Guardar cambios" else "Confirmar eliminación")}},
        dismissButton={TextButton(enabled=!ocupado,onClick={editar=false;eliminar=false}){Text("Cancelar")}})
}
