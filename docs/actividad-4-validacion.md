# Actividad 4 — Registro de validación

## Bloque 3 — Sincronización
Pruebas manuales informadas por el desarrollador: 10/10 aprobadas.
- Sincronización inicial, creación, modificación y eliminación online.
- Creación y modificación offline, reconexión automática, ausencia de duplicados.
- Aislamiento de cuentas y recuperación desde un segundo emulador.

### Pruebas automatizadas QA
Resultados de consola e informes XML aportados por el desarrollador:
| Grupo | Clases | Pruebas registradas | Fallos | Errores |
| --- | ---: | ---: | ---: | ---: |
| Unitarias | 14 | 78 | 0 | 0 |
| Instrumentadas | 15 | 74 | 0 | 0 |
| Total | 29 | 152 | 0 | 0 |

La salida compartida no muestra los valores de skipped. Ejecución específica MotorFirestoreTest: BUILD SUCCESSFUL (1m 3s), siete casos registrados sin fallos ni errores. Regresión instrumentada: BUILD SUCCESSFUL (1m 53s), Pixel 7 Android 15. Unitarias: BUILD SUCCESSFUL (2s), tareas UP-TO-DATE.
Commit de pruebas: 4940e366ad773b23dbb903cbceeea416326de607.
Esquema Room v3 incorporado en b0866a58.
La fuente Firestore simulada permite comprobar reintentos y cancelación de corrutinas; no demuestra que el SDK cancele una escritura remota ya iniciada.

## Bloque 4 — Seguridad y distribución
Versión: 1.4.0 (versionCode 4).
Release firmado: 15/15 validaciones manuales aprobadas según el desarrollador: compilación, firma y verificación, instalación, inicio, autenticación, persistencia de datos, recuperación Firestore, creación, modificación, eliminación, creación offline, reconexión, aislamiento y persistencia de sesión.
Pixel 6 Android 17. Optimización Release deshabilitada en 77c68a9 para resolver el cierre observado por IllegalAccessError; causa interna exacta no determinada.
Simulador de reglas: lectura propia permitida; anónima y ajena denegadas (resultados previos informados).
Evidencias del APK definitivo registradas abajo. Pendiente documental: confirmar pruebas omitidas si las hubiera y fecha exacta de ejecución de las pruebas manuales Release.
Nunca subir claves ni contraseñas al repositorio.

### Auditoría de reglas Firestore — 2026-12-12
Resultados informados por el desarrollador mediante el simulador: 15/15 aprobados.

| Operación | Propietario | Otro usuario | Sin autenticar |
| --- | --- | --- | --- |
| Lectura | Permitida | Denegada | Denegada |
| Creación | Permitida | Denegada | Denegada |
| Actualización | Permitida | Denegada | Denegada |
| Eliminación | Permitida | Denegada | Denegada |

Tres casos adicionales aprobados: rechazo de título inválido, categoría inválida y UUID inválido.
No se modificaron las reglas ni los datos reales durante esta actualización documental. La revisión estática identificó validación incompleta de tipos opcionales y rangos de coordenadas; quedan como mejoras pendientes, no cubiertas por estos 15 escenarios. Los resultados del simulador fueron comunicados por el desarrollador, no ejecutados independientemente desde GitHub.

### Evidencia del APK firmado definitivo — 2026-12-12
Resultados de PowerShell y apksigner aportados por el desarrollador.
- Archivo: app/release/app-release.apk
- Versión 1.4.0, versionCode 4 (configuración del proyecto).
- Tamaño: 37636081 bytes.
- Última modificación local: 2026-12-12 00:12:52.
- SHA256 del archivo: 1D7577BFDA9314FAF96631970633293CB6DCFF8830BA2151ED0DE808C6CA91BE
- apksigner (build-tools 36.0.0): Verifies; esquema v2 verdadero; v1, v3, v3.1 y v4 falsos; un firmante; RSA 2048 bits.
- SHA256 del certificado: ec9dc68c455753572ddd3d5f893839d9c4f878f40495a64d635c3f0367462dc9
- Advertencias Java de acceso nativo no bloqueantes.
- Bloque 4: validaciones previstas y evidencias de distribución completadas según resultados informados. El APK no fue inspeccionado independientemente desde GitHub. Las mejoras de seguridad opcionales y la confirmación de skipped quedan documentadas como limitaciones.
