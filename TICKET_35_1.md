# Ticket 35.1 — Persistencia y lógica de bonos temporales

Fecha: 28/10/2026. Tiempo de trabajo: no registrado.

## Datos y reglas

- `Bono` relaciona cada periodo con un `Usuario` cliente. Guarda tipo, inicio, fin e importe pagado en céntimos (`long` / INTEGER de SQLite). Se permite importe cero, nunca negativo desde el gestor. No hay tarifas prefijadas.
- `TipoBono`: diez días, mensual, trimestral y anual. `LocalDate` suma días, meses o años; por ejemplo, 31/01/2027 + un mes = 28/02/2027, y 29/02/2028 + un año = 28/02/2029.
- Intervalo **[inicio, fin)**: incluye el inicio y excluye el fin. Un bono de diez días que empieza el 01/10 cubre hasta el 10/10; el 11/10 ya ha caducado.
- Room guarda fechas ISO `yyyy-MM-dd`, restringidas por el gestor a años 0001–9999. Esto permite compararlas en SQL. No se guardan horas ni estados.
- `EstadoBono`: ACTIVO si algún periodo cubre la fecha consultada; CADUCADO si no hay uno activo pero existe alguno terminado; SIN_BONO si no hay ninguno o solo hay periodos futuros. El estado del bono es independiente del estado de la cuenta.
- El último bono es el de mayor fecha de fin (desempate por identificador). No equivale necesariamente al bono activo: puede ser una renovación futura.
- Asignar añade un periodo y rechaza inicios anteriores al final del último periodo. Renovar requiere un bono previo y empieza en la mayor de estas dos fechas: fecha indicada y fin del último bono. Cada renovación se calcula desde su propio inicio; no se conserva un día de aniversario aparte.
- Cada operación añade una fila y conserva el historial de fechas, tipos e importes. No se editan ni eliminan bonos. Las comprobaciones y la inserción se hacen en una transacción para evitar solapamientos entre asignaciones simultáneas.
- Asignar y renovar requieren sesión válida de administrador y un cliente activo. Las consultas son métodos internos de datos; los futuros accesos desde pantallas deberán aplicar los permisos de la sesión.

## Archivos y uso

- `modelo/Bono.java`, `TipoBono.java`, `EstadoBono.java`: datos y duración de cada tipo.
- `datos/BonoDao.java`: inserción, último bono, historial y consultas para calcular el estado.
- `logica/GestorBonos.java`: asignación, renovación, validaciones, permisos y cálculo del estado para hoy o una fecha explícita. Llamar desde un hilo secundario, igual que los demás gestores.
- `datos/GymManagerDatabase.java`: versión 5, nuevo DAO y migración 4→5 registrada. La migración solo crea `bonos` y su índice; no sustituye ni altera las tres tablas anteriores. La clave ajena impide dejar bonos sin usuario.
- `app/build.gradle.kts` y `gradle/libs.versions.toml`: desugaring de `java.time` para mantener minSdk 24. [Documentación oficial de Android](https://developer.android.com/studio/write/java8-support).
- `BonosTest`, `GestorBonosTest` y `MigracionBonosTest`: pruebas nuevas. Las pruebas antiguas `MigracionCodigoQrTest` y `MigracionEstadoCuentaTest` registran también 4→5 y esperan versión 5; `MigracionCredencialesTest` hereda estas comprobaciones.

No se integran todavía pantallas, reservas ni QR. No se cambian sus reglas.

## Comprobaciones

- JVM: `:app:testDebugUnitTest` (98 casos) y `:app:testReleaseUnitTest` (100 casos), sin fallos ni errores. Incluyen siete pruebas nuevas de fechas, renovaciones, importes `long` y entradas no válidas.
- Compilación debug y APK de pruebas correctos.
- Las pruebas instrumentadas usan exclusivamente el nuevo AVD `GymManagerTicket351`, Android 16/API 36, y el paquete `com.example.gymmanager.ticket351`. El AVD original no se arranca. Las bases son sintéticas y exclusivas de prueba o Room en memoria.
- Instrumentadas: 41 casos distintos superados entre la primera batería y la repetición. Desglose: `GestorBonosTest` 5/5, `MigracionBonosTest` 2/2, migraciones previas 9/9 y regresión de reservas 25/25. La migración 4→5 compara todos los campos de usuarios, clases y reservas antes y después, comprueba reapertura, claves ajenas e integridad, y persistencia de importes mayores que `Integer.MAX_VALUE`.
- La primera batería terminó con 40/41: la prueba de permisos iniciaba sesión como cliente e intentaba reutilizar después el token anterior del administrador. Se corrigió la preparación para volver a autenticar al administrador; la clase completa pasó después 5/5. No se modificó la lógica de sesión de la aplicación para resolverlo.
- Evidencias y herramientas temporales: `build/ticket35-1/`, excluido de Git. Incluye compilaciones, APK aislados, registro de la primera batería, resumen JSON y registro de la repetición. Los APK habituales se regeneraron al terminar, sin instalarlos.
- El primer intento de Gradle buscó su caché en `C:\.gradle` y no pudo crearla; se ejecutó con `GRADLE_USER_HOME` apuntando a la caché existente del usuario. La configuración JVM local ajena al ticket permanece intacta.
- Pendiente comprobar la ejecución en API 24; la compilación incluye desugaring, pero eso no sustituye una prueba en ese dispositivo.

## Para la defensa

Explicar la diferencia entre una fila histórica, el último bono y el bono activo; por qué el fin es exclusivo; por qué se usan meses y años de calendario; por qué se guardan céntimos enteros; y cómo una migración aditiva conserva usuarios, clases y reservas. La transacción hace indivisibles la consulta del periodo anterior y la inserción del nuevo.
