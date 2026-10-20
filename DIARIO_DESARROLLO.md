# Diario de desarrollo — GymManager

## Ticket 2 — Modelo de datos y reglas de negocio

Fecha del registro: 06/10/2026.

Se ha definido, revisado y aprobado el modelo de datos de GymManager.

### Entidades y campos

- `Usuario`: `idUsuario`, `nombre`, `email`, `telefono`, `contrasenaHash`, `salContrasena`, `esAdministrador`.
- `Clase`: `idClase`, `nombre`, `fecha`, `hora`, `capacidad`.
- `Reserva`: `idReserva`, `idUsuario`, `idClase`.

### Claves y relaciones

- Claves primarias: `Usuario.idUsuario`, `Clase.idClase` y `Reserva.idReserva`.
- Claves foráneas: `Reserva.idUsuario` referencia a `Usuario.idUsuario` y `Reserva.idClase` referencia a `Clase.idClase`.
- Relación `Usuario` 1:N `Reserva`: un usuario puede tener cero o muchas reservas; cada reserva pertenece a un usuario.
- Relación `Clase` 1:N `Reserva`: una clase puede tener cero o muchas reservas; cada reserva corresponde a una clase.
- La combinación `Reserva.idUsuario` + `Reserva.idClase` deberá ser única para impedir reservas duplicadas del mismo usuario en la misma clase.

### Reglas básicas de negocio definidas

- No se puede reservar una clase si el cliente ya tiene una reserva para ella o si no quedan plazas.
- Las plazas disponibles se calculan restando el número de reservas a la capacidad de la clase.
- La comprobación de plazas y la creación de la reserva deberán realizarse como una sola operación de base de datos para evitar superar la capacidad.
- El cliente puede ver clases, reservar, consultar sus propias reservas y cancelarlas.
- Cancelar una reserva elimina su registro y libera una plaza. Inicialmente no se conservará un historial de cancelaciones.
- El administrador puede crear, editar y eliminar clases, y consultar los usuarios apuntados a cada clase.
- La capacidad de una clase debe ser mayor que cero y no se podrá reducir por debajo del número de reservas existentes.
- Al eliminar una clase, se eliminarán también sus reservas, con confirmación previa en la pantalla.
- El administrador puede consultar y buscar clientes por nombre o email, abrir su ficha y ver sus datos y reservas.
- La sección de clientes mostrará usuarios con `esAdministrador = false`.
- El email debe ser único. La contraseña se almacenará mediante un hash y su sal, sin guardar la contraseña como texto legible.
- Los permisos deberán comprobarse al ejecutar las operaciones.

### Diagrama entidad-relación

Se ha realizado manualmente el diagrama entidad-relación en diagrams.net.

Este ticket corresponde al diseño del modelo y sus reglas; no se ha implementado Room ni programado funcionalidades.

## Ticket 3 — Room y entidades

Fecha del registro: 06/10/2026.

### Trabajo realizado

- Se han leído `AGENTS.md` y este diario, y se ha revisado la estructura actual del proyecto antes de modificar archivos.
- Se han añadido las dependencias `room-runtime` y `room-compiler` de Room 2.8.5 al catálogo `gradle/libs.versions.toml`.
- Se han incorporado esas dependencias a `app/build.gradle.kts`, utilizando `annotationProcessor` para el compilador de Room en Java.
- Se han creado `Usuario.java`, `Clase.java` y `Reserva.java` en el paquete `com.example.gymmanager.modelo`, con los campos y tipos aprobados, atributos privados y getters y setters.
- Se han declarado las tablas `usuarios`, `clases` y `reservas` con `@Entity`, y sus claves primarias autogeneradas con `@PrimaryKey(autoGenerate = true)`.
- Se ha declarado un índice único para `Usuario.email`.
- Se han declarado las claves foráneas de `Reserva` hacia `Usuario` y `Clase`, y un índice único para la combinación `idUsuario` + `idClase`.
- Se ha declarado un índice adicional sobre `Reserva.idClase` para facilitar las consultas por clase.
- Se ha configurado `ForeignKey.CASCADE` en la relación con `Clase`, siguiendo la regla aprobada de eliminar sus reservas cuando se elimine una clase.

### Comprobaciones realizadas

- Se han revisado los campos, los tipos, las claves y los índices de las tres entidades respecto al modelo aprobado.
- Se ha ejecutado `:app:assembleDebug` mediante el Gradle Wrapper del proyecto, con el JDK incluido en Android Studio.
- La compilación ha terminado con `BUILD SUCCESSFUL`, sin errores, y se ha generado el APK de depuración.
- Se ha ejecutado `git diff --check` sobre los cambios en archivos versionados, sin errores de formato. Git ha mostrado avisos sobre la conversión de finales de línea LF a CRLF.

### Alcance de este ticket

Se han añadido las dependencias y las entidades. No se han implementado DAO, `RoomDatabase`, repositorios, ViewModel, login, pantallas ni lógica de reservas. Las restricciones están declaradas en las entidades; todavía no se han probado operaciones sobre una base de datos real.

No se ha realizado commit ni push.

## Ticket 4 — DAO y base de datos Room

Fecha del registro: 06/10/2026.

### Trabajo realizado

- Se han leído `AGENTS.md`, este diario y las entidades actuales antes de modificar archivos.
- Se ha creado el paquete `com.example.gymmanager.datos` con los tres DAO y la clase de base de datos.
- Se ha creado `UsuarioDao.java` como interfaz con `@Dao`: permite insertar un usuario, buscarlo por email, obtener los clientes y buscar clientes por coincidencias parciales en nombre o email. Las consultas de clientes filtran `esAdministrador = 0`. La búsqueda por email puede devolver `null` si el usuario no existe.
- Se ha creado `ClaseDao.java`: permite insertar una clase, obtener todas las clases ordenadas por fecha y hora, actualizar una clase y eliminarla.
- Se ha creado `ReservaDao.java`: permite insertar y eliminar una reserva, obtener las reservas de un usuario, consultar los usuarios inscritos en una clase mediante `INNER JOIN`, contar las reservas de una clase con `COUNT(*)` y comprobar una reserva con `EXISTS`.
- Se han utilizado `@Insert`, `@Update` y `@Delete` para las operaciones básicas, y `@Query` con parámetros para las consultas SQL. Las inserciones devuelven el identificador generado y mantienen la estrategia de conflicto predeterminada de Room, que rechaza los duplicados.
- Se ha creado `GymManagerDatabase.java` como clase abstracta que extiende `RoomDatabase`, registra `Usuario`, `Clase` y `Reserva` con `@Database`, utiliza la versión inicial `1` y expone los tres DAO.
- Se ha configurado `exportSchema = false`; no se han generado archivos JSON de esquema en este ticket.
- Las entidades y la configuración de dependencias de Room no han requerido cambios.

### Comprobaciones realizadas

- Se ha ejecutado `:app:assembleDebug` mediante el Gradle Wrapper del proyecto y el JDK incluido en Android Studio.
- La compilación ha terminado con `BUILD SUCCESSFUL`, sin errores, y se ha generado el APK de depuración.
- Room ha validado las consultas durante la compilación y ha generado `UsuarioDao_Impl`, `ClaseDao_Impl`, `ReservaDao_Impl` y `GymManagerDatabase_Impl`.
- Se ha revisado el código generado para comprobar la presencia de las claves primarias autogeneradas, las claves foráneas, el índice único del email, el índice único de la combinación usuario-clase y el borrado en cascada desde `Clase` hacia sus reservas.

### Alcance de este ticket

Se ha implementado el acceso básico a datos. La base de datos todavía no se abre ni se utiliza desde la aplicación; no se han ejecutado operaciones sobre ella en un dispositivo. No se han añadido pantallas, Activities, login, repositorios, ViewModel, lógica completa de reservas, datos de ejemplo ni migraciones.

No se han encontrado errores durante la implementación ni la compilación. No se ha realizado commit ni push.

## Ticket 5 — Inicialización de la base de datos

Fecha del registro: 06/10/2026.

### Trabajo realizado

- Se han leído `AGENTS.md`, este diario y el código actual antes de modificar archivos.
- Se ha añadido a `GymManagerDatabase.java` un atributo privado y estático `instancia` para conservar la base de datos compartida dentro del proceso de la aplicación.
- Se ha creado el método estático `obtenerInstancia(Context contexto)`. La primera llamada construye la instancia mediante `Room.databaseBuilder` con el nombre `gymmanager.db`; las siguientes llamadas devuelven la instancia almacenada.
- El método utiliza `contexto.getApplicationContext()` para no conservar una referencia al contexto de una Activity.
- Se ha declarado el método como `synchronized` para evitar que dos hilos creen la instancia al mismo tiempo.
- Se han mantenido las entidades, los DAO y la versión inicial de base de datos `1`.

### Comprobaciones realizadas

- Se ha ejecutado `:app:assembleDebug` mediante el Gradle Wrapper del proyecto y el JDK incluido en Android Studio.
- La compilación ha terminado con `BUILD SUCCESSFUL`, sin errores, y se ha generado el APK de depuración.
- Se ha revisado el cambio de código y se ha ejecutado `git diff --check`, sin errores de formato. Git ha mostrado avisos sobre la conversión de finales de línea LF a CRLF.

### Alcance de este ticket

Se ha implementado únicamente la obtención de la instancia de Room. Todavía no se llama al método desde la aplicación ni se ha probado la apertura de la base de datos en un dispositivo. No se han añadido datos de prueba, login, Activities, repositorios, ViewModel, lógica de reservas, migraciones ni `fallbackToDestructiveMigration`.

No se han encontrado errores durante la implementación ni la compilación. No se ha realizado commit ni push.

## Ticket 6 — Autenticación básica y usuarios iniciales

Fecha del registro: 06/10/2026.

### Trabajo realizado

- Se han leído `AGENTS.md`, este diario y el código actual antes de modificar archivos.
- Se ha creado `seguridad/SeguridadContrasenas.java` con métodos para generar una sal, generar un hash y comprobar una contraseña.
- Se ha utilizado PBKDF2-HMAC-SHA256 con 600.000 iteraciones, una sal aleatoria de 16 bytes generada con `SecureRandom` y un hash de 256 bits. El hash y la sal se representan como cadenas Base64 para almacenarlos en los campos existentes `contrasenaHash` y `salContrasena`.
- La comprobación vuelve a calcular el hash con la sal guardada y compara los bytes mediante `MessageDigest.isEqual`. Devuelve `false` ante una contraseña incorrecta, datos nulos o hash/sal con formato inválido. Se borra el contenido del array temporal de bytes de la contraseña al terminar el cálculo.
- Se ha añadido Bouncy Castle 1.86 a `gradle/libs.versions.toml` y `app/build.gradle.kts` para utilizar PBKDF2-HMAC-SHA256 manteniendo la compatibilidad con Android 7.0 y sin implementar el algoritmo criptográfico manualmente.
- Se ha añadido un callback `onOpen` a `GymManagerDatabase.java` para crear un administrador y un cliente de demostración cuando se abra la base de datos, también si la base ya existía.
- Antes de crear cada usuario se consulta su email. Si existe, se conserva sin modificar sus datos ni su contraseña. La inserción utiliza la conexión SQLite recibida del callback, con `CONFLICT_IGNORE` y el índice único de email como protección frente a duplicados.
- Los usuarios nuevos reciben nombre, email, teléfono vacío, hash, sal y su rol. Las contraseñas de demostración se documentan para las pruebas; no se insertan como texto plano en la base de datos.
- No ha sido necesario modificar `UsuarioDao`, las entidades ni la versión de la base de datos.

### Credenciales de demostración

| Rol | Email | Contraseña |
|---|---|---|
| Administrador | `admin@gymmanager.test` | `Admin123!` |
| Cliente | `cliente@gymmanager.test` | `Cliente123!` |

### Comprobaciones realizadas

- Se ha creado `SeguridadContrasenasTest.java` con tres pruebas locales: comparación del hash con PBKDF2-HMAC-SHA256 de Java usando una contraseña con caracteres Unicode; aceptación de la contraseña correcta y rechazo de contraseña incorrecta y datos inválidos; y comprobación de que sales distintas producen hashes distintos.
- Se han ejecutado `:app:assembleDebug` y `:app:testDebugUnitTest` mediante el Gradle Wrapper y el JDK de Android Studio.
- La ejecución ha terminado con `BUILD SUCCESSFUL` y se ha generado el APK de depuración.
- Los informes XML muestran tres pruebas de `SeguridadContrasenasTest` y una prueba de ejemplo ya existente, todas sin fallos ni errores y sin pruebas omitidas.
- Se ha revisado el cambio de código y se ha ejecutado `git diff --check`, sin errores de formato. Git ha mostrado avisos sobre finales de línea LF/CRLF.
- Se ha consultado `adb devices -l` y no había ningún dispositivo o emulador conectado. No se ha ejecutado la creación de usuarios ni comprobado los reinicios sobre una base de datos real en Android.

### Compatibilidad y decisiones técnicas

La documentación de Android indica que `PBKDF2WithHmacSHA256` mediante `SecretKeyFactory` está disponible desde API 26, mientras que GymManager tiene `minSdk = 24`. Se ha resuelto utilizando la implementación de Bouncy Castle, manteniendo la versión mínima del proyecto. Las 600.000 iteraciones corresponden a la recomendación consultada de OWASP para PBKDF2-HMAC-SHA256.

Room abre la base de datos de forma diferida: el callback se ejecutará al abrirla para una operación, no simplemente al construir la instancia. La apertura y el cálculo de contraseñas deberán ejecutarse fuera del hilo de interfaz cuando se conecte el futuro login. No se ha añadido una llamada desde `MainActivity` ni se ha permitido el acceso a Room en el hilo principal.

Fuentes consultadas: [OWASP — almacenamiento de contraseñas](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html), [Android — SecretKeyFactory](https://developer.android.com/reference/javax/crypto/SecretKeyFactory), [RoomDatabase.Callback](https://developer.android.com/reference/androidx/room/RoomDatabase.Callback) y [Bouncy Castle — PBKDF2](https://downloads.bouncycastle.org/java/docs/bcprov-jdk18on-javadoc/org/bouncycastle/crypto/generators/PKCS5S2ParametersGenerator.html).

### Alcance de este ticket

Se ha implementado únicamente la protección de contraseñas y la creación de los dos usuarios iniciales. No se han añadido pantalla de login, Activities, navegación, repositorios, ViewModel, clases ni reservas de demostración. No se ha realizado commit ni push.

## Pantalla de inicio de sesión

Fecha del registro: 06/10/2026.

### Trabajo realizado

- Se han leído `AGENTS.md`, este diario y el código actual antes de modificar archivos.
- No se ha encontrado un archivo de wireframe en el proyecto. Se ha consultado su distribución y el usuario ha confirmado un formulario vertical centrado, con título, texto de inicio de sesión, correo, contraseña y botón, en ese orden.
- Se ha reutilizado `MainActivity.java`, sin crear Activities adicionales.
- Se ha sustituido el contenido de ejemplo de `activity_main.xml` por el formulario con `GYMMANAGER`, `Iniciar sesión`, campo de correo electrónico, campo de contraseña y botón `INICIAR SESIÓN`.
- El formulario utiliza un `LinearLayout` vertical dentro de un `ScrollView`. Se ha mantenido el ajuste a las barras del sistema y añadido el espacio del teclado. El campo de contraseña utiliza `textPassword` y desactiva el guardado automático del contenido como estado de la vista.
- Se han añadido a `strings.xml` los textos de la pantalla, las validaciones y los mensajes de resultado.
- Se comprueba que el correo y la contraseña no estén vacíos y se muestran errores en los campos necesarios. Se eliminan los espacios exteriores del correo, pero no se modifica la contraseña escrita.
- Se busca el usuario mediante `UsuarioDao.buscarPorEmail` y se comprueba la contraseña con `SeguridadContrasenas`, manteniendo PBKDF2-HMAC-SHA256 y Bouncy Castle.
- Si el usuario no existe o la contraseña no coincide, se muestra `Correo o contraseña incorrectos`. Si las credenciales son correctas, se consulta `esAdministrador` y se muestra temporalmente `Login correcto - Cliente` o `Login correcto - Administrador`.
- Se ha utilizado un `ExecutorService` de un solo hilo para obtener y abrir Room, consultar el usuario y calcular el hash fuera del hilo principal. El callback existente de usuarios iniciales se ejecutará al abrir la base de datos en ese hilo.
- Se utiliza `runOnUiThread` para volver a habilitar el botón y mostrar el resultado mediante un `Toast`. El botón permanece desactivado durante la comprobación para evitar solicitudes repetidas.
- Ante un error de ejecución se registra la excepción sin registrar explícitamente las credenciales y se muestra un mensaje sencillo para volver a intentarlo.
- En `onDestroy` se cierra el ejecutor con `shutdown`; una tarea ya iniciada puede terminar, pero se ignora su resultado si la Activity se ha cerrado o destruido.

### Comprobaciones realizadas

- Se han ejecutado `:app:assembleDebug` y `:app:testDebugUnitTest` mediante el Gradle Wrapper y el JDK de Android Studio.
- La ejecución ha terminado con `BUILD SUCCESSFUL` y se ha generado el APK de depuración.
- Se han revisado los informes XML: las tres pruebas de `SeguridadContrasenasTest` y la prueba de ejemplo existente han pasado, sin fallos, errores ni pruebas omitidas. Estas pruebas no comprueban la pantalla ni la integración del login con Room.
- Se ha revisado el código y se ha ejecutado `git diff --check`, sin errores de formato. Git ha mostrado avisos de conversión de finales de línea LF/CRLF.
- Se ha consultado `adb devices -l`, sin dispositivos ni emuladores conectados. No se ha ejecutado la prueba instrumentada existente ni el login en Android.

### Pendiente de probar en dispositivo

Quedan pendientes la distribución visual y el teclado, la ocultación de la contraseña, la validación de campos vacíos, el rechazo de credenciales incorrectas y los mensajes de ambos roles con las cuentas de demostración del Ticket 6. También quedan pendientes la creación inicial de usuarios, su conservación sin duplicados al reiniciar y el comportamiento al girar o cerrar la pantalla durante una comprobación.

### Alcance

Se ha implementado únicamente la pantalla y la comprobación del inicio de sesión con un mensaje temporal. No se ha añadido navegación, pantallas de cliente o administrador, persistencia de sesión, repositorios, ViewModel ni nuevas dependencias. No se han modificado las entidades, los DAO ni la base de datos. No se han encontrado errores de compilación ni fallos en las pruebas unitarias ejecutadas. No se ha realizado commit ni push.

## Pruebas manuales e inicio del cliente

Fecha del registro: 06/10/2026.

### Trabajo y pruebas manuales comunicados por el usuario

- Se ha probado correctamente el login de administrador y cliente en un emulador.
- Se han probado credenciales incorrectas y campos vacíos.
- Se ha modificado manualmente la interfaz del login.
- Se han creado manualmente `InicioClienteActivity.java` y `activity_inicio_cliente.xml`.
- Se ha implementado la navegación desde el login a `InicioClienteActivity` mediante un `Intent` cuando las credenciales corresponden a un cliente.
- Se ha creado una interfaz inicial de cliente con `GYMMANAGER`, un saludo, el apartado `Próximas clases`, una tarjeta de Yoga y el botón `Ver clase`.
- El botón `Ver clase` muestra temporalmente el Toast `Has seleccionado Yoga`.

### Incidencia durante las pruebas manuales

Durante las pruebas pareció fallar la navegación a la pantalla de cliente. Se depuró con Toasts y se comprobó que la causa era una contraseña introducida incorrectamente, no un fallo del código de navegación.

### Revisión y limpieza realizadas

- Se han leído las instrucciones y el diario y se han revisado los cambios actuales antes de modificar archivos.
- Se ha comprobado que la Activity de cliente está declarada en `AndroidManifest.xml` y que el `Intent` se ejecuta en el hilo de interfaz únicamente tras un login correcto de cliente.
- La pantalla inicial contiene un saludo y datos de Yoga fijos; todavía no los obtiene de Room.
- Se han eliminado de `MainActivity.java` los Toasts temporales `VOY A ABRIR CLIENTE` y `NO SE ABRE CLIENTE`, conservando el Toast normal del resultado del login, la navegación y el Toast `Has seleccionado Yoga`.
- No se han realizado otros cambios en la funcionalidad durante esta revisión.

### Comprobaciones realizadas en esta revisión

- Se ha consultado `adb devices -l` y se ha encontrado el emulador `emulator-5554` conectado.
- Se han ejecutado `:app:assembleDebug`, `:app:testDebugUnitTest` y `:app:connectedDebugAndroidTest` mediante el Gradle Wrapper y el JDK de Android Studio. La ejecución ha terminado con `BUILD SUCCESSFUL`.
- Los informes XML confirman que las cuatro pruebas unitarias existentes han pasado sin fallos, errores ni pruebas omitidas.
- El informe XML de la ejecución en el emulador confirma que la prueba instrumentada existente `ExampleInstrumentedTest.useAppContext` ha pasado, sin fallos, errores ni pruebas omitidas. Esta prueba comprueba el paquete de la aplicación, no el login ni la navegación.
- Durante la ejecución, Gradle ha mostrado un aviso de uso de `sun.misc.Unsafe` por una dependencia de sus herramientas y mensajes de fallo al intentar desinstalar los paquetes de aplicación y pruebas al terminar (`Broken pipe (32)` y `Can't find service: package`). No han impedido el resultado correcto de las pruebas. No se ha determinado su causa ni realizado cambios para corregirlos.
- Se ha vuelto a consultar la conexión y el emulador seguía conectado.
- Se ha comprobado que no quedan los Toasts de depuración en el código y que se conservan los Toasts normales solicitados.
- Se ha ejecutado `git diff --check`, sin errores de formato; Git ha mostrado avisos de conversión de finales de línea LF/CRLF.
- No se han repetido manualmente en esta revisión las pruebas de login y navegación comunicadas por el usuario. Se han registrado como sus pruebas manuales, separadas de las pruebas automatizadas ejecutadas.
- Se ha revisado el estado de Git. No se ha realizado commit ni push.

## Ticket 8 — Datos reales de clase y paso de identificadores

Fecha del registro: 07/10/2026.

### Trabajo realizado

- Tras un login correcto de cliente, `MainActivity` pasa su `idUsuario` a `InicioClienteActivity` mediante un extra del `Intent`.
- `InicioClienteActivity` recibe ese identificador y carga desde Room la clase Yoga de demostración, con fecha `12/10/2026`, hora `18:00` y capacidad de 15 personas.
- Se ha ampliado el callback de apertura de `GymManagerDatabase` para insertar Yoga únicamente si no existe una clase con ese nombre, fecha y hora. Si existe, se conserva sin modificar sus datos. No se presupone un identificador fijo para la clase.
- Se han añadido a `ClaseDao` las consultas mínimas de búsqueda por `idClase` y por nombre, fecha y hora.
- Al pulsar `Ver clase`, el `Intent` transmite `idUsuario` y el `idClase` real a `DetalleClaseActivity`.
- El detalle recibe ambos identificadores y consulta la clase por ID para mostrar nombre, fecha, hora y capacidad. Tanto el inicio como el detalle calculan las plazas disponibles restando `ReservaDao.contarPorClase()` a la capacidad.
- Las consultas de Room se ejecutan con un `ExecutorService` y las actualizaciones de interfaz con `runOnUiThread`. Al regresar al inicio, `onResume` vuelve a cargar los datos de la tarjeta.
- Se han añadido los IDs necesarios a los textos de los XML, conservando el diseño manual.
- Se ha configurado `DetalleClaseActivity` como pantalla interna, con `exported="false"` y sin filtro de arranque.
- Se ha conservado el botón `VOLVER` añadido manualmente por el usuario y su llamada a `finish()`, que cierra el detalle y vuelve al inicio.
- `RESERVAR` sigue mostrando únicamente el Toast `Reserva realizada correctamente`; todavía no inserta registros en Room ni aplica las reglas de reserva.
- No se han cambiado las entidades, `ReservaDao`, las dependencias ni la arquitectura, y no se han añadido repositorios, ViewModel ni SharedPreferences.

### Prueba manual comunicada por el usuario

El usuario ha comunicado una prueba manual correcta en el emulador del flujo de este ticket. Se registra como prueba manual realizada por el usuario, separada de las comprobaciones automatizadas del cierre.

### Incidencia real comunicada por el usuario

Se produjo anteriormente un error XML por un atributo `android:layout_marginTop` duplicado. Se solucionó eliminando el atributo duplicado. No se ha reproducido ese error durante la revisión del estado actual.

### Comprobaciones para el cierre

- Se ha revisado el diff completo, incluidos los archivos nuevos del detalle, y no se han encontrado cambios fuera del alcance del Ticket 8.
- Se han ejecutado `:app:assembleDebug`, `:app:testDebugUnitTest` y `:app:connectedDebugAndroidTest` con el Gradle Wrapper y el JDK de Android Studio. La ejecución ha terminado con `BUILD SUCCESSFUL`.
- Los informes XML confirman cuatro pruebas unitarias y una instrumentada superadas, sin fallos, errores ni pruebas omitidas. La prueba instrumentada existente comprueba el paquete de la aplicación; no automatiza la navegación ni la carga de clases.
- Durante las pruebas instrumentadas se ha mostrado un aviso de `sun.misc.Unsafe` procedente de una dependencia de las herramientas de Gradle. No ha impedido la compilación ni el resultado correcto de las pruebas.
- Se ha ejecutado `git diff --check`, sin errores de formato; Git ha mostrado avisos sobre finales de línea LF/CRLF.
- Al revisar los archivos preparados con `git diff --cached --check`, se ha detectado y eliminado una línea vacía al final del XML del detalle, sin modificar el diseño ni el botón `VOLVER`.

## Ticket 9 — Reserva real de una clase

Fecha del registro: 07/10/2026.

### Trabajo realizado

- Se ha sustituido el Toast de éxito sin inserción por una reserva real almacenada con Room desde `DetalleClaseActivity`.
- Se ha añadido únicamente `UsuarioDao.buscarPorId` para comprobar el usuario recibido del login. Se han reutilizado `Reserva`, `ReservaDao`, `ClaseDao.buscarPorId` y la base de datos existente.
- Antes de insertar, se comprueba que usuario y clase existan y que el usuario no sea administrador: solo los clientes pueden reservar.
- Se comprueba la reserva duplicada mediante `existeReserva(idUsuario, idClase)` y se conserva la protección del índice único usuario-clase de la entidad existente.
- Se cuenta el número de reservas con `contarPorClase` y se rechaza la inserción si alcanza la capacidad de la clase.
- La comprobación y la inserción se ejecutan dentro de `runInTransaction`. Si todo es válido, se crea una `Reserva` con ambos identificadores y se inserta mediante el DAO. El mensaje de éxito se muestra tras finalizar correctamente la transacción.
- Al abrir el detalle y tras un intento de reserva, se vuelven a consultar el estado y las plazas disponibles, calculadas como capacidad menos número de reservas.
- El botón se desactiva durante la carga y la inserción. Si ya existe reserva, queda desactivado con `Ya tienes una reserva`; si la clase está completa, muestra `Clase completa` y permanece desactivado.
- Todas las operaciones Room se ejecutan en el `ExecutorService` existente. Los cambios de la interfaz y los mensajes se realizan con `runOnUiThread`.
- Se ha mantenido el botón `VOLVER` y su llamada a `finish()`. El inicio vuelve a consultar las plazas al regresar, mediante su `onResume` existente.
- No se han cambiado las entidades, `ReservaDao`, los XML, las dependencias ni la arquitectura. No se han añadido cancelación, Mis reservas, pantallas nuevas, repositorios, ViewModel ni SharedPreferences.

### Pruebas manuales realizadas en el emulador

- Se ha iniciado sesión con el cliente de demostración y realizado correctamente una reserva de Yoga.
- Las plazas disponibles han pasado de 15 a 14.
- Después de reservar, el botón ha quedado desactivado con `Ya tienes una reserva`.
- Un segundo toque sobre el botón desactivado no ha generado una segunda reserva ni reducido de nuevo las plazas.
- El botón `VOLVER` ha funcionado y el inicio ha mostrado las 14 plazas actualizadas.
- Al volver a abrir el detalle, la reserva ha continuado existiendo, con 14 plazas y el botón desactivado.

### NO probado manualmente

- Clase completa.
- Intento de reserva como administrador.
- Concurrencia entre intentos de reserva.

### Revisión para el cierre

Se ha revisado el diff completo y se ha confirmado que los cambios de código son únicamente los necesarios para la reserva real. En el cierre se ha actualizado este diario sin ampliar la funcionalidad ni refactorizar el código.

- Se han ejecutado `:app:assembleDebug`, `:app:testDebugUnitTest` y `:app:connectedDebugAndroidTest` con el Gradle Wrapper y el JDK de Android Studio. La ejecución ha terminado con `BUILD SUCCESSFUL`; `assembleDebug` ha reutilizado el APK vigente (`UP-TO-DATE`).
- Se han vuelto a ejecutar las cuatro pruebas unitarias existentes mediante la opción `--rerun` y la prueba instrumentada existente en el emulador. Los informes XML confirman cinco pruebas superadas, sin fallos, errores ni pruebas omitidas.
- Estas pruebas automatizadas comprueban la utilidad de contraseñas y los ejemplos existentes; no cubren clase completa, reserva como administrador ni concurrencia.
- El aviso de `sun.misc.Unsafe` procede de las herramientas utilizadas para las pruebas instrumentadas y no es un fallo de la aplicación. No se han encontrado errores en la compilación ni en las pruebas ejecutadas.
- Se ha ejecutado `git diff --check`, sin errores de formato. Git ha mostrado avisos de conversión de finales de línea LF/CRLF.

## Ticket 10 — Consulta y cancelación de reservas del cliente

Fecha del registro: 07/10/2026.

### Trabajo realizado

- El usuario ha creado manualmente `MisReservasActivity.java` y `activity_mis_reservas.xml`, con el título y el botón `VOLVER`.
- Se ha añadido manualmente el botón `MIS RESERVAS` en `InicioClienteActivity` y la navegación mediante un `Intent` que pasa `idUsuario`. La nueva Activity está declarada como interna en `AndroidManifest.xml`.
- `MisReservasActivity` recibe `idUsuario`, comprueba que sea positivo y consulta que exista un usuario cliente con ese identificador.
- Se cargan las reservas reales de ese usuario con `ReservaDao.obtenerPorUsuario`. Para cada reserva se consulta su clase con `ClaseDao.buscarPorId`.
- Se muestran nombre, fecha y hora de cada clase reservada en una lista vertical desplazable. Se ha creado `item_reserva.xml` para el texto de cada reserva y su botón `CANCELAR RESERVA`.
- Si la lista está vacía, se muestra `No tienes reservas`.
- Cada botón permite cancelar una reserva concreta. Se comprueba que pertenece al usuario recibido y se utiliza `ReservaDao.eliminar`, que borra el registro por su clave primaria `idReserva`. El botón se desactiva durante la operación.
- Después de cancelar se vuelve a cargar la lista. Las reservas también se cargan y refrescan en `onResume`.
- Se ha conservado `VOLVER` con `finish()`. Al regresar a `InicioClienteActivity`, su `onResume` existente vuelve a consultar las plazas disponibles.
- Las operaciones Room se ejecutan mediante `ExecutorService` y los cambios de interfaz mediante `runOnUiThread`.
- Se han reutilizado los DAO existentes. No se han cambiado las entidades, la estructura de la base de datos ni las dependencias, y no se han añadido RecyclerView, repositorios, ViewModel ni SharedPreferences.

### Incidencia real comunicada por el usuario

La aplicación se cerraba al entrar en `InicioClienteActivity` porque Java buscaba `botonMisReservas`, pero el botón todavía no existía en `activity_inicio_cliente.xml`. `findViewById` devolvía `null` y no se podía asignar el listener. Se solucionó manualmente añadiendo `botonMisReservas` al XML. Esta incidencia ya estaba corregida antes de implementar la carga y cancelación de reservas.

### Pruebas manuales reales en el emulador

- La reserva real de Yoga aparecía en Mis reservas con nombre, fecha `12/10/2026` y hora `18:00`.
- Se canceló correctamente mediante `CANCELAR RESERVA`.
- Después de cancelar apareció `No tienes reservas`.
- Al volver al inicio con `VOLVER`, las plazas disponibles pasaron de 14 a 15.
- Al reabrir Mis reservas, la lista continuó vacía.

La reserva de demostración quedó cancelada durante estas pruebas.

### Revisión para el cierre

Se ha revisado el diff completo, incluidos los archivos nuevos, y se ha confirmado que únicamente contiene el Ticket 10 y los cambios manuales relacionados. En el cierre se ha actualizado este diario sin añadir funcionalidad ni refactorizar el código.

- Se han ejecutado `:app:assembleDebug`, `:app:testDebugUnitTest` con `--rerun` y `:app:assembleDebugAndroidTest` mediante el Gradle Wrapper y el JDK de Android Studio. La ejecución ha terminado con `BUILD SUCCESSFUL`.
- Los informes XML confirman cuatro pruebas unitarias superadas, sin fallos, errores ni pruebas omitidas.
- Se han instalado los APK de aplicación y pruebas en el emulador con `adb install -r`, conservando los datos locales, y se ha ejecutado el test instrumentado existente mediante `am instrument`. El resultado ha sido `OK (1 test)`.
- Las pruebas automatizadas existentes comprueban la utilidad de contraseñas y los ejemplos del proyecto; la consulta y cancelación de reservas se han comprobado mediante las pruebas manuales indicadas arriba.
- Se ha ejecutado `git diff --check`, sin errores de formato. Git ha mostrado avisos de conversión de finales de línea LF/CRLF.
- No se han encontrado errores en la compilación ni en los tests ejecutados durante el cierre.

## Ticket 11 — Pantalla inicial del administrador

Fecha del registro: 08/10/2026.

### Trabajo realizado

- Se ha creado `InicioAdminActivity.java` y su interfaz `activity_inicio_admin.xml` utilizando Java y XML.
- La pantalla muestra `GYMMANAGER`, la bienvenida al administrador y los botones `GESTIONAR CLASES` y `CLIENTES`.
- Por ahora, cada botón muestra un Toast que indica que su función está pendiente de implementar.
- Se ha modificado `MainActivity` para abrir `InicioAdminActivity` tras autenticar correctamente a un administrador y pasar su `idUsuario` mediante un `Intent`.
- La nueva Activity recibe el identificador con `getIntExtra` y comprueba que sea positivo. Si falta, muestra un mensaje y se cierra.
- El cliente mantiene su acceso a `InicioClienteActivity` con su identificador de usuario.
- Se ha declarado la nueva Activity como interna en `AndroidManifest.xml` y se han añadido sus textos a `strings.xml`.
- No se han modificado Room, los DAO, las entidades ni la lógica de reservas. No se han añadido dependencias ni arquitectura adicional.

### Prueba manual realizada

Se ha comprobado en el emulador que cliente y administrador acceden a pantallas diferentes tras iniciar sesión: el cliente abre `InicioClienteActivity` y el administrador abre `InicioAdminActivity`.

### Revisión para el cierre

Se ha revisado el diff completo, incluidos los archivos nuevos, y se ha comprobado que los cambios de código corresponden únicamente al Ticket 11. En el cierre se ha actualizado este diario sin añadir funcionalidades ni refactorizar.

- Se han ejecutado `:app:assembleDebug`, `:app:testDebugUnitTest` con `--rerun` y `:app:assembleDebugAndroidTest` mediante el Gradle Wrapper y el JDK de Android Studio. El resultado ha sido `BUILD SUCCESSFUL`.
- Los informes XML confirman cuatro tests unitarios superados, sin fallos, errores ni omisiones.
- Se han instalado los APK con `adb install -r`, conservando los datos del emulador, y se ha ejecutado el test instrumentado existente mediante `am instrument`. Ha terminado con `OK (1 test)`.
- Estos tests existentes comprueban la utilidad de contraseñas y los ejemplos del proyecto; el acceso a pantallas diferentes se ha comprobado mediante la prueba manual registrada arriba.
- Se ha ejecutado `git diff --check`, sin errores de formato. Git ha mostrado avisos de conversión de finales de línea LF/CRLF.

## Ticket 12 — Listado de clases y consulta de inscritos del administrador

Fecha del registro: 08/10/2026.

### Trabajo realizado

- Se han creado `GestionClasesActivity.java`, `activity_gestion_clases.xml` e `item_clase_admin.xml` para mostrar las clases reales de Room en una lista vertical desplazable.
- Se ha conectado el botón `GESTIONAR CLASES` de `InicioAdminActivity` con el listado mediante un `Intent` que pasa `idUsuario`.
- El listado consulta `ClaseDao.obtenerTodas` y muestra nombre, fecha, hora, capacidad, inscritos y plazas disponibles de cada clase. Los inscritos se cuentan con `ReservaDao.contarPorClase`; las plazas disponibles se calculan como capacidad menos número de reservas.
- Cada clase incluye `VER INSCRITOS`, que abre `InscritosClaseActivity` pasando `idUsuario` e `idClase` mediante un `Intent`.
- Se han creado `InscritosClaseActivity.java` y `activity_inscritos_clase.xml`. La pantalla consulta la clase con `ClaseDao.buscarPorId` y sus usuarios inscritos con `ReservaDao.obtenerUsuariosInscritos`.
- Se muestran únicamente clientes inscritos, con nombre, email y teléfono cuando no está vacío. Si no hay clientes inscritos, se muestra `No hay inscritos`.
- Ambas pantallas comprueban los identificadores recibidos y consultan `UsuarioDao.buscarPorId` para validar que el usuario existe y es administrador antes de cargar los datos. Si no cumple esa condición, muestran un mensaje y se cierran. La consulta de inscritos también comprueba que la clase exista.
- Ambas pantallas cargan y refrescan los datos en `onResume` y mantienen `VOLVER` con `finish()`.
- Las operaciones Room se ejecutan con `ExecutorService` y la interfaz se actualiza con `runOnUiThread`.
- Se han registrado las dos Activities como internas en `AndroidManifest.xml` y añadido sus textos a `strings.xml`.
- Se han reutilizado los DAO existentes, sin modificar entidades, estructura de base de datos, dependencias ni lógica de reservas. No se han implementado creación, edición o eliminación de clases.

### Pruebas manuales realizadas en el emulador

- Se ha iniciado sesión con el administrador de demostración y abierto el listado desde `GESTIONAR CLASES`.
- Yoga se ha mostrado con fecha `12/10/2026`, hora `18:00`, capacidad 15, un inscrito y 14 plazas disponibles.
- Se ha abierto `VER INSCRITOS` y se ha mostrado `Cliente de demostración` con email `cliente@gymmanager.test`. No se ha mostrado teléfono, ya que el cliente de demostración lo tiene vacío.
- `VOLVER` desde inscritos ha regresado al listado, que ha vuelto a mostrar los datos de Yoga; `VOLVER` desde el listado ha regresado a `InicioAdminActivity`.

Estas comprobaciones no han creado ni cancelado reservas.

### Pendiente de prueba manual

- Clase sin inscritos y mensaje `No hay inscritos`.
- Visualización de un cliente inscrito con teléfono informado.
- Rechazo de acceso con un usuario cliente en ambas pantallas.
- Identificadores ausentes o de un usuario o clase inexistentes.
- Listado con varias clases y listado sin clases.
- Refresco tras cambios en las reservas mientras se navega entre pantallas.

### Revisión para el cierre

- Se ha revisado el diff completo, incluidos los archivos nuevos, y se ha confirmado que únicamente contiene el Ticket 12 y la actualización de este diario. Durante el cierre no se ha añadido funcionalidad ni refactorizado el código.
- Se han ejecutado `:app:assembleDebug`, `:app:testDebugUnitTest` con `--rerun` y `:app:assembleDebugAndroidTest` mediante el Gradle Wrapper y el JDK de Android Studio. La ejecución ha terminado con `BUILD SUCCESSFUL`; la compilación ha reutilizado los archivos vigentes (`UP-TO-DATE`).
- Los informes XML confirman cuatro pruebas unitarias superadas, sin fallos, errores ni pruebas omitidas.
- Se han instalado los APK con `adb install -r`, conservando los datos del emulador, y se ha ejecutado el test instrumentado existente mediante `am instrument`. El resultado ha sido `OK (1 test)`.
- Estas pruebas existentes comprueban la utilidad de contraseñas y los ejemplos del proyecto; no automatizan el listado de clases, la consulta de inscritos ni la validación del rol administrador. Las pruebas manuales y los casos pendientes se han registrado por separado.
- Se ha ejecutado `git diff --check`, sin errores de formato. Git ha mostrado avisos de conversión de finales de línea LF/CRLF.
- No se han encontrado errores en la compilación ni en los tests ejecutados durante el cierre.

## Ticket 13 — Gestión de clases del administrador

Fecha del registro: 08/10/2026.

### Funcionalidades implementadas

- Se ha añadido `CREAR CLASE` en `GestionClasesActivity` y `EDITAR` y `ELIMINAR` en cada fila de clase.
- Se han creado `FormularioClaseActivity.java` y `activity_formulario_clase.xml`, compartidos para crear y editar. El formulario recibe `idUsuario`; si recibe también `idClase`, consulta la clase existente y carga sus datos.
- El formulario contiene nombre, fecha, hora y capacidad. Utiliza `DatePickerDialog` y `TimePickerDialog`, conservando los formatos de Room `dd/MM/yyyy` y `HH:mm`.
- Se valida nombre no vacío, fecha real con formato estricto, hora válida y capacidad entera mayor que cero. También se rechazan valores que no caben en un `int`.
- La creación utiliza `ClaseDao.insertar` y la edición utiliza `ClaseDao.actualizar`, conservando el identificador de la clase y sus reservas.
- Antes de guardar se comprueba que el usuario exista y sea administrador. La validación del rol, la comprobación de capacidad respecto a `ReservaDao.contarPorClase` y el guardado se realizan dentro de `runInTransaction`. No se permite reducir la capacidad por debajo del número de inscritos.
- La eliminación muestra un diálogo de confirmación. Antes de borrar se valida al administrador y se comprueba que no existan reservas; el rol, la existencia de la clase y el número de reservas se vuelven a comprobar dentro de la misma transacción que ejecuta `ClaseDao.eliminar`.
- Una clase con reservas no se elimina. Esta comprobación impide que se borren sus datos relacionados mediante la relación en cascada existente.
- Las operaciones Room se ejecutan con `ExecutorService` y la interfaz se actualiza con `runOnUiThread`. Se muestran mensajes de resultado, se desactiva `GUARDAR` durante el guardado y se bloquean las acciones del listado durante la eliminación.
- El listado se refresca en `onResume` al regresar del formulario y después de los intentos de eliminación. Se conserva `VOLVER` con `finish()`.
- Se han actualizado el manifiesto, los layouts del listado y de la fila, y `strings.xml`. Se han reutilizado los DAO sin modificar las entidades, el esquema, la versión de la BD ni las dependencias.

### Problemas detectados y ajustes aplicados

- Al revisar el código se detectó que la clase Yoga de demostración se creaba en `onOpen` si no coincidían su nombre, fecha y hora originales. Esto podía hacerla reaparecer tras editarla o eliminarla. Se ha trasladado únicamente la creación de esa clase a `onCreate`, conservando la inicialización de usuarios en `onOpen`.
- El inicio del cliente buscaba Yoga por nombre, fecha y hora fijos. Se ha ajustado la tarjeta para cargar la primera clase devuelta por `ClaseDao.obtenerTodas`, utilizando su ID real. La pantalla mantiene una sola tarjeta; todavía no muestra todas las clases ni permite elegir entre ellas.
- Durante las pruebas iniciales hubo interacción simultánea en el emulador, por lo que algunas pulsaciones de las comprobaciones no encontraron el control esperado. Se intentó abrir una instancia temporal, pero el emulador rechazó el arranque porque la instancia existente no se había iniciado en modo `read-only`. El usuario autorizó continuar con el emulador principal. Estas incidencias de las pruebas no fueron fallos de la aplicación.
- En la revisión y las pruebas del cierre no se han encontrado errores que requieran modificar el código del Ticket 13.

### Pruebas manuales realizadas

Durante la implementación:

- Se comprobó la edición de la clase temporal `PruebaT13`, cuya capacidad pasó de 22 a 23 plazas.
- Se intentó guardar capacidad cero y el formulario rechazó el guardado.
- Se observó la confirmación de borrado y posteriormente la clase temporal dejó de aparecer en el listado. Las pruebas iniciales se realizaron compartiendo el uso del emulador con el usuario.
- Se confirmó un intento de eliminar Yoga con una reserva existente; se conservaron la clase, su capacidad 15, un inscrito y 14 plazas disponibles.
- El cliente pudo consultar la tarjeta y el detalle de Yoga, con `Ya tienes una reserva`, y la reserva continuó apareciendo en Mis reservas.

En el cierre se ha comprobado nuevamente el ciclo completo en el emulador:

- Se creó `RevisionT13` con fecha `08/10/2026` elegida en DatePicker, hora `12:34` elegida en TimePicker y capacidad 3. Apareció en el listado con cero inscritos y tres plazas disponibles.
- Se editó su nombre a `RevisionT13Editada` y su capacidad a 4. El listado mostró los datos actualizados.
- Al reabrir el formulario, el nombre, fecha, hora y capacidad guardados continuaron presentes.
- Se canceló una confirmación de eliminación y después se volvió a abrir la confirmación para eliminar esa clase sin reservas. Tras confirmar, desapareció del listado.
- Se volvió a confirmar un intento de eliminar Yoga con inscritos. La eliminación quedó bloqueada: Yoga mantuvo capacidad 15, un inscrito y 14 plazas disponibles.

La clase temporal del cierre quedó eliminada. Se conservaron Yoga, su reserva existente y SPINNING con fecha `28/10/2026`, hora `23:20` y capacidad 25. No se crearon ni cancelaron reservas durante estas pruebas del cierre.

### Pendiente de prueba manual

- Reducción de capacidad por debajo de varios inscritos, con una capacidad propuesta mayor que cero.
- Rechazo de creación, edición y eliminación utilizando un usuario cliente, y casos de identificadores ausentes o inexistentes.
- Concurrencia entre reserva de un cliente y edición o eliminación por el administrador.
- Casos extremos de validación de fecha, hora y capacidad, incluida una capacidad fuera del rango de `int`.
- Edición de fecha y hora, recreación del formulario y conservación de cambios sin guardar al girar la pantalla.
- Reinicio después de editar o eliminar Yoga y comprobación de su creación únicamente en una instalación con BD nueva. No se ha borrado ni editado Yoga para realizar estas pruebas.

### Comprobaciones para el cierre

- Se han leído `AGENTS.md` y los cambios actuales y revisado el diff completo, incluidos los dos archivos nuevos. Los cambios corresponden al Ticket 13 y sus ajustes necesarios de integración; no se ha implementado el Ticket 14.
- Se han ejecutado `:app:assembleDebug`, `:app:testDebugUnitTest` con `--rerun` y `:app:assembleDebugAndroidTest` mediante el Gradle Wrapper y el JDK de Android Studio. El resultado ha sido `BUILD SUCCESSFUL`; el build ha reutilizado los archivos vigentes (`UP-TO-DATE`).
- Los informes XML confirman cuatro pruebas unitarias superadas, sin fallos, errores ni pruebas omitidas.
- Se han instalado los APK con `adb install -r`, conservando los datos locales, y ejecutado el test instrumentado existente mediante `am instrument`. El resultado ha sido `OK (1 test)`.
- Los tests existentes comprueban la utilidad de contraseñas y los ejemplos del proyecto; no automatizan el CRUD de clases, la validación de administrador ni la concurrencia. Las comprobaciones manuales y los casos pendientes se han registrado por separado.
- Se ha ejecutado `git diff --check`, sin errores de formato. Git ha mostrado avisos sobre finales de línea LF/CRLF.

### Punto de continuación — Ticket 14

Mostrar al cliente todas las clases disponibles desde Room y permitir seleccionar cuál abrir y reservar, reutilizando el paso de `idUsuario` e `idClase` y la lógica existente de `DetalleClaseActivity`.

Este trabajo queda pendiente. En el Ticket 13 el cliente sigue mostrando una única clase en su tarjeta; no se ha implementado el listado completo ni la selección entre varias clases.

## Ticket 14 — Listado de clases para el cliente

Fecha del registro: 14/10/2026.

### Funcionalidades implementadas

- `InicioClienteActivity` muestra todas las clases almacenadas en Room (`ClaseDao.obtenerTodas`), no solo la primera. Cada clase se pinta con una fila inflada de `item_clase_cliente.xml` dentro de un `LinearLayout` en un `ScrollView`.
- Cada fila muestra nombre, fecha, hora, capacidad y plazas disponibles (capacidad menos `ReservaDao.contarPorClase`). Si no quedan plazas aparece el aviso `Clase completa`; no se muestran plazas negativas.
- `VER CLASE` abre `DetalleClaseActivity` enviando `idUsuario` y el `idClase` real de esa fila. La reserva, el control de plazas y de duplicados siguen en `DetalleClaseActivity`, sin duplicar lógica.
- Si no hay clases se muestra `No hay clases`; si Room falla, un mensaje de error.
- El listado se recarga en `onResume`, por lo que se actualiza al volver desde el detalle o desde `MIS RESERVAS`.
- Se comprueba que el usuario existe y no es administrador, igual que en `MisReservasActivity`; en caso contrario se avisa y se cierra la pantalla.
- Las consultas Room se ejecutan en un `ExecutorService` y la interfaz se actualiza con `runOnUiThread`.
- Orden cronológico: las fechas se guardan como texto `dd/MM/yyyy`, por lo que `ORDER BY fecha` ordenaba por día antes que por año. Se ha cambiado la consulta de `obtenerTodas` para ordenar por `substr` de año, mes, día y después hora. No cambia el esquema ni los datos guardados. Esta consulta también la usa el listado del administrador, que queda ordenado igual.
- Archivos modificados: `InicioClienteActivity.java`, `ClaseDao.java`, `activity_inicio_cliente.xml`, `strings.xml`. Archivo nuevo: `item_clase_cliente.xml`.
- No se han modificado las entidades, el esquema, la versión de la BD, `DetalleClaseActivity` ni las dependencias.

### Pruebas automáticas

- `:app:assembleDebug` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL`.
- Informes XML: `ExampleUnitTest` (1 prueba) y `SeguridadContrasenasTest` (3 pruebas), cuatro en total, sin fallos, errores ni omitidas.
- Los tests existentes no cubren esta pantalla ni el orden de las clases; no se han añadido tests nuevos.

### Pruebas manuales

No se registra ninguna prueba manual como realizada en este ticket. Pendientes de hacer en el emulador:

- Listado con varias clases: datos correctos y todas visibles.
- Orden cronológico con fechas de distintos meses y años (por ejemplo `20/11/2026`, `05/12/2026`, `01/01/2027`), en la vista del cliente y en la del administrador.
- `VER CLASE` en una clase que no sea la primera: el detalle debe corresponder a esa clase.
- Reservar y volver: las plazas disponibles bajan y la reserva aparece en `MIS RESERVAS`.
- Cancelar desde `MIS RESERVAS` y volver: la plaza se recupera.
- Clase completa: aviso visible y reserva bloqueada en el detalle.
- Intento de reserva duplicada bloqueado.
- Sin clases: mensaje `No hay clases`.
- Scroll con muchas clases hasta `MIS RESERVAS`.
- Giro de pantalla sin errores.
- Navegación de `MIS RESERVAS` y `VOLVER`.

### Punto de continuación — Ticket 15

Pendiente de definir. Posibles mejoras:

- Saludo dinámico con el nombre del cliente (el texto `Hola Álvaro` sigue escrito a mano en `activity_inicio_cliente.xml`).
- Gestión de clientes desde el administrador (buscar usuarios, consultar sus datos y ver sus reservas).

## Ticket 15 — Gestión y consulta de clientes del administrador

Fecha del registro: 14/10/2026.

### Funcionalidades implementadas

- El botón `CLIENTES` de `InicioAdminActivity` abre `GestionClientesActivity` enviando `idUsuario`.
- `GestionClientesActivity` lista los usuarios que no son administradores con nombre, correo y teléfono si está registrado. Cada fila tiene `VER FICHA`.
- Buscador por nombre o correo con campo de texto y botón `BUSCAR` (también la tecla de buscar del teclado). Sin texto usa `UsuarioDao.obtenerClientes`; con texto usa `UsuarioDao.buscarClientes`. La lista se recarga en `onResume` conservando el texto escrito.
- Mensajes para cuando no hay clientes y para cuando la búsqueda no encuentra resultados.
- `FichaClienteActivity` muestra nombre, correo y teléfono (`No registrado` si no existe) y las clases en las que el cliente está inscrito con nombre, fecha y hora, o `El cliente no tiene reservas`. Las reservas se obtienen con `ReservaDao.obtenerPorUsuario` y cada clase con `ClaseDao.buscarPorId`.
- Ambas pantallas comprueban en Room que `idUsuario` pertenece a un administrador antes de mostrar datos. La ficha además rechaza ids inexistentes o de administradores.
- Botones `VOLVER` con `finish()`; datos refrescados en `onResume`; consultas Room en `ExecutorService` y actualización de la interfaz con `runOnUiThread`.
- No se muestran hashes ni sales de contraseña, y no se permite editar ni eliminar clientes ni cancelar reservas desde el administrador.
- Archivos nuevos: `GestionClientesActivity.java`, `FichaClienteActivity.java`, `activity_gestion_clientes.xml`, `activity_ficha_cliente.xml`, `item_cliente.xml`. Modificados: `InicioAdminActivity.java`, `AndroidManifest.xml`, `strings.xml` (se sustituye el texto `clientes_pendiente`, ya sin uso).
- Se han reutilizado los DAO existentes sin cambios. No se han modificado el esquema de Room, la versión de la BD, las entidades ni la lógica de reservas.

### Pruebas automáticas

- `:app:assembleDebug` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL`.
- Informes XML: `ExampleUnitTest` (1 prueba) y `SeguridadContrasenasTest` (3 pruebas), sin fallos, errores ni omitidas.
- Los tests existentes no cubren las pantallas de clientes; no se han añadido tests nuevos.
- Revisión del diff: solo archivos del ticket; sin referencias a hash ni sal en las nuevas pantallas.

### Observaciones

- El buscador usa `LIKE` de SQL, por lo que `%` y `_` escritos por el administrador actúan como comodines. No afecta a la seguridad ni a los datos.

### Pruebas manuales pendientes (no realizadas)

- Lista de clientes: solo clientes, con nombre, correo y teléfono si existe.
- Búsqueda por nombre, por correo, con mayúsculas y minúsculas distintas, sin resultados y con el texto borrado.
- Ficha de un cliente con reservas, sin reservas y sin teléfono.
- Reservar como cliente y comprobar la ficha como administrador; cancelar y volver a comprobar.
- `VOLVER` desde lista y ficha, y conservación del texto de búsqueda.
- Giro de pantalla en la lista y en la ficha.
- Mensaje `No hay clientes` sin clientes en la BD.
- Comprobar que `GESTIONAR CLASES`, el inicio del cliente y `MIS RESERVAS` siguen funcionando.

### Punto de continuación — Ticket 16

Propuesta: mostrar el nombre real del cliente en su pantalla de inicio, sustituyendo el saludo fijo `Hola Álvaro` de `activity_inicio_cliente.xml`. Pendiente de implementar.

## Ticket 16 — Saludos personalizados por usuario

Fecha del registro: 14/10/2026.

### Funcionalidades implementadas

- `InicioClienteActivity` sustituye el saludo fijo `Hola Álvaro` por `Hola [nombre]`. Reutiliza el `Usuario` que ya se consultaba con `UsuarioDao.buscarPorId` para validar el rol en `cargarClases()`, por lo que no se añade ninguna consulta. El saludo se actualiza en el mismo `runOnUiThread` que el listado de clases.
- `InicioAdminActivity` consulta el usuario con `UsuarioDao.buscarPorId` en un `ExecutorService` (`cargarSaludo()`). Si no existe o no es administrador, muestra `acceso_solo_administrador` y cierra la pantalla. Si es administrador, muestra `Hola [nombre]`. Si Room falla, se conserva el texto del layout `Bienvenido, administrador` y se registra el error en el log.
- Si el nombre es `null` o está vacío, se muestra el saludo genérico `Hola`.
- Los `TextView` del saludo tienen el id `textoSaludo`. Se añaden los textos `saludo_usuario` (`Hola %1$s`) y `saludo_generico` (`Hola`) en `strings.xml`. Ya no hay nombres escritos directamente en el código ni en los layouts.
- Archivos modificados: `InicioClienteActivity.java`, `InicioAdminActivity.java`, `activity_inicio_cliente.xml`, `activity_inicio_admin.xml`, `strings.xml`.
- No se han modificado los DAO, las entidades, el esquema de Room ni las dependencias.

### Pruebas automáticas

- `:app:assembleDebug` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL`.
- Informes XML: `ExampleUnitTest` (1 prueba) y `SeguridadContrasenasTest` (3 pruebas), sin fallos, errores ni omitidas.
- Los tests existentes no cubren los saludos; no se han añadido tests nuevos.
- El caso de nombre vacío se ha revisado en el código, pero no se ha probado en ejecución.

### Pruebas manuales pendientes (no realizadas)

- Inicio de cliente: el saludo muestra su nombre real.
- Inicio con otro cliente: el saludo cambia.
- Inicio de administrador: el saludo muestra su nombre y `GESTIONAR CLASES` y `CLIENTES` siguen funcionando.
- Listado de clases, `VER CLASE`, reserva, `MIS RESERVAS` y `VOLVER` siguen funcionando en el cliente.
- Giro de pantalla en ambos inicios.
- Usuario con nombre vacío (solo en una BD de prueba): debe mostrar `Hola` sin errores.

### Punto de continuación

Revisar los requisitos del Proyecto Intermodular para identificar qué falta antes de preparar la memoria, las pruebas y la entrega final.

## Ticket 17 — Correcciones de navegación y login

Fecha del registro: 14/10/2026.

### Correcciones implementadas

- Detectadas en la auditoría del proyecto realizada tras el Ticket 16.
- `activity_mis_reservas.xml`: se elimina el botón `MIS RESERVAS` que aparecía dentro de la propia pantalla de reservas y no tenía ninguna función. `MisReservasActivity` no lo referenciaba; el botón `botonMisReservas` de `activity_inicio_cliente.xml`, usado por `InicioClienteActivity`, se mantiene.
- `MainActivity`: tras un inicio de sesión correcto (cliente o administrador) se vacía `campoContrasena` antes de abrir la pantalla correspondiente. Así, al volver atrás al login la contraseña no aparece escrita. Si el login falla, la contraseña no se borra para poder corregirla.
- No se han modificado Room, entidades, DAO, dependencias ni otras pantallas.

### Pruebas automáticas

- `:app:assembleDebug` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL`.
- Informes XML: `ExampleUnitTest` (1 prueba) y `SeguridadContrasenasTest` (3 pruebas), sin fallos, errores ni omitidas.
- Búsqueda en el código: la única referencia Java a `R.id.botonMisReservas` es la de `InicioClienteActivity`.

### Pruebas manuales pendientes (no realizadas)

- Mis reservas sin el botón duplicado; `VOLVER` y `CANCELAR RESERVA` siguen funcionando.
- Login de cliente y de administrador, volver atrás: el email se conserva y la contraseña aparece vacía.
- Login con contraseña incorrecta: mensaje de error y la contraseña se conserva.
- Nuevo inicio de sesión tras volver al login.

## Requisitos oficiales identificados

Fuente: guía de Universae "Estructura básica del proyecto intermodular — Línea 2: Desarrollo de una aplicación", proporcionada por el usuario el 14/10/2026. Se resumen sin añadir requisitos que no aparezcan en ella.

### Obligatorios (la guía indica suspenso si faltan)

- Apartado 5 de la memoria (Contenidos): mockups, wireframes o prototipos de la interfaz; explicación de componentes (clases, métodos, estructura de carpetas); justificación de decisiones de diseño; descripción de las funciones; diagrama entidad-relación con un mínimo de 3 tablas relacionadas; diagrama de casos de uso con sus descripciones.
- Anexo I, manual de instalación/despliegue (pasos y requisitos de los equipos), y Anexo II, manual de usuario.

### Exigidos por la guía

- Código adjuntado mediante enlace a un repositorio con visibilidad pública (Google Drive o GitHub).
- Requisitos generales mínimos de la aplicación: Java/Kotlin en móvil; interfaz XML con componentes nativos y eventos de usuario; almacenamiento adecuado con la estructura de datos definida y documentada; proyecto bien estructurado con separación clara entre lógica de negocio y presentación; navegación coherente; experiencia intuitiva, accesible y visualmente coherente, con animaciones, transiciones y estilos; seguridad (almacenamiento seguro, autenticación, protección frente a vulnerabilidades comunes); rendimiento y adaptación a distintos tamaños de pantalla y orientaciones. La guía indica que estos requisitos pueden verse afectados por la naturaleza del proyecto, y que las funcionalidades no implementadas deben describirse y justificarse en la memoria.
- Estructura de la memoria: Resumen (300-500 palabras y 4-5 palabras clave), Abstract, Introducción (con análisis de mercado), Descripción y objetivos, Contenidos, Metodología y planificación (ciclo de vida, tareas, tabla de tiempos por fase con horas, control de versiones y copias de seguridad), Desarrollo (tecnologías y versiones, requisitos funcionales y no funcionales, diagrama de clases, diario de desarrollo, estructura de carpetas, pruebas y resultados), Conclusiones y proyección a futuro, Bibliografía y Anexos.

### Recomendados o valorados

- Uso de patrones arquitectónicos como MVVM o MVP en móvil ("se valorará"). El proyecto no los utiliza por decisión recogida en `AGENTS.md`; deberá justificarse en la memoria.
- Bibliografía siguiendo las normas de un manual de publicación ("se recomienda").

### Pendientes identificados respecto a la guía

- Revisar la separación entre lógica de negocio y presentación: actualmente las reglas de reservas, aforo y validaciones están dentro de las Activities. Decidir si se justifica en la memoria o se aplica un ajuste sencillo, sin cambiar la arquitectura sin consultarlo.
- Revisar los requisitos de experiencia de usuario (animaciones, transiciones, accesibilidad) y de adaptación a orientaciones y tamaños de pantalla.
- Preparar mockups, diagrama de casos de uso, diagrama de clases, requisitos funcionales y no funcionales, y los anexos obligatorios. El diagrama entidad-relación se realizó en diagrams.net (Ticket 2) pero no está en el repositorio.
- Comprobar que el repositorio de GitHub tiene visibilidad pública antes de la entrega.

### Punto de continuación

Revisar el plan de tickets de la auditoría con estos requisitos oficiales y decidir el siguiente ticket.

## Ticket 19 — Accesibilidad básica y adaptación visual

Fecha del registro: 14/10/2026.

### Objetivo

Corregir los problemas detectados en la auditoría de la guía oficial (Ticket 18) relacionados con el contraste en modo oscuro, la adaptación a la orientación horizontal, la coherencia de estilos, la accesibilidad básica y las transiciones entre pantallas. Solo se han modificado recursos XML; no se han cambiado Java, Room, entidades, DAO, dependencias ni reglas de negocio.

### Decisión: mantener el tema DayNight

Se valoró usar un tema claro fijo, pero se descartó: todas las Activities llaman a `EdgeToEdge.enable(this)`, que elige el color de los iconos de la barra de estado según el modo del sistema. Con un tema claro fijo y el dispositivo en modo oscuro, los iconos se verían blancos sobre fondo blanco, y corregirlo exigía modificar el Java de todas las Activities. Se ha mantenido `Theme.Material3.DayNight.NoActionBar` con colores propios para cada modo.

### Cambios realizados

- Colores: `values/colors.xml` define `color_primario`, `color_sobre_primario`, `color_titulo`, `fondo_tarjeta` y `texto_aviso` para el modo claro. El nuevo `values-night/colors.xml` define los mismos nombres con tonos adaptados al fondo oscuro (título lila claro `#D0BCFF`, tarjeta `#2B2930`, aviso `#FFB4AB`). Android elige automáticamente el archivo según el modo.
- Antes, las tarjetas tenían un fondo gris claro fijo (`#F2F2F2`) y el texto tomaba el color claro del tema oscuro, y el título morado `#4A148C` tenía poco contraste sobre fondo oscuro.
- Tema: `values/themes.xml` asigna `colorPrimary` y `colorOnPrimary`, por lo que los botones usan el morado de la aplicación. Se ha eliminado `values-night/themes.xml`, que redefinía el tema en modo oscuro sin estos valores y los anulaba.
- Layouts: los colores escritos directamente (`#4A148C`, `#F2F2F2`, `#B00020`) se han sustituido por `@color/...` en los 10 layouts de pantalla y en `item_clase_cliente.xml` e `item_cliente.xml`.
- Orientación horizontal: `activity_detalle_clase.xml` se ha envuelto en un `ScrollView` para que `RESERVAR` y `VOLVER` sean accesibles en horizontal. Se conservan los mismos IDs que usa `DetalleClaseActivity` (incluido `main`, ahora en el `ScrollView` raíz), los mismos textos y el mismo orden. Se ha ordenado la sangría y retirado `tools:ignore="ExtraText"`.
- Revisión de otros layouts: el resto de pantallas ya tenía `ScrollView`. `activity_mis_reservas.xml` mantiene la cabecera fija y la lista desplazable; en horizontal la zona de la lista queda reducida y se ha dejado como prueba manual.
- Accesibilidad: los 7 botones `VOLVER` tienen `contentDescription="@string/volver_descripcion"` ("Volver a la pantalla anterior"), para que el lector de pantalla no lea la flecha. El `VOLVER` de Mis reservas usa ahora `@string/volver` en lugar de un texto escrito en el XML. Los campos ya tenían `hint` o `labelFor` y no hay imágenes sin descripción.
- Transición: el tema define `android:windowAnimationStyle` con el estilo `AnimacionPantallas`, que usa las animaciones incluidas en Android `@android:anim/fade_in` y `@android:anim/fade_out` al abrir y cerrar pantallas. No requiere código Java ni archivos de animación propios. Si una versión de Android no la aplica, se muestra la transición por defecto.
- Archivos modificados: `values/colors.xml`, `values/themes.xml`, `values/strings.xml`, `activity_detalle_clase.xml`, `activity_ficha_cliente.xml`, `activity_formulario_clase.xml`, `activity_gestion_clases.xml`, `activity_gestion_clientes.xml`, `activity_inicio_admin.xml`, `activity_inicio_cliente.xml`, `activity_inscritos_clase.xml`, `activity_main.xml`, `activity_mis_reservas.xml`, `item_clase_cliente.xml`, `item_cliente.xml`. Nuevo: `values-night/colors.xml`. Eliminado: `values-night/themes.xml`.

### Pruebas automáticas

- `:app:assembleDebug` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL`.
- Informes XML: `ExampleUnitTest` (1 prueba) y `SeguridadContrasenasTest` (3 pruebas), sin fallos, errores ni omitidas.
- Comprobaciones sobre el código: los 5 colores existen en `values` y `values-night`; no quedan referencias al tema eliminado; los IDs de `activity_detalle_clase.xml` coinciden con los usados en `DetalleClaseActivity`; `volver_descripcion` aparece en los 7 botones `VOLVER`; no quedan colores hexadecimales en los layouts.
- La compilación verifica que los recursos existen, pero no el aspecto visual ni el contraste real.

### Pruebas manuales pendientes (no realizadas)

- Modo claro: título morado, botones morados con texto blanco, tarjetas gris claro con texto oscuro en todas las pantallas.
- Modo oscuro: fondo oscuro, título lila claro legible, tarjetas oscuras con texto claro, aviso `Clase completa` legible e iconos de la barra de estado visibles.
- Horizontal: desplazamiento hasta `RESERVAR` y `VOLVER` en el detalle; lista y `CANCELAR RESERVA` accesibles en Mis reservas; `GUARDAR` accesible en el formulario con el teclado abierto; login y búsqueda de clientes con el teclado abierto; giro con datos escritos.
- Transición de fundido al abrir y cerrar pantallas (o transición por defecto) y funcionamiento de todos los `VOLVER`.
- Opcional con TalkBack: `VOLVER` se anuncia como "Volver a la pantalla anterior".

### Punto de continuación

Antes de implementar el Ticket 20, revisar la separación entre lógica de negocio y presentación señalada en la guía oficial: decidir si se trasladan las validaciones y reglas de reservas y clases a clases Java sencillas o si se justifica en la memoria.

## Ticket 20A — Separación de las validaciones de clases y tests unitarios

Fecha del registro: 14/10/2026.

### Objetivo

Primer paso para cumplir el requisito de la guía oficial de "separación clara entre lógica de negocio y presentación": sacar de `FormularioClaseActivity` las reglas de validación de una clase y cubrirlas con pruebas unitarias, sin cambiar su comportamiento ni utilizar arquitecturas avanzadas.

### Archivos

- Nuevo paquete `com.example.gymmanager.logica`.
- Nuevo `logica/ValidacionesClase.java`: clase `final` con constructor privado y métodos `static`, con el mismo estilo que `SeguridadContrasenas`.
  - `fechaValida(String)`: formato `dd/MM/yyyy` y `SimpleDateFormat` estricto (`setLenient(false)`). Código trasladado sin cambios.
  - `horaValida(String)`: formato `HH:mm` entre `00:00` y `23:59`. Código trasladado sin cambios.
  - `capacidadValida(int)`: devuelve `true` si la capacidad es mayor que cero; equivale a la condición anterior `capacidad <= 0` negada.
- Nuevo `app/src/test/.../logica/ValidacionesClaseTest.java` con 7 tests JUnit.
- Modificado `FormularioClaseActivity.java`: se eliminan los métodos privados `fechaValida` y `horaValida` y los imports `SimpleDateFormat` y `ParseException`; las cinco comprobaciones (selectores de fecha y hora, y validación de fecha, hora y capacidad al guardar) llaman ahora a `ValidacionesClase`.

### Separación entre presentación y lógica

- `ValidacionesClase` contiene solo las reglas: recibe un dato y responde si es válido. No usa vistas, Context ni Room.
- `FormularioClaseActivity` mantiene lo que corresponde a la pantalla: leer los campos, convertir la capacidad con `Integer.parseInt`, mostrar errores con `setError` y `Toast`, `requestFocus`, el botón `GUARDAR` y la navegación.
- No se han modificado `guardarEnRoom`, Room, entidades, DAO, mensajes, layouts ni navegación.

### Por qué mejora la arquitectura

- La guía de Universae pide separar la lógica de negocio de la presentación. Ahora las reglas de validación de una clase están en un paquete propio (`logica`) y no dentro de la pantalla.
- Al no depender de Android, las reglas se pueden comprobar con tests unitarios que se ejecutan en el ordenador, sin emulador.
- Si otra pantalla necesitara validar una fecha o una capacidad, reutilizaría el mismo método en lugar de copiarlo.
- Se ha conseguido con una clase Java sencilla, sin MVVM, MVP ni dependencias nuevas.

### Pruebas automáticas

- Antes de trasladar el código se comprobó que los casos pedidos coincidían con el comportamiento existente; no fue necesario cambiar ninguna regla.
- `ValidacionesClaseTest`: `31/02/2026` inválida, `29/02/2028` válida, `1/1/2026` inválida, `24:00` inválida, `23:59` válida, capacidad `0` y `-1` inválidas, capacidad `1` válida.
- `:app:assembleDebug` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL`.
- Informes XML: `ValidacionesClaseTest` (7), `SeguridadContrasenasTest` (3) y `ExampleUnitTest` (1). En total 11 tests superados, sin fallos, errores ni omitidos.

### Pruebas manuales pendientes (no realizadas)

- Nombre vacío: error en el campo nombre.
- Guardar sin fecha o sin hora: error y aviso correspondiente.
- Capacidad `0` o vacía: error en capacidad.
- Crear una clase válida con los selectores: se guarda y aparece en el listado.
- Editar una clase: los selectores se abren con la fecha y hora guardadas.
- Editar bajando la capacidad por debajo de los inscritos: sigue bloqueado.

### Punto de continuación — Ticket 20B

Separar de las Activities la lógica de gestión de clases y reservas: trasladar `guardarEnRoom` (`FormularioClaseActivity`), `eliminarEnRoom` (`GestionClasesActivity`) y `reservarEnRoom` (`DetalleClaseActivity`) a clases del paquete `logica` (`GestorClases` y `GestorReservas`), manteniendo las transacciones `runInTransaction`, las comprobaciones de rol dentro de ellas, las reglas actuales y los mismos valores de retorno. Hacerlo en pasos pequeños, compilando y probando después de cada uno.

## Ticket 20B — Separación de la lógica de clases y reservas y pruebas instrumentadas

Fecha del registro: 14/10/2026.

### Objetivo

Completar la separación entre lógica de negocio y presentación iniciada en el Ticket 20A: sacar de las Activities las operaciones de crear, editar y eliminar clases y de reservar, manteniendo exactamente las mismas reglas, transacciones, permisos y mensajes, y comprobarlas con pruebas automatizadas.

### Nuevas clases de lógica

Ambas están en `com.example.gymmanager.logica`, son `final`, tienen constructor privado y métodos `static` (mismo estilo que `ValidacionesClase` y `SeguridadContrasenas`). No crean hilos ni usan vistas: reciben la base de datos y los identificadores, y devuelven el mensaje que mostrará la Activity.

- `GestorClases`:
  - `guardarClase(baseDatos, idUsuario, idClase, nombre, fecha, hora, capacidad)`: trasladado desde `FormularioClaseActivity.guardarEnRoom`. Si `idClase` es mayor que 0 edita la clase; si no, la crea. Devuelve un `R.string`.
  - `eliminarClase(baseDatos, idUsuario, idClase)`: trasladado desde `GestionClasesActivity.eliminarEnRoom`. Mantiene la comprobación previa y la repetición de comprobaciones dentro de la transacción. Devuelve un `R.string`.
- `GestorReservas`:
  - `reservar(baseDatos, idUsuario, idClase)`: trasladado desde `DetalleClaseActivity.reservarEnRoom`. Devuelve el mismo texto que antes.

### Cambios en las Activities

- `FormularioClaseActivity`, `GestionClasesActivity` y `DetalleClaseActivity` solo cambian la llamada al método trasladado y añaden su import. `DetalleClaseActivity` deja de importar `Reserva`, que ya no utiliza.
- Las Activities mantienen la lectura de campos, `ExecutorService`, `runOnUiThread`, la captura de errores, `Toast`, botones, `finish()`, la recarga de datos y la navegación.
- Se comparó automáticamente el código eliminado de cada Activity con el método nuevo: es el mismo, salvo la sangría y los identificadores, que ahora llegan como parámetros.

### Transacciones, aforo y permisos

- Los tres `runInTransaction` están ahora en `GestorClases` (2) y `GestorReservas` (1), con todas sus comprobaciones dentro. No queda ninguno en las Activities.
- Se conservan el orden de las comprobaciones (usuario, clase, rol, duplicado y aforo con `>=`), la comprobación de administrador al guardar y eliminar, el rechazo de reservas de administradores, el bloqueo de capacidad inferior a los inscritos y el bloqueo de eliminación de clases con reservas.
- Los valores de retorno no cambian, por lo que las comparaciones de las Activities (por ejemplo `R.string.clase_creada`) siguen funcionando.
- No se han modificado Room, entidades, DAO, esquema, interfaz, textos ni dependencias.

### Segundo cliente de demostración

- Se añade `Cliente Pruebas` (`cliente2@gymmanager.test`, rol cliente) en el callback `onOpen` de `GymManagerDatabase`, reutilizando `crearUsuarioDemoSiNoExiste`: mismo hash PBKDF2 con sal aleatoria y misma comprobación previa del email.
- Finalidad: probar manualmente reglas que necesitan dos clientes, como intentar reservar una clase completa.
- Como `onOpen` se ejecuta en cada apertura de la base de datos, el usuario se crea también en instalaciones existentes sin borrar datos, y no se duplica.

### Pruebas instrumentadas

- Nuevos `app/src/androidTest/.../logica/GestorReservasTest.java` (5 tests) y `GestorClasesTest.java` (6 tests), con `AndroidJUnit4`.
- Cada test crea en `@Before` una base de datos vacía con `Room.inMemoryDatabaseBuilder` y la cierra en `@After`. No utilizan `gymmanager.db` ni los datos de demostración, y los tests no dependen entre sí.
- Los usuarios de prueba se crean sin hash ni sal porque estas reglas solo consultan el rol; así se evita el coste de PBKDF2 en cada test.
- Cada test comprueba el mensaje devuelto y el estado final de la base de datos.

Reglas de negocio verificadas:

1. Un cliente puede reservar una clase con plazas disponibles.
2. Un cliente no puede reservar dos veces la misma clase.
3. No se puede reservar una clase con el aforo completo.
4. Un administrador no puede reservar.
5. Al reservar, el número de inscritos aumenta correctamente.
6. Un administrador puede crear una clase.
7. Un administrador puede editar una clase conservando sus reservas.
8. No se puede reducir la capacidad por debajo del número de inscritos.
9. Se puede eliminar una clase sin reservas.
10. No se puede eliminar una clase con reservas.
11. Un cliente no puede crear, editar ni eliminar clases.

### Ejecución y resultados

- `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL`.
- Tests unitarios: 11 superados (`ValidacionesClaseTest` 7, `SeguridadContrasenasTest` 3, `ExampleUnitTest` 1), sin fallos.
- Tests instrumentados: ejecutados en el emulador `emulator-5554`. No se usó `connectedDebugAndroidTest` porque desinstala la aplicación al terminar y habría borrado `gymmanager.db`. Se instalaron los APK con `adb install -r` (conserva los datos) y se ejecutaron con `adb shell am instrument -w -r com.example.gymmanager.test/androidx.test.runner.AndroidJUnitRunner`. Resultado: `OK (12 tests)` (los 11 nuevos y `ExampleInstrumentedTest`), sin fallos.
- Después de la ejecución se comprobó con `run-as` que `gymmanager.db` seguía presente en el emulador.
- En total, 23 pruebas automatizadas superadas.

### Pruebas manuales realizadas por el usuario en el emulador

- Reserva correcta: superada.
- Reserva duplicada: el botón queda desactivado y no permite duplicar.
- Clase completa: el segundo cliente no puede reservar la clase "Prueba Aforo" cuando quedan 0 plazas.
- Creación de clase: superada.

### Pruebas de interfaz pendientes (no realizadas)

- Administrador en el detalle de una clase: texto "Solo clientes pueden reservar" y botón desactivado.
- Edición de una clase desde el formulario: mensaje, datos actualizados en el listado y reservas conservadas.
- Reducción de capacidad por debajo de los inscritos desde el formulario: mensaje de error y el formulario no se cierra.
- Eliminación desde el listado de una clase sin reservas y de otra con reservas.
- Validaciones del formulario (Ticket 20A): nombre vacío, fecha u hora sin elegir y capacidad 0.

### Explicación para la memoria

La aplicación separa ahora dos responsabilidades:

- Las Activities (presentación) se encargan de la pantalla: leen lo que escribe el usuario, muestran mensajes, activan botones y navegan. También lanzan las operaciones en un hilo secundario para no bloquear la interfaz.
- El paquete `logica` (lógica de negocio) contiene las reglas del gimnasio: qué datos de una clase son válidos (`ValidacionesClase`), quién puede crear, editar o eliminar clases y cuándo (`GestorClases`), y cuándo se puede reservar (`GestorReservas`). Estas clases no conocen las pantallas.

Ventajas: las reglas están en un único sitio, se pueden reutilizar desde cualquier pantalla y se han podido comprobar con pruebas automáticas (unitarias para las validaciones e instrumentadas con una base de datos en memoria para las reglas que usan Room). Se ha logrado con clases Java sencillas, sin MVVM, MVP, Repository ni dependencias nuevas.

## Ticket 21 — Correcciones de interfaz en reservas y formulario de clases

Fecha del registro: 14/10/2026.

### Objetivo

Corregir tres problemas detectados en la auditoría visual realizada en el emulador tras el Ticket 20B, antes de empezar el rediseño de la aplicación.

### Correcciones

- Márgenes de Mis reservas: el contenido tocaba los bordes laterales de la pantalla. La causa era que el listener de márgenes del sistema de `MisReservasActivity` sustituye el padding de la vista raíz `main`, y el `padding="24dp"` estaba precisamente en esa vista. En `activity_mis_reservas.xml` el contenido se ha colocado dentro de un `LinearLayout` interior con `padding="24dp"`; la raíz conserva el tratamiento de los márgenes del sistema. Se mantienen los ids, el `ScrollView` desplazable y los listeners.
- Confirmación al cancelar una reserva: `CANCELAR RESERVA` llama ahora a `confirmarCancelacion`, que muestra un `AlertDialog` con el mensaje "¿Quieres cancelar esta reserva?" y los botones "Volver" y "Sí, cancelar". Solo "Sí, cancelar" ejecuta `cancelarReserva`, que no se ha modificado. Es el mismo tipo de diálogo que ya se usaba para eliminar clases.
- Título del formulario de clases: al crear mostraba "CREAR CLASE" porque reutilizaba el texto del botón de la pantalla de gestión. Ahora usa el nuevo texto `titulo_crear_clase` ("Crear clase"); al editar sigue mostrando "Editar clase". El botón `CREAR CLASE` de la gestión de clases no cambia.
- Archivos modificados: `activity_mis_reservas.xml`, `MisReservasActivity.java`, `FormularioClaseActivity.java` (1 línea) y `strings.xml` (`titulo_crear_clase`, `confirmar_cancelar_reserva`, `volver_dialogo`, `si_cancelar`).
- No se han modificado entidades, DAO, Room, lógica de negocio ni ids.

### Pruebas automáticas

- `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL`.
- Tests unitarios: 11 de 11 superados.
- Tests instrumentados en `emulator-5554`, instalando con `adb install -r` y ejecutando con `am instrument` (sin `connectedDebugAndroidTest`, para no borrar datos): `OK (12 tests)`. `gymmanager.db` se conservó.

### Pruebas visuales realizadas en el emulador

Se navegó por la aplicación con `adb` y se tomaron capturas, sin guardar, eliminar ni cancelar datos:

- Mis reservas en modo claro y oscuro: el contenido tiene margen de 24 dp a cada lado y `VOLVER` queda a la misma altura que en el resto de pantallas.
- El diálogo de cancelación aparece con el texto y los botones correctos, legible en modo claro y oscuro.
- Pulsar "Volver" en el diálogo no cancela: las dos reservas del cliente de demostración se conservan.
- Cerrar el diálogo con el botón atrás no cancela: las dos reservas se conservan.
- Formulario en modo crear: título "Crear clase".
- Formulario en modo editar: título "Editar clase" con los datos de la clase cargados, legible en modo oscuro.
- Salir del formulario sin guardar no modifica el listado de clases.

### Pruebas pendientes (no realizadas)

- Pulsar "Sí, cancelar" con una reserva temporal y comprobar que aparece "Reserva cancelada" y desaparece la fila.
- Estado vacío de Mis reservas: mensaje "No tienes reservas" con margen.
- Mis reservas en orientación horizontal.

## Ticket 22 — Identidad visual y recursos de GymManager

Fecha del registro: 14/10/2026.

### Objetivo

Crear una identidad visual coherente con Material3 (colores, estilos de texto, botones y tarjetas, e icono propio) y dejar preparados los recursos para el rediseño de las pantallas, sin modificar Java, Room, DAO, lógica de negocio ni ids, y sin añadir dependencias.

### Colores

- `values/colors.xml` y `values-night/colors.xml` definen una paleta semántica con los mismos nombres en ambos modos:
  - Acción principal: `color_primario` (`#4A148C` en claro, `#D0BCFF` en oscuro) y `color_sobre_primario`.
  - Acción secundaria y selección: `color_primario_contenedor` y `color_sobre_primario_contenedor`.
  - Acciones destructivas: `color_error` (`#B3261E` en claro, `#F2B8B5` en oscuro para mantener el contraste) y `color_sobre_error`.
  - Estado positivo: `color_exito`. Texto secundario: `texto_secundario`. Bordes: `color_borde`. Fondo del icono: `icono_fondo`.
  - Se conservan `color_titulo`, `fondo_tarjeta` y `texto_aviso`, ya utilizados.
- `values/themes.xml` asigna estos colores a los atributos de Material3 (`colorPrimary`, `colorPrimaryContainer`, `colorSecondaryContainer`, `colorError`, `colorOutline` y sus colores "sobre").

### Estilos reutilizables

- Nuevo `values/styles.xml`:
  - Textos: `Texto.Marca`, `Texto.TituloPantalla`, `Texto.TituloTarjeta`, `Texto.Normal`, `Texto.Secundario` y `Texto.Estado` con las variantes `.Exito` y `.Aviso`.
  - Botones basados en los estilos de Material3: `Boton.Principal` (relleno), `Boton.Secundario` (tonal), `Boton.Peligroso` (borde y texto rojos) y `Boton.Navegacion` (solo texto).
  - `Tarjeta`: `MaterialCardView` con esquinas y padding comunes.
- Nuevo `values/dimens.xml` con espacios (8, 16 y 24 dp), radio de tarjeta y tamaño de icono.
- Aplicados en este ticket: `Texto.Marca` en el título "GYMMANAGER" de 9 pantallas (sustituye 4 atributos repetidos) y `Boton.Navegacion` en los 7 botones `VOLVER`, que pasan a ser botones de texto discretos. El resto de estilos se aplicarán en los tickets siguientes, añadiendo `style="@style/..."` en los layouts.

### Icono de la aplicación

- Mancuerna blanca sobre fondo morado, en formato vectorial (icono "fitness_center" de Material Icons, licencia Apache 2.0) en `drawable/ic_marca.xml`.
- Android 8.0 o superior: icono adaptativo en `mipmap-anydpi-v26` (fondo `@color/icono_fondo`, primer plano `ic_launcher_foreground.xml` con la mancuerna en la zona segura central y versión monocroma para los iconos temáticos).
- Android 7.0 y 7.1: `mipmap-anydpi/ic_launcher.xml` e `ic_launcher_round.xml`, formados por una forma morada y la mancuerna.
- Se eliminan los 10 archivos `.webp` y `ic_launcher_background.xml` de la plantilla de Android Studio.

### Recursos preparados para el rediseño

- `ic_qr.xml`, `ic_calendario.xml` e `ic_perfil.xml` (Material Icons, Apache 2.0), con `tint` para adaptarse al modo claro y oscuro, para las futuras pantallas Mi QR, Clases con calendario y Perfil.
- `fondo_dia_seleccionado.xml` para el día elegido en el futuro calendario semanal compacto.
- Estas pantallas no se han implementado.

### Incidencia: estilo `Texto.Marca` no encontrado

- Problema: la primera compilación falló con `AAPT: error: resource style/Texto ... not found`.
- Causa: en Android, un estilo con un nombre como `Texto.Marca` hereda implícitamente de un estilo llamado `Texto`, que no existía. Los estilos `Boton.*` no fallaron porque declaran su `parent` explícitamente.
- Solución: añadir un estilo base vacío `<style name="Texto" />` en `styles.xml`.
- En esa ejecución fallida Gradle mostró resultados de tests de una compilación anterior; no se tuvieron en cuenta. Se borraron los informes, se recompiló y se repitieron todas las pruebas con el APK nuevo.

### Pruebas automáticas

- `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL` tras la corrección.
- Tests unitarios: 11 de 11 superados.
- Tests instrumentados en `emulator-5554` (`adb install -r` y `am instrument`): `OK (12 tests)`. `gymmanager.db` se conservó.
- En el cierre se repitieron `:app:assembleDebug` y los 11 tests unitarios, con resultado correcto.

### Comprobaciones visuales realizadas en el emulador (Android 16)

- El icono aparece en el cajón de aplicaciones: mancuerna blanca sobre círculo morado.
- Detalle de clase en modo claro y oscuro: `VOLVER` como botón de texto y título "GYMMANAGER" legible.
- Mis reservas en modo claro y oscuro: `VOLVER` discreto y título correcto.

### Pendiente de comprobar (no realizado)

- Pantalla de arranque con el icono (la captura se tomó antes de que apareciera).
- Icono en Android 7.0 y 7.1 (el emulador disponible es Android 16).
- Resto de pantallas con `Texto.Marca` y `Boton.Navegacion` aplicados.

### Punto de continuación — Ticket 23

Aplicar los estilos preparados en las listas: tarjetas `MaterialCardView`, nombre destacado y detalles secundarios, botones secundarios y botones peligrosos en rojo para `ELIMINAR` y `CANCELAR RESERVA`, conservando los ids existentes.

## Ticket 23 — Rediseño de listas, tarjetas y botones

Fecha del registro: 16/10/2026.

### Objetivo

Aplicar los estilos del Ticket 22 a las listas y botones: filas como tarjetas `MaterialCardView`, nombre separado de los datos secundarios, jerarquía de botones y títulos con estilo común. Sin modificar entidades, DAO, Room, lógica de reservas, navegación ni ids existentes, y sin añadir dependencias.

### Archivos modificados (19 iniciales)

- Layouts de fila (ahora `MaterialCardView` con estilo `Tarjeta`): `item_clase_cliente.xml`, `item_clase_admin.xml`, `item_cliente.xml` e `item_reserva.xml`. Cada fila tiene un `TextView` nuevo para el nombre (`textoNombreClaseCliente`, `textoNombreClaseAdmin`, `textoNombreCliente`, `textoNombreClaseReservada`) y se conservan los ids anteriores para los datos.
- `activity_detalle_clase.xml`: los datos de la clase van dentro de una tarjeta.
- Estilos de botón y de título: `activity_main.xml`, `activity_inicio_cliente.xml`, `activity_inicio_admin.xml`, `activity_gestion_clases.xml`, `activity_gestion_clientes.xml`, `activity_formulario_clase.xml`, `activity_ficha_cliente.xml`, `activity_inscritos_clase.xml` y `activity_mis_reservas.xml`.
- `values/strings.xml`: textos nuevos para datos de clase, email, fecha y hora y `CANCELAR RESERVA`.
- Java: `InicioClienteActivity`, `GestionClasesActivity`, `GestionClientesActivity` y `MisReservasActivity`.

### Estilos aplicados

- Botón principal: INICIAR SESIÓN, GESTIONAR CLASES, CLIENTES, CREAR CLASE, GUARDAR y RESERVAR.
- Botón secundario (tonal): VER CLASE, MIS RESERVAS, BUSCAR, VER INSCRITOS, EDITAR y VER FICHA.
- Botón peligroso (rojo): ELIMINAR y CANCELAR RESERVA.
- Textos: `Texto.TituloPantalla` en 9 layouts, `Texto.TituloTarjeta` para el nombre, `Texto.Secundario` para los datos y `Texto.Estado` (verde para plazas, `.Aviso` en rojo para "Clase completa").
- En la lista del administrador, VER INSCRITOS ocupa una fila y EDITAR y ELIMINAR comparten la de debajo a partes iguales.

### Cambios mínimos en Java

Solo `findViewById` y `setText`/visibilidad de los textos; no se tocan consultas, DAO ni lógica.
- Cada fila separa el nombre (`textoNombre...`) de los datos.
- `InicioClienteActivity`: las plazas aparecen en verde, o "Clase completa" en rojo si no quedan. Se usa un recurso `plurals` (`plazas_disponibles_cliente`) con `getResources().getQuantityString`: "1 plaza disponible" / "N plazas disponibles". Se eliminó el `Math.max`, porque con 0 plazas se muestra "Clase completa".
- `GestionClientesActivity`: email y teléfono como datos secundarios. `MisReservasActivity`: fecha y hora con un texto de recursos.

### Ajuste final antes del cierre

El plural de las plazas disponibles se añadió al cerrar el ticket (en la primera versión mostraba "1 plazas"). Con él, `strings.xml` e `InicioClienteActivity.java` tuvieron un cambio adicional.

### Incidencia: `jlink.exe does not exist`

- Problema: `:app:assembleDebug` falló con `jlink executable ... redhat.java-1.57.0 ... jlink.exe does not exist`.
- Causa: el daemon de Gradle se lanzó con el JRE de la extensión de Java de VS Code, que no incluye `jlink`. No es un fallo del proyecto.
- Solución: ejecutar Gradle con `--no-daemon "-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr"` (y `JAVA_HOME` apuntando al mismo JDK). No se modificó ningún archivo del proyecto. Alternativa en Android Studio: Settings → Build Tools → Gradle → Gradle JDK → `jbr`.

### Pruebas automáticas (ejecutadas al cierre, con el plural ya incluido)

- `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL`.
- Tests unitarios: 11 de 11 superados (ValidacionesClaseTest 7, SeguridadContrasenasTest 3, ExampleUnitTest 1).
- Tests instrumentados en `emulator-5554` (`adb install -r` y `am instrument`, sin desinstalar): `OK (12 tests)`.

### Comprobaciones visuales realizadas en el emulador (Android 16)

- Con el APK del primer desarrollo, en modo claro y oscuro: lista de clases del cliente, Mis reservas, detalle de clase, lista de clases del administrador, formulario de crear clase (sin guardar), lista de clientes, inicio del administrador (solo claro) y ficha del cliente. Sin textos cortados; EDITAR y ELIMINAR caben en una fila y los botones peligrosos se leen en ambos modos.
- Con el APK final: login en modo claro y oscuro correcto; "1 plaza disponible" en singular; "Clase completa" en rojo (claro) y rosado (oscuro) con la tarjeta bien distribuida; en horizontal las pantallas del cliente se desplazan y los botones son accesibles.
- Prueba aislada: se creó un usuario temporal de Android (user 10, con su propia base de datos) donde se bajó la capacidad de Yoga a 1 y se reservó; después se eliminó el usuario. `gymmanager.db` del usuario real no se modificó (sus fechas de última escritura son anteriores a estas pruebas).
- En las pruebas no se pulsó ELIMINAR ni CANCELAR RESERVA en los datos reales.

### Observaciones

- Al empezar el ticket, la reserva de Yoga del cliente demo ya no estaba en el emulador (Yoga mostraba 15 plazas y Mis reservas solo tenía SPINNING). No se ha determinado la causa.
- El detalle de clase muestra "Capacidad: 1 personas" y "Plazas disponibles: 0" con textos anteriores a este ticket; no se han cambiado.

### Pendiente de comprobar (no realizado)

- Pulsar "Sí, cancelar" en la reserva real y Mis reservas vacío.
- Pantalla de arranque con el icono e icono en Android 7.
- Orientación horizontal de las pantallas del administrador (solo se revisaron las del cliente).

### Punto de continuación — Ticket 24

Navegación inferior del cliente con cuatro pestañas (finalmente implementada en el Ticket 24); la barra superior con flecha de volver queda para un ticket posterior.

## Ticket 24 — Navegación inferior del cliente

Fecha del registro: 16/10/2026.

### Objetivo

Dar al cliente una barra inferior fija con cuatro pestañas (Mi QR, Clases, Mis clases y Perfil) que se mantiene visible al cambiar de sección. Sin modificar entidades, DAO, Room, reglas de reserva ni autenticación, sin añadir dependencias y sin implementar el QR real ni el calendario semanal.

### Arquitectura: una Activity contenedora y cuatro fragments

- `InicioClienteActivity` pasa a ser la pantalla contenedora: `activity_inicio_cliente.xml` tiene un `FragmentContainerView` (`contenedorSeccion`) y un `BottomNavigationView` de Material (`barraNavegacionCliente`, menú `menu/menu_cliente.xml`, etiquetas siempre visibles).
- Al elegir una pestaña, `mostrarSeccion` hace `replace` del fragment. La barra pertenece a la Activity, así que no se recrea al cambiar de sección.
- Al entrar se abre Clases (`setSelectedItemId` solo si `savedInstanceState == null`); al girar la pantalla Android restaura la pestaña y el fragment.
- Se eligieron fragments (en lugar de cuatro Activities con la barra repetida) porque es la forma estándar de tener secciones bajo una barra común y no requiere librerías nuevas: `appcompat` ya incluye `androidx.fragment`.

### Las cuatro pestañas

- **Mi QR** (`MiQrFragment`, `fragment_mi_qr.xml`): tarjeta con el icono QR y el texto "Aquí se mostrará tu código QR personal." No genera ningún QR ni usa la base de datos.
- **Clases** (`ClasesFragment`, `fragment_clases.xml`): el listado anterior de `InicioClienteActivity` (saludo, tarjetas del Ticket 23, plurales de plazas y "Clase completa"). VER CLASE abre `DetalleClaseActivity` con el usuario y la clase; al volver se refresca en `onResume`.
- **Mis clases** (`MisClasesFragment`, `fragment_mis_clases.xml`): la antigua `MisReservasActivity` convertida en fragment, con el mismo diálogo de confirmación "Sí, cancelar" / "Volver".
- **Perfil** (`PerfilFragment`, `fragment_perfil.xml`): nombre y correo del usuario autenticado en una tarjeta y botón CERRAR SESIÓN. No muestra contraseña ni hash.
- Icono nuevo `drawable/ic_mis_clases.xml` (Material "list", Apache 2.0); se usan `ic_qr`, `ic_calendario` e `ic_perfil` del Ticket 22. Textos nuevos en `strings.xml` (pestañas, texto de Mi QR y CERRAR SESIÓN).

### Paso del idUsuario y reutilización de la lógica

- `InicioClienteActivity` lee `idUsuario` del Intent una sola vez (si no es válido, avisa y cierra) y lo expone con `getIdUsuario()`. Cada fragment lo obtiene de su Activity, de modo que todas las pestañas usan el mismo cliente autenticado.
- La lógica de clases y reservas no se duplica: el código de `InicioClienteActivity` y `MisReservasActivity` se movió a los fragments con los mismos accesos a Room y las mismas comprobaciones de rol (un administrador no puede usar estas pantallas). Los hilos siguen siendo un `ExecutorService` por fragment y los resultados se ignoran si el fragment ya no está añadido (`isAdded()`).
- No se modifican entidades, DAO, Room, `GestorReservas` ni las reglas de capacidad.

### Eliminación de archivos antiguos

- Se comprobó con una búsqueda que `MisReservasActivity.java` y `activity_mis_reservas.xml` solo se referenciaban entre sí (y en un comentario), y se eliminaron junto con su entrada del `AndroidManifest.xml`. El primer intento de borrado lo denegó el sistema; se repitió tras la confirmación explícita.

### Corrección de la navegación Atrás

- Antes, `MainActivity` no se cerraba al iniciar sesión, por lo que Atrás desde la pantalla principal volvía al login con la sesión abierta (para cliente y administrador).
- Ahora `MainActivity` llama a `finish()` tras abrir `InicioAdminActivity` o `InicioClienteActivity`. No se modifican las reglas de autenticación.
- CERRAR SESIÓN del cliente abre `MainActivity` con `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`: se borran las pantallas anteriores y Atrás sale de la app.

### Incidencia visual inicial

- Problema: en la primera versión solo se veía la etiqueta de la pestaña activa y quedaba una franja vacía debajo de la barra.
- Causa: con cuatro opciones, Material muestra por defecto solo la etiqueta de la seleccionada, y la Activity añadía además el margen inferior del sistema sobre la barra.
- Solución: `app:labelVisibilityMode="labeled"` en la barra, y la Activity ya no aplica padding inferior (la barra respeta por sí misma la barra del sistema).

### Pruebas automáticas (ejecutadas durante el desarrollo y repetidas en el cierre)

- Durante el desarrollo, con el código final: `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:testDebugUnitTest --rerun` con `BUILD SUCCESSFUL`; 11 de 11 tests unitarios; 12 instrumentados (`OK (12 tests)`) en `emulator-5554` con `adb install -r` y `am instrument`. Se usó el JDK de Android Studio por la incidencia de `jlink` del Ticket 23.
- Las ejecuciones del cierre (compilación y tests unitarios) se indican en el apartado "Pruebas del cierre".

### Comprobaciones visuales realizadas en el emulador (Android 16)

- Las cuatro pestañas en modo claro y oscuro: la barra queda fija y no tapa contenido.
- Datos correctos: Clases con 3 clases y sus plazas; Mis clases con SPINNING; Perfil con el nombre y correo del cliente. Con el segundo cliente (`cliente2`): Perfil con sus datos y Mis clases solo con "Cross training".
- Detalle de clase con el usuario correcto y vuelta a la pestaña Clases con la barra.
- Diálogo de cancelación en Mis clases (claro y oscuro): "Volver" y cerrar con Atrás no cancelan la reserva real.
- Orientación horizontal de las cuatro pestañas en claro y oscuro: el contenido se desplaza por encima de la barra.
- Atrás: sale de la app para cliente, segundo cliente y administrador; tras CERRAR SESIÓN aparece el login con los campos vacíos y Atrás sale de la app.

### Prueba de reserva y cancelación en un usuario Android temporal

- Para no modificar los datos reales se creó un usuario temporal de Android (con su propia base de datos) en el emulador, donde se probó: sin reservas → reservar Yoga (Clases pasa de 15 a 14 plazas y Mis clases muestra la reserva) → "Sí, cancelar" (Mis clases vacío y Clases vuelve a 15). El usuario temporal se eliminó después.
- `gymmanager.db` del usuario real no se modificó y no se reservó ni canceló nada con los usuarios reales.

### Pendiente de comprobar o resolver (no realizado)

- Accesibilidad de CERRAR SESIÓN en horizontal: con la barra visible queda parcialmente tapado y hay que desplazar el contenido; no se ha comprobado a mano que el botón se alcance con scroll.
- El administrador no tiene todavía cierre de sesión (tras la corrección de Atrás, para cambiar de usuario debe cerrar la app).
- Acceso del cliente a otras pantallas y orientación horizontal de las pantallas del administrador, no revisadas en este ticket.
- Mi QR y el calendario semanal siguen sin implementarse (no era objetivo de este ticket).

### Pruebas del cierre

- Ejecutado en el cierre (con los informes de tests anteriores borrados): `:app:assembleDebug` y `:app:testDebugUnitTest --rerun` con `BUILD SUCCESSFUL`; 11 de 11 tests unitarios superados (ValidacionesClaseTest 7, SeguridadContrasenasTest 3, ExampleUnitTest 1).
- Los 12 tests instrumentados no se repitieron en el cierre; su resultado (`OK (12 tests)`) corresponde a la ejecución durante el desarrollo, con el mismo código.

### Punto de continuación — Ticket 25

Pendiente de definir con el usuario.

## Ticket 25 — Calendario semanal en la pestaña Clases

Fecha del registro: 16/10/2026.

### Objetivo

Sustituir el listado de todas las clases juntas por un calendario semanal compacto (lunes a domingo) y la lista de clases del día seleccionado, ordenadas por hora. Sin modificar Room, DAO, entidades ni reglas de reserva, sin añadir dependencias y sin tocar las otras pestañas.

### Solución implementada

- **Formato real de los datos:** las fechas se guardan como texto `dd/MM/yyyy` y las horas como `HH:mm`. `ClaseDao.obtenerTodas()` ya devuelve las clases ordenadas por fecha y hora, así que no se añadió ninguna consulta: se filtra la lista en Java por el día elegido, suficiente para un proyecto de este tamaño.
- **Lógica sin Android:** nueva clase `logica/CalendarioSemanal` con métodos pequeños: `soloDia`, `lunesDeLaSemana`, `diasDeLaSemana`, `sumarDias`, `mismoDia`, `formatearFecha`, `mesYAnio`, `descripcionDia` y `clasesDelDia` (filtra por fecha y ordena por hora). Usa `Calendar` porque `java.time` no está disponible en Android 7 (minSdk 24) sin ampliar el proyecto.
- **Pantalla:** `fragment_clases.xml` muestra, bajo el saludo, la cabecera con el mes y año y las flechas ‹ y › de semana anterior y siguiente, la fila de siete días y la lista de tarjetas. Cada día es un `item_dia_calendario.xml` (abreviatura LUN, MAR, MIÉ... y número en dos líneas) que `ClasesFragment` añade en Java; el día elegido usa `fondo_dia_seleccionado` y los colores de la paleta. Se mantienen las tarjetas `MaterialCardView` del Ticket 23 y la barra inferior del Ticket 24.
- **Funcionamiento:**
  - Al abrir se selecciona la fecha actual.
  - Pulsar un día actualiza la lista sin abrir otra Activity ni volver a leer Room.
  - Al cambiar de semana se suman o restan 7 días, de modo que se mantiene el mismo día de la semana. El mes y año de la cabecera son los del día elegido.
  - VER CLASE abre el detalle existente con el `idUsuario` correcto; al volver se conserva el día y se recargan los datos en `onResume`.
  - El día elegido se guarda en `onSaveInstanceState` para conservarlo al girar el dispositivo.
  - Si el día no tiene clases se muestra "No hay clases programadas para este día".
  - Los datos son los reales de Room: no se añadieron clases de ejemplo.
- **Clases pasadas:** no se ocultan; siguen apareciendo al consultar fechas anteriores. La etiqueta "Finalizada" y la prohibición de reservarlas se dejan para un ticket posterior, tanto en interfaz como en lógica de negocio, para no dejar reglas inconsistentes.
- Accesibilidad: cada día tiene `contentDescription` con su nombre completo (por ejemplo "lunes 12 de octubre") y las flechas tienen descripción.

### Archivos

- Creados (3): `logica/CalendarioSemanal.java`, `res/layout/item_dia_calendario.xml` y `test/.../logica/CalendarioSemanalTest.java`.
- Modificados (3): `ClasesFragment.java`, `fragment_clases.xml` y `strings.xml` (días abreviados, semana anterior y siguiente, flechas y "No hay clases programadas para este día").
- Se elimina el título "Próximas clases" de la pestaña, sustituido por el calendario.

### Pruebas automáticas

- Antes de compilar se borraron los informes de tests anteriores.
- `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL` (con el JDK de Android Studio).
- Tests unitarios: 22 de 22 superados (los 11 anteriores más 11 nuevos de `CalendarioSemanalTest`: semana de lunes a domingo, domingo y lunes dentro de su semana, semana que cruza de mes, suma y resta de 7 días con cambio de año, mes y año en español, comparación de días, filtrado y orden por hora, día sin clases y clases pasadas).
- Tests instrumentados con `adb install -r` y `am instrument`, sin desinstalar la app: `OK (12 tests)` en `emulator-5554`.
- Las ejecuciones del cierre (compilación, tests unitarios y `git diff --check`) se indican en el apartado "Pruebas del cierre".

### Comprobaciones realizadas en el emulador (Android 16)

- Al abrir se selecciona el viernes 16/10/2026 y aparece "No hay clases programadas para este día".
- Días con clases: MIÉ 14 muestra Cross training, LUN 12 muestra Yoga y MIÉ 28 muestra SPINNING, con sus plazas.
- Cambio de semana: mantiene el mismo día de la semana. La cabecera pasa de Octubre 2026 a Noviembre 2026 y, avanzando 9 semanas más, a Enero 2027 (cambio de año); retrocediendo vuelve a Octubre 2026.
- Detalle: al entrar desde el 28/10 y volver, se conserva el 28/10 y los datos se recargan.
- Giro a horizontal: se conserva la fecha y el calendario se ve completo.
- Modo claro y oscuro: el día seleccionado, las flechas y las tarjetas se leen bien.
- Varias clases el mismo día: se probó en un usuario Android temporal con su propia base de datos (eliminado al terminar). El 12/10 tenía Yoga (18:00) y otra clase creada después a las 11:05, y salen ordenadas por hora.
- `gymmanager.db` del usuario real no se modificó y no se reservó ni canceló nada con los usuarios reales.

### Limitaciones y pendientes

- Orientación horizontal: con la barra inferior visible, las tarjetas quedan bajo el calendario y hay que desplazar el contenido (misma limitación que en las otras pestañas).
- Conservación de la fecha entre pestañas: al salir de Clases y volver desde otra pestaña, el calendario vuelve a la fecha de hoy; solo se conserva al volver del detalle o al girar la pantalla. Se resolvería guardando el día en `InicioClienteActivity`.
- Clases pasadas: siguen siendo visibles y reservables; la etiqueta "Finalizada" y la prohibición de reservar se implementarán en un ticket posterior.
- El día actual no se marca de forma especial; solo se selecciona al abrir.
- Incidencia en la prueba: al crear las clases de prueba en el usuario temporal por adb, el campo Nombre no recibió bien el texto y una clase quedó con el nombre "Pr". Solo afectó a esa base temporal, que ya no existe.

### Pruebas del cierre

- Ejecutado en el cierre, con los informes de tests borrados antes: `:app:assembleDebug` y `:app:testDebugUnitTest --rerun` con `BUILD SUCCESSFUL`; 22 de 22 tests unitarios superados (ExampleUnitTest 1, CalendarioSemanalTest 11, ValidacionesClaseTest 7, SeguridadContrasenasTest 3).
- Los 12 tests instrumentados no se repitieron en el cierre; su resultado (`OK (12 tests)`) corresponde a la ejecución durante el desarrollo, con el mismo código.
- `git diff --check` sin errores de espacios en los archivos del ticket.

### Punto de continuación — Ticket 26

Ticket 26 realizado: QR personal persistente (ver su apartado).

## Ticket 26 — QR personal persistente

Fecha del registro: 16/10/2026.

### Objetivo

Que cada cliente tenga un código QR real, único y persistente en la pestaña Mi QR: distinto para cada usuario, igual al cerrar sesión, reiniciar o actualizar la aplicación, visible sin Internet, sin datos personales y que permita identificar al cliente con un lector en el futuro. Sin lector QR, regeneración ni revocación en este ticket, y sin cambiar las reglas de reserva.

### Decisión: UUID aleatorio persistente

- Se comparó (A) un identificador aleatorio guardado en la base de datos con (B) derivar el contenido del `idUsuario`. Se eligió A: con B los ids son consecutivos (1, 2, 3...) y cualquiera podría fabricar el QR de otro usuario; con A el código no se puede adivinar y se podría regenerar o revocar en el futuro sin cambiar el `idUsuario`.
- Contenido del QR: `gymmanager:qr:<UUID>` (UUID aleatorio de Java, 122 bits). El prefijo permite a un lector futuro rechazar QR de otras aplicaciones. No incluye nombre, correo, teléfono, contraseña ni hash.
- Todos los usuarios, incluido el administrador, tienen código; solo se muestra en la pestaña Mi QR del cliente (el administrador no tiene esa pestaña).

### Base de datos: columna `codigoQr` y migración Room 1 → 2

- `Usuario` tiene un campo nuevo `codigoQr` (texto, admite nulos) con un índice único `index_usuarios_codigoQr`, que garantiza que dos usuarios no compartan el mismo código. `UsuarioDao` incorpora `buscarPorCodigoQr`, el punto de entrada para un futuro lector.
- `GymManagerDatabase` pasa a `version = 2` con `MIGRACION_1_2`: `ALTER TABLE usuarios ADD COLUMN codigoQr TEXT`, asignación de un UUID distinto a cada usuario existente y creación del índice único. Solo añade datos: no borra ni modifica el resto de columnas, ni las clases ni las reservas.
- No se usa `fallbackToDestructiveMigration`: sin migración, la aplicación fallaría en lugar de borrar datos.
- Los códigos existentes nunca se regeneran automáticamente. Los usuarios de demostración nuevos reciben el código una sola vez al insertarse. Como red de seguridad existe `asignarCodigosQrFaltantes`, un método explícito e idempotente que solo rellena filas con `codigoQr IS NULL` (con `UPDATE ... AND codigoQr IS NULL`) y no hace nada si no hay ninguna; se llama en `onOpen` y en la propia migración. Por esta vía no se puede cambiar el código de un usuario que ya lo tiene.
- Ni los logs ni los mensajes de error muestran el código: el único `Log.e` de la pestaña registra la excepción, no el UUID.

### Copia de seguridad previa a la migración real

- Antes de instalar la versión con migración sobre la base real del emulador se hizo una copia con la aplicación parada: `gymmanager.db`, `gymmanager.db-wal` y `gymmanager.db-shm` copiados juntos (el WAL tenía 387 KB de datos pendientes), con sus sumas MD5, y una copia consolidada en un solo archivo (`.backup` de SQLite sobre una copia de trabajo) más el esquema real de la versión 1.
- Verificación: `PRAGMA integrity_check` devuelve `ok` tanto en el triple de archivos como en la copia consolidada, que conserva 3 usuarios, 3 clases y 2 reservas; los volcados SQL de ambas son idénticos y las sumas MD5 de los archivos copiados coinciden con las originales.
- Ubicación definitiva: `C:\Users\Usuario\Documents\Backups\GymManager\pre_ticket26\` (fuera del repositorio). La base de datos y los códigos personales no se incluyen en el repositorio ni se publican en GitHub.
- Resultado de la migración real: 3 usuarios migrados, cada uno con un código distinto; versión 2; `integrity_check` = `ok`; índice único y columna `TEXT` que admite nulos, tal como los espera Room; usuarios (hash y sal de contraseña incluidos), clases y reservas idénticos a la copia (comparados con `cmp`). El inicio de sesión funciona con las contraseñas migradas y, tras todas las pruebas, los códigos son los mismos que justo después de migrar.

### Generación y visualización del QR (ZXing)

- Nueva dependencia declarada en `gradle/libs.versions.toml` y `app/build.gradle.kts`: `com.google.zxing:core:3.5.3` (Apache 2.0). Es Java puro, funciona sin conexión y no necesita servicios de Google; solo se usa para generar la matriz de módulos.
- `logica/CodigoQr` (sin Android, por lo que se puede probar con JUnit): `generarCodigo`, `esCodigoValido`, `crearMatriz` (corrección de errores M y margen de 4 módulos) y `crearPixeles` (negro sobre blanco, solo dos colores, también en modo oscuro para que sea legible).
- `MiQrFragment` lee el código del usuario en un hilo con Room, lo valida y dibuja un `Bitmap` de 720 px en un `ImageView`. No genera ningún código al abrir la pestaña: solo lee el guardado. Si el usuario no es válido o falla algo, muestra un mensaje y no el QR.

### Pruebas automáticas

- Se borraron los informes de tests anteriores antes de compilar. `:app:assembleDebug`, `:app:assembleDebugAndroidTest` y `:app:testDebugUnitTest --rerun` con `BUILD SUCCESSFUL` (con el JDK de Android Studio).
- Tests unitarios: 30 de 30 superados. Los 8 nuevos de `CodigoQrTest` comprueban formato y prefijo, ausencia de datos personales, unicidad de 1000 códigos, rechazo de textos inválidos, que un QR generado se decodifica con ZXing y devuelve exactamente su contenido (20 códigos distintos), margen blanco y dos colores, y que códigos distintos dan QR distintos.
- Tests instrumentados en `emulator-5554` con `adb install -r` y `am instrument`, sin desinstalar: `OK (17 tests)`. Los 5 nuevos de `MigracionCodigoQrTest` usan una base temporal propia (`migracion_prueba.db`, que se borra) con el esquema real de la versión 1 y 3 usuarios, 3 clases y 2 reservas, y comprueban: código válido y distinto para cada usuario, conservación de usuarios, contraseñas, clases y reservas, esquema final (columna e índice único) validado por Room, rechazo de un código repetido, código estable al cerrar y reabrir con `buscarPorCodigoQr`, y reparación idempotente. Estos tests nunca abren `gymmanager.db`.
- Las ejecuciones del cierre (compilación y tests unitarios) se indican en el apartado "Pruebas del cierre"; los 17 instrumentados no se repitieron porque el código no cambió.

### Comprobaciones visuales y de persistencia en el emulador (Android 16)

- Mi QR en modo claro y oscuro: QR negro sobre blanco con margen, sin Internet.
- Se decodificaron capturas reales de pantalla con ZXing (programa temporal fuera del proyecto) y el texto leído coincide con el código guardado en la base: el QR de un cliente se lee igual en claro, oscuro, tras cerrar sesión y volver a entrar y tras cerrar y reabrir la aplicación; otro cliente tiene un QR diferente.
- El perfil de cada cliente corresponde a su QR; el administrador no tiene la pestaña Mi QR.

### Limitaciones y pendientes

- Un QR estático puede copiarse con una captura o una foto y no demuestra que quien lo enseña sea su titular. No caduca; si se filtra hay que regenerarlo (regeneración y revocación no implementadas). El código está en claro en la base local, que en un móvil con root se puede leer. Un control de acceso más sólido usaría códigos que cambian cada pocos segundos o firmados con caducidad, lo que necesita un servidor o una clave compartida con el lector y queda fuera del alcance del TFG; se recoge como limitación en la memoria.
- Pendiente de comprobar: el escaneo con una cámara física (la lectura se ha comprobado con ZXing sobre las capturas de pantalla).
- En horizontal, con la barra inferior visible, el QR queda cortado por el borde de la barra y hay que desplazar el contenido para verlo entero; tras desplazarse se lee correctamente (misma limitación que las otras pestañas).
- No existe todavía lector QR, regeneración ni revocación de códigos.

### Pruebas del cierre

- Ejecutado en el cierre, con los informes de tests borrados antes: `:app:assembleDebug` y `:app:testDebugUnitTest --rerun` con `BUILD SUCCESSFUL`; 30 de 30 tests unitarios superados (ExampleUnitTest 1, CalendarioSemanalTest 11, CodigoQrTest 8, ValidacionesClaseTest 7, SeguridadContrasenasTest 3).
- Los 17 tests instrumentados no se repitieron en el cierre; su resultado (`OK (17 tests)`) corresponde a la ejecución durante el desarrollo, con el mismo código.
- La copia de seguridad definitiva se verificó de nuevo antes del commit: las sumas MD5 de los tres archivos coinciden, `integrity_check` = `ok` y la copia consolidada conserva 3 usuarios, 3 clases y 2 reservas.

### Punto de continuación — Ticket 27

Ticket 27 realizado: bloqueo de reservas y cancelaciones de clases finalizadas (ver su apartado).

## Ticket 27 — Clases finalizadas y conservación de reservas históricas

Fecha del registro: 16/10/2026.
Tiempo aproximado de implementación: no registrado en el traspaso; no se estima sin datos.

### Implementación revisada

- Se considera una clase «Finalizada» desde su fecha y hora de inicio, incluido el instante exacto de comienzo. El modelo no tiene duración ni hora de fin; esta etiqueta significa que la clase ya ha comenzado.
- `logica/ValidacionesClase.java` centraliza la interpretación de fecha y hora local del dispositivo. Exige `dd/MM/yyyy` y `HH:mm`, comprueba fechas reales con `setLenient(false)` y acepta valores nulos sin lanzar una excepción. `estaFinalizada` identifica clases ya comenzadas; `admiteCambios` solo admite clases futuras con datos válidos. Una fecha inválida no se etiqueta como finalizada, pero tampoco permite reservar ni cancelar.
- `logica/GestorReservas.java` comprueba fecha y hora dentro de `runInTransaction` antes de insertar una reserva. Mantiene las comprobaciones de usuario, rol cliente, duplicados y aforo. El nuevo método `cancelar` busca la reserva entre las del propio usuario, vuelve a consultar la clase y solo elimina si todavía es futura y válida, dentro de otra transacción. No permite cancelar reservas ajenas.
- Las llamadas de producción utilizan la hora actual al solicitar la operación al gestor. Las sobrecargas con `ahoraMillis` permiten probar los límites temporales con una referencia fija, sin depender del día de ejecución.
- `ClasesFragment.java` muestra «Finalizada» en lugar de las plazas o «Clase completa» para clases pasadas. `DetalleClaseActivity.java` muestra el estado y mantiene desactivada la reserva si la clase ya ha comenzado o tiene fecha u hora inválidas.
- `MisClasesFragment.java` conserva visibles las reservas históricas, muestra «Finalizada» y oculta su botón de cancelación. Las cancelaciones confirmadas pasan por `GestorReservas.cancelar`, de modo que la regla se vuelve a comprobar aunque la pantalla se hubiera abierto antes del inicio de la clase.
- Recursos implicados: `item_clase_cliente.xml`, `item_reserva.xml` y `values/strings.xml`, con las etiquetas y los textos nuevos.
- No se borran reservas por el paso del tiempo ni se añaden entidades, consultas DAO, dependencias o migraciones. Se mantiene el esquema y la versión 2 de Room.

### Pruebas y ajuste del test QR

- `ValidacionesClaseTest.java` pasa de 7 a 22 tests: clases de ayer, de hoy antes y después de la hora, comienzo exacto, un minuto antes, fechas futuras y antiguas, año bisiesto, fechas imposibles, horas fuera de rango, formatos incorrectos y datos nulos. Los casos temporales usan una fecha de referencia fija.
- `GestorReservasTest.java` pasa de 5 a 19 tests con Room en memoria: restricciones temporales al reservar y cancelar, comienzo exacto, aforo de una clase futura, conservación del historial, reserva ajena o inexistente y rechazo de fechas y horas inválidas. También se adaptan los tests anteriores a la hora fija. Estos tests no abren `gymmanager.db`.
- Según el traspaso del desarrollo, se ejecutaron y superaron 46 tests unitarios y 31 instrumentados antes de esta revisión. Los 31 instrumentados corresponden a `GestorReservasTest` (19), `GestorClasesTest` (6), `MigracionCodigoQrTest` (5) y `ExampleInstrumentedTest` (1). No se han repetido durante el cierre: la revisión no ha requerido cambiar código ni pruebas.
- Se conserva el ajuste de `CodigoQrTest.java` para evitar el fallo aleatorio intermitente comunicado durante el desarrollo. La lectura de imágenes generadas usa `PURE_BARCODE` y comprueba 300 códigos aleatorios; un test adicional comprueba el detector general con tres códigos fijos de prueba. No se ha modificado `CodigoQr.java`, la generación del QR de producción ni los códigos persistidos.
- Hallazgo del detector general de ZXing: el comentario de `CodigoQrTest` recoge fallos en torno al 0,5 % en una exploración de 20 000 códigos durante el desarrollo. Esa exploración no se ha repetido en el cierre y la cifra se registra como antecedente del desarrollo, no como una tasa general demostrada para lectores físicos. `PURE_BARCODE` comprueba la decodificación de una imagen limpia; no sustituye una prueba con cámara.

### Revisión y pruebas del cierre

- Se han leído `AGENTS.md` y este diario y revisado el diff completo de los 11 archivos recibidos, junto con sus llamadas y recursos. No se han detectado errores bloqueantes ni cambios ajenos al alcance comunicado. Durante el cierre solo se modifica este diario; no se cambia el código de producción ni los tests.
- El primer intento de Gradle no pudo crear el bloqueo del Wrapper en `C:\.gradle`. Se resolvió indicando `GRADLE_USER_HOME=C:\Users\Usuario\.gradle` y utilizando el JDK de Android Studio mediante `JAVA_HOME` y `-Dorg.gradle.java.home`, sin modificar la configuración del proyecto.
- Ejecutado con el Gradle Wrapper: `:app:assembleDebug` y `:app:testDebugUnitTest --rerun`, con `BUILD SUCCESSFUL`. El APK estaba actualizado (`UP-TO-DATE`) y la tarea de tests se ejecutó de nuevo.
- Informes XML de esta ejecución: 46 tests superados, sin fallos, errores ni omisiones: `ExampleUnitTest` (1), `CalendarioSemanalTest` (11), `CodigoQrTest` (9), `ValidacionesClaseTest` (22) y `SeguridadContrasenasTest` (3).
- `git diff --check` sin errores de espacios; Git muestra avisos de conversión LF/CRLF.
- No se ha instalado ni desinstalado la aplicación ni ejecutado operaciones en el emulador durante este cierre. La base real y sus QR, comunicados como intactos en el traspaso, no se han abierto ni modificado en esta revisión. No se incorporan bases de datos, copias de seguridad ni secretos al commit.

### Limitaciones y pendientes

- Escaneo QR pendiente con una cámara física. Los tests con imágenes limpias y los códigos fijos no garantizan la detección de todos los QR en condiciones reales.
- La etiqueta «Finalizada» queda pendiente en las pantallas del administrador, incluida la consulta de reservas en la ficha del cliente; este ticket actualiza las pantallas del cliente.
- Las pruebas visuales en horizontal siguen pendientes de mejorar. Los tickets anteriores registran espacio reducido y contenido que requiere desplazamiento con la barra inferior visible. En este cierre no se han repetido pruebas visuales ni se afirma que esas limitaciones estén resueltas.
- La comparación depende del reloj y de la zona horaria del dispositivo, conforme al almacenamiento local de fecha y hora; no existe un servidor que proporcione una referencia independiente.
- La etiqueta se calcula al cargar o volver a mostrar los datos; no hay un temporizador que la actualice automáticamente mientras la pantalla permanece abierta. La operación de reserva o cancelación vuelve a validar la fecha y hora en el gestor.

### Qué explicar en la defensa

- Diferencia entre presentación y regla de negocio: ocultar o desactivar un botón orienta al usuario; el gestor impide la operación cuando se solicita.
- La condición es `inicio <= ahora` para «Finalizada» y `inicio > ahora` para permitir cambios, siempre con fecha y hora válidas.
- La transacción agrupa la lectura, las comprobaciones y la escritura; la cancelación verifica además que la reserva pertenezca al usuario recibido.
- El historial se conserva manteniendo los registros existentes de `Reserva`; no necesita una tabla nueva ni una migración.
- Los tests unitarios comprueban las fechas sin Android; los instrumentados comprueban las operaciones con Room y datos de prueba. El ajuste del test QR afecta al modo de lectura de la prueba, no a los QR almacenados.

El cierre se limita al Ticket 27; no se ha iniciado el Ticket 28.

### Ampliación del cierre — Guía de estudio y defensa del código

Fecha del registro: 16/10/2026. Tiempo de documentación: no medido; no se añade una estimación sin datos.

- El estado recibido en la nueva solicitud estaba desactualizado: el Ticket 27 y su diario ya se habían revisado y publicado en `262a1f6001542de4befc407a3e40a002b9ae882d`, posterior a `d96804a0df436495aaa607dd41f2e2e988b6a851`. Se comprobó que `main` estaba limpia y coincidía con `origin/main`. Se revisaron los archivos incorporados por ese commit; no había once modificaciones pendientes ni se ha reescrito el commit publicado.
- Se han releído las instrucciones y el registro del cierre, y analizado las 26 clases Java de producción, los layouts, recursos, manifiesto, configuración de Gradle y pruebas del proyecto para crear `GUIA_CODIGO_GYMMANAGER.md` en la raíz.
- La guía explica paquetes, pantallas y XML, entidades y relaciones, DAO y Room, gestores y validaciones, reserva y cancelación, calendario, QR, migración 1 a 2, contraseñas, pruebas, compilación y limitaciones. Para las clases principales recoge responsabilidad, métodos, entradas, salidas, dependencias y ejemplos. Incluye fragmentos reales comentados, 15 preguntas con respuesta y un guion de cinco minutos.
- Se han comprobado los 26 enlaces a archivos y contrastado los 11 fragmentos Java con las fuentes reales, ignorando solo la sangría. También se ha verificado que todas las clases Java de producción estén mencionadas. La guía no reproduce contraseñas de demostración, UUID completos, emails personales, hashes, sales ni secretos; no se han consultado datos de la base real para redactarla.
- Se han vuelto a ejecutar `:app:assembleDebug` y `:app:testDebugUnitTest --rerun` con el Wrapper, `JAVA_HOME` y `-Dorg.gradle.java.home` apuntando al JDK de Android Studio, y `GRADLE_USER_HOME` a la caché del usuario. Resultado: `BUILD SUCCESSFUL` en 13 segundos; APK actualizado y tarea de tests ejecutada de nuevo.
- Los informes XML de esta nueva ejecución confirman 46 tests unitarios superados: ExampleUnitTest 1, CalendarioSemanalTest 11, CodigoQrTest 9, ValidacionesClaseTest 22 y SeguridadContrasenasTest 3; sin fallos, errores ni omisiones. Los 31 instrumentados corresponden al desarrollo y no se han repetido.
- No se han detectado errores bloqueantes. Solo se añaden o actualizan la guía y este diario; no se cambia código funcional, tests, Room ni esquema. No se ha instalado, desinstalado, reiniciado ni borrado la aplicación o la base del emulador; tampoco se han modificado los QR ni iniciado el Ticket 28.
- Permanecen los pendientes documentados: cámara física para QR, hallazgo del detector general de ZXing, estado Finalizada en administrador y mejora de pruebas horizontales. La guía también diferencia las validaciones del formulario de las comprobaciones del gestor y señala las limitaciones de sesión, historial, copias del sistema y escala del prototipo.
- Se han comprobado `git diff --check` y `git diff --cached --check`, sin errores. El índice contiene exclusivamente este diario y la guía; el código del Ticket 27 ya está en el commit anterior. No se incluyen bases, copias ni archivos de configuración local.

## Ticket 28 — Mejora del panel del administrador

Fecha del registro y del cierre: 19/10/2026.
Tiempo aproximado: no medido por separado; no se añade una estimación sin un registro de tiempos.

### Implementación aprobada

- El panel principal muestra una cabecera fija con «GymManager», «Administración» y «Cerrar sesión». Se construye con `LinearLayout` y componentes existentes, reutilizando los estilos y colores claros y oscuros del proyecto. Debajo queda un único `ScrollView` para el saludo y los botones de gestión; no se anidan desplazamientos.
- `InicioAdminActivity.cerrarSesion()` abre una nueva `MainActivity` con `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`. Los campos de correo y contraseña aparecen vacíos y se retiran las pantallas anteriores. No se cambia el comportamiento del login ni se borran usuarios o reservas al salir.
- `GestionClasesActivity` añade el estado a cada tarjeta, manteniendo fecha, hora, capacidad, inscritos y disponibles. `InscritosClaseActivity` muestra el estado de la clase consultada y `FichaClienteActivity` lo añade a cada reserva del cliente, incluidas las históricas.
- Las tres pantallas reutilizan `ValidacionesClase.estaFinalizada` y `admiteCambios`, con la hora actual del dispositivo. «Finalizada» significa que ya ha llegado la fecha y hora de inicio, incluido el instante exacto de comienzo; «Programada» corresponde a una clase futura válida. Una fecha u hora inválidas se muestran como tales, sin clasificarlas como futuras. No se duplica la interpretación de fechas ni se cambia `ValidacionesClase`.
- Las etiquetas son presentación: no desactivan la edición ni introducen restricciones temporales nuevas en la gestión del administrador. Se conservan las reglas de creación, edición, aforo y eliminación, las comprobaciones de rol y las consultas de inscritos. El estado se calcula al cargar los datos; no se añade un temporizador.
- Se conservan los `ScrollView` de las pantallas de gestión, formulario, inscritos, clientes y ficha. Los textos y botones usan los estilos existentes y se han revisado en vertical y horizontal, en claro y oscuro.
- `GestionClientesActivity` aplica también los espacios de `WindowInsetsCompat.Type.ime()` para el teclado. Los campos de nombre y capacidad del formulario y el buscador usan `flagNoExtractUi` para evitar el editor del teclado a pantalla completa en horizontal. Se combina con `actionSearch` en la búsqueda y `actionDone` en capacidad. Con el teclado abierto se puede desplazar el contenido hasta mostrar y pulsar BUSCAR o GUARDAR.

### Archivos de la implementación

- Java, en `app/src/main/java/com/example/gymmanager/`: `InicioAdminActivity.java`, `GestionClasesActivity.java`, `InscritosClaseActivity.java`, `FichaClienteActivity.java` y `GestionClientesActivity.java`.
- XML, en `app/src/main/res/layout/`: `activity_inicio_admin.xml`, `item_clase_admin.xml`, `activity_inscritos_clase.xml`, `activity_formulario_clase.xml` y `activity_gestion_clientes.xml`.
- Textos: `app/src/main/res/values/strings.xml`.
- Son 11 archivos funcionales aprobados. En el cierre solo se actualizan este diario y las referencias desactualizadas del administrador en `GUIA_CODIGO_GYMMANAGER.md`: 13 archivos en total para publicar.
- No se modifican Room, entidades, DAO, esquema o versión 2 de la base, migraciones, gestores, reglas de reservas, código QR, dependencias ni las cuatro pestañas del cliente. No se inicia el Ticket 29.

### Pruebas realizadas durante el desarrollo

- Se compilaron `:app:assembleDebug` y `:app:assembleDebugAndroidTest` y se ejecutó `:app:testDebugUnitTest --rerun`, con `BUILD SUCCESSFUL`. Tras el ajuste final de `flagNoExtractUi` se repitieron las comprobaciones: 46 tests unitarios superados, sin fallos, errores ni omisiones.
- Se instalaron los APK de aplicación y pruebas con `adb install -r --user 15` y se ejecutó `am instrument --user 15 -w -r com.example.gymmanager.test/androidx.test.runner.AndroidJUnitRunner`. Resultado con el APK final: `OK (31 tests)`. Corresponden a `GestorClasesTest` (6), `GestorReservasTest` (19), `MigracionCodigoQrTest` (5) y `ExampleInstrumentedTest` (1). No se utilizó `connectedDebugAndroidTest` ni se desinstaló la aplicación real.
- Las pruebas que escriben datos se realizaron en el usuario Android temporal `GymManagerTicket28` (15), con su almacenamiento separado. Los tests de gestores utilizan Room en memoria y los de migración su base de prueba; no abren la base real del usuario original.
- Se creó `PruebaT28` con fecha `20/10/2026`, hora `07:31` y capacidad 3. Apareció como «Programada». Se cambió el nombre a `PruebaT28Editada` y la capacidad a 4; el listado mostró los valores actualizados. Cancelar la confirmación de eliminación conservó la clase; confirmar después su eliminación la retiró del listado al no tener reservas.
- En esa base temporal se cambió Yoga a una fecha futura y se reservó desde un cliente de demostración. El administrador mostró capacidad 15, un inscrito y 14 disponibles. La consulta de inscritos identificó al cliente; los intentos confirmados de eliminar la clase con su reserva quedaron bloqueados y conservaron los datos.
- La búsqueda por correo permitió abrir la ficha del cliente correcto y consultar la reserva «Programada». También se comprobaron una clase sin inscritos y la ficha de otro cliente sin reservas. Al editar después la fecha de Yoga a `12/10/2026`, la reserva siguió existiendo y se mostró «Finalizada» en listado, inscritos y ficha.
- Las seis pantallas del administrador se recorrieron en el emulador Pixel 9 Pro, Android 16 / API 36, en las cuatro combinaciones de tema claro u oscuro y orientación vertical u horizontal. Se comprobaron cabecera, tarjetas, datos, botones y diálogos legibles, desplazamiento hasta las acciones y uso del formulario y de la búsqueda con el teclado abierto. Estas comprobaciones se hicieron con el código final; no se afirma que cubran todos los dispositivos o tamaños de letra.
- Se verificó el cierre de sesión: ambos campos del login vacíos y una sola entrada activa en la pila de la aplicación, `MainActivity`. Atrás mostró el lanzador de Android y no recuperó el administrador.

### Incidencias del entorno de pruebas

- Al iniciar las pruebas no había un emulador conectado. Se arrancó el existente sin borrar datos y sin cargar ni guardar snapshots. La ejecución inicial de `adb` en el entorno restringido no podía crear su directorio de configuración; se utilizó la ejecución autorizada fuera de esa restricción, sin cambiar archivos del proyecto.
- Gboard mostró el tutorial de escritura con lápiz y capturó texto destinado al nombre de una clase. Se desactivó la escritura con lápiz únicamente en el usuario temporal y se repitió la entrada. No se atribuyó ese fallo a la aplicación.
- El editor de Gboard a pantalla completa ocultaba los controles en horizontal. Se resolvió en los XML con `flagNoExtractUi` y se repitieron compilación, tests y comprobaciones de pantalla con el APK actualizado.
- Las primeras comprobaciones por ADB incluyeron pulsaciones sobre controles parcialmente tapados, gestos sobre campos o teclado y la apertura de otra ficha de demostración. Se ajustaron los gestos al margen del contenido, se comprobó la visibilidad completa de los botones y se buscó el correo exacto antes de verificar la ficha. Los fallos de esos intentos no se contaron como pruebas funcionales superadas. La herramienta temporal también necesitó ampliar el buffer de lectura de los volcados de Android.
- El volcado de Android conserva referencias históricas a Activities como fuentes de orientación. Para comprobar el cierre se revisaron las entradas activas `Hist` de la pila, que contenían solo `MainActivity`, y se confirmó el resultado pulsando Atrás.
- Se volvió al usuario Android original y se detuvo el temporal antes de eliminarlo; el primer intento de retirarlo durante la transición de usuario no tuvo éxito. La retirada final se completó y solo quedó el usuario original. Esto pertenece al desarrollo: durante el cierre no se repiten esas operaciones ni se borra ningún dato del emulador.

### Conservación de los datos

- Durante el desarrollo se compararon las huellas SHA-256 de `gymmanager.db`, `gymmanager.db-wal` y `gymmanager.db-shm` del usuario original antes y después de las pruebas y tras retirar el usuario temporal. Las tres coincidieron exactamente. La base real y los códigos QR persistidos se conservaron; no fue necesario leer ni publicar sus códigos.
- Las capturas, scripts auxiliares y salida de los instrumentados quedaron como artefactos locales en `build/ticket28`, excluidos por Git. No se incorporan bases, copias de seguridad, credenciales, hashes de contraseñas, sales ni QR personales a los cambios de este ticket.

### Revisión y pruebas del cierre

- Aprobación de la implementación recibida antes del cierre. Se han releído `AGENTS.md`, el diario y la guía, y revisado `git status`, el diff completo de los 11 archivos y las referencias de navegación, estilos y validaciones. Los cambios corresponden exclusivamente al Ticket 28; no se ha encontrado un error bloqueante ni se ha alterado el código funcional aprobado.
- Tras `git fetch origin`, `HEAD` y `origin/main` coincidían en `4bc3ccb6eae7c97e54b8bd8656b77df63e719324`, sin commits pendientes en ninguna dirección.
- Ejecutados en este cierre `:app:assembleDebug` y `:app:testDebugUnitTest --rerun`, con el Wrapper, el JDK de Android Studio y la caché Gradle del usuario: `BUILD SUCCESSFUL` en 16 segundos. El APK estaba actualizado (`UP-TO-DATE`) y la tarea de tests se ejecutó de nuevo.
- Los informes XML actuales confirman 46 tests superados, sin fallos, errores ni omisiones: `ExampleUnitTest` (1), `CalendarioSemanalTest` (11), `CodigoQrTest` (9), `ValidacionesClaseTest` (22) y `SeguridadContrasenasTest` (3).
- Los 31 instrumentados y las comprobaciones visuales y funcionales anteriores pertenecen al desarrollo del Ticket 28. No se repiten en este cierre porque el código funcional no cambia; se conserva su resultado como antecedente real, separado de las pruebas actuales.
- En este cierre no se instala, desinstala, inicia ni borra la aplicación o sus datos en el emulador. La conservación de base y QR se apoya en las comparaciones realizadas durante el desarrollo; no se presenta como una nueva comprobación de datos del cierre.
- `git diff --check` correcto. Se han comprobado los 26 enlaces locales de la guía, todos existentes, y la selección de archivos: únicamente los 11 de implementación aprobados y los dos documentos. No se añaden bases, secretos, copias de seguridad, capturas ni herramientas temporales.
- El usuario ha aprobado el cierre y autorizado la publicación con el mensaje `feat: mejora panel de administracion` y un push normal a `origin/main`, sin force.

### Qué explicar en la defensa

- La cabecera y el desplazamiento se resuelven con contenedores XML sencillos y estilos existentes; no requieren otra Activity ni dependencias nuevas.
- El cierre crea un login nuevo y limpia su tarea mediante las flags del `Intent`. La pila de navegación no es una base de datos de sesiones y limpiarla no elimina los registros de Room.
- Las pantallas presentan el estado reutilizando `ValidacionesClase`; «Finalizada» se calcula desde el inicio porque el modelo no contiene hora de fin. Estas etiquetas no cambian las reglas del administrador ni las reservas históricas.
- Los espacios del teclado evitan solapamientos y `flagNoExtractUi` evita su editor a pantalla completa. El contenido sigue desplazándose para alcanzar las acciones cuando queda poco espacio.
- Las pruebas se separan por propósito y fecha: unitarias en el ordenador, instrumentadas con bases aisladas y comprobaciones de pantalla en un usuario Android temporal. Los resultados del desarrollo no se presentan como nuevas ejecuciones del cierre.

## Ticket 29 — Interfaz del cliente y estado del calendario

Fecha del registro y de las pruebas de desarrollo: 19/10/2026.
Fecha de revisión y cierre: 19/10/2026.
Tiempo aproximado: no registrado; no se estima sin datos.

### Implementación aprobada

- `InicioClienteActivity` reutiliza los cuatro Fragments del cliente. `mostrarSeccion` busca cada sección por una etiqueta formada con el ID de la pestaña, la crea y añade solo la primera vez y después utiliza `hide` y `show`. Volver a Clases conserva el día y la semana seleccionados en lugar de crear otro calendario situado en hoy. Reseleccionar la pestaña activa no crea otro Fragment.
- `setMaxLifecycle` deja las pestañas ocultas en `STARTED` y permite que la visible llegue a `RESUMED`. De este modo, solo la visible ejecuta la actualización de datos de `onResume()`. `commitNow()` aplica el cambio antes de atender otra selección.
- La Activity guarda `pestanaActual` en `onSaveInstanceState`. Al girar, Android restaura los Fragments por sus etiquetas y la Activity recupera la pestaña elegida. `ClasesFragment` reutiliza su guardado existente de `diaSeleccionado` en milisegundos; la semana se calcula a partir de ese día. También se conserva la selección si Clases estaba oculta al girar.
- Clases mantiene sus filas durante la consulta de actualización para evitar vaciar el contenido y perder innecesariamente el desplazamiento al volver. Se siguen actualizando las clases y plazas al regresar, incluidas las vueltas desde el detalle.
- El calendario mantiene siete días, de lunes a domingo. Hoy se identifica con borde, etiqueta «Hoy» y descripción accesible; el día seleccionado utiliza relleno y texto destacado. Si coinciden, se conservan borde y relleno. La comparación reutiliza `CalendarioSemanal.mismoDia`; no se duplica la lógica de fechas ni se cambian las reglas de reserva.
- Las cuatro pestañas conservan un único `ScrollView` por sección, ahora con ID propio. Los espacios se definen en dimensiones comunes del cliente y se reducen en `values-land/dimens.xml`. Las flechas del calendario mantienen un ancho de 48 dp y la fila evita alinear por línea base textos de distinta altura.
- El QR utiliza ancho adaptable, `fitCenter` y altura de 260 dp en vertical o 160 dp en horizontal. Se puede desplazar hasta mostrar la imagen completa y su margen blanco. No se modifica `MiQrFragment`, `CodigoQr`, el contenido del QR ni la creación o persistencia del UUID.
- Los insets del contenedor incluyen las barras del sistema y el recorte de pantalla. La barra inferior sigue gestionando el espacio inferior del sistema. Se reutilizan tarjetas, estilos y colores del proyecto para claro y oscuro.

### Archivos incluidos

- Java, en `app/src/main/java/com/example/gymmanager/`: `InicioClienteActivity.java` y `ClasesFragment.java`.
- Layouts, en `app/src/main/res/layout/`: `fragment_clases.xml`, `fragment_mi_qr.xml`, `fragment_mis_clases.xml`, `fragment_perfil.xml` e `item_dia_calendario.xml`.
- Recursos: `app/src/main/res/values/dimens.xml`, `values/strings.xml`, el nuevo `drawable/fondo_dia_actual.xml` y el nuevo `values-land/dimens.xml`.
- Son 9 archivos modificados y 2 nuevos de implementación. El cierre añade la actualización de este diario y de `GUIA_CODIGO_GYMMANAGER.md`: 13 archivos en total. La guía explica la reutilización y restauración de Fragments y elimina las referencias desactualizadas a la pérdida de selección y a las limitaciones horizontales anteriores del cliente.
- Se mantienen Room versión 2, entidades, DAO, migraciones, dependencias y reglas de reservas. No se inicia el Ticket 30.

### Pruebas realizadas durante el desarrollo

- Se compilaron `:app:assembleDebug` y `:app:assembleDebugAndroidTest` y se ejecutó `:app:testDebugUnitTest --rerun`, con `BUILD SUCCESSFUL` y 46 tests unitarios superados, sin fallos, errores ni omisiones. Se repitieron tras el ajuste final de alineación de los días del calendario.
- Con el APK final se instalaron aplicación y pruebas mediante `adb install -r --user 16` y se ejecutó `am instrument --user 16 -w -r com.example.gymmanager.test/androidx.test.runner.AndroidJUnitRunner`: `OK (31 tests)`. El registro indica 1,445 segundos. Corresponden a `GestorReservasTest` (19), `GestorClasesTest` (6), `MigracionCodigoQrTest` (5) y `ExampleInstrumentedTest` (1). No se utilizó `connectedDebugAndroidTest` ni se desinstaló la aplicación real.
- Las pruebas funcionales que escriben datos se realizaron en el usuario Android temporal `GymManagerTicket29` (16), con almacenamiento separado. Los tests de gestores utilizan Room en memoria y los de migración su base de prueba; no abren la base real del usuario original.
- En el emulador Pixel 9 Pro, Android 16 / API 36, se revisaron Mi QR, Clases, Mis clases y Perfil en claro y oscuro, vertical y horizontal. Se comprobaron textos y tarjetas legibles, los siete días, las marcas de hoy y selección y el desplazamiento hasta VER CLASE, CANCELAR RESERVA y CERRAR SESIÓN. Se verificó la conservación del desplazamiento de Clases al visitar Mi QR y volver. No se afirma cobertura de todos los dispositivos o tamaños de letra.
- Se seleccionó el 20/10/2026, distinto de hoy, y se recorrieron las cuatro pestañas. La selección se mantuvo al volver y al pulsar de nuevo Clases. Se avanzaron dos semanas hasta el 03/11/2026 y se comprobó el cambio de mes. Giros con Clases visible u oculta, incluida la vuelta desde Perfil o Mi QR, conservaron día y semana.
- En la base temporal se creó `T29Futura` para el 20/10/2026 con capacidad 2. Se reservó desde el cliente, se verificó la reserva existente y se volvió al calendario con la fecha conservada. En Mis clases, Volver en el diálogo mantuvo la reserva; confirmar su cancelación la eliminó y mostró el estado sin reservas. Se pudo reservar de nuevo.
- Para preparar el historial en esa misma base aislada se cambió Yoga a una fecha futura, se reservó y después se volvió a fechar el 12/10/2026. La reserva siguió en Mis clases como «Finalizada», junto a la reserva futura de `T29Futura`. No se cambiaron reglas ni datos del usuario real.
- Se decodificaron con ZXing las capturas del QR completo en las cuatro combinaciones de tema y orientación. El detector general funcionó y las huellas del contenido decodificado coincidieron tras navegar, girar y cerrar e iniciar sesión. No se publican códigos personales ni capturas del QR en el repositorio.

### Incidencias y conservación de datos

- La primera presentación de «Hoy» quedaba cortada por la alineación de línea base de la fila. Se corrigió con `baselineAligned="false"` y se repitieron compilación, tests y comprobaciones sobre la versión final.
- En horizontal, la herramienta de prueba tomó inicialmente los límites visibles de un QR parcialmente desplazado como si fueran su altura completa y la decodificación falló. Se corrigió la comprobación para exigir la altura completa del `ImageView` y desplazar antes de capturar; la lectura posterior pasó. Ese intento fallido no se contó como prueba superada.
- Las herramientas locales de JDK y ADB necesitaron ejecución autorizada fuera del entorno restringido. Se desactivó el tutorial de escritura con lápiz de Gboard únicamente en el usuario temporal para las entradas de prueba. No se cambió la configuración del proyecto por estas incidencias.
- Al retirar el usuario temporal, el primer intento durante el cambio al usuario original no tuvo éxito. Se comprobó que el original estaba activo y el temporal detenido; la retirada posterior se completó y solo quedó el usuario original. Estas operaciones pertenecen al desarrollo y no se repiten durante el cierre.
- Se compararon las huellas SHA-256 de `gymmanager.db`, `gymmanager.db-wal` y `gymmanager.db-shm` del usuario original antes y después de las pruebas y tras retirar el usuario temporal. Las tres coincidieron exactamente: los datos reales y los UUID persistentes quedaron intactos. No se regeneraron los QR reales ni fue necesario publicarlos para verificar esa conservación.
- Capturas, herramientas auxiliares y salida de instrumentados quedaron en `build/ticket29`, excluido por Git. No forman parte de la publicación bases, secretos, copias de seguridad ni artefactos temporales.

### Revisión y pruebas del cierre

- La implementación fue aprobada antes de iniciar el cierre. Se han leído `AGENTS.md`, este diario y la guía y revisado los 11 archivos del diff, sus recursos nuevos y el estado de Git. Solo se ha actualizado documentación durante el cierre; no se cambia el código funcional ni los tests aprobados.
- Tras `git fetch origin`, `HEAD` y `origin/main` coincidían en `7175370c1cca63bec4400e74d0be0637694d7101`, en la rama `main`.
- Se ejecutaron con el Wrapper y el JDK de Android Studio `:app:assembleDebug :app:testDebugUnitTest`, con `BUILD SUCCESSFUL` en 6 segundos y las tareas actualizadas, y después `:app:assembleDebug :app:testDebugUnitTest --rerun`, con `BUILD SUCCESSFUL` en 12 segundos y la tarea de tests ejecutada de nuevo.
- Los informes XML de esta última ejecución confirman 46 tests superados, sin fallos, errores ni omisiones: `ExampleUnitTest` (1), `CalendarioSemanalTest` (11), `CodigoQrTest` (9), `ValidacionesClaseTest` (22) y `SeguridadContrasenasTest` (3).
- Los 31 instrumentados, las pruebas funcionales y las comprobaciones visuales corresponden al desarrollo del Ticket 29 del 19/10/2026. No se repiten en el cierre porque solo cambia documentación. Tampoco se instala, inicia o elimina ninguna aplicación o dato del emulador; la integridad de base y QR se apoya en las comparaciones del desarrollo, no en una nueva comprobación de datos de este cierre.
- `git diff --check` correcto y 26 enlaces locales de la guía comprobados, todos existentes. La selección revisada contiene exactamente los 13 archivos de fuentes, recursos y documentación previstos, sin bases, secretos, backups ni archivos ajenos.
- La publicación autorizada utiliza el mensaje `feat: mejora interfaz del cliente y calendario` y push normal a `origin/main`, sin force, con selección exclusiva de los 11 archivos aprobados y estos dos documentos.

### Pendientes y defensa

- El escaneo del QR con una cámara física sigue pendiente. La decodificación de capturas con ZXing no sustituye esa prueba ni garantiza todos los lectores y condiciones reales.
- El contenido puede necesitar desplazamiento en horizontal; las acciones y el QR completo son alcanzables. Las pruebas no cubren todos los dispositivos, escalas de letra o servicios de accesibilidad.
- Para la defensa: distinguir la reutilización de una instancia al cambiar de pestaña del guardado de estado que Android usa al recrear la Activity. La semana deriva del día seleccionado y no necesita otro dato persistido. `setMaxLifecycle` controla cuándo se refrescan las secciones; no cambia las reglas de Room o de las reservas.
- Borde y etiqueta representan hoy; relleno representa selección. Ajustar la vista del QR no genera otro UUID ni cambia su contenido. Las comprobaciones visuales, los tests y las comparaciones de archivos tienen propósitos distintos y se documentan por separado.

## Ticket 31 — Refuerzo de validaciones y permisos

Fecha del desarrollo, las pruebas y el cierre: 20/10/2026.
Tiempo aproximado: no registrado por separado; no se añade una estimación sin datos.

### Implementación aprobada

- `GestorClases.guardarClase` comprueba dentro de la transacción que el usuario exista y sea administrador y que nombre, fecha, hora y capacidad sean válidos antes de insertar o actualizar. Una llamada directa al gestor queda protegida aunque no pase por `FormularioClaseActivity`.
- Se añade `ValidacionesClase.nombreValido`: rechaza `null`, texto vacío y texto sin contenido después de `trim()`. El formulario y el gestor utilizan esta función, junto con `fechaValida`, `horaValida` y `capacidadValida`; las reglas no se copian en dos lugares. El gestor guarda el nombre con `trim()`, igual que el formulario.
- Se conservan las reglas de clases: crear o editar con fecha pasada sigue permitido; al editar se mantienen ID y reservas; la capacidad debe ser positiva y no inferior al número de inscritos; una clase con reservas no se elimina. Las comprobaciones de administrador en el borrado ya existían y se mantienen.
- `GestorReservas.cancelar` consulta al usuario dentro de la transacción y rechaza usuarios inexistentes y administradores. Después mantiene la búsqueda de la reserva entre las del propio cliente: no se pueden cancelar reservas ajenas. Se mantienen las comprobaciones de fecha y hora, la conservación del historial y la eliminación solo de reservas futuras válidas. La reserva de clases ya comprobaba existencia y rol cliente.
- `InicioClienteActivity` consulta existencia y rol cliente en `onResume`, en un ejecutor. La primera sección se muestra después de validar; mientras no se valida, el listener no acepta selecciones de la barra. `onPause` invalida el booleano en memoria y al regresar se consulta otra vez. Si el usuario no es válido o falla la consulta se cierra la Activity. No se añade una sesión persistente ni un sistema de autenticación nuevo.
- `PerfilFragment` limpia los textos anteriores y solo muestra datos de un cliente existente. Si el usuario no existe o es administrador muestra un aviso y cierra la Activity. Comprueba también que la vista y la Activity sigan disponibles antes de presentar el resultado.
- Se conservan Java y XML, la arquitectura sencilla, las dependencias, entidades, DAO, esquema y versión 2 de Room y la migración existente. No se modifica QR, calendario ni diseño visual ni se comienza el Ticket 32.

### Archivos incluidos

- Producción, en `app/src/main/java/com/example/gymmanager/`: `FormularioClaseActivity.java`, `InicioClienteActivity.java`, `PerfilFragment.java`, `logica/GestorClases.java`, `logica/GestorReservas.java` y `logica/ValidacionesClase.java`.
- Unitarios: `app/src/test/java/com/example/gymmanager/logica/ValidacionesClaseTest.java`.
- Instrumentados, en `app/src/androidTest/java/com/example/gymmanager/logica/`: `GestorClasesTest.java` y `GestorReservasTest.java`.
- Son nueve archivos Java de implementación y pruebas aprobados. En el cierre solo se modifican este diario y `GUIA_CODIGO_GYMMANAGER.md`: once archivos en total para publicar.

### Pruebas añadidas y resultados del desarrollo

- `ValidacionesClaseTest` pasa de 22 a 24 tests: rechazo de nombres nulos, vacíos o compuestos por espacios y aceptación de nombres con contenido.
- `GestorClasesTest` pasa de 6 a 13 tests con Room en memoria. Se prueban datos inválidos al crear y editar sin formulario, usuarios inexistentes, clases inexistentes y conservación de la creación y edición de clases pasadas. Las aserciones comprueban los mensajes y que los rechazos no inserten ni modifiquen la clase o su reserva. Se mantiene la cobertura de permisos de cliente, aforo y borrado.
- `GestorReservasTest` pasa de 19 a 24 tests con Room en memoria: usuarios o clases inexistentes y cancelación rechazada por usuario inexistente o administrador. Se comprueba que un administrador tampoco cancele una reserva propia insertada mediante DAO ni una de un cliente, y que las reservas se conserven. Siguen pasando los casos válidos, reservas ajenas, aforo, duplicados y límites temporales con hora de referencia fija.
- Se ejecutaron `:app:assembleDebug`, `:app:testDebugUnitTest` y `:app:assembleDebugAndroidTest`, y se repitieron compilación y unitarios con `--rerun`: `BUILD SUCCESSFUL`, con 48 unitarios superados, sin fallos, errores ni omisiones.
- El 20/10/2026 se instalaron los APK mediante `adb install -r --user 17` y se ejecutó `am instrument --user 17 -w -r com.example.gymmanager.test/androidx.test.runner.AndroidJUnitRunner`. Resultado: `OK (43 tests)`, en 10,861 segundos según el registro. Distribución: `GestorClasesTest` 13, `GestorReservasTest` 24, `MigracionCodigoQrTest` 5 y `ExampleInstrumentedTest` 1. No se utilizó `connectedDebugAndroidTest` ni se desinstaló la aplicación real.
- Las pruebas de pantalla se realizaron con la cuenta de demostración en el usuario temporal `GymManagerTicket31` (17). Se comprobaron login, perfil, cambio de pestañas, recreación al girar, conservación del día elegido tras avanzar dos semanas y volver desde Perfil, y cierre de sesión con campos vacíos. No se afirma cobertura completa de interfaz ni una nueva revisión visual de todos los temas y dispositivos.

### Incidencias y conservación de datos

- ADB y Gradle encontraron restricciones de acceso a sus directorios de configuración y caché. Se utilizó ejecución autorizada con las herramientas instaladas y el JDK de Android Studio, sin modificar la configuración del proyecto. Al no haber emulador conectado, se arrancó el existente sin borrar datos ni cargar o guardar snapshots.
- La primera comprobación de pantalla encontró el usuario temporal bloqueado. Se desbloqueó y se repitió. El verificador del cierre de sesión confundió las pistas de los campos vacíos con texto escrito; se corrigió el verificador local y la repetición completa pasó. Esos intentos iniciales no se contaron como pruebas superadas ni requirieron cambiar código de producción.
- Los tests de gestores utilizan Room en memoria y los de migración su archivo de prueba. Las comprobaciones de pantalla utilizan el almacenamiento separado del usuario temporal; no escriben en la base real del usuario original.
- Se compararon las huellas SHA-256 de `gymmanager.db`, `gymmanager.db-wal` y `gymmanager.db-shm` del usuario original registradas antes de las pruebas y después de retirar el usuario temporal. Las tres coincidieron exactamente. Los datos reales y los códigos QR persistidos se conservaron. Se restauró el usuario original y se retiró únicamente el usuario temporal creado para este ticket.
- Los registros y herramientas auxiliares permanecen en `build/ticket31`, excluido por Git. No se publican bases de datos, copias de seguridad, secretos ni artefactos temporales.

### Revisión y pruebas del cierre

- Recibida la aprobación de la implementación y la autorización de publicación. Se han leído las instrucciones y la documentación y revisado los nueve archivos del diff y el índice vacío. Corresponden exclusivamente al Ticket 31; no se ha encontrado un problema bloqueante ni se ha modificado el código aprobado durante el cierre.
- Tras `git fetch origin`, `HEAD` y `origin/main` coinciden en `3463d717838fb2aa63b1989e99302f2950552d4e`, sin commits pendientes en ninguna dirección.
- Ejecutado `:app:assembleDebug :app:testDebugUnitTest`: `BUILD SUCCESSFUL` en 6 segundos, con tareas actualizadas. Ejecutado después `:app:assembleDebug :app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL` en 12 segundos, con la tarea de tests ejecutada de nuevo.
- Los informes XML del cierre confirman 48 unitarios, sin fallos, errores ni omisiones: `ExampleUnitTest` 1, `CalendarioSemanalTest` 11, `CodigoQrTest` 9, `ValidacionesClaseTest` 24 y `SeguridadContrasenasTest` 3.
- Los 43 instrumentados se ejecutaron durante el desarrollo de este ticket el 20/10/2026. No se repiten en el cierre porque solo se modifica documentación. Se ha revisado su registro final y la igualdad de los registros de huellas del desarrollo; no se presenta como una nueva comprobación del emulador. En este cierre no se instala, inicia, detiene ni borra la aplicación ni se realizan operaciones en sus datos.
- La guía actualiza las explicaciones de formulario, gestores, validaciones, permisos, transacciones, Inicio del cliente y Perfil, así como los recuentos de pruebas y las preguntas de defensa. Se mantiene la distinción entre resultados actuales y antecedentes de otros tickets.
- `git diff --check` correcto y 26 enlaces locales de la guía comprobados, todos existentes. La selección revisada contiene exclusivamente los once archivos previstos, sin bases de datos, secretos, backups ni archivos ajenos.
- La publicación autorizada utiliza el mensaje `fix: refuerza validaciones y permisos`, con selección exclusiva de los nueve archivos aprobados y los dos documentos, y push normal a `origin/main`, sin force.

### Pendientes y defensa

- Quedan por automatizar los casos negativos de acceso en `InicioClienteActivity` y `PerfilFragment`. Las comprobaciones de existencia, rol y propiedad en los gestores sí tienen pruebas automatizadas. No se afirma que los tests de lógica sustituyan esos casos de pantalla.
- Para la defensa: el formulario muestra el error en el campo; el gestor vuelve a comprobar la regla antes de escribir. Los dos reutilizan las mismas funciones de `ValidacionesClase`.
- Un ID recibido no demuestra existencia, rol ni propiedad. Por eso el gestor consulta al usuario y, para cancelar, busca la reserva entre las de ese cliente antes de eliminar nada.
- La transacción agrupa consulta, comprobaciones y escritura. Si una excepción sale del bloque, Room revierte sus escrituras. Un rechazo normal devuelve un mensaje antes de escribir, por lo que no modifica los datos.
- `clienteValidado` es una comprobación temporal en memoria, no una sesión guardada. La Activity consulta en segundo plano y solo actualiza la interfaz si su ciclo de vida permite hacerlo. Se mantienen las comprobaciones propias de las secciones.

## Ticket 32 — Rediseño visual del cliente

Fecha del desarrollo, las pruebas y el cierre: 20/10/2026.
Tiempo aproximado: no registrado por separado; no se añade una estimación sin datos.

### Implementación aprobada

- La barra inferior de `InicioClienteActivity` presenta Inicio, Clases, Mi QR y Perfil. Inicio es la sección inicial. Se reutiliza la navegación con Fragments, etiquetas, `hide`/`show` y `setMaxLifecycle`; las secciones ocultas permanecen como máximo en `STARTED` y la visible puede llegar a `RESUMED`.
- `InicioFragment` muestra el saludo con el nombre del cliente y una tarjeta con su próxima clase reservada o un mensaje si no tiene próximas reservas. Incluye accesos directos a Mis clases, Clases y Mi QR. VER CLASE reutiliza el detalle existente con los identificadores del usuario y de la clase. No hay publicaciones, tienda, pagos ni datos ficticios en el resumen.
- `buscarProximaClase` recorre las clases ordenadas por fecha y hora que ya devuelve `ClaseDao.obtenerTodas()`. Reutiliza `ValidacionesClase.admiteCambios` y `ReservaDao.existeReserva` para elegir la primera clase futura válida reservada por ese cliente. Solo lee datos; no añade consultas DAO, tablas, migraciones ni reglas de negocio. Las reservas históricas o con fechas inválidas se descartan del resumen, pero se conservan en la base.
- Inicio consulta Room en un ejecutor desde `onResume()`, comprueba existencia y rol cliente y publica los datos en el hilo de interfaz. Al regresar del detalle o volver desde otra sección consulta de nuevo; así refleja reservas y cancelaciones. Durante la consulta se oculta la acción de la tarjeta anterior. No se añade temporizador, sesión persistente ni autenticación nueva.
- Mis clases sigue utilizando `MisClasesFragment`, con reservas futuras, historial y cancelación existentes. Se abre desde Inicio o Perfil como sección auxiliar. La Activity recuerda el origen y conserva su marca en la barra; el botón Volver y Atrás de Android regresan a él, también después de girar. Se guardan `pestanaActual` y `origenMisClases` en el estado de Android.
- Clases conserva calendario semanal, selección de fecha y restauración al girar. El saludo pasa a Inicio; las tarjetas muestran nombre, fecha, hora, plazas y estado con las comprobaciones ya existentes. No cambia la reserva, cancelación ni consulta del detalle.
- Se añade el tema local `Theme.GymManager.Cliente` en el manifiesto para el contenedor del cliente y el detalle: azul, negro, blanco y grises, paletas clara y oscura, cabecera GymManager compartida, tarjetas redondeadas y barra inferior con indicador. Se reutilizan componentes Material e iconos existentes y se añade un vector sencillo para Inicio. Los recursos de horizontal compactan espacios y cabecera. No se añaden dependencias ni imágenes externas.
- Mi QR solo cambia de presentación. No se modifican `MiQrFragment`, `CodigoQr`, la generación ni el identificador persistente. Perfil conserva sus datos personales y cierre de sesión y añade el acceso a Mis clases. Permanecen las reglas, permisos, entidades, DAO, esquema y versión 2 de Room y su migración. No se comienza el Ticket 33 ni se implementan notificaciones.

### Archivos incluidos

- Los siete nuevos son `app/src/androidTest/java/com/example/gymmanager/InicioFragmentTest.java`, `app/src/main/java/com/example/gymmanager/InicioFragment.java`, `app/src/main/res/color/navegacion_cliente.xml`, `app/src/main/res/drawable/ic_inicio.xml`, `app/src/main/res/layout/cabecera_cliente.xml`, `app/src/main/res/layout/fragment_inicio.xml` y `app/src/main/res/values/ids.xml`.
- Java modificado, en `app/src/main/java/com/example/gymmanager/`: `ClasesFragment.java`, `InicioClienteActivity.java`, `MisClasesFragment.java` y `PerfilFragment.java`.
- Configuración: `app/src/main/AndroidManifest.xml`, únicamente para el tema de las dos Activities del cliente.
- Layouts modificados, en `app/src/main/res/layout/`: `activity_detalle_clase.xml`, `activity_inicio_cliente.xml`, `fragment_clases.xml`, `fragment_mi_qr.xml`, `fragment_mis_clases.xml`, `fragment_perfil.xml`, `item_clase_cliente.xml`, `item_dia_calendario.xml` e `item_reserva.xml`.
- Otros recursos modificados, en `app/src/main/res/`: `drawable/fondo_dia_actual.xml`, `drawable/fondo_dia_seleccionado.xml`, `menu/menu_cliente.xml`, `values-land/dimens.xml`, `values-night/colors.xml`, `values/colors.xml`, `values/dimens.xml`, `values/strings.xml`, `values/styles.xml` y `values/themes.xml`.
- Son 31 archivos aprobados: 24 modificados y 7 nuevos. El cierre solo modifica este diario y `GUIA_CODIGO_GYMMANAGER.md`: 33 archivos en total. No se incluyen capturas, registros de prueba, archivos generados, bases, copias de seguridad ni secretos.

### Pruebas realizadas durante el desarrollo

- Se ejecutaron `:app:assembleDebug`, `:app:testDebugUnitTest` y `:app:assembleDebugAndroidTest`, con `BUILD SUCCESSFUL` y 48 unitarios superados, sin fallos, errores ni omisiones.
- Se instalaron aplicación y APK de pruebas mediante `adb install -r --user 18` y se ejecutó `am instrument --user 18 -w -r com.example.gymmanager.test/androidx.test.runner.AndroidJUnitRunner`. Resultado final: `OK (48 tests)`, en 10,53 segundos según el registro. Distribución: `InicioFragmentTest` 5, `GestorClasesTest` 13, `GestorReservasTest` 24, `MigracionCodigoQrTest` 5 y `ExampleInstrumentedTest` 1. No se utilizó `connectedDebugAndroidTest` ni se desinstaló la aplicación real.
- Los cinco casos nuevos de `InicioFragmentTest` utilizan Room en memoria y una hora fija: resumen sin reservas; exclusión de historial, inicio exacto y fechas u horas inválidas sin borrar sus registros; orden cronológico entre fechas y años; reservas solo del cliente consultado; y elección de la siguiente clase al cancelar la primera. Prueban el método de búsqueda, no automatizan toda la pantalla.
- Las comprobaciones de interfaz con escritura se realizaron en el usuario Android temporal `GymManagerTicket32` (18), con almacenamiento separado. Se prepararon clases y reservas de prueba únicamente allí. Los tests de gestores y del resumen usan Room en memoria y los de migración su propia base de prueba.
- Se verificaron saludo, estado sin próximas reservas, reserva desde el calendario, próxima clase correcta en Inicio, apertura del detalle y regreso. Se comprobó Mis clases desde Inicio y Perfil y la vuelta al origen con el botón y con Atrás, incluso tras recrear la Activity.
- En la cancelación, Volver en el diálogo conservó la reserva; confirmar eliminó la reserva futura y actualizó Inicio al regresar. El historial siguió visible sin ofrecer cancelar. Una reserva realizada de nuevo apareció otra vez en el resumen.
- El día seleccionado del calendario se conservó al visitar otras secciones, abrir el detalle y girar, con Clases visible u oculta. Se revisaron Inicio, Clases, Mis clases, detalle, Mi QR y Perfil en claro y oscuro, vertical y horizontal, desplazando hasta las acciones cuando era necesario.
- Se decodificó el QR completo con ZXing en las cuatro combinaciones de tema y orientación; el detector general funcionó y las huellas del contenido coincidieron. Tras cerrar e iniciar sesión se obtuvo el mismo contenido. El cierre de sesión dejó los campos vacíos y retiró el inicio anterior de la pila de navegación. No se publican capturas ni códigos personales.

### Incidencias y conservación de datos

- Gradle y ADB utilizaron las herramientas instaladas con ejecución autorizada fuera del entorno restringido, sin cambiar la configuración del proyecto. En el usuario temporal se desactivó la escritura con lápiz de Gboard y se ajustó el tiempo de apagado para permitir las comprobaciones; no se modificaron esos ajustes del usuario original.
- Algunos intentos de la herramienta de prueba encontraron la pantalla bloqueada, una transición de giro sin terminar o el QR parcialmente desplazado. Se desbloqueó, se esperó a que la pestaña estuviera visible y se ajustaron los gestos de desplazamiento antes de repetir. También se corrigió un error de sintaxis de la herramienta local. Esos intentos no se contabilizaron como resultados superados ni requirieron modificar el código de la aplicación.
- Las huellas SHA-256 de `gymmanager.db`, `gymmanager.db-wal` y `gymmanager.db-shm` del usuario original coincidieron exactamente antes de las pruebas y después de retirar el usuario temporal. Se conservaron datos reales y códigos QR persistentes. Se volvió al usuario original, se restauraron tema y orientación y se retiró únicamente el usuario temporal creado para este ticket.
- Las herramientas, capturas y registros permanecen en `build/ticket32`, excluido por Git. No se publican datos del emulador ni artefactos de prueba.

### Revisión y pruebas del cierre

- Recibidas la aprobación del Ticket 32 y la autorización para publicar. Se han leído `AGENTS.md`, este diario y la guía y revisado los 31 archivos de implementación y pruebas, incluidos los siete nuevos. Todos corresponden al ticket y solo contienen fuentes Java y recursos XML. No se modifica el código aprobado durante el cierre.
- Tras `git fetch origin`, `HEAD` y `origin/main` coincidían en `a3c77c120b0bfb08a52dee3222fbc7375ebf8396`, en `main`, sin commits pendientes en ninguna dirección.
- Ejecutado con el Wrapper y el JDK de Android Studio `:app:assembleDebug :app:testDebugUnitTest --rerun`: `BUILD SUCCESSFUL` en 13 segundos. El APK estaba actualizado y la tarea de tests se ejecutó de nuevo. Los informes XML confirman 48 unitarios, sin fallos, errores ni omisiones: `ExampleUnitTest` 1, `CalendarioSemanalTest` 11, `CodigoQrTest` 9, `ValidacionesClaseTest` 24 y `SeguridadContrasenasTest` 3.
- Los 48 instrumentados y las comprobaciones funcionales y visuales corresponden al desarrollo del Ticket 32 del 20/10/2026. No se repiten porque el cierre solo cambia documentación. Se revisaron su registro final y la igualdad de las huellas guardadas del desarrollo; no se presenta como una comprobación nueva de datos. En este cierre no se realizan operaciones en el emulador ni se instala, inicia o borra la aplicación.
- La guía explica Inicio, la búsqueda de la próxima reserva, el refresco al regresar, las cuatro pestañas, el acceso y regreso de Mis clases, los recursos visuales y las pruebas. Conserva las explicaciones de reglas y permisos y los resultados históricos de otros tickets.
- `git diff --check` correcto y 27 enlaces locales de la guía comprobados, todos existentes. La selección coincide exactamente con los 33 archivos previstos. Los registros, capturas y huellas del desarrollo están excluidos por Git; no se incluyen archivos ajenos.
- La publicación autorizada utiliza el mensaje `feat: moderniza interfaz y navegacion del cliente`, con selección exclusiva de los 31 archivos aprobados y los dos documentos, y push normal a `origin/main`, sin force.

### Pendientes y defensa

- No se ha probado el escaneo con cámara física ni todos los dispositivos, tamaños de letra o servicios de accesibilidad. La lectura de capturas con ZXing no sustituye esas pruebas. Siguen pendientes de automatizar los accesos rechazados de Inicio del cliente y Perfil; las pruebas de permisos de los gestores sí están automatizadas.
- Para explicar Inicio: Room entrega clases ordenadas; se elige la primera futura con una reserva del cliente. El resumen lee datos reales y se consulta otra vez al volver; no guarda otra copia de la reserva ni elimina el historial.
- Para explicar la navegación: las cuatro pestañas comparten una Activity. Mis clases es una sección auxiliar que recuerda su origen. Reutilizar un Fragment al cambiar de sección y restaurar su estado tras un giro son mecanismos distintos. El calendario conserva su fecha y semana.
- El tema del cliente y los XML cambian la presentación, mientras los gestores y DAO mantienen las reglas. Ajustar el contenedor del QR no cambia el texto persistido ni cómo se genera.
