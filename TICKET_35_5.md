# Ticket 35.5 — Torno automático simulado con cámara

Fecha: 29/10/2026. Tiempo de trabajo: no registrado.

## Revisión del QR

Se revisan `CodigoQr`, `Usuario`, el índice único de `codigoQr` y `UsuarioDao.buscarPorCodigoQr` antes de implementar el torno. El contenido actual es `gymmanager:qr:` seguido de un UUID aleatorio generado con `UUID.randomUUID()`. No contiene nombre, correo, identificador correlativo, rol ni estado de bono.

El lector exige formato válido y coincidencia exacta con un código guardado en Room. Crear otro UUID o escribir un correo no identifica a ningún cliente. No se modifica el formato, la generación ni los QR ya asignados.

El QR es una credencial estática: una fotografía de un QR válido puede utilizarse como el original. No demuestra la identidad física de quien lo presenta. No se implementan códigos dinámicos, biometría ni sincronización entre dispositivos.

## Funcionamiento

- Administración dispone del botón «Torno / Control de acceso». La Activity no está exportada y comprueba la sesión de administrador antes de iniciar la cámara. El gestor vuelve a comprobarla al registrar, sin confiar en el rol recibido desde la interfaz.
- CameraX muestra la cámara trasera, con alternativa frontal si no existe trasera. ML Kit analiza solo QR, incluyendo posibles códigos todavía no descifrados. El modelo está incluido en el APK; no necesita descargarlo al escanear. Las imágenes se procesan en memoria y no se guardan.
- Se pide el permiso de cámara mediante el diálogo normal de Android. Denegarlo o no poder iniciar la cámara mantiene el torno cerrado y muestra una explicación. No se desactivan protecciones del dispositivo.
- Un QR de cliente conocido con cuenta ACTIVA y bono activo en el día local permite el acceso. Se conserva el inicio inclusivo y fin exclusivo del bono. Un administrador no puede usar su QR como cliente. Un bono futuro o una renovación futura sin bono vigente no autorizan el paso.
- El primer movimiento permitido es ENTRADA. El siguiente es SALIDA, después ENTRADA, etc. Se utiliza el identificador del último movimiento para determinar el orden, incluso si cambia el reloj del dispositivo.
- Se muestra automáticamente «ACCESO PERMITIDO — TORNO ABIERTO» o «ACCESO DENEGADO — TORNO CERRADO». No hay botón de confirmar el paso. La apertura verde dura 1,5 segundos y se cierra visualmente; ese temporizador no habilita otra lectura.
- Las denegaciones no insertan movimientos ni alteran la presencia del cliente. También una salida requiere cuenta aprobada y bono vigente, de acuerdo con la regla solicitada para este prototipo. No existe un mecanismo de salida de emergencia: no se controla ningún torno físico.

## Evitar duplicados

`ControlLecturasQr` empieza bloqueado. Antes de presentar un código hay que observar al menos cinco imágenes sin ningún QR, durante al menos 1.200 ms. Tras aceptar un código vuelve a bloquearse, aunque se mantenga visible un minuto o aparezca otro QR distinto.

Un QR potencial sin texto descifrado o varios QR presentes interrumpen el periodo de retirada. Un error de análisis, pausa o recreación de pantalla tampoco se considera retirada. Mientras Room está resolviendo una lectura no se rearma el control. El reloj de esta regla es monotónico (`SystemClock.elapsedRealtime`), independiente de la fecha del teléfono.

Además, cada lectura aceptada recibe un UUID propio (`idLectura`), distinto del QR del usuario. Room impide duplicarlo mediante un índice único. Entregar dos veces o simultáneamente el mismo intento devuelve el mismo movimiento sin alternar entrada/salida.

La retirada se infiere de las imágenes: hay que validar enfoque, iluminación y distancia en un dispositivo real. No es un sensor físico de presencia. No se debe presentar un QR que ocupe toda la imagen o esté deliberadamente oculto o desenfocado.

## Room y atomicidad

Se añade `Acceso` y `AccesoDao`. Cada fila de `accesos` contiene identificador, cliente, ENTRADA/SALIDA, fecha/hora en milisegundos y el identificador de lectura. No guarda el texto del QR ni imágenes.

`GestorAccesos` ejecuta en una transacción la comprobación de administrador, búsqueda del QR exacto, estado de cuenta, estado del bono mediante `GestorBonos`, comprobación de repetición, consulta del último movimiento e inserción. La sesión también queda protegida frente a `SesionActual.cerrar()` durante esa operación. Un fallo al insertar revierte el movimiento y no consume una alternancia.

La migración `MIGRACION_5_6` solo crea la tabla nueva y sus índices. Mantiene las migraciones 1→2→3→4→5 y no usa borrado destructivo. Las pruebas de migración anteriores se actualizan para llegar a la versión 6 conservando sus aserciones previas.

Al pausar se cierra la cámara, se bloquean lecturas y se cierra la simulación. Las respuestas pendientes no pueden abrir visualmente una pantalla pausada ni una sesión distinta. Un movimiento ya aceptado puede terminar de guardarse aunque se abandone la pantalla antes de que llegue su respuesta.

## Archivos

- `TornoActivity.java`, `activity_torno.xml` y `strings_torno.xml`: cámara, permiso, estado visual y ciclo de vida.
- `InicioAdminActivity.java`, `activity_inicio_admin.xml` y `AndroidManifest.xml`: entrada desde administración, Activity privada y permiso de cámara.
- `ControlLecturasQr.java`: bloqueo hasta retirada estable, sin dependencias de Android.
- `GestorAccesos.java`: validación y registro atómicos.
- `Acceso.java`, `AccesoDao.java` y `GymManagerDatabase.java`: persistencia y migración 5→6.
- `app/build.gradle.kts` y `gradle/libs.versions.toml`: CameraX 1.6.2 y ML Kit barcode-scanning 17.3.0.
- Pruebas nuevas: `ControlLecturasQrTest`, `GestorAccesosTest`, `LectorQrInstrumentadoTest`, `TornoActivityTest` y `MigracionAccesosTest`.
- Pruebas anteriores adaptadas a versión 6: `MigracionBonosTest`, `MigracionEstadoCuentaTest` y `MigracionCodigoQrTest`. `MigracionCredencialesTest` hereda las comprobaciones actualizadas.

Referencias consultadas: [CameraX](https://developer.android.com/jetpack/androidx/releases/camera), [análisis de imágenes](https://developer.android.com/media/camera/camerax/analyze) y [ML Kit para Android](https://developers.google.com/ml-kit/vision/barcode-scanning/android). La configuración existente Java 11, minSdk 24 y desugaring se conserva.

## Verificación

- Compilación debug y release correcta. APK release sin firmar, como en la configuración anterior del proyecto.
- JVM debug: 119 casos correctos. JVM release: 121 correctos. Incluyen diez pruebas nuevas de retirada, persistencia del QR, cambio de QR, varios QR, pérdida breve de detección y bloqueo tras pausa/error.
- Lint debug: cero errores y 51 avisos en archivos anteriores; no hay avisos en los archivos nuevos del torno.
- Comprobación manual del permiso: el diálogo de Android se muestra y, tras «No permitir», la pantalla indica «TORNO CERRADO» y explica el permiso requerido.
- Pruebas de pantalla aisladas: 3/3 correctas, incluyendo rechazo de sesión de cliente, Activity no exportada y adquisición de imágenes de CameraX analizadas por ML Kit hasta mostrar «Preparado».
- Instrumentadas finales: **87/87 correctas en una sola ejecución**, sin errores ni omitidas, en 169,074 segundos. Son 21 casos nuevos (15 de gestor, 1 de ML Kit y registro, 3 de pantalla y 2 de migración 5→6), 11 casos de migraciones anteriores y 55 de regresión de reservas, bonos y seguridad de sesión. Evidencias completas en `build/ticket35-5/instrumentadas-final.log` y `casos-instrumentados.json`.

### Aislamiento e incidencias del entorno

Se usa un paquete exclusivo `com.example.gymmanager.ticket355` con pruebas `com.example.gymmanager.ticket355.test`, directorios de compilación separados y evidencias en `build/ticket35-5/` (ignorado por Git).

El intento de crear `GymManagerTicket355` no pudo arrancar por espacio libre insuficiente. Reducir su configuración a 2 GB no resuelve el mínimo exigido por la imagen de Android. No se borra ningún archivo para liberar espacio. Se ejecuta el AVD previo de pruebas `GymManagerTicket353`, API 36, en puerto 5590, con `-read-only -no-snapshot`. El arranque final limita temporalmente por línea de comandos la partición a 1024 MB y la RAM a 1536 MB, sin modificar sus imágenes anteriores. Sus cambios son temporales; el AVD de revisión visual del ticket 35.4, puerto 5588, permanece intacto.

La primera batería obtiene 86/87 casos correctos: falla la comprobación de llegada a «Preparado» con la escena virtual. Se amplía el margen de inicialización de 20 a 45 segundos, se inspeccionan los registros y se comprueba visualmente que CameraX recibe imágenes, pero la escena tiene un panel ajedrezado y no se acredita una ausencia de QR. El intento de sustituir los paneles de esa escena no cambia la imagen mostrada. La configuración final usa la fuente nativa `-camera-back imagefile:.../panel-blanco.png`, una imagen blanca generada exclusivamente como dato de prueba, y cámara frontal emulada. La Activity de prueba se abre en una tarea limpia y se verifica expresamente que la sesión del administrador sigue activa. Con esta preparación pasan las tres pruebas de pantalla. No se modifica la regla de detección, no se ignoran QR potenciales y no se añade ningún atajo en producción.

Se conceden únicamente CAMERA y POST_NOTIFICATIONS al paquete ticket355. No se instala ni ejecuta nada en el paquete original. Los archivos previos ajenos al ticket se comparan con hashes iniciales; solo cambian los nueve archivos existentes enumerados en el apartado Archivos, conservando las modificaciones de los tickets anteriores. Word no se toca. Sin commit ni push.

Al terminar se apaga únicamente la instancia temporal del puerto 5590. Se conservan los APK, informes JVM, resultados instrumentados, capturas de diagnóstico y configuración temporal. El paquete y los datos de la sesión `-read-only` son temporales; no se deja preparada una base demo persistente de este ticket.

## Cómo demostrarlo con el QR en otra pantalla

1. En la instalación que actuará como torno, entrar como administrador y asignar al cliente una cuenta aprobada y un bono activo hoy.
2. Entrar como ese cliente en **esa misma instalación**, abrir Mi perfil y obtener una captura de su QR. Mostrar esa captura en un ordenador u otro teléfono, con margen blanco y brillo suficiente.
3. Cerrar sesión y entrar de nuevo como administrador. Abrir «Torno / Control de acceso» y conceder el permiso de cámara.
4. Dejar la cámara sin QR hasta que indique «Preparado». Presentar la captura desde la otra pantalla: debe registrar una entrada y mostrar la apertura verde automáticamente.
5. Mantener el QR delante: no debe crear nuevos movimientos ni alternar a salida, aunque el indicador vuelva a cerrado. Retirarlo durante más de 1,2 segundos, esperar «Preparado» y volver a presentarlo: debe registrar una salida.
6. Para enseñar una denegación, usar un cliente sin bono vigente o no aprobado y repetir tras retirar el QR. Debe permanecer cerrado sin añadir movimientos.

Un QR generado por una instalación independiente no está en esta base local y será denegado. La captura debe proceder de la misma base de datos que consulta el torno. En un AVD se necesita una webcam configurada para escanear una pantalla física; la cámara virtual de escena no observa el monitor del ordenador.

## Para la defensa y comprobaciones pendientes

Explicar las responsabilidades de la cámara, el control de retirada y el gestor; por qué comprobar solo el formato del QR no autoriza nada; la diferencia entre el UUID del cliente y el UUID de cada lectura; por qué el temporizador visual no debe reactivar el lector; y cómo la transacción y el índice único evitan registros parciales o duplicados.

Queda pendiente la comprobación física de una pantalla con webcam o teléfono Android, API 24, orientación, accesibilidad y condiciones de iluminación variadas. El test con QR generado utiliza el modelo real de ML Kit sobre una imagen en memoria; no sustituye esa comprobación óptica física.
