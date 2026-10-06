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
