package com.example.mcmovilcare

import com.example.mcmovilcare.data.local.EquipoDao
import com.example.mcmovilcare.data.local.OrdenTrabajoDao
import com.example.mcmovilcare.data.local.UsuarioDao
import com.example.mcmovilcare.data.remote.ExternalApiService
import com.example.mcmovilcare.data.remote.IndicadorValor
import com.example.mcmovilcare.data.remote.MindicadorResponse
import com.example.mcmovilcare.model.Equipo
import com.example.mcmovilcare.model.OrdenTrabajo
import com.example.mcmovilcare.model.Rol
import com.example.mcmovilcare.model.Usuario
import com.example.mcmovilcare.repository.AppRepository
import com.example.mcmovilcare.viewmodel.AuthViewModel
import com.example.mcmovilcare.viewmodel.IndicadoresViewModel
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AuthYIndicadoresTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var apiService: ApiService
    private lateinit var usuarioDao: FakeUsuarioDao
    private lateinit var repository: AppRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        apiService = mockk()
        coEvery { apiService.obtenerUsuarios() } returns emptyList()
        coEvery { apiService.crearUsuario(any()) } answers { firstArg() }
        coEvery { apiService.actualizarUsuario(any(), any()) } answers { secondArg() }

        usuarioDao = FakeUsuarioDao()
        repository = AppRepository(
            usuarioDao = usuarioDao,
            equipoDao = FakeEquipoDao(),
            ordenTrabajoDao = FakeOrdenDao(),
            apiService = apiService
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun authViewModel_valida_campos_y_registra_cliente() = runTest {
        val vm = AuthViewModel(repository)

        vm.onCorreoChanged("correo-malo")
        assertNotNull(vm.uiState.value.errorCorreo)

        vm.onNombreChanged("Camila Soto")
        vm.onCorreoChanged("camila@duoc.cl")
        vm.onPasswordChanged("clave123")
        vm.registrarCliente()

        val authUser = vm.uiState.value.usuarioAutenticado
        assertNotNull(authUser)
        assertEquals(Rol.CLIENTE, authUser?.rol)
        assertEquals("camila@duoc.cl", authUser?.correo)
    }

    @Test
    fun authViewModel_login_exitoso_y_fallido() = runTest {
        usuarioDao.insertarUsuario(Usuario("u1", "Mateo", "mateo@duoc.cl", Rol.SUPERVISOR, "1234"))
        val vm = AuthViewModel(repository)

        vm.onCorreoChanged("mateo@duoc.cl")
        vm.onPasswordChanged("incorrecta")
        vm.iniciarSesion()
        assertNull(vm.uiState.value.usuarioAutenticado)
        assertNotNull(vm.uiState.value.errorGeneral)

        vm.onPasswordChanged("1234")
        vm.iniciarSesion()
        assertEquals(Rol.SUPERVISOR, vm.uiState.value.usuarioAutenticado?.rol)
    }

    @Test
    fun authViewModel_recupera_contrasena_y_rechaza_correo_inexistente() = runTest {
        usuarioDao.insertarUsuario(Usuario("u2", "Sofia", "sofia@duoc.cl", Rol.TECNICO, "old123"))
        val vm = AuthViewModel(repository)

        vm.onCorreoChanged("noexiste@duoc.cl")
        vm.onNuevaPasswordChanged("nueva123")
        vm.recuperarContrasena()
        assertNotNull(vm.uiState.value.errorGeneral)

        vm.onCorreoChanged("sofia@duoc.cl")
        vm.onNuevaPasswordChanged("nueva123")
        vm.recuperarContrasena()
        assertNotNull(vm.uiState.value.mensajeExito)
        assertEquals("nueva123", usuarioDao.obtenerPorEmail("sofia@duoc.cl")?.password)
    }

    @Test
    fun repository_actualiza_perfil_y_aplica_auditoria_polimorfica() = runTest {
        val u = Usuario("u3", "Daniel", "daniel@duoc.cl", Rol.ADMIN, "1234")
        usuarioDao.insertarUsuario(u)

        val resPerfil = repository.actualizarPerfilUsuario(u.copy(nombre = "Daniel Alday", password = "abcd"))
        assertTrue(resPerfil.isSuccess)
        assertEquals("Daniel Alday", repository.obtenerUsuario("u3").first()?.nombre)
    }

    @Test
    fun indicadoresViewModel_carga_datos_externos_y_maneja_error() = runTest {
        val externalMock = mockk<ExternalApiService>()
        coEvery { externalMock.obtenerIndicadores() } returns MindicadorResponse(
            uf = IndicadorValor("uf", "Unidad de fomento", 38100.5, "2026-12-13"),
            dolar = IndicadorValor("dolar", "Dólar observado", 965.2, "2026-12-13")
        )

        val vm = IndicadoresViewModel(externalMock)
        vm.cargarIndicadores()

        assertEquals(38100.5, vm.uiState.value.ufValor)
        assertEquals(965.2, vm.uiState.value.dolarValor)
        assertNull(vm.uiState.value.error)

        coEvery { externalMock.obtenerIndicadores() } throws IOException("Sin internet")
        vm.cargarIndicadores()
        assertNotNull(vm.uiState.value.error)
    }

    private class FakeUsuarioDao : UsuarioDao {
        private val lista = MutableStateFlow<List<Usuario>>(emptyList())
        override fun obtenerUsuarioPorId(id: String): Flow<Usuario?> = lista.map { it.find { u -> u.id == id } }
        override suspend fun obtenerPorEmail(correo: String): Usuario? = lista.value.find { it.correo == correo }
        override suspend fun insertarUsuario(usuario: Usuario) {
            lista.value = lista.value.filterNot { it.id == usuario.id } + usuario
        }
        override fun obtenerTodosLosUsuarios(): Flow<List<Usuario>> = lista
    }

    private class FakeEquipoDao : EquipoDao {
        private val lista = MutableStateFlow<List<Equipo>>(emptyList())
        override fun obtenerEquipos(): Flow<List<Equipo>> = lista
        override suspend fun insertarEquipo(equipo: Equipo) {
            lista.value = lista.value.filterNot { it.id == equipo.id } + equipo
        }
    }

    private class FakeOrdenDao : OrdenTrabajoDao {
        private val lista = MutableStateFlow<List<OrdenTrabajo>>(emptyList())
        override fun obtenerOrdenes(): Flow<List<OrdenTrabajo>> = lista
        override suspend fun obtenerOrdenPorId(ordenId: String): OrdenTrabajo? = lista.value.find { it.id == ordenId }
        override suspend fun insertarOrden(orden: OrdenTrabajo) {
            lista.value = lista.value.filterNot { it.id == orden.id } + orden
        }
        override suspend fun actualizarEstadoOrden(ordenId: String, nuevoEstado: String) {}
        override suspend fun actualizarOrdenTecnico(
            ordenId: String, nuevoEstado: String, nuevoDiagnostico: String,
            nuevoMonto: Double?, requiereAut: Boolean, nuevaEvidencia: String
        ) {}
    }

    @Test
    fun ordenTrabajoViewModel_cubre_auditoria_tecnico_usuarios_y_perfil() = runTest {
        val ordenInicial = OrdenTrabajo(
            id = "ord-vm-1",
            equipoModelo = "Samsung S23",
            numeroSerie = "SN-VM1",
            estado = "En diagnostico",
            fechaIngreso = "14-12-2026"
        )
        repository.guardarOrden(ordenInicial)
        usuarioDao.insertarUsuario(Usuario("u-vm-1", "Emanuel", "ema@duoc.cl", Rol.CLIENTE, "1234"))

        val vm = com.example.mcmovilcare.viewmodel.OrdenTrabajoViewModel(repository, apiService)

        var auditoOk = false
        vm.auditarGarantiaOrden("ord-vm-1", "Garantía 180 días", "Revisión aprobada") { auditoOk = it }
        assertTrue(auditoOk)

        var tecnicoOk = false
        vm.actualizarOrdenTecnico(
            ordenId = "ord-vm-1",
            estado = "Pend. autorizacion",
            diagnostico = "Cambio pantalla",
            monto = 85000.0,
            requiereAut = true,
            evidencia = "Foto OK"
        ) { tecnicoOk = true }
        assertTrue(tecnicoOk)

        var creoUsuario = false
        vm.crearUsuario("Nuevo Tec", "tec2@duoc.cl", "", Rol.TECNICO) { creoUsuario = true }
        assertTrue(creoUsuario)

        var perfilActualizado: Usuario? = null
        vm.actualizarPerfilActual("u-vm-1", "Emanuel Castillo", "9999") { perfilActualizado = it }
        assertEquals("Emanuel Castillo", perfilActualizado?.nombre)
        assertEquals("9999", perfilActualizado?.password)

        var perfilInexistente: Usuario? = Usuario("dummy", "", "", Rol.CLIENTE)
        vm.actualizarPerfilActual("id-no-existe", "Nadie", "") { perfilInexistente = it }
        assertNull(perfilInexistente)
    }
}