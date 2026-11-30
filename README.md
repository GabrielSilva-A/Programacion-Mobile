# Recordatorios Contextuales — Actividad 3

Aplicación Android en Kotlin desarrollada para Programación Mobile. Esta tercera versión instalable incorpora persistencia local, preferencias de usuario, repositorios, sincronización controlada y funcionamiento offline, manteniendo la interfaz navegable de la Actividad 2.

## Evolución

- Actividad 1: modelos Kotlin y listado de recordatorios de ejemplo.
- Actividad 2: pantallas de listado, creación y detalle, formularios validados, Navigation Compose, ViewModel, UiState y StateFlow; almacenamiento temporal en memoria.
- Actividad 3: DataStore, Room, repositorio local-first y servicio remoto mediante Retrofit y OkHttp.

## Funcionalidades

- Crear, consultar, editar y eliminar recordatorios con categoría, prioridad y estado.
- Conservar registros y preferencias entre sesiones.
- Configurar modo oscuro, visibilidad de completados y orden por fecha o prioridad.
- Crear y modificar registros sin conexión al servicio remoto.
- Consultar operaciones pendientes y sincronizar manualmente desde Configuración.

## Arquitectura y persistencia

```mermaid
flowchart TD
    UI[Compose / Navigation] --> VM[ViewModel / UiState]
    VM --> PR[PreferenciasRepository]
    PR <--> DS[DataStore]
    VM --> RR[RoomRecordatorioRepository]
    RR <--> DB[Room: recordatorios y operaciones pendientes]
    VM --> SR[RepositorioSincronizacion]
    SR --> SY[SincronizadorRecordatorios]
    SY <--> DB
    SY <--> API[RecordatoriosApi]
    API --> HTTP[Retrofit / OkHttp]
    API --> SIM[Servicio simulado]
    DB -->|Flow| RR
    RR -->|Flow / StateFlow| VM
    DS -->|Flow| PR
```

DataStore guarda preferencias simples con claves tipadas y valores predeterminados: modo oscuro desactivado, mostrar completados activado y orden por fecha. Un valor de orden desconocido o un error de lectura de tipo IOException utiliza valores seguros.

Room es la fuente de verdad de los recordatorios. Incluye entidades, DAO con CRUD y consultas Flow, una base de datos de instancia única y esquemas versionados. Las pantallas no acceden directamente a los DAO.

Los modelos de dominio, entidades Room y DTO remotos están separados mediante funciones de mapeo explícitas.

### Sincronización local-first

Las escrituras se aplican primero en Room y se registra la operación pendiente en la misma transacción. El sincronizador procesa la cola en orden, conserva el identificador local y confirma operaciones exitosas. No mantiene transacciones abiertas durante las llamadas HTTP. Las respuestas válidas se incorporan a Room sin sobrescribir cambios locales pendientes; la consulta remota no elimina registros ausentes de la respuesta.

Los errores HTTP 400 y otros errores permanentes se registran sin reintentos automáticos; HTTP 500, timeout y falta de conexión permiten un nuevo intento manual. Los datos locales se conservan. La estrategia evita duplicaciones en el escenario de un único cliente probado; no pretende resolver conflictos entre múltiples dispositivos.

## Tecnologías y requisitos

- Kotlin, Jetpack Compose, Material 3, Navigation Compose, ViewModel, Coroutines y Flow.
- DataStore Preferences, Room, KSP, Retrofit, OkHttp y Gson.
- Android Studio compatible con la configuración Gradle del proyecto, Android SDK 37 para compilar, JDK compatible con el Gradle Wrapper.
- Android mínimo API 28; emulador utilizado: Pixel 7, Android 15 (API 35).
- Python 3 únicamente para ejecutar el servidor HTTP local de QA.

## Configurar y ejecutar

Clonar el repositorio y seleccionar la rama:

```powershell
git clone -b actividad-3 https://github.com/GabrielSilva-A/Programacion-Mobile.git
cd Programacion-Mobile
```

Abrir el proyecto en Android Studio, sincronizar Gradle e iniciar un emulador. En Windows:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

En macOS/Linux utilizar `./gradlew` en lugar de `.\gradlew.bat`. El APK principal se genera en `app/build/outputs/apk/debug/app-debug.apk`.

La variante Debug funciona sin servidor externo: utiliza un servicio simulado persistente en el almacenamiento privado de la aplicación.

### Comunicación HTTP con Retrofit y OkHttp (QA)

En una terminal independiente iniciar el servidor de prueba:

```powershell
py -3 .\tools\servidor_qa.py
```

En macOS/Linux: `python3 tools/servidor_qa.py`.

Comprobar el servidor desde Windows:

```powershell
curl.exe -i http://127.0.0.1:8080/recordatorios
```

Con el emulador iniciado, instalar la variante HTTP:

```powershell
.\gradlew.bat :app:installQa "-PrecordatoriosRemoteBaseUrl=http://10.0.2.2:8080/"
```

La dirección 10.0.2.2 permite al emulador acceder al equipo anfitrión. Abrir la aplicación QA HTTP (paquete `com.example.recordatoriocontextuales.qa.http`) y utilizar Configuración > Sincronizar ahora. La pantalla identifica el servicio activo.

La propiedad Gradle `recordatoriosRemoteBaseUrl` admite una URL HTTPS terminada en / o la URL HTTP local indicada. Consultar `remote.properties.example` como referencia; no se carga automáticamente. No se necesitan credenciales. El servidor Python conserva sus registros únicamente mientras está ejecutándose.

| Variante | Servicio | Paquete |
| --- | --- | --- |
| Debug | Simulado persistente | com.example.recordatoriocontextuales |
| QA sin URL | Simulado persistente | com.example.recordatoriocontextuales.qa |
| QA con URL | Retrofit / OkHttp | com.example.recordatoriocontextuales.qa.http |

## Pruebas

Ejecutar sin la propiedad de URL remota para utilizar QA aislado:

```powershell
.\gradlew.bat :app:testQaUnitTest --rerun-tasks
.\gradlew.bat :app:connectedQaAndroidTest
```

Las pruebas instrumentadas requieren un emulador o dispositivo conectado. La variante QA evita reemplazar la instalación principal durante las pruebas.

Validaciones realizadas:

| Validación | Resultado |
| --- | --- |
| Pruebas unitarias e instrumentadas QA | BUILD SUCCESSFUL |
| Compilación e instalación Debug | BUILD SUCCESSFUL |
| Persistencia de preferencias y CRUD Room después del cierre | Correcta |
| Comunicación HTTP GET, POST, PUT y DELETE | Verificada con servidor local y pruebas |
| Creación y edición con servidor detenido | Datos locales conservados |
| Recuperación manual al reiniciar el servidor | Operaciones confirmadas sin duplicados en el escenario probado |
| HTTP 400, HTTP 500, timeout y error de conexión | Cubiertos mediante pruebas con fallos simulados |

Las pruebas HTTP unitarias utilizan MockWebServer. Las advertencias de sun.misc.Unsafe observadas durante las pruebas no impidieron su ejecución.

## Estructura

Dentro de `app/src/main/java/com/example/recordatoriocontextuales/`:

- `model/`: modelos de dominio y preferencias.
- `data/preferences/`: persistencia DataStore.
- `data/local/`: entidades, DAO, base Room, mapeos y repositorio local.
- `data/remote/`: DTO, mapeos, interfaz API, Retrofit, simulador y resultados remotos.
- `data/sync/`: cola y coordinación de sincronización.
- `ui/` y `navigation/`: pantallas, componentes, ViewModel y navegación.

Las pruebas se encuentran en `app/src/test/` y `app/src/androidTest/`. Los esquemas Room están en `app/schemas/`.

## Alcance académico

MVP de la Actividad 3. La recuperación de conexión se verifica mediante sincronización manual; no se implementa sincronización automática en segundo plano, GPS ni notificaciones. El servidor HTTP local es de prueba, no un servicio de producción.

Repositorio: https://github.com/GabrielSilva-A/Programacion-Mobile
