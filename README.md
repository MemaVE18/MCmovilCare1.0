# MCmovil Care

## Descripcion del Proyecto
Aplicacion movil nativa para Android desarrollada en Kotlin para la empresa MCmovil SpA. Este MVP centraliza la gestion de ordenes de trabajo, equipos registrados, diagnosticos tecnicos, autorizacion de presupuestos y garantias de soporte de hardware, operando de forma independiente al sistema interno Gestioo.

El proyecto implementa el patron de arquitectura MVVM (Model-View-ViewModel) junto con principios de POO (clases, herencia y polimorfismo mediante `BaseRepository` y `AccionOrden`), combinando vistas en XML y Jetpack Compose, persistencia local con Room (SQLite), backend propio en FastAPI y consumo de API REST con Retrofit.

## Integrantes
- Daniel Ignacio Alday Troncoso
- Emanuel Castillo

## Funcionalidades Implementadas
- **Autenticacion y 4 Roles:** Inicio de sesion con correo/contrasena y cuenta de Google (Credential Manager), registro de clientes, recuperacion de contrasena, edicion de perfil (`PerfilDialog`), persistencia de sesion mediante `SharedPreferences` y redireccion automatica segun cuatro perfiles (`Cliente`, `Tecnico`, `Admin`, `Supervisor`).
- **Perfil Cliente:** Visualizacion reactiva de equipos en reparacion, revision de detalle de ordenes, aprobacion o rechazo de presupuestos, visualizacion de indicadores economicos (UF/Dolar) y descarga de orden de servicio en formato PDF.
- **Perfil Tecnico:** Registro de nuevos equipos mediante lectura de codigos QR/SKU con camara (Google ML Kit y autocompletado con `SkuCatalogo`) y actualizacion en tiempo real de diagnosticos, montos, evidencias y estados de las ordenes.
- **Perfil Supervisor:** Auditoria de calidad y condiciones de garantia sobre las ordenes de trabajo, junto con resumen de ordenes listas y en proceso.
- **Perfil Administrador:** Creacion de nuevos usuarios con asignacion de rol, catalogo activo de servicios/repuestos y supervision global del historial de usuarios y ordenes.
- **Persistencia Local (Room):** Almacenamiento en SQLite con sincronizacion reactiva mediante `Flow` y corrutinas para tablas de Usuarios, Equipos y Ordenes de Trabajo.
- **Recursos Nativos:** Solicitud de permisos en tiempo de ejecucion, notificaciones locales en la barra de estado, escaneo con camara, generacion nativa de documentos PDF y Google Credential Manager.
- **Conexion a Red:** Consumo y sincronizacion con backend propio en FastAPI (SQLite) y consumo de API externa publica (`mindicador.cl`) configurados mediante Retrofit y Gson.

## Endpoints API REST

### Backend Propio (FastAPI + SQLite)
- **URL Base (emulador Android):** `[http://10.0.2.2:8000/](http://10.0.2.2:8000/)`
  - `GET /ordenes` — Lista todas las ordenes de trabajo.
  - `POST /ordenes` — Crea una nueva orden de trabajo.
  - `PUT /ordenes/{id}` — Actualiza estado, diagnostico, garantia o autorizacion de una orden.
  - `DELETE /ordenes/{id}` — Elimina una orden de trabajo.
  - `GET /usuarios` — Lista los usuarios registrados.
  - `POST /usuarios` — Registra un nuevo usuario.
  - `PUT /usuarios/{id}` — Actualiza datos de un usuario o su contrasena.
  - `DELETE /usuarios/{id}` — Elimina un usuario.
  - `GET /equipos` — Lista los equipos registrados.
  - `POST /equipos` — Registra un nuevo equipo.
  - `PUT /equipos/{id}` — Actualiza los datos de un equipo.
  - `DELETE /equipos/{id}` — Elimina un equipo.

### API Externa Publica (mindicador.cl)
- **URL Base:** `[https://mindicador.cl/](https://mindicador.cl/)`
  - `GET /api` — Obtiene el valor actual del Dolar observado y la UF para mostrarlos en `IndicadoresCard`, sin interferir con los microservicios propios ni con Room.

## APK Firmado y Keystore (.jks)
- **Ubicacion del keystore (`.jks`):** `app/mcmovilcare-release.jks` (configurado en `app/build.gradle.kts` dentro de `signingConfigs.release`).
- **Ubicacion del APK firmado:** `app/build/outputs/apk/release/app-release.apk` (generado con `.\gradlew assembleRelease`).

## Pasos para Ejecutar

### Backend (FastAPI)
1. Abrir una terminal en la raiz del proyecto y entrar a la carpeta `backend`:
   ```powershell
   cd backend
   pip install -r requirements.txt
   python -m uvicorn main:app --host 0.0.0.0 --port 8000 --reload
   ```
2. Al iniciar, se creara automaticamente `mcmovilcare_backend.db` con las tablas y usuarios semilla.

### Aplicacion Movil (Android Studio)
1. Abrir Android Studio y seleccionar **Clone** (o **Get from VCS**).
2. Copiar la URL `[https://github.com/MemaVE18/MCmovilCare1.0.git](https://github.com/MemaVE18/MCmovilCare1.0.git)`, pegarla en el apartado de clonacion y seleccionar la carpeta de destino.
3. Esperar a que Gradle descargue las dependencias y termine la sincronizacion (**Sync Project with Gradle Files**).
4. Configurar un emulador o conectar un dispositivo fisico con **Android 7.0 (API 24)** o superior.
5. Presionar el boton **Run 'app'** (`Shift + F10`) en Android Studio.
6. Para pruebas rapidas en el login sin crear usuarios previos, ingresar con:
  - **Admin:** `admin@duoc.cl` / `1234`
  - **Tecnico:** `tecnico@duoc.cl` / `1234`
  - **Cliente:** `cliente@duoc.cl` / `1234`
  - **Supervisor:** `supervisor@duoc.cl` / `1234`

## Testing
1. **Pruebas unitarias (sin emulador):** en la terminal de la raiz del proyecto ejecutar `.\gradlew testDebugUnitTest` (29 pruebas con JUnit, MockK y Coroutines Test).
2. **Pruebas instrumentadas (con emulador o dispositivo encendido):** en el panel izquierdo, dirigirse a `app > src > androidTest > java > com.example.mcmovilcare`, hacer clic derecho y seleccionar **Run 'Tests in 'com.example.mcmovilcare''** (19 pruebas con Room in-memory, Espresso y Compose UI Test).

## Visualizar Cobertura del Testing
1. Con el emulador encendido, abrir la pestana **Terminal** en Android Studio en la raiz del proyecto.
2. Ejecutar el comando:
   ```powershell
   .\gradlew createDebugCoverageReport
   ```

## Evidencia de Trabajo Colaborativo
- **Repositorio Git:** `[https://github.com/MemaVE18/MCmovilCare1.0.git](https://github.com/MemaVE18/MCmovilCare1.0.git)`
- Para visualizar el historial y la distribucion de commits por integrante:
  ```bash
  git shortlog -sn
  ```