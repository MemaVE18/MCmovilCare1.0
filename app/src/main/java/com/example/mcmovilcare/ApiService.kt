package com.example.mcmovilcare

import com.example.mcmovilcare.model.Equipo
import com.example.mcmovilcare.model.OrdenTrabajo
import com.example.mcmovilcare.model.Usuario
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface ApiService {
    @GET("ordenes")
    suspend fun obtenerOrdenes(): List<OrdenTrabajo>

    @POST("ordenes")
    suspend fun crearOrden(@Body orden: OrdenTrabajo): OrdenTrabajo

    @PUT("ordenes/{id}")
    suspend fun actualizarOrden(@Path("id") id: String, @Body orden: OrdenTrabajo): OrdenTrabajo

    @DELETE("ordenes/{id}")
    suspend fun eliminarOrden(@Path("id") id: String)

    @GET("usuarios")
    suspend fun obtenerUsuarios(): List<Usuario>

    @POST("usuarios")
    suspend fun crearUsuario(@Body usuario: Usuario): Usuario

    @PUT("usuarios/{id}")
    suspend fun actualizarUsuario(@Path("id") id: String, @Body usuario: Usuario): Usuario

    @DELETE("usuarios/{id}")
    suspend fun eliminarUsuario(@Path("id") id: String)

    @GET("equipos")
    suspend fun obtenerEquipos(): List<Equipo>

    @POST("equipos")
    suspend fun crearEquipo(@Body equipo: Equipo): Equipo

    @PUT("equipos/{id}")
    suspend fun actualizarEquipo(@Path("id") id: String, @Body equipo: Equipo): Equipo

    @DELETE("equipos/{id}")
    suspend fun eliminarEquipo(@Path("id") id: String)
}

object RetrofitClient {
    private const val BASE_URL = "http://10.0.2.2:8000/"

    @Volatile
    private var overrideService: ApiService? = null

    private val defaultService: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    val apiService: ApiService
        get() = overrideService ?: defaultService

    fun setApiServiceForTesting(service: ApiService?) {
        overrideService = service
    }
}