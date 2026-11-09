# Ticket 35.3 — Mi bono en Mi perfil

Fecha: 28/10/2026. Tiempo de trabajo: no registrado.

## Funcionamiento

- Se añade una tarjeta «Mi bono» dentro de Mi perfil, con los mismos estilos de tarjeta, texto y colores del cliente. No se crean pantallas nuevas ni acciones para asignar, editar o renovar.
- Se muestra el estado actual y, si existe un bono relevante, su tipo, inicio, último día válido e importe pagado. Se reutilizan los tipos, estados y formatos de los tickets anteriores.
- El último día válido es `fechaFin.minusDays(1)`: el fin almacenado sigue siendo exclusivo y no se cambia en Room. Por ejemplo, un bono iniciado el 01/10 con fin 11/10 muestra como último día válido el 10/10.
- Sin bono se indica consultar con administración. Si ha caducado, se indica contactar con administración para renovarlo.
- Si hay una renovación futura, se muestra el periodo que sigue activo. Si hay un hueco entre bonos, se muestra el último terminado con estado Caducado. Si solo hay bonos futuros, se muestra el próximo periodo y se explica que todavía no está activo. No se añade otro estado ni se almacenan estados calculados.

## Consulta y sesión

- `GestorBonos.consultarMiBono` recibe el identificador y token del usuario autenticado y comprueba su sesión y rol de cliente antes y después de consultar. No permite obtener los datos de otro identificador ni usar una sesión de administrador.
- Estado y bono se leen en una transacción, reutilizando `obtenerEstado` y las consultas de `BonoDao`. No hay cambios en las duraciones, renovaciones, importes o historial de los tickets anteriores.
- `PerfilFragment` usa el identificador de `InicioClienteActivity`, sin aceptar un identificador de cliente adicional para la consulta. Room se ejecuta en su ejecutor de datos, fuera del hilo principal.
- Se recarga en `onResume`. La navegación existente lleva la pestaña oculta a STARTED y la visible a RESUMED, por lo que volver a Mi perfil vuelve a consultar los datos.
- Al pausar o destruir la vista se vacían nombre, correo y bono, y se invalida la carga pendiente mediante un número de revisión. La entrega comprueba revisión, vista concreta, ciclo de vida y sesión antes de mostrar datos. Los textos personales tampoco se restauran desde el estado de las vistas.
- Una respuesta de la sesión anterior se descarta y cierra la Activity antigua sin cerrar una sesión nueva de otro usuario. El botón Cerrar sesión limpia también los textos e invalida explícitamente el token.
- Un error de consulta muestra un aviso; no se presenta como «Sin bono».

## Archivos del ticket

- `PerfilFragment.java` y `fragment_perfil.xml`: consulta, presentación y limpieza de la vista.
- `strings.xml`: título, datos y mensajes para el cliente.
- `GestorBonos.java`: consulta autenticada y cálculo del último día válido.
- `BonoDao.java`: dos consultas de lectura para el último bono terminado y el próximo futuro.
- `BonosTest.java`: dos pruebas JVM nuevas sobre el fin exclusivo, bisiestos y cambio de año.
- `GestorBonosTest.java`: cinco pruebas nuevas de estados, selección del periodo, permisos y aislamiento.
- `MiBonoPerfilTest.java`: siete pruebas de pantalla, actualización al volver, aislamiento, carga pendiente y cierre de sesión.

Room sigue en versión 5; no cambia el esquema ni se necesita otra migración. Reservas, QR, Word y el emulador original no se modifican. Se conservan los cambios locales anteriores; sin commit ni push.

## Comprobaciones

- JVM debug: 105 casos. JVM release: 107 casos. Todos correctos, sin omitidos.
- Compilación debug y del APK de pruebas correcta. Se regeneran los APK con el identificador habitual sin instalarlos.
- Pruebas instrumentadas: **19/19 correctas en una única batería** (7 de `MiBonoPerfilTest` y 12 de `GestorBonosTest`). Se comprueban los tres estados, último día válido, importes, ausencia de acciones de edición, recarga al volver a la pestaña, dos usuarios con bonos distintos, carga pendiente durante el cambio de sesión y limpieza al cerrar sesión. La carga pendiente se prueba bloqueando temporalmente una transacción de la base de prueba y cambiando de sesión antes de liberar la consulta.
- AVD nuevo `GymManagerTicket353`, Android 16/API 36, puerto 5586. Aplicación `com.example.gymmanager.ticket353`; las pruebas de pantalla verifican este paquete antes de abrir Room. Los datos de prueba tienen usuarios propios; solo se limpian los bonos y usuarios de esos identificadores.
- La revisión automática rechazó `adb install -g` por conceder todos los permisos solicitados. Se instaló sin esa opción y se concedió únicamente `POST_NOTIFICATIONS` a la copia aislada para que el diálogo del sistema no interrumpiera las pruebas. No se cambió la seguridad del AVD ni se concedieron permisos al paquete original.
- Evidencias, APK y configuración temporal en `build/ticket35-3/`, excluido de Git.
- Pendiente: ejecución en API 24 y revisión manual completa en modo oscuro, otras dimensiones y accesibilidad.

## Para la defensa

Explicar la diferencia entre el fin exclusivo guardado y el último día válido presentado; por qué un bono futuro no sustituye al activo en esta consulta; por qué el identificador debe comprobarse junto al token; y por qué una respuesta de Room no puede rellenar una vista o sesión que ya ha cambiado. El cliente solo consulta; las operaciones administrativas siguen comprobando sus permisos en el gestor.
