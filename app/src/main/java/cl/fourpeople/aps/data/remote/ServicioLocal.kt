package cl.fourpeople.aps.data.remote

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ServicioLocal {
    // adb reverse conecta este puerto del emulador con el servidor local del PC.
    const val BASE_URL="http://127.0.0.1:8765/"
    val api:DocumentosApiService by lazy {
        Retrofit.Builder().baseUrl(BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(DocumentosApiService::class.java)
    }
}
