package cl.fourpeople.aps.ui.navigation

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import cl.fourpeople.aps.MainActivity
import cl.fourpeople.aps.data.local.DatosSolicitudes
import cl.fourpeople.aps.security.ControlAcceso

@Composable
fun NavegacionFuncionario(actual: String, onNavegar: (String) -> Unit) {
    // Cada destino corresponde al nombre de pantalla que maneja MainActivity.
    val destinos = listOf("inicio", "documentos", "solicitudes", "avisos")
    val nombres = listOf("Inicio", "Documentos", "Solicitudes", "Avisos")
    val iconos = listOf(android.R.drawable.ic_menu_view, android.R.drawable.ic_menu_agenda,
        android.R.drawable.ic_menu_today, android.R.drawable.ic_dialog_info)
    val contexto = androidx.compose.ui.platform.LocalContext.current
    val sinLeer = ControlAcceso.avisos(contexto).count { it.id !in DatosSolicitudes.estado.avisosLeidos }
    NavigationBar(containerColor = Color.White) {
        destinos.forEachIndexed { indice, destino ->
            NavigationBarItem(
                selected = actual == destino,
                enabled = when (destino) {
                    "documentos" -> ControlAcceso.puede(contexto, "documentos.propios", propio = true)
                    "solicitudes" -> ControlAcceso.puede(contexto, "solicitudes.propias", propio = true)
                    else -> true
                },
                // Evita volver a navegar si el funcionario pulsa la sección que ya está abierta.
                onClick = { if (actual != destino) onNavegar(destino) },
                icon = {
                    BadgedBox(badge = {
                        // Muestra el contador de avisos sin leer, limitado a 99 para que quepa en la insignia.
                        if (destino == "avisos" && sinLeer > 0) {
                            Badge { androidx.compose.material3.Text(sinLeer.coerceAtMost(99).toString()) }
                        }
                    }) {
                        Icon(painterResource(iconos[indice]), contentDescription = null)
                    }
                },
                label = { Text(nombres[indice], fontSize = 10.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color(0xFF115D55),
                    selectedTextColor = Color(0xFF115D55),
                    indicatorColor = Color(0xFFDDEFE6)
                )
            )
        }
    }
}
