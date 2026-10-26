# Cuentas de demostración — Ticket 34.4.8

La apertura de Room solo crea las cuentas de demostración cuando
`BuildConfig.DEBUG` es `true`. Gradle genera este valor para cada variante:
`true` en debug y `false` en release. No debe marcarse release como depurable.

En debug se conservan las tres cuentas de prueba y sus credenciales actuales.
Si ya existe un usuario con ese correo, no se sustituye ni se cambia su contraseña.
En release se omite la inicialización de esas cuentas. La clase de muestra y la
reparación de códigos QR mantienen su comportamiento anterior.

No se cambia el esquema, la versión 4 ni las migraciones de Room. Tampoco se
modifican el login, registro, roles ni recuperación de contraseñas.

## Riesgo con una base de datos existente

Desactivar la creación no elimina ni desactiva cuentas ya guardadas. Si una
instalación release conserva o recibe una base anterior con cuentas demo, estas
pueden seguir permitiendo el acceso con sus contraseñas conocidas, incluida la
cuenta administrativa. También puede ocurrir al restaurar una copia de datos.

Una actualización directa necesita una firma compatible; no se ha instalado
ninguna variante para comprobarla. Este cambio no garantiza que una base
existente esté libre de cuentas demo. Su revisión y saneamiento requieren una
decisión y un procedimiento explícitos: no se borran ni alteran automáticamente.

## Limitación de una instalación release nueva

Una base nueva no recibe un administrador demo. El registro sigue creando
clientes pendientes de aprobación y este ticket no incorpora un procedimiento
para crear el primer administrador. Esa inicialización deberá resolverse antes
de utilizar una instalación release nueva como aplicación operativa.

## Verificación sin emulador

`testReleaseUnitTest` incluye dos pruebas exclusivas de release: comprueban el
valor real de `BuildConfig.DEBUG` y llaman al método de inicialización sin base
de datos para verificar que termina sin intentar consultarla ni escribir.
No prueban una actualización instalada ni abren la base existente del dispositivo.

Resultados de esta revisión:

- `testDebugUnitTest`: 91 pruebas superadas, sin fallos ni errores.
- `testReleaseUnitTest`: 93 pruebas superadas, incluidas las dos exclusivas de release.
- `assembleDebug` y `assembleRelease`: compilación y empaquetado correctos.
- Se comprobaron los archivos generados: `DEBUG = true` en debug y `false` en release.
- No se instaló ni ejecutó la aplicación ni se accedió al emulador.
