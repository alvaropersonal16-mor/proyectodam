# Guía del código de GymManager

Documento de estudio para el Proyecto Intermodular de DAM. Revisión: 20/10/2026, con el Ticket 32 incorporado.

Esta guía explica los archivos que existen en el repositorio. Los ejemplos de usuarios son hipotéticos; no se reproducen contraseñas, hashes, sales ni códigos QR personales. Para localizar el código, los enlaces son relativos a la raíz del proyecto.

## 1. Qué hace la aplicación y cómo estudiar su código

GymManager es un prototipo Android que guarda sus datos en el dispositivo. El cliente inicia sesión, consulta clases, reserva, consulta sus reservas y cancela las futuras. El administrador crea, edita y elimina clases sin reservas, consulta inscritos y busca clientes para ver su ficha y reservas.

También hay un calendario semanal y un QR personal persistente. No hay aplicación web, servidor, sincronización entre móviles ni lector QR implementado.

El recorrido más útil para estudiar es: `MainActivity` → `InicioClienteActivity` → `InicioFragment`. Desde Inicio se puede pasar a `ClasesFragment` → `DetalleClaseActivity` → `GestorReservas` → `ReservaDao`. Después, abrir Mis clases desde Inicio o Perfil, seguir la cancelación en `MisClasesFragment` y estudiar el administrador.

El proyecto separa responsabilidades de forma sencilla:

```mermaid
flowchart TD
    XML[Layouts XML y recursos] --- Pantallas[Activities y Fragments]
    Pantallas --> Logica[GestorClases y GestorReservas]
    Pantallas --> DAO[UsuarioDao, ClaseDao y ReservaDao]
    Logica --> DAO
    Logica --> Validacion[ValidacionesClase]
    DAO --> Room[GymManagerDatabase / Room]
    Room --> SQLite[SQLite local: gymmanager.db]
```

Las pantallas también realizan consultas sencillas directamente a los DAO. No se utiliza MVVM, Repository, ViewModel ni LiveData. La separación actual permite explicar las reglas sin introducir más capas para este prototipo.

## 2. Carpetas, paquetes y configuración

| Ruta real | Para qué sirve |
|---|---|
| `app/src/main/java/com/example/gymmanager/` | Activities y Fragments: interfaz, eventos, navegación y carga de datos. |
| `.../modelo/` | Entidades `Usuario`, `Clase` y `Reserva`. |
| `.../datos/` | Tres DAO y `GymManagerDatabase`: acceso a SQLite mediante Room. |
| `.../logica/` | Reglas de clases y reservas, validaciones, calendario y generación del QR. |
| `.../seguridad/` | `SeguridadContrasenas`: sal, hash y comprobación de contraseñas. |
| `app/src/main/res/layout/` | Pantallas, fragments y filas repetibles en XML. |
| `app/src/main/res/values/` | Textos, plurales, colores, dimensiones, estilos y tema. |
| `app/src/main/res/values-night/` | Colores para modo oscuro. |
| `app/src/main/res/drawable/` | Iconos vectoriales y fondo del día seleccionado. |
| `app/src/main/res/color/` | Selector de colores de la navegación del cliente. |
| `app/src/main/res/mipmap-anydpi/` y `mipmap-anydpi-v26/` | Iconos de la aplicación, incluidos los adaptativos. |
| `app/src/main/res/menu/menu_cliente.xml` | Inicio, Clases, Mi QR y Perfil en la barra inferior. |
| `app/src/main/res/xml/` | Reglas de copia de seguridad y extracción de datos de Android. |
| `app/src/main/AndroidManifest.xml` | Registro de Activities, entrada principal, tema y opciones de aplicación. |
| `app/src/main/keepRules/rules.keep` | Plantilla comentada de reglas R8; no contiene reglas propias activas. |
| `app/src/test/` | Tests unitarios que se ejecutan en el ordenador. |
| `app/src/androidTest/` | Tests que necesitan Android y Room real. |
| `gradle/libs.versions.toml` | Versiones y nombres de dependencias. |
| `gradle/wrapper/` y `gradlew.bat` / `gradlew` | Wrapper para ejecutar la versión de Gradle del proyecto. |
| `app/build.gradle.kts` | Configuración del módulo Android, SDK, Java y dependencias. |
| `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` | Plugin principal, módulo `app`, repositorios y ajustes de Gradle. |
| `AGENTS.md` y `DIARIO_DESARROLLO.md` | Alcance, criterios de trabajo y registro de tareas y pruebas. |

`.../` en la tabla abrevia `app/src/main/java/com/example/gymmanager`; no es una carpeta adicional.

Los archivos `.gradle.kts` usan el lenguaje de configuración de Gradle. El código de la aplicación sigue siendo Java y XML: no hay pantallas Compose ni clases Kotlin propias. Una dependencia llamada `activity-ktx` no cambia ese hecho.

Versiones declaradas en los archivos revisados:

| Elemento | Valor |
|---|---|
| Gradle / Android Gradle Plugin | 9.6.0 / 9.4.1 |
| SDK mínimo | API 24, Android 7.0 |
| SDK de compilación y objetivo | API 37 |
| Compatibilidad del código Java | Java 11 |
| Room | 2.8.5 |
| Bouncy Castle | 1.86 |
| ZXing Core | 3.5.3 |
| JUnit local | 4.13.2 |

La versión del JDK que ejecuta Gradle no es la versión del lenguaje del código. `gradle/gradle-daemon-jvm.properties` solicita Java 25; el JDK de Android Studio usado en este cierre es 25.0.3. `compileOptions` mantiene Java 11.

## 3. Cómo se relacionan Java, las Activities, los Fragments y XML

Una **Activity** representa una pantalla y participa en la navegación de Android. Un **Fragment** representa una sección alojada en una Activity. Un **layout XML** describe las vistas: textos, botones, campos y contenedores. Java conecta esas vistas con los datos y las acciones.

En una Activity, `onCreate(Bundle)` recibe el estado guardado, carga el XML con `setContentView` y configura eventos. En un Fragment, `onCreateView(...)` recibe el inflador, el contenedor y el estado, y devuelve la `View` creada desde XML; `onViewCreated(...)` conecta sus controles. Estos métodos los llama Android.

`onResume()` se utiliza para refrescar datos cuando se vuelve a una pantalla. `onDestroy()` cierra los ejecutores con `shutdown()`: una tarea ya iniciada puede terminar. Antes de mostrar muchos resultados se comprueba `isFinishing()` / `isDestroyed()` en Activities o `isAdded()` en Fragments; no es un sistema completo de cancelación de tareas.

Los métodos de pantalla como `cargarClases()` o `mostrarClientes(...)` suelen devolver `void`: su resultado es actualizar la interfaz. Los gestores y DAO sí devuelven mensajes o datos para que la pantalla decida qué mostrar.

### Mapa completo de pantallas y layouts

Todas las clases de esta tabla están en `app/src/main/java/com/example/gymmanager/`; los XML están en `app/src/main/res/layout/`.

| Clase | Layout principal | Función |
|---|---|---|
| `MainActivity` | `activity_main.xml` | Login. |
| `InicioClienteActivity` | `activity_inicio_cliente.xml` | Contenedor de las cuatro pestañas y de la sección auxiliar Mis clases. |
| `InicioFragment` | `fragment_inicio.xml` | Saludo, próxima reserva y accesos rápidos. |
| `ClasesFragment` | `fragment_clases.xml` | Calendario y clases del día. |
| `MiQrFragment` | `fragment_mi_qr.xml` | QR del cliente. |
| `MisClasesFragment` | `fragment_mis_clases.xml` | Reservas, historial y cancelación; se abre desde Inicio o Perfil. |
| `PerfilFragment` | `fragment_perfil.xml` | Nombre, correo, acceso a Mis clases y cierre de sesión. |
| `DetalleClaseActivity` | `activity_detalle_clase.xml` | Datos de una clase y reserva. |
| `InicioAdminActivity` | `activity_inicio_admin.xml` | Entrada a clases y clientes y cierre de sesión. |
| `GestionClasesActivity` | `activity_gestion_clases.xml` | Listado y acciones sobre clases. |
| `FormularioClaseActivity` | `activity_formulario_clase.xml` | Crear o editar una clase. |
| `InscritosClaseActivity` | `activity_inscritos_clase.xml` | Usuarios apuntados a una clase. |
| `GestionClientesActivity` | `activity_gestion_clientes.xml` | Listado y búsqueda de clientes. |
| `FichaClienteActivity` | `activity_ficha_cliente.xml` | Datos y reservas de un cliente. |

| XML de fila | Quién lo utiliza |
|---|---|
| `item_clase_cliente.xml` | `ClasesFragment`: nombre, datos, plazas o estado y VER CLASE. |
| `item_clase_admin.xml` | `GestionClasesActivity`: datos, estado, VER INSCRITOS, EDITAR y ELIMINAR. |
| `item_cliente.xml` | `GestionClientesActivity`: datos y VER FICHA. |
| `item_reserva.xml` | `MisClasesFragment`: clase, fecha, estado y CANCELAR RESERVA. |
| `item_dia_calendario.xml` | `ClasesFragment`: un día pulsable de la semana. |

Las listas se construyen inflando filas y añadiéndolas a un `LinearLayout`; no hay adaptadores RecyclerView propios. Es fácil de seguir para pocos datos, aunque crea todas las vistas de la lista.

Fragmento real de `ClasesFragment`:

```java
Intent intent = new Intent(requireActivity(), DetalleClaseActivity.class);
intent.putExtra("idUsuario", idUsuario);
intent.putExtra("idClase", clase.getIdClase());
startActivity(intent);
```

1. Crea una petición para abrir `DetalleClaseActivity` desde la Activity que aloja el Fragment.
2. Añade el identificador del usuario actual.
3. Añade el identificador de la clase pulsada.
4. Pide a Android que abra la pantalla. El objeto `Clase` completo no se envía; el detalle vuelve a consultarlo.

En el manifiesto, solo `MainActivity` está exportada y tiene el filtro de arranque. Las otras ocho Activities tienen `exported="false"`. Los Fragments no se registran como Activities.

### Recursos visuales

`ScrollView` permite desplazar contenido; `LinearLayout` organiza elementos en fila o columna. `MaterialCardView` forma tarjetas. `dp` se usa para tamaños de interfaz y `sp` para texto. `tools:text` solo sirve para la vista previa y no carga datos en ejecución.

`styles.xml` define `Texto.*`, `Boton.*` y `Tarjeta`. `themes.xml` aplica `Theme.Material3.DayNight.NoActionBar`, colores y transiciones de fundido. `values-night/colors.xml` cambia la paleta en modo oscuro. `strings.xml` reúne mensajes y plurales, aunque todavía quedan textos escritos directamente en Java o XML. `labelFor`, `contentDescription` y las descripciones de días aportan accesibilidad básica.

El manifiesto aplica `Theme.GymManager.Cliente` a `InicioClienteActivity` y `DetalleClaseActivity`. Este tema utiliza azul, superficies claras u oscuras y tarjetas redondeadas; login y administrador conservan sus temas. `cabecera_cliente.xml` comparte la cabecera oscura con el nombre GymManager y el icono de mancuerna existente. `ic_inicio.xml` añade un icono vectorial sencillo. `color/navegacion_cliente.xml` distingue la opción seleccionada de la barra. `values/ids.xml` define el ID de la sección auxiliar Mis clases, que no necesita otra opción en el menú inferior. Son recursos locales; no hay imágenes externas ni dependencias nuevas.

## 4. MainActivity: login y navegación por roles

Fuente: [MainActivity.java](app/src/main/java/com/example/gymmanager/MainActivity.java).

**Responsabilidad:** recoger credenciales, comprobarlas y abrir el inicio correspondiente. Utiliza `GymManagerDatabase`, `UsuarioDao`, `Usuario`, `SeguridadContrasenas` e `Intent`.

| Método | Qué recibe | Qué devuelve o hace |
|---|---|---|
| `onCreate(Bundle)` | Estado de Android. | `void`; carga `activity_main`, conecta campos y botón y ajusta espacio de barras y teclado. |
| `iniciarSesion()` | Lee email y contraseña de los campos. | `void`; muestra errores si están vacíos y encarga la comprobación al ejecutor. |
| `comprobarCredenciales(String email, String contrasena)` | Credenciales escritas. | `void`; consulta el usuario, valida el hash y publica el resultado en la interfaz. |
| `onDestroy()` | Sin parámetros. | `void`; cierra `ejecutorLogin`. |

El email se lee con `trim()`; la contraseña se comprueba tal como está escrita. La validación explícita del login comprueba campos vacíos, no un formato completo de email. Si no existe el usuario o la contraseña falla, se muestra el mismo mensaje de credenciales incorrectas.

Fragmento real:

```java
Usuario usuario = baseDatos.usuarioDao().buscarPorEmail(email);

if (usuario == null || !SeguridadContrasenas.comprobarContrasena(
        contrasena, usuario.getContrasenaHash(), usuario.getSalContrasena())) {
    mensaje = R.string.credenciales_incorrectas;
} else if (usuario.getEsAdministrador()) {
```

1. El DAO busca por email y puede devolver `null`.
2. `||` evita comprobar la contraseña si no hay usuario; `!` significa que la comprobación ha fallado.
3. Se utilizan el hash y la sal guardados; no se compara una contraseña en texto plano almacenada.
4. `R.string.credenciales_incorrectas` es el identificador del mensaje, no su texto.
5. Si las credenciales son válidas se consulta el rol para elegir el inicio.

Durante la comprobación se desactiva el botón. Room y PBKDF2 se ejecutan con `ExecutorService`; `runOnUiThread` permite mostrar el resultado. Si hay éxito se vacía el campo de contraseña, se pasa `idUsuario` y se abre `InicioAdminActivity` o `InicioClienteActivity`. `finish()` cierra el login para que Atrás no vuelva a él desde el inicio.

**Ejemplo:** un cliente con credenciales válidas abre el inicio del cliente. Cambiar el texto del email por otro que no existe produce el mismo error que una contraseña incorrecta. Este ejemplo no necesita conocer ni publicar las credenciales reales.

No hay registro de cuentas, recuperación de contraseña ni sesión persistente guardada en SharedPreferences.

## 5. InicioClienteActivity y sus cuatro pestañas

Fuente: [InicioClienteActivity.java](app/src/main/java/com/example/gymmanager/InicioClienteActivity.java).

**Responsabilidad:** mantener la barra inferior y alojar el Fragment elegido. Las cuatro pestañas principales son Inicio, Clases, Mi QR y Perfil. Mis clases utiliza un quinto Fragment como sección auxiliar. La Activity recibe `idUsuario` por `Intent` y rechaza valores no positivos. Utiliza `BottomNavigationView`, el gestor de Fragments y `UsuarioDao` para comprobar el acceso.

En `onResume()` consulta Room en un ejecutor y comprueba que el usuario exista y sea cliente. Si no cumple los requisitos, muestra un aviso y cierra la Activity; si falla la consulta, también cierra. La primera sección se muestra después de esa comprobación. `clienteValidado` permite atender las selecciones de la barra solo tras validar al usuario; `onPause()` lo vuelve a poner a `false` y al regresar se consulta otra vez. Es un booleano en memoria, no una sesión persistente ni una autenticación nueva. Cada sección conserva sus propias comprobaciones, también al restaurarse tras un giro. `onDestroy()` cierra el ejecutor.

`mostrarSeccion(int idPestana)` devuelve `void`: busca el Fragment por una etiqueta formada con el ID de la pestaña. Solo lo crea y añade a `contenedorSeccion` la primera vez; después oculta el anterior y muestra el elegido mediante `hide` y `show`. `setMaxLifecycle` limita las secciones ocultas a `STARTED` y permite que la visible llegue a `RESUMED`, donde refresca sus datos en `onResume()`. `commitNow()` aplica el cambio antes de atender otra selección. Pulsar de nuevo la pestaña actual no crea otro Fragment.

`getIdUsuario()` no recibe parámetros y devuelve el `int` que necesitan las secciones. Inicialmente se selecciona Inicio. `onSaveInstanceState(Bundle)` guarda `pestanaActual` y `origenMisClases`; al girar, Android restaura los Fragments y la Activity recupera la sección y su origen. Conservar una instancia entre pestañas y guardar su estado para una recreación son mecanismos distintos.

`seleccionarPestana(int)` permite que los accesos rápidos elijan Clases o Mi QR. `abrirMisClases()` recuerda si se abrió desde Inicio o Perfil y muestra `R.id.seccionMisClases`. La barra mantiene marcada esa opción de origen. `volverDeMisClases()` regresa a ella; lo usan el botón visible Volver y el callback de Atrás de Android. Este callback solo está activo dentro de Mis clases. Los accesos siguen dependiendo de `clienteValidado`.

**Ejemplo:** al elegir un miércoles y pasar por Inicio, Mi QR o Perfil, volver a Clases recupera el mismo día y su semana. Abrir Mis clases desde Perfil y girar sigue permitiendo volver a Perfil. Las vistas visitadas permanecen en el contenedor, ocultas salvo la elegida. La barra inferior pertenece a la Activity y sigue visible.

Las cuatro pestañas y Mis clases usan un único `ScrollView` por sección, con ID propio para guardar el desplazamiento. La cabecera compartida y la barra inferior quedan fuera de ese contenido desplazable. Los márgenes, espacios y altura de cabecera de `values/dimens.xml` se reducen en `values-land/dimens.xml`. La Activity respeta las barras superior y laterales y el recorte de pantalla mediante insets; `BottomNavigationView` gestiona el espacio inferior del sistema. En horizontal puede ser necesario desplazar el contenido hasta alcanzar una acción o ver el QR entero.

### InicioFragment

Fuente: [InicioFragment.java](app/src/main/java/com/example/gymmanager/InicioFragment.java).

**Responsabilidad:** mostrar un resumen real del cliente, con saludo, próxima clase reservada y accesos a Mis clases, Clases y Mi QR. Usa `fragment_inicio.xml`, los DAO existentes y `ValidacionesClase`. Solo consulta datos; reservar y cancelar siguen en las pantallas y gestores existentes.

- `onViewCreated(...)`: conecta los textos, el botón de detalle y los tres accesos rápidos con la Activity contenedora.
- `cargarResumen()`: sin parámetros ni retorno; muestra el estado de carga y oculta la acción anterior mientras consulta Room en un ejecutor. Comprueba que el usuario exista y sea cliente, obtiene el nombre y busca su próxima clase. Publica el resultado en el hilo de interfaz solo si siguen disponibles la vista y la Activity. Si falla la consulta muestra un mensaje y mantiene oculta la acción.
- `buscarProximaClase(GymManagerDatabase, int idUsuario, long ahoraMillis)`: devuelve una `Clase` o `null`. `ClaseDao.obtenerTodas()` ya ordena por año, mes, día y hora. El método recorre esa lista y devuelve la primera clase futura válida para la que `ReservaDao.existeReserva` confirma una reserva de ese usuario. Reutiliza `ValidacionesClase.admiteCambios` para el límite temporal. Una clase que ya empieza en ese instante tampoco se elige. No necesita otra tabla, consulta DAO nueva ni migración.
- `mostrarProximaClase(Clase, int idUsuario)`: actualiza la tarjeta con nombre, fecha y hora. Si hay clase, VER CLASE abre el `DetalleClaseActivity` existente con ambos IDs. Si recibe `null`, muestra que no hay próximas reservas. Las reservas históricas siguen guardadas y accesibles en Mis clases.
- `onResume()`: llama a `cargarResumen()`; `onDestroy()` cierra el ejecutor.

**Cómo se actualiza al volver:** al regresar del detalle, Inicio vuelve a `RESUMED` y consulta Room otra vez. Al cambiar de sección, `setMaxLifecycle` también permite que solo la visible esté en `RESUMED`. Por eso, tras reservar en Clases o cancelar en Mis clases, volver a Inicio obtiene el resumen actualizado. El dato no se guarda por duplicado en otro sitio y no hay temporizador ni notificaciones.

**Ejemplo:** si el cliente tiene reservas para dos días futuros, Inicio muestra la primera por fecha y hora. Si cancela esa reserva desde Mis clases, al volver aparece la siguiente. Si solo quedan clases pasadas, muestra el mensaje sin próximas reservas; el historial no se elimina. El saludo toma el nombre guardado, con un texto genérico si está vacío. No se muestran publicaciones, pagos ni datos ficticios.

### ClasesFragment

Fuente: [ClasesFragment.java](app/src/main/java/com/example/gymmanager/ClasesFragment.java).

**Responsabilidad:** mostrar semana y clases del día seleccionado. El saludo se muestra ahora en Inicio. Utiliza `InicioClienteActivity`, `CalendarioSemanal`, `ValidacionesClase` y los tres DAO para usuario, clases y recuentos de reservas.

- `onCreate(Bundle)` y `onSaveInstanceState(Bundle)`: recuperan o guardan el día como milisegundos; devuelven `void`.
- `cargarClases()`: sin parámetros ni retorno; valida que el usuario sea cliente, obtiene todas las clases y construye un `Map<Integer, Integer>` de plazas disponibles por ID. Conserva las filas ya cargadas mientras consulta Room para evitar vaciar la pantalla y perder innecesariamente el desplazamiento al volver. Después publica los datos actualizados en la interfaz.
- `seleccionarDia(Calendar dia)`: recibe el día; devuelve `void`, actualiza calendario y filtra lo ya cargado sin repetir la lectura de Room.
- `dibujarCalendario()`: sin parámetros; añade los siete días y sus eventos. Compara cada fecha con hoy mediante `CalendarioSemanal.mismoDia`. Hoy lleva borde, etiqueta y descripción accesible; `marcarComoSeleccionado(TextView)` aplica relleno y texto destacado al día elegido. Si hoy también está seleccionado, conserva borde y relleno. Se vuelve a dibujar en `onResume()`.
- `mostrarClasesDelDia()`: filtra por fecha e infla tarjetas con nombre, fecha, hora, estado Programada o Finalizada y las plazas o Clase completa cuando corresponde. Si la fecha u hora son inválidas lo indica. VER CLASE abre el detalle con ambos IDs. Estas etiquetas reutilizan las comprobaciones existentes y no cambian las reglas de reserva.

**Ejemplo:** seleccionar un miércoles muestra solo sus clases, ordenadas por hora. La flecha siguiente suma siete días y mantiene el miércoles. Un día pasado puede consultarse aunque no permita reservar.

### MisClasesFragment

Fuente: [MisClasesFragment.java](app/src/main/java/com/example/gymmanager/MisClasesFragment.java).

**Responsabilidad:** mostrar las reservas del cliente y tramitar su cancelación. Utiliza `Usuario`, `Reserva`, `Clase`, sus DAO, `ValidacionesClase`, `GestorReservas` y `AlertDialog`.

Se abre con el acceso directo de Inicio o con el botón de Perfil. Se conserva el mismo Fragment, sus reservas futuras, el historial y las cancelaciones. El botón Volver llama a la Activity para regresar al origen guardado; retirar su opción de la barra inferior no elimina su funcionalidad.

- `cargarReservas()`: sin parámetros ni retorno; valida usuario cliente, obtiene sus reservas y consulta la clase de cada una. Dos listas mantienen las mismas posiciones para relacionar reserva y clase.
- `mostrarReservas(List<Reserva>, List<Clase>)`: recibe esas listas, devuelve `void` y construye las filas. Omite clases que ya no estén disponibles y muestra el mensaje vacío si no queda ninguna fila.
- `confirmarCancelacion(Reserva, Button)`: recibe la reserva y su botón; devuelve `void` y muestra el diálogo.
- `cancelarReserva(Reserva, Button)`: comprueba el propietario en la pantalla, desactiva el botón y llama al gestor en segundo plano. Muestra el mensaje y recarga la lista.

Una reserva finalizada permanece visible y no ofrece cancelar. Los datos con fecha u hora inválidas tampoco ofrecen ese botón. El gestor vuelve a comprobar la operación al confirmarla.

**Ejemplo:** pulsar Volver en el diálogo no borra nada. Confirmar una reserva futura la elimina y libera una plaza. Si su clase ya comenzó, se conserva como historial.

### MiQrFragment

Fuente: [MiQrFragment.java](app/src/main/java/com/example/gymmanager/MiQrFragment.java).

**Responsabilidad:** leer el código persistido y dibujarlo. Utiliza `UsuarioDao`, `CodigoQr`, `BitMatrix`, `Bitmap` e `ImageView`.

`cargarQr()` no recibe parámetros ni devuelve valor: obtiene al usuario, rechaza usuarios inexistentes, administradores o códigos de formato inválido, crea la imagen en segundo plano y la muestra. `dibujarQr(BitMatrix matriz)` recibe la matriz y devuelve un `Bitmap` de 720 × 720 píxeles. `mostrarError()` devuelve `void`, limpia la imagen y muestra un mensaje.

**Ejemplo:** al volver a Mi QR se puede dibujar otra imagen del mismo texto guardado; no se crea un identificador nuevo. El administrador tiene código en la tabla, pero no dispone de esta pestaña.

El XML muestra el bitmap completo con `fitCenter`, ancho adaptable y altura de 260 dp en vertical o 160 dp en horizontal. El contenedor permite desplazarse hasta verlo entero, manteniendo el margen blanco del QR. Estos ajustes solo cambian su presentación; `CodigoQr` y el UUID persistente conservan su comportamiento.

### PerfilFragment

Fuente: [PerfilFragment.java](app/src/main/java/com/example/gymmanager/PerfilFragment.java).

El botón Mis clases llama a `InicioClienteActivity.abrirMisClases()`. Desde esa sección se puede volver a Perfil con el botón Volver o con Atrás de Android, también después de girar. Los datos personales y el cierre de sesión conservan su funcionamiento.

**Responsabilidad:** mostrar nombre y email y permitir salir. Utiliza `InicioClienteActivity`, `UsuarioDao`, `Usuario` e `Intent`.

`cargarPerfil()` no recibe parámetros ni devuelve valor: vacía los textos anteriores, consulta por el ID de la Activity y muestra nombre y email solo si el usuario existe y es cliente. Si no existe o es administrador, muestra un aviso y cierra la Activity. Antes de actualizar las vistas comprueba que el Fragment siga añadido y tenga vista y que la Activity no esté cerrándose ni destruida. `cerrarSesion()` tampoco devuelve valor: abre `MainActivity` con `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK` para retirar las pantallas anteriores.

**Ejemplo:** tras cerrar sesión se ve el login y Atrás no recupera el perfil. No se elimina ningún usuario, reserva ni código QR al salir.

## 6. Detalle de clase y pantallas del administrador

### DetalleClaseActivity

Fuente: [DetalleClaseActivity.java](app/src/main/java/com/example/gymmanager/DetalleClaseActivity.java).

**Responsabilidad:** presentar una clase y permitir reservar cuando corresponde. Recibe `idUsuario` e `idClase` por `Intent`. Utiliza sus DAO, `ValidacionesClase` y `GestorReservas`.

`cargarClase()` devuelve `void`: consulta usuario, clase, reserva existente y número de inscritos. Si faltan usuario o clase, cierra la pantalla. Muestra datos y mantiene desactivado el botón para administrador, fecha inválida, clase finalizada, reserva duplicada o clase completa. `reservarClase()` no recibe parámetros ni devuelve valor: desactiva el botón, llama al gestor en segundo plano, muestra su mensaje y recarga el detalle.

**Ejemplo:** una clase futura con capacidad 10 y 9 reservas muestra una plaza. Después de una reserva correcta, el detalle muestra que el cliente ya tiene reserva. VOLVER usa `finish()`.

### InicioAdminActivity

Fuente: [InicioAdminActivity.java](app/src/main/java/com/example/gymmanager/InicioAdminActivity.java).

**Responsabilidad:** entrada del administrador. Recibe `idUsuario`. `cargarSaludo()` no recibe parámetros ni devuelve valor; consulta `UsuarioDao`, valida el rol y muestra el nombre o un saludo genérico. Los listeners abren `GestionClasesActivity` y `GestionClientesActivity` con el mismo ID. Si falla la consulta se registra el error y se mantiene el saludo del layout.

`activity_inicio_admin.xml` tiene una cabecera fija con GymManager, Administración y Cerrar sesión. Debajo, un único `ScrollView` permite alcanzar los botones de gestión en vertical y horizontal. Reutiliza los estilos y colores del proyecto para claro y oscuro.

`cerrarSesion()` no recibe parámetros ni devuelve valor: abre una nueva `MainActivity` con `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`. El login aparece con ambos campos vacíos y las Activities anteriores se retiran de la pila. No cambia la comprobación de credenciales ni elimina datos.

**Ejemplo:** pulsar CLIENTES abre la búsqueda de clientes. Al regresar y cerrar sesión, Atrás desde el login muestra el lanzador del dispositivo; no recupera el administrador.

### GestionClasesActivity

Fuente: [GestionClasesActivity.java](app/src/main/java/com/example/gymmanager/GestionClasesActivity.java).

**Responsabilidad:** listado de clases y navegación a sus acciones. Recibe `idUsuario`; utiliza `UsuarioDao`, `ClaseDao`, `ReservaDao`, `GestorClases`, `ValidacionesClase` y las Activities de formulario e inscritos.

- `cargarClases()`: sin parámetros, `void`; valida al administrador y obtiene clases y sus recuentos de reservas.
- `mostrarClases(List<Clase>, List<Integer>)`: recibe clases y recuentos en el mismo orden; `void`, construye las tarjetas y muestra el estado junto a capacidad, inscritos y disponibles.
- `abrirFormulario(int idClase)`: `void`; con ID positivo abre edición; con 0 no envía `idClase`, por lo que el formulario crea una clase.
- `confirmarEliminacion(Clase)`: `void`; pide confirmación. `eliminarClase(int)` llama al gestor y recarga. `eliminacionEnCurso` evita lanzar acciones repetidas durante ese proceso.

**Ejemplo:** eliminar una clase con inscritos muestra un rechazo y conserva la clase. VER INSCRITOS pasa los IDs del administrador y de la clase.

El estado se calcula con `ValidacionesClase.estaFinalizada` y `admiteCambios`, pasando `System.currentTimeMillis()`: Finalizada desde el inicio, Programada si es futura válida y Fecha u hora no válidas si no se puede interpretar. No se copia la lógica de fechas ni se utilizan estas etiquetas para cambiar las reglas de creación, edición o eliminación del administrador. Se recalculan al cargar los datos; no hay temporizador.

### FormularioClaseActivity

Fuente: [FormularioClaseActivity.java](app/src/main/java/com/example/gymmanager/FormularioClaseActivity.java).

**Responsabilidad:** recoger y validar los datos de alta o edición. Recibe `idUsuario` y, solo en edición, `idClase`. Utiliza `ValidacionesClase`, `GestorClases`, los DAO y los selectores nativos de fecha y hora.

- `cargarFormulario(boolean rellenarCampos)`: `void`; valida rol y existencia de la clase. En edición carga valores si el booleano es verdadero. Al recrearse no los sobrescribe, para respetar la restauración de campos de Android.
- `seleccionarFecha()` y `seleccionarHora()`: sin parámetros ni retorno; abren `DatePickerDialog` y `TimePickerDialog` y escriben los formatos esperados. En `Calendar` el mes empieza en 0; por eso se suma 1 al mostrarlo.
- `guardarClase()`: sin parámetros ni retorno; convierte la capacidad escrita a `int` y rechaza texto no entero o fuera de rango. Reutiliza `ValidacionesClase.nombreValido`, `fechaValida`, `horaValida` y `capacidadValida` para mostrar errores en los campos. Después llama al gestor en segundo plano, que vuelve a aplicar esas reglas antes de guardar.
- `mostrarErrorYCerrar(int mensaje)`: recibe un ID de texto; `void`, muestra el mensaje y cierra la pantalla.

**Ejemplo:** cambiar la capacidad de una clase con 8 inscritos a 5 supera la validación de número positivo, pero el gestor rechaza el guardado porque faltan plazas para las reservas existentes.

El formulario conserva un único `ScrollView` y aplica espacio para las barras del sistema y el teclado. En `activity_formulario_clase.xml`, nombre y capacidad usan `flagNoExtractUi` para evitar el editor a pantalla completa en horizontal; capacidad usa además `actionDone`. Con el teclado abierto se puede desplazar el contenido hasta mostrar y pulsar GUARDAR.

### InscritosClaseActivity

Fuente: [InscritosClaseActivity.java](app/src/main/java/com/example/gymmanager/InscritosClaseActivity.java).

**Responsabilidad:** consultar quién está apuntado. Recibe `idUsuario` e `idClase`. `cargarInscritos()` no recibe parámetros ni devuelve valor; valida al administrador y la clase, usa `ReservaDao.obtenerUsuariosInscritos` y compone un texto con `StringBuilder`. Filtra administradores si los hubiera en el resultado y muestra teléfono solo cuando tiene contenido.

**Ejemplo:** una clase sin clientes inscritos muestra el estado vacío. La pantalla consulta datos; no cancela reservas.

`textoEstadoClaseInscritos` muestra el estado de la clase utilizando las mismas llamadas a `ValidacionesClase` que el listado. Las consultas de inscritos y sus permisos se mantienen.

### GestionClientesActivity

Fuente: [GestionClientesActivity.java](app/src/main/java/com/example/gymmanager/GestionClientesActivity.java).

**Responsabilidad:** buscar y listar clientes. Recibe `idUsuario`. Utiliza `UsuarioDao` y abre `FichaClienteActivity`.

`cargarClientes()` lee el buscador, valida al administrador y elige `obtenerClientes()` o `buscarClientes(texto)`. Devuelve `void`. `mostrarClientes(List<Usuario>, String textoBuscado)` recibe el resultado y el filtro, devuelve `void` y muestra tarjetas o el mensaje vacío adecuado. Botón y acción del teclado llaman a la carga; `onResume()` la repite conservando el texto.

**Ejemplo:** buscar una parte del nombre devuelve clientes coincidentes. VER FICHA pasa `idUsuario` del administrador e `idCliente` de la fila; no son el mismo dato.

El ajuste de espacios incluye `WindowInsetsCompat.Type.ime()` para el teclado. `activity_gestion_clientes.xml` combina `actionSearch` con `flagNoExtractUi`: se conserva la búsqueda desde el teclado y se evita su editor a pantalla completa. El `ScrollView` permite alcanzar BUSCAR con el teclado abierto.

### FichaClienteActivity

Fuente: [FichaClienteActivity.java](app/src/main/java/com/example/gymmanager/FichaClienteActivity.java).

**Responsabilidad:** consulta de datos y reservas de un cliente. Recibe `idUsuario` e `idCliente`; utiliza `UsuarioDao`, `ReservaDao` y `ClaseDao`.

`cargarFicha()` devuelve `void`: valida al administrador, rechaza fichas inexistentes o de administradores, consulta las reservas del cliente y obtiene la clase de cada una. Compone los textos de nombre, email, teléfono y reservas; el teléfono vacío se presenta como no registrado. `cerrarConMensaje(int)` recibe un recurso de texto y cierra con un aviso.

**Ejemplo:** un cliente con dos reservas aparece con las dos clases, sus fechas, horas y estados Programada o Finalizada. `cargarFicha()` reutiliza `ValidacionesClase` y muestra un aviso si la fecha u hora no son válidas. La ficha no modifica datos ni ofrece cancelar; las reservas históricas siguen visibles.

## 7. Entidades y relaciones: Usuario, Clase y Reserva

Una entidad es una clase Java cuyos objetos representan filas de una tabla. `@Entity` identifica la tabla y `@PrimaryKey(autoGenerate = true)` hace que SQLite asigne el identificador al insertar una fila nueva.

### Usuario

Fuente: [Usuario.java](app/src/main/java/com/example/gymmanager/modelo/Usuario.java).

**Responsabilidad:** representar tanto clientes como administradores en `usuarios`. Campos: `idUsuario`, `nombre`, `email`, `telefono`, `contrasenaHash`, `salContrasena`, `esAdministrador` y `codigoQr`.

Sus métodos son getters y setters: por ejemplo, `getNombre()` no recibe parámetros y devuelve `String`; `setNombre(String nombre)` recibe el valor, lo asigna y devuelve `void`. `getEsAdministrador()` devuelve `boolean`. No contiene autenticación, consultas ni generación automática del QR en el setter.

Utiliza anotaciones de Room y es utilizada por los DAO, las pantallas y los gestores. Los índices únicos de `email` y `codigoQr` impiden repetir valores no nulos. `codigoQr` admite `null`: un índice único de SQLite no equivale a exigir que todos los usuarios tengan código.

**Ejemplo:** un objeto con `esAdministrador=false` representa un cliente. La sección Clientes consulta esa misma tabla; no existe una entidad `Cliente` independiente.

### Clase

Fuente: [Clase.java](app/src/main/java/com/example/gymmanager/modelo/Clase.java).

**Responsabilidad:** representar una actividad del gimnasio en `clases`. Campos: `idClase`, `nombre`, `fecha`, `hora` y `capacidad`. Fecha y hora se guardan como texto, en `dd/MM/yyyy` y `HH:mm`.

Tiene getters sin parámetros que devuelven el campo y setters que reciben su tipo y devuelven `void`. No valida por sí misma sus valores. La utilizan `ClaseDao`, gestores, pantallas y calendario.

**Ejemplo:** una clase de Pilates con capacidad 12 no guarda una columna de plazas libres: se calculan restando sus reservas. Tampoco guarda duración, instructor ni hora de fin.

### Reserva

Fuente: [Reserva.java](app/src/main/java/com/example/gymmanager/modelo/Reserva.java).

**Responsabilidad:** relacionar un usuario con una clase en `reservas`. Campos: `idReserva`, `idUsuario` e `idClase`, todos `int`. Sus getters devuelven esos enteros y sus setters reciben el nuevo entero y devuelven `void`.

Utiliza `Usuario` y `Clase` en las declaraciones de claves foráneas; `ReservaDao` y `GestorReservas` manejan sus objetos. No almacena copias del nombre del usuario o de la clase.

Fragmento real de sus índices:

```java
@Index(value = {"idUsuario", "idClase"}, unique = true),
@Index(value = {"idClase"})
```

La primera línea exige que la pareja usuario-clase sea única. El mismo usuario puede reservar varias clases, pero no dos veces la misma. La segunda crea un índice para buscar o contar reservas por clase; no impide que varios usuarios reserven esa clase.

**Ejemplo hipotético:** una fila con usuario 7 y clase 12 relaciona esos registros por sus IDs. Insertar otra con la misma pareja se rechaza aunque tenga otro `idReserva`.

```mermaid
erDiagram
    USUARIO ||--o{ RESERVA : realiza
    CLASE ||--o{ RESERVA : recibe
```

Un usuario puede tener cero o muchas reservas; una clase puede tener cero o muchas reservas. Cada reserva referencia un usuario y una clase existentes. En conjunto, usuarios y clases tienen una relación muchos a muchos resuelta mediante Reserva.

La clave foránea hacia Clase tiene `onDelete = ForeignKey.CASCADE`: un borrado directo de esa clase en SQLite eliminaría sus reservas. La aplicación evita ese caso en `GestorClases`, que no permite eliminar clases con reservas. La clave hacia Usuario conserva `NO ACTION`; no se ha implementado borrado de usuarios. El historial se conserva manteniendo las reservas de clases pasadas, sin tabla histórica adicional.

## 8. Room, los DAO y GymManagerDatabase

**SQLite** es el motor de base de datos local. **Room** es una biblioteca que permite declarar tablas y operaciones mediante clases e interfaces, verifica consultas durante la compilación y genera el código que ejecuta SQL y convierte filas en objetos.

Un **DAO** es un objeto de acceso a datos. Aquí se escribe la interfaz; Room genera su implementación. `@Insert` inserta, `@Update` actualiza por clave primaria, `@Delete` elimina por clave primaria y `@Query` contiene una consulta SQL.

Fragmento real de `UsuarioDao`:

```java
@Nullable
@Query("SELECT * FROM usuarios WHERE email = :email")
Usuario buscarPorEmail(String email);
```

1. `@Nullable` avisa de que la respuesta puede ser `null`.
2. La consulta filtra la tabla; `:email` es un parámetro enlazado por Room, no texto SQL escrito por el usuario.
3. El método recibe un email y devuelve un objeto `Usuario`, o `null` si no hay coincidencia.

Los parámetros evitan construir SQL concatenando la entrada del usuario. En la búsqueda con `LIKE`, `%` y `_` siguen siendo comodines de búsqueda; no se tratan como caracteres literales.

### UsuarioDao

Fuente: [UsuarioDao.java](app/src/main/java/com/example/gymmanager/datos/UsuarioDao.java). Responsabilidad: insertar y consultar usuarios; utiliza `Usuario` y lo proporciona `GymManagerDatabase`.

| Método | Recibe | Devuelve |
|---|---|---|
| `insertar(Usuario)` | Objeto nuevo. | `long`: ID generado. |
| `buscarPorEmail(String)` | Email. | `Usuario` o `null`. |
| `buscarPorId(int)` | ID. | `Usuario` o `null`. |
| `buscarPorCodigoQr(String)` | Texto del QR. | `Usuario` o `null`; previsto para un lector futuro. |
| `obtenerClientes()` | Nada. | `List<Usuario>` de no administradores, ordenados por nombre. |
| `buscarClientes(String)` | Parte del nombre o email. | `List<Usuario>` de clientes coincidentes. |

**Ejemplo:** `GestionClientesActivity` usa `obtenerClientes()` al buscar con el campo vacío; no lista administradores.

### ClaseDao

Fuente: [ClaseDao.java](app/src/main/java/com/example/gymmanager/datos/ClaseDao.java). Responsabilidad: persistencia de clases; utiliza `Clase` y Room.

| Método | Recibe | Devuelve |
|---|---|---|
| `insertar(Clase)` | Clase nueva. | `long`: ID generado. |
| `obtenerTodas()` | Nada. | `List<Clase>` ordenada por año, mes, día y hora. |
| `buscarPorId(int)` | ID. | `Clase` o `null`. |
| `buscarPorNombreFechaHora(String, String, String)` | Los tres valores. | Primera coincidencia por ID, o `null`. |
| `actualizar(Clase)` | Clase con su ID. | `void`; actualiza esa fila. |
| `eliminar(Clase)` | Clase con su ID. | `void`; borra esa fila. |

El orden usa `substr(fecha, 7, 4)`, `substr(fecha, 4, 2)` y `substr(fecha, 1, 2)` porque ordenar directamente `dd/MM/yyyy` pondría primero el día. La búsqueda por nombre, fecha y hora existe, aunque la creación de la clase de demostración usa SQL directamente en el callback.

**Ejemplo:** el listado coloca diciembre de un año antes de enero del siguiente aunque el número del día de enero sea menor.

### ReservaDao

Fuente: [ReservaDao.java](app/src/main/java/com/example/gymmanager/datos/ReservaDao.java). Responsabilidad: persistencia y consultas de reservas; utiliza `Reserva` y `Usuario`.

| Método | Recibe | Devuelve |
|---|---|---|
| `insertar(Reserva)` | Reserva nueva. | `long`: ID generado. |
| `eliminar(Reserva)` | Reserva con su ID. | `void`. |
| `obtenerPorUsuario(int)` | ID del usuario. | `List<Reserva>`; sin orden explícito en SQL. |
| `obtenerUsuariosInscritos(int)` | ID de clase. | `List<Usuario>`, mediante `INNER JOIN`, ordenados por nombre. |
| `contarPorClase(int)` | ID de clase. | `int`: número de reservas. |
| `existeReserva(int, int)` | ID de usuario y de clase. | `boolean`, mediante `EXISTS`. |

`INNER JOIN` une las reservas de una clase con las filas de sus usuarios. **Ejemplo:** el listado de inscritos obtiene sus datos sin copiar nombre o email dentro de Reserva.

Los DAO no comprueban el rol ni si la clase está finalizada. Esas son reglas del gestor y de las pantallas; llamar directamente a `eliminar` no ejecuta `GestorReservas.cancelar`.

### GymManagerDatabase

Fuente: [GymManagerDatabase.java](app/src/main/java/com/example/gymmanager/datos/GymManagerDatabase.java).

**Responsabilidad:** declarar la base Room, proporcionar los DAO, configurar la migración y los datos iniciales. Registra las tres entidades en versión 2 con `exportSchema=false`; no se exporta un historial JSON de esquemas.

| Método o componente | Entrada | Salida o efecto |
|---|---|---|
| `obtenerInstancia(Context)` | Contexto Android. | Instancia compartida de `GymManagerDatabase` para el proceso. |
| `usuarioDao()`, `claseDao()`, `reservaDao()` | Nada. | El DAO correspondiente generado por Room. |
| Callback `onCreate(SupportSQLiteDatabase)` | Conexión SQLite. | `void`; crea la clase de demostración solo al crear la base. |
| Callback `onOpen(SupportSQLiteDatabase)` | Conexión SQLite. | `void`; añade usuarios de demostración ausentes y rellena QR nulos. |
| `crearUsuarioDemoSiNoExiste(...)` | Conexión, nombre, email, contraseña y rol. | `void`; consulta email y solo inserta si falta, con sal, hash y QR. |
| `crearClaseDemoSiNoExiste(...)` | Conexión. | `void`; inserta la clase de demostración si no coincide con una existente. |
| `asignarCodigosQrFaltantes(...)` | Conexión. | `void`; asigna código exclusivamente donde `codigoQr IS NULL`. |
| `MIGRACION_1_2.migrate(...)` | Conexión de la versión anterior. | `void`; adapta el esquema y rellena códigos. |

Utiliza Room, SQLite, entidades, DAO, `CodigoQr` y `SeguridadContrasenas`. `synchronized` evita crear dos instancias simultáneas; `getApplicationContext()` evita guardar la Activity en la instancia estática. El archivo se llama `gymmanager.db` y está en el almacenamiento privado de la aplicación, no dentro del repositorio.

Construir Room con `build()` no implica ejecutar inmediatamente todas las consultas o callbacks: la apertura efectiva se produce al acceder a la base. Por eso las pantallas obtienen y utilizan Room desde ejecutores.

Se crean tres usuarios de demostración si faltan; aquí no se publican sus credenciales. `onOpen` no sobrescribe usuarios existentes. La clase de demostración se limita a `onCreate` para que no reaparezca en cada apertura después de editarla o eliminarla.

**Ejemplo:** una segunda llamada a `obtenerInstancia(contexto)` devuelve el mismo objeto dentro del proceso. Tras cerrar y abrir la aplicación, se construye otra instancia en memoria, pero se vuelve a utilizar el archivo persistente.

## 9. GestorClases, GestorReservas y ValidacionesClase

Son clases `final` con constructor privado y métodos `static`: no hay que crear un objeto para llamar a sus operaciones. Los gestores reciben la base; no abren pantallas ni crean hilos. Las pantallas deben ejecutarlos en segundo plano.

### GestorClases

Fuente: [GestorClases.java](app/src/main/java/com/example/gymmanager/logica/GestorClases.java).

**Responsabilidad:** aplicar permisos y reglas de persistencia de clases. Utiliza `GymManagerDatabase`, sus DAO, `Usuario`, `Clase` y los identificadores de mensajes `R.string`.

`guardarClase(baseDatos, idUsuario, idClase, nombre, fecha, hora, capacidad)` recibe esos datos y devuelve un `int` con un recurso de texto. Dentro de la transacción comprueba que el usuario exista y sea administrador y valida nombre, fecha, hora y capacidad con `ValidacionesClase`. Si `idClase>0`, busca la clase y rechaza una capacidad inferior a sus reservas. Conserva el ID al actualizar. Sin ID positivo crea un objeto y lo inserta. Guarda el nombre con `trim()`, igual que el formulario.

Validar en el formulario permite indicar el error en el campo correspondiente antes de pedir el guardado. Validar en el gestor protege también las llamadas que no pasan por ese formulario. Ambos utilizan las mismas funciones de `ValidacionesClase`: se repite la comprobación en dos puntos, pero la regla se escribe una sola vez. Por ejemplo, una capacidad cero se rechaza tanto desde la pantalla como desde una llamada directa al gestor.

Los permisos se comprueban antes de modificar los datos porque recibir un ID no demuestra que el usuario exista ni que tenga el rol adecuado. `GestorClases` exige administrador para guardar o eliminar; `GestorReservas` exige cliente para reservar o cancelar. Al cancelar también comprueba que la reserva sea de ese cliente. La comprobación en el gestor protege la operación aunque la pantalla no haya filtrado la petición.

`eliminarClase(baseDatos, idUsuario, idClase)` recibe los IDs y devuelve otro `R.string`. Comprueba rol y reservas antes de la transacción y vuelve a comprobar rol, existencia y reservas dentro de ella antes de eliminar.

**Ejemplo:** con cuatro inscritos, editar capacidad de diez a seis funciona; bajarla a tres se rechaza. Con cualquier reserva, incluso histórica, el borrado de la clase se bloquea.

En estas operaciones intervienen `FormularioClaseActivity` para recoger datos y mostrar mensajes, `ValidacionesClase` para las reglas de los campos y `GestorClases` para decidir si se guarda o elimina. `GymManagerDatabase.runInTransaction` agrupa las comprobaciones y la escritura; los DAO consultan o modifican las filas. La transacción evita que la comprobación del aforo o de las reservas quede separada del cambio. Si una excepción sale del bloque, Room revierte sus escrituras. Devolver un mensaje de rechazo no provoca por sí mismo un rollback: en esas ramas no se ha escrito nada.

### ValidacionesClase

Fuente: [ValidacionesClase.java](app/src/main/java/com/example/gymmanager/logica/ValidacionesClase.java).

**Responsabilidad:** validar valores y comparar el inicio de una clase con una hora de referencia. Utiliza Java (`SimpleDateFormat`, `Locale`), sin vistas ni Room.

| Método | Recibe | Devuelve |
|---|---|---|
| `nombreValido(String)` | Nombre. | `boolean`: no nulo y con contenido después de `trim()`. |
| `fechaValida(String)` | Fecha. | `boolean`: formato exacto y día real. |
| `horaValida(String)` | Hora. | `boolean`: `HH:mm`, entre 00:00 y 23:59. |
| `capacidadValida(int)` | Capacidad. | `boolean`: mayor que cero. |
| `inicioEnMillis(String, String)` | Fecha y hora. | `Long` con inicio local o `null`; método privado. |
| `fechaHoraValidas(String, String)` | Fecha y hora. | `boolean`: si pueden interpretarse juntas. |
| `estaFinalizada(String, String, long)` | Fecha, hora y referencia temporal. | `boolean`: inicio válido menor o igual a la referencia. |
| `admiteCambios(String, String, long)` | Los mismos datos. | `boolean`: inicio válido posterior a la referencia. |

Fragmento real:

```java
public static boolean admiteCambios(String fecha, String hora, long ahoraMillis) {
    Long inicio = inicioEnMillis(fecha, hora);
    return inicio != null && inicio > ahoraMillis;
}
```

1. Recibe los textos y un instante en milisegundos; no lee campos de pantalla.
2. Convierte ambos textos a un instante, o devuelve `null` si no son válidos.
3. `&&` exige que haya un inicio válido y que sea futuro. Si es nulo no se realiza la comparación.
4. Termina el método devolviendo el booleano a quien lo llamó.

`setLenient(false)` impide que una fecha imposible se corrija automáticamente a otro día. La hora y fecha se interpretan en la zona horaria local del dispositivo.

**Ejemplo:** con referencia a las 12:00, una clase de hoy a las 12:00 ya no admite cambios; a las 12:01 sí. `31/02/2027` no es válida: no se etiqueta como Finalizada y tampoco admite reservar o cancelar.

### GestorReservas

Fuente: [GestorReservas.java](app/src/main/java/com/example/gymmanager/logica/GestorReservas.java).

**Responsabilidad:** reservar y cancelar respetando tiempo, propiedad y aforo. Utiliza los tres DAO, `Usuario`, `Clase`, `Reserva` y `ValidacionesClase`.

`reservar(GymManagerDatabase, int idUsuario, int idClase)` devuelve `String` con el mensaje. Su sobrecarga añade `long ahoraMillis` para pruebas. `cancelar(GymManagerDatabase, int idUsuario, int idReserva)` también devuelve `String` y tiene la misma variante temporal. Los métodos sin fecha explícita capturan `System.currentTimeMillis()` al entrar al gestor; las comprobaciones y escrituras se ejecutan dentro de `runInTransaction`.

Las constantes `MENSAJE_*` reúnen textos de resultado reutilizados por los tests y la interfaz. A diferencia de `GestorClases`, sus retornos son textos `String`, no IDs `R.string`.

**Ejemplo:** si una pantalla seguía mostrando RESERVAR desde antes del inicio, al solicitar la operación después del comienzo el gestor la rechaza. La protección no depende únicamente de que el botón esté desactivado.

## 10. Recorrido completo de una reserva y su cancelación

### Reserva

1. `ClasesFragment` abre el detalle con usuario y clase.
2. `DetalleClaseActivity.cargarClase()` presenta su estado.
3. Pulsar RESERVAR desactiva el botón y encarga el trabajo al ejecutor.
4. `GestorReservas.reservar` inicia una transacción, consulta usuario y clase y comprueba que existan y que el usuario sea cliente.
5. Rechaza fecha/hora inválida o inicio ya alcanzado.
6. Rechaza una reserva duplicada y cuenta reservas para comprobar el aforo con `>=`.
7. Crea una `Reserva`, asigna ambos IDs e inserta con el DAO.
8. Devuelve el mensaje; la Activity lo muestra y vuelve a cargar los datos. Al regresar, Clases se refresca en `onResume()`.

Fragmento real dentro de la transacción:

```java
Reserva reserva = new Reserva();
reserva.setIdUsuario(idUsuario);
reserva.setIdClase(idClase);
baseDatos.reservaDao().insertar(reserva);
return "Reserva realizada correctamente";
```

Cada línea crea el objeto, asigna el propietario, asigna la clase, persiste la relación y devuelve el resultado. Este bloque se alcanza después de las comprobaciones; por sí solo no representa todas las reglas.

Una transacción agrupa lecturas, comprobaciones y escritura como una operación. Esto evita separar el recuento de plazas de la inserción frente a otras operaciones de escritura. Si una excepción sale del bloque, Room revierte sus cambios. La interfaz captura el error y no muestra éxito. El índice único aporta además protección frente a duplicados.

**Ejemplo:** capacidad 2, una reserva existente: un segundo cliente puede reservar; cuando hay dos, el siguiente intento devuelve Clase completa. Si el cliente ya estaba apuntado, devuelve Ya tienes una reserva.

### Cancelación

1. `MisClasesFragment` lee las reservas del usuario y muestra las clases asociadas.
2. Solo una clase futura válida ofrece el botón de cancelar.
3. El diálogo exige pulsar Sí, cancelar; Volver no hace cambios.
4. Dentro de la transacción, el gestor consulta `UsuarioDao.buscarPorId` y rechaza usuarios inexistentes o administradores. Después consulta las reservas del cliente y busca `idReserva` entre ellas. Un ID de reserva ajeno o inexistente devuelve La reserva ya no existe.
5. Consulta la clase y comprueba fecha y hora respecto al instante recibido.
6. Si sigue siendo futura, ejecuta `ReservaDao.eliminar(reserva)`; si ya comenzó o los datos son inválidos, conserva el registro.
7. El Fragment muestra el mensaje y vuelve a cargar las reservas. La plaza libre se recupera porque los recuentos posteriores ya no incluyen esa fila.

Cancelar no cambia una columna de plazas ni guarda un estado Cancelada: elimina la reserva futura. No hay historial de cancelaciones. Las reservas históricas de clases ya comenzadas sí permanecen.

**Ejemplo:** una clase a las 18:00 reservada por la mañana puede cancelarse a las 17:59. Si se confirma a las 18:00, el gestor conserva la reserva aunque el diálogo se hubiera abierto antes.

## 11. Calendario semanal y filtrado por fechas

Fuente: [CalendarioSemanal.java](app/src/main/java/com/example/gymmanager/logica/CalendarioSemanal.java).

**Responsabilidad:** cálculos y textos del calendario, separados de las vistas. Utiliza `Calendar`, formateadores Java, listas y `Clase`. No hace consultas Room.

| Método | Entrada | Salida |
|---|---|---|
| `soloDia(Calendar)` | Una fecha. | Nuevo `Calendar` a medianoche local. |
| `lunesDeLaSemana(Calendar)` | Una fecha de la semana. | `Calendar` del lunes correspondiente. |
| `diasDeLaSemana(Calendar)` | Día seleccionado. | `List<Calendar>` de siete fechas, lunes a domingo. |
| `sumarDias(Calendar, int)` | Fecha y desplazamiento positivo o negativo. | Nuevo `Calendar` desplazado. |
| `mismoDia(Calendar, Calendar)` | Dos fechas. | `boolean`, comparando año y día del año. |
| `formatearFecha(Calendar)` | Fecha. | `String` en `dd/MM/yyyy`. |
| `mesYAnio(Calendar)` | Fecha. | Cabecera `String` en español. |
| `descripcionDia(Calendar)` | Fecha. | Descripción `String` para accesibilidad. |
| `clasesDelDia(List<Clase>, Calendar)` | Todas las clases y día elegido. | Nueva lista filtrada y ordenada por hora. |

Fragmento real de `diasDeLaSemana`:

```java
for (int numero = 0; numero < DIAS_SEMANA; numero++) {
    dias.add((Calendar) dia.clone());
    dia.add(Calendar.DAY_OF_MONTH, 1);
}
```

La primera línea repite el proceso siete veces. La segunda añade una copia independiente: `Calendar` es mutable y añadir siempre el mismo objeto haría que todas las posiciones terminaran apuntando al mismo día. La tercera avanza al día siguiente.

Para filtrar se compara `formatearFecha(dia)` con `clase.getFecha()`. Para ordenar se comparan las horas como texto; funciona con el formato uniforme `HH:mm`. No se excluyen clases pasadas.

**Ejemplo:** la semana del 30/12/2026 puede cruzar al año siguiente; `Calendar.add` resuelve el cambio. Si hay clases a las 18:00 y 09:00 del día elegido, la lista muestra primero 09:00.

Se usa `Calendar` para mantener la implementación compatible con API 24 sin configurar desugaring de `java.time`. No significa que `java.time` sea imposible en versiones antiguas con otra configuración.

La selección pertenece a `ClasesFragment`, no a `CalendarioSemanal`: `diaSeleccionado` se guarda como milisegundos en `onSaveInstanceState` y se recupera en `onCreate`. La semana se calcula a partir de ese día, por lo que no necesita otro valor guardado. Reutilizar el Fragment conserva la selección entre pestañas; el estado guardado la recupera al girar, incluso si Clases estaba oculta. Esto no cambia el filtrado de fechas ni las reglas de reserva.

## 12. Generación, persistencia y visualización del QR; migración 1 → 2

### CodigoQr

Fuente: [CodigoQr.java](app/src/main/java/com/example/gymmanager/logica/CodigoQr.java).

**Responsabilidad:** generar un identificador y convertir un texto en los módulos y píxeles de un QR. Utiliza `UUID` de Java y ZXing Core; no depende de vistas Android ni de la base.

| Método | Entrada | Salida |
|---|---|---|
| `generarCodigo()` | Nada. | `String` con prefijo `gymmanager:qr:` y UUID aleatorio. |
| `esCodigoValido(String)` | Texto a comprobar. | `boolean`: prefijo y representación canónica del UUID. No consulta si está registrado. |
| `crearMatriz(String)` | Texto. | `BitMatrix`; puede lanzar `WriterException`. |
| `crearPixeles(BitMatrix, int tamano)` | Matriz y lado de imagen. | `int[]` de `tamano * tamano` píxeles ARGB. |

Fragmento real:

```java
public static String generarCodigo() {
    return PREFIJO + UUID.randomUUID();
}
```

La firma indica que no necesita objeto ni parámetros y devuelve texto. La segunda línea une el prefijo constante con un UUID nuevo. El identificador se guarda al crear o migrar al usuario; este método no se llama cada vez que se abre Mi QR.

`crearMatriz` configura corrección de errores M y margen de cuatro módulos; pide a ZXing el tamaño mínimo. `crearPixeles` recorre la imagen y relaciona cada píxel con un módulo de la matriz mediante división entera. Usa siempre negro y blanco, también en modo oscuro. `MiQrFragment` convierte esos píxeles a `Bitmap.Config.ARGB_8888` y los asigna al `ImageView`.

**Ejemplo:** dos clientes tienen textos diferentes y por ello dibujos diferentes. Al reiniciar, cada uno vuelve a leer su texto de Room y conserva el QR. El formato conceptual es `gymmanager:qr:<UUID>`; aquí no se copia ningún código personal.

El QR no incluye nombre ni email, pero sí permite identificar al usuario mediante una consulta de la base. No es cifrado ni una prueba de identidad de quien lo muestra. No es una credencial usada para el login actual.

### Migración Room versión 1 a 2

Antes del Ticket 26, Usuario no tenía `codigoQr`. Cambiar la clase Java no basta para actualizar una base SQLite ya instalada. Por eso existe `GymManagerDatabase.MIGRACION_1_2`, registrada con `addMigrations(MIGRACION_1_2)`.

El cuerpo real de `migrate` es:

```java
baseDatos.execSQL("ALTER TABLE usuarios ADD COLUMN codigoQr TEXT");
asignarCodigosQrFaltantes(baseDatos);
baseDatos.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_usuarios_codigoQr` "
        + "ON `usuarios` (`codigoQr`)");
```

1. Añade una columna de texto que admite nulos; conserva las demás columnas y filas.
2. Recorre los usuarios sin código y asigna un identificador a cada uno.
3. Inicia la sentencia que crea el índice único con el nombre esperado por Room.
4. Completa la sentencia indicando tabla y columna. Las líneas 3 y 4 forman una sola operación SQL.

`asignarCodigosQrFaltantes` selecciona IDs con valor `NULL`, cierra el cursor y realiza actualizaciones parametrizadas que vuelven a exigir `codigoQr IS NULL`. Es **idempotente**: repetirla no cambia códigos que ya existen. No repara cadenas vacías o de formato incorrecto; solo nulos.

En una instalación nueva, Room crea directamente el esquema 2. En una base de versión 1 se ejecuta la migración. No se utiliza `fallbackToDestructiveMigration`; la aplicación no está configurada para borrar la base si falta una migración.

**Ejemplo:** un usuario existente conserva su ID, datos, hash, sal y reservas; gana un código. Una segunda apertura en versión 2 no vuelve a migrar. Los códigos conservados no se regeneran al actualizar la aplicación.

## 13. Hash de contraseñas, sal y autenticación

Fuente: [SeguridadContrasenas.java](app/src/main/java/com/example/gymmanager/seguridad/SeguridadContrasenas.java).

**Responsabilidad:** producir una sal aleatoria, derivar el hash y comprobar una contraseña. Utiliza Bouncy Castle para PBKDF2-HMAC-SHA256, `SecureRandom`, Base64 y `MessageDigest` de Java.

| Método | Entrada | Salida |
|---|---|---|
| `generarSal()` | Nada. | `String` Base64 con 16 bytes aleatorios. |
| `generarHash(String contrasena, String sal)` | Contraseña y sal Base64. | `String` Base64 con hash de 256 bits; rechaza datos necesarios ausentes o sal inadecuada. |
| `comprobarContrasena(String, String hashGuardado, String salGuardada)` | Lo escrito y los datos guardados. | `boolean`; devuelve falso para datos nulos, formato inválido o hash de longitud incorrecta. |

El código configura **600 000 iteraciones**, hash de **256 bits** y sal de **16 bytes**. Son los parámetros implementados, no una afirmación de que sean óptimos para cualquier dispositivo o requisito futuro.

Una sal es un valor aleatorio distinto por usuario. No es la contraseña ni necesita mantenerse secreta como ella. Hace que dos usuarios con la misma contraseña obtengan hashes diferentes. PBKDF2 repite una derivación costosa para dificultar probar muchas contraseñas rápidamente.

Base64 solo representa bytes como texto; no cifra. El hash tampoco es un cifrado reversible: el login vuelve a calcular un hash con la sal guardada y compara ambos resultados.

Fragmento real de la comprobación:

```java
byte[] hashCalculado = Base64.decode(generarHash(contrasena, salGuardada));
return MessageDigest.isEqual(hashEsperado, hashCalculado);
```

La primera línea deriva un hash con lo escrito y la sal del usuario, y recupera sus bytes. La segunda compara los bytes con el hash esperado mediante la utilidad de Java, sin implementar una comparación manual.

`generarHash` convierte la contraseña a UTF-8 y borra ese array temporal en un bloque `finally` con `Arrays.fill`. Esto no garantiza borrar todas las copias de la contraseña: los `String` de Java son inmutables. Bouncy Castle permite mantener la implementación elegida en Android 7 sin depender de la disponibilidad del algoritmo en cada proveedor del sistema.

**Ejemplo:** dos cuentas que eligieran la misma contraseña pueden tener hashes diferentes por sus sales distintas. Para autenticar una cuenta siempre hay que recuperar su sal; generar otra al comprobar daría un resultado diferente.

Las cuentas de demostración reciben hash y sal al insertarse. Sus contraseñas iniciales están definidas en el código de inicialización: son cuentas de prototipo, no un sistema de aprovisionamiento para producción. Esta guía no reproduce sus valores. La base no está cifrada por Room; hash de contraseña y cifrado de todos los datos son conceptos distintos.

## 14. Tests unitarios e instrumentados

Un test prepara datos, ejecuta una operación y comprueba el resultado con aserciones. `assertEquals` compara con el valor esperado; `assertTrue` y `assertFalse` comprueban condiciones. `@Before` prepara cada prueba y `@After` libera recursos. Un test superado demuestra los casos que comprueba, no que toda la aplicación carezca de errores.

### Unitarios: `app/src/test/java/com/example/gymmanager/`

Se ejecutan en el ordenador con JUnit y no abren la base real. Estas son todas las clases presentes:

| Clase | Tests | Responsabilidad y ejemplo |
|---|---:|---|
| `ExampleUnitTest` | 1 | Prueba de plantilla `addition_isCorrect`: suma básica; no prueba una función del gimnasio. |
| `logica/CalendarioSemanalTest` | 11 | Comprueba lunes a domingo, cambios de mes y año, textos y filtrado ordenado. Ejemplo: un día devuelve únicamente sus clases y primero la de la mañana. |
| `logica/CodigoQrTest` | 9 | Formato, ausencia de datos personales en el contenido, 1000 códigos distintos, rechazos, decodificación, margen y colores y QR distintos. Incluye lectura de 300 códigos aleatorios con `PURE_BARCODE` y detector general con tres códigos fijos de prueba. |
| `logica/ValidacionesClaseTest` | 24 | Nombre, fechas y horas, capacidad y límites temporales. Ejemplo: rechaza nombres nulos, vacíos o de espacios y acepta nombres con contenido. |
| `seguridad/SeguridadContrasenasTest` | 3 | Compara PBKDF2 con Java, verifica aceptación/rechazo y sales diferentes. |
| **Total** | **48** | Sin fallos, errores ni omisiones en el cierre del Ticket 32, el 20/10/2026. |

Sus métodos `@Test` no reciben parámetros y devuelven `void`; una aserción fallida hace fallar el caso. Los ayudantes de calendario preparan fechas y clases de prueba. `CodigoQrTest.leerQr(int[], int)` recibe píxeles y tamaño y devuelve el texto decodificado; utiliza ZXing como lector de prueba, no como lector de la aplicación.

Durante el desarrollo se detectó un fallo intermitente al usar el detector general de ZXing con algunos QR aleatorios generados. El ajuste del Ticket 27 utiliza `PURE_BARCODE` para imágenes limpias, manteniendo un caso separado con detector general y códigos fijos. La exploración y su cifra aproximada constan como antecedente en el diario; no constituyen una garantía de lectura con cámara. `CodigoQr` de producción no cambió.

### Instrumentados: `app/src/androidTest/java/com/example/gymmanager/`

Necesitan un dispositivo o emulador y se ejecutan con `AndroidJUnit4`. Permiten probar Room y SQLite de Android, algo que estos tests unitarios locales no hacen.

| Clase | Tests | Dependencias, preparación y ejemplo |
|---|---:|---|
| `ExampleInstrumentedTest` | 1 | `useAppContext` comprueba el paquete de la aplicación; no automatiza una navegación. |
| `InicioFragmentTest` | 5 | Room en memoria y hora fija: resumen vacío, exclusión de historial y fechas u horas inválidas, orden entre fechas y años, reservas solo del cliente y actualización de la próxima clase tras cancelar. Comprueba también la conservación de datos descartados del resumen. |
| `logica/GestorClasesTest` | 13 | Room en memoria y `GestorClases`: alta, edición, aforo, borrado, datos inválidos sin formulario, usuarios inexistentes y rol incorrecto. Comprueba que un rechazo conserve los datos y las reservas y que siga permitiéndose crear o editar clases pasadas. |
| `logica/GestorReservasTest` | 24 | Room en memoria, gestor y referencia temporal fija: reserva correcta, duplicados, aforo, roles, clases comenzadas, cancelación propia o ajena, datos inválidos e historial. Añade usuarios o clases inexistentes y rechazo de cancelaciones por administradores, incluso si tienen una reserva propia. |
| `datos/MigracionCodigoQrTest` | 5 | SQLite temporal y Room: migración, conservación de datos, esquema e índice, rechazo de duplicados, persistencia y reparación idempotente. |
| **Total** | **48** | Superados durante el desarrollo del Ticket 32 el 20/10/2026. No repetidos en este cierre documental. |

En los tests de gestores, `crearBaseDatos()` construye una base en memoria en cada caso y `cerrarBaseDatos()` la cierra; ambos devuelven `void`. Los ayudantes reciben los datos de prueba y devuelven los IDs insertados. Las variantes temporales del gestor evitan que los tests de clases futuras fallen solo porque pasa el tiempo.

`InicioFragmentTest` también crea y cierra Room en memoria en cada caso. Llama a `InicioFragment.buscarProximaClase` con un instante fijo y comprueba qué clase devuelve; no pulsa los controles de la pantalla ni abre la base real. Las pruebas de navegación y aspecto se documentan por separado en el diario.

En `MigracionCodigoQrTest`, `crearBaseDatosVersion1()` reproduce el esquema anterior y datos de prueba; `abrirConMigracion()` devuelve una base Room configurada sobre `migracion_prueba.db`. `limpiar()` cierra y elimina exclusivamente esa base de prueba. Se comprueban datos y versión después de migrar. No se abre `gymmanager.db`.

Fragmento real de un test instrumentado de reservas:

```java
String mensaje = GestorReservas.reservar(baseDatos, idCliente, idClase, AHORA);

assertEquals("Reserva realizada correctamente", mensaje);
assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
```

La primera línea ejecuta la lógica con una hora fija. La segunda comprueba el mensaje esperado. La tercera consulta el estado real de la base de prueba: no basta con que el método diga que ha reservado.

### Qué sigue necesitando pruebas manuales

El conjunto actual no automatiza todas las pantallas, la cámara física, el aspecto horizontal, TalkBack o todos los casos de recreación de pantallas. Quedan por automatizar los casos negativos de acceso en `InicioClienteActivity` y `PerfilFragment`; las pruebas de permisos de los gestores sí están automatizadas. El diario separa pruebas visuales realizadas de pendientes. Tener Espresso declarado como dependencia no significa que exista una suite de pruebas visuales de todos los flujos.

## 15. Cómo compilar y ejecutar el proyecto

### Desde Android Studio

1. Abrir la raíz que contiene `settings.gradle.kts`, no solo la carpeta `app`.
2. Tener instalado el SDK de Android API 37 y las herramientas solicitadas por Gradle. La primera sincronización puede necesitar Internet para descargar dependencias; la aplicación instalada trabaja localmente.
3. En la configuración de Gradle del IDE, seleccionar el JDK incluido en Android Studio compatible con el proyecto. La configuración del daemon solicita Java 25; en este cierre se ha usado el JBR 25.0.3 instalado.
4. Sincronizar Gradle. La ubicación local del SDK corresponde a cada equipo y puede configurarse en `local.properties`, que no se versiona.
5. Elegir el módulo `app` y un dispositivo Android API 24 o superior. Usar Run para ejecutar con una instalación compatible ya existente, conservando sus datos. No desinstalar, limpiar el almacenamiento ni usar Wipe Data sobre el emulador con datos que se quieran conservar.
6. Iniciar sesión con una cuenta de demostración configurada en el entorno. Esta guía no contiene credenciales.

No hay que arrancar un servidor ni configurar una base remota. Abrir por primera vez una base nueva crea datos de demostración; abrir una existente utiliza sus datos y la migración correspondiente.

### Desde PowerShell, en la raíz del proyecto

Comandos utilizados para la compilación y los unitarios del cierre:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:GRADLE_USER_HOME = Join-Path $env:USERPROFILE '.gradle'
.\gradlew.bat --no-daemon '-Dorg.gradle.java.home=C:\Program Files\Android\Android Studio\jbr' :app:assembleDebug :app:testDebugUnitTest --rerun
```

La primera línea selecciona el JDK de esa instalación de Android Studio; si está en otra ubicación debe adaptarse. La segunda selecciona la caché del usuario. La tercera usa el Wrapper, compila el APK debug y vuelve a ejecutar la tarea de tests locales aunque estuviera actualizada. `--no-daemon` evita mantener un daemon reutilizable después de esta ejecución.

`assembleDebug` puede indicar `UP-TO-DATE` si el código y los recursos ya estaban compilados. `--rerun` se aplica aquí a `testDebugUnitTest`, cuya ejecución debe aparecer en la salida. No hay que ejecutar `clean` ni borrar los informes para forzar esta tarea.

Resultados que se pueden consultar:

| Ruta | Contenido |
|---|---|
| `app/build/outputs/apk/debug/app-debug.apk` | APK de depuración. |
| `app/build/test-results/testDebugUnitTest/TEST-*.xml` | Resultados con número de tests, fallos y errores. |
| `app/build/reports/tests/testDebugUnitTest/index.html` | Informe navegable de tests unitarios. |

Para ejecutar manualmente el APK, con `adb` del SDK disponible en PATH, estos comandos consultan el dispositivo y actualizan una instalación compatible:

```powershell
adb devices -l
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`-r` solicita conservar los datos de la aplicación durante la actualización, siempre que firma y paquete sean compatibles. Si la instalación se rechaza, hay que analizar el motivo; no desinstalar como solución automática. Estos comandos se explican como instrucciones de uso y no se han ejecutado durante este cierre.

Los instrumentados requieren preparar también el APK de pruebas. En el desarrollo del Ticket 32, el 20/10/2026, se utilizaron `adb install -r --user 18` y `am instrument --user 18` con el usuario temporal `GymManagerTicket32` y su almacenamiento separado. Los 48 tests pasaron. No se han repetido ni se ha utilizado `connectedDebugAndroidTest` en este cierre, que solo modifica documentación.

### Comprobaciones de Git

`git status` muestra los cambios locales; `git diff` permite revisarlos antes de preparar un commit. `git diff --check` detecta errores de espacios en el diff. Se deben versionar fuentes y documentación revisadas, excluyendo bases de datos, copias, credenciales privadas y configuración local. Un push normal publica el commit; no hace falta reescribir commits anteriores.

## 16. Limitaciones actuales y mejoras pendientes

Estas observaciones describen el código revisado y los pendientes del diario; no son funcionalidades implementadas por esta guía.

| Área | Estado actual y posible mejora |
|---|---|
| Alcance local | No hay backend ni sincronización. Cada instalación mantiene su propia base. |
| Cuentas | Usuarios de demostración inicializados por código; no hay registro, edición de clientes, cambio o recuperación de contraseña. No es un sistema comercial de cuentas. |
| Sesión y roles | Login con ID transmitido entre pantallas; sin sesión persistente ni token. Inicio del cliente y Perfil comprueban existencia y rol cliente. Los gestores validan el rol antes de escribir y la cancelación exige propiedad. No se ha añadido una clase central de sesión ni un sistema de autenticación nuevo. |
| Administrador | Cabecera y cierre de sesión disponibles. Listado, consulta de inscritos y reservas de la ficha muestran Programada o Finalizada mediante `ValidacionesClase`, sin cambiar las reglas de gestión. |
| Significado de Finalizada | Se aplica desde el inicio, porque Clase no tiene duración ni hora de fin. Depende del reloj y zona horaria del dispositivo; no hay referencia temporal del servidor. |
| Actualización temporal | La etiqueta se calcula al cargar o mostrar datos; no hay temporizador. El gestor comprueba la operación cuando se solicita con el instante capturado a su entrada. |
| Historial | Las reservas pasadas se conservan, pero no son una fotografía inmutable: editar la clase puede cambiar los datos que se presentan. No hay historial de cancelaciones. |
| Edición de clases | Formulario y gestor reutilizan las reglas de nombre, fecha, hora y capacidad; el gestor comprueba además capacidad respecto a inscritos. No hay prohibición de crear o editar clases con fecha pasada ni de cambiar su fecha con reservas existentes. |
| QR | Generación y visualización disponibles, sin lector, regeneración ni revocación. Escaneo con cámara física pendiente. Un QR estático se puede copiar y no demuestra quién lo presenta. |
| Detector ZXing | El fallo intermitente de desarrollo se aisló en el test; `PURE_BARCODE` no comprueba todas las situaciones de una cámara. No se debe prometer lectura física universal. |
| Orientación | Las pantallas del administrador se revisaron en el Ticket 28. En el Ticket 32 se comprobaron Inicio, Clases, Mi QR, Perfil, Mis clases y detalle en vertical y horizontal, en claro y oscuro. En el cliente, el contenido se desplaza para alcanzar botones y mostrar el QR completo cuando hay poco espacio. No se han probado todos los dispositivos ni tamaños de letra. |
| Calendario | Conserva día y semana entre pestañas, al girar y al volver del detalle. Distingue hoy con borde y etiqueta y la selección con relleno. La marca de hoy se recalcula al volver a mostrar Clases; no hay temporizador. |
| Volumen de datos | Se cargan listas completas y se consultan recuentos o clases en bucles; las listas inflan todas sus filas. Adecuado al prototipo; para muchos datos habría que revisar consultas y presentación. |
| Interfaz y accesibilidad | Hay estilos, tema oscuro y descripciones básicas. Quedan textos sin extraer a recursos y pruebas más completas de teclado, accesibilidad y tamaños de pantalla. |
| Datos y copias | Room no cifra la base. El manifiesto permite backup y los XML de backup/extracción son plantillas sin exclusiones propias activas; no se debe afirmar que la base está excluida de las copias del sistema. |
| Pruebas | Las 96 pruebas entre unitarias e instrumentadas no cubren todos los flujos de interfaz ni todas las condiciones simultáneas posibles. Quedan por automatizar los casos negativos de acceso en Inicio del cliente y Perfil. |

El Ticket 28 mejora la presentación del administrador y añade su cierre de sesión. Mantiene la arquitectura, el esquema Room y las reglas de reservas y de gestión de clases.

El Ticket 29 conserva el estado del calendario al navegar y mejora la presentación de las cuatro pestañas del cliente. Reutiliza los Fragments existentes y mantiene Room, las reglas de reservas y el contenido y generación del QR. Los 31 instrumentados y las comprobaciones visuales se ejecutaron durante su desarrollo; el cierre solo actualiza documentación y repite compilación y unitarios.

El Ticket 31 refuerza la validación en el gestor y los permisos existentes, sin cambiar esquema, migraciones, QR, calendario, diseño ni reglas funcionales. Se han superado 48 unitarios en su cierre y 43 instrumentados durante su desarrollo el 20/10/2026. Las huellas de los tres archivos de la base real coincidieron antes y después de las pruebas del desarrollo; el cierre documental no realiza operaciones en el emulador.

El Ticket 32 renueva la presentación del cliente y organiza la barra en Inicio, Clases, Mi QR y Perfil. Inicio consulta la próxima reserva de Room y Mis clases sigue accesible desde Inicio y Perfil, con historial y cancelaciones. Conserva reglas, permisos, esquema, migraciones, estado del calendario y generación e identificador QR. El 20/10/2026 se superaron 48 unitarios y 48 instrumentados durante el desarrollo. En el cierre se repitieron compilación y unitarios, con 48 superados; solo se modificó documentación. Las huellas guardadas del desarrollo confirman la conservación de la base original; el cierre no realiza operaciones en el emulador. No se implementan notificaciones ni se comienza el Ticket 33.

## 17. Quince preguntas posibles del profesor y respuestas

1. **¿Qué problema resuelve GymManager?**
   Organiza clases y reservas de un gimnasio en un prototipo Android local. Distingue clientes y administradores y permite consultar los datos que necesita cada rol.

2. **¿Por qué Java y XML?**
   Son las tecnologías elegidas para el proyecto y permiten utilizar componentes Android conocidos. Java contiene el comportamiento y XML describe las vistas. Los scripts de Gradle no cambian el lenguaje de la aplicación.

3. **¿Qué diferencia hay entre Activity y Fragment?**
   La Activity es la pantalla contenedora. Un Fragment es una sección que puede colocarse dentro de ella. Las cuatro pestañas comparten `InicioClienteActivity` y su barra inferior.

4. **¿Cómo decides si un usuario entra como cliente o administrador?**
   Busco el email, verifico la contraseña con su sal y hash y después consulto `esAdministrador`. Si es válido, abro el inicio del rol y envío su ID. Las operaciones de gestión también comprueban permisos.

5. **¿Por qué hay una tabla Reserva?**
   Porque un usuario puede apuntarse a muchas clases y una clase tener muchos usuarios. Reserva une las dos entidades con claves foráneas y un ID propio.

6. **¿Cómo evitas una reserva duplicada?**
   El gestor consulta si la pareja usuario-clase ya existe. Además, el índice único de esa pareja impide guardar dos filas iguales en la base.

7. **¿Qué diferencia hay entre Room y SQLite?**
   SQLite guarda y consulta los datos. Room utiliza SQLite y genera el código de acceso a partir de entidades y DAO, verificando consultas durante la compilación.

8. **¿Para qué sirve la transacción al reservar?**
   Agrupa las comprobaciones y la inserción para evitar separar la lectura del aforo de su modificación. Si una excepción sale del bloque, se revierten sus cambios. Así no dependo solo de lo que mostraba el botón.

9. **¿Qué ocurre con una clase que ya empezó?**
   Se muestra Finalizada desde el instante de inicio, ya que no hay hora de fin en el modelo. No permite nuevas reservas ni cancelar las existentes. Sus reservas siguen guardadas y se pueden consultar.

10. **¿Cómo evitas cancelar la reserva de otra persona?**
    El gestor comprueba primero que el usuario exista y sea cliente. Busca el ID de la reserva únicamente entre sus reservas; si no está, no elimina nada. También comprueba la fecha de la clase. Todo ocurre dentro de la transacción antes de borrar.

11. **¿Por qué no guardas la contraseña directamente?**
    Guardo una derivación PBKDF2 y una sal aleatoria. Al autenticar, calculo con lo escrito y esa misma sal y comparo hashes. No necesito recuperar la contraseña original. Las cuentas de demostración siguen siendo una limitación del prototipo.

12. **¿Por qué el QR no cambia al abrir la pestaña?**
    El texto aleatorio se guarda en Usuario al crearlo o migrarlo. La pestaña solo lee y dibuja ese texto. No hay lector físico implementado y una copia del QR podría usarse para mostrar el mismo identificador.

13. **¿Cómo actualizas una base de datos existente sin perder datos?**
    Registro la migración 1 a 2. Añade la columna del QR, asigna códigos a quienes no tienen y crea el índice único. No borra las tablas ni se usa una migración destructiva como alternativa.

14. **¿Por qué utilizas hilos secundarios?**
    Para que las consultas de Room y el cálculo de contraseñas no bloqueen la interfaz. `ExecutorService` ejecuta el trabajo y `runOnUiThread` actualiza las vistas. Los gestores no crean sus propios hilos.

15. **¿Qué has probado y qué mejorarías después?**
    Hay 48 tests unitarios y 48 instrumentados; estos últimos se ejecutaron durante el desarrollo del Ticket 32 el 20/10/2026. Se prueban validaciones, permisos, reglas, fechas, próxima reserva, QR, contraseñas y migración con datos aislados. Administrador y cliente se han comprobado en claro, oscuro y ambas orientaciones durante los tickets de interfaz. El calendario conserva la selección al navegar y girar. Mejoraría las pruebas con cámara física, la accesibilidad, la gestión de sesión y la automatización de accesos rechazados en Inicio del cliente y Perfil. Los tests no sustituyen todas las pruebas manuales.

## 18. Guion de cinco minutos para presentar GymManager

Los intervalos suman cinco minutos. Ensayar el texto con las pausas para enseñar pantallas; ajustar la velocidad de la exposición, sin presentar los pendientes como terminados. Para una demostración usar datos de prueba preparados, sin publicar credenciales ni QR personales en capturas.

### 0:00–0:35 — Objetivo y alcance

«GymManager es mi proyecto de gestión de un gimnasio para Android. Lo he desarrollado con Java y XML, y almacena los datos localmente mediante Room y SQLite. He centrado el prototipo en usuarios, clases y reservas. Hay dos roles: el cliente consulta clases y gestiona sus reservas; el administrador mantiene las clases y consulta clientes e inscritos. No necesita un servidor ni conexión para trabajar con los datos ya instalados.»

### 0:35–1:25 — Login y recorrido del cliente

«En el login compruebo los campos, busco al usuario y verifico su contraseña y rol. El cliente tiene una Activity con cuatro pestañas: Inicio, Clases, Mi QR y Perfil. Inicio saluda al usuario y consulta su próxima reserva de Room; al regresar vuelve a cargarla. La barra pertenece a la Activity y permanece visible. En Clases se elige un día y se abre el detalle. Mis clases se abre desde Inicio o Perfil y conserva reservas, historial y cancelaciones. Perfil muestra los datos y permite cerrar sesión.»

Mostrar brevemente las pestañas y una clase futura de prueba.

### 1:25–2:15 — Modelo de datos

«La base tiene tres tablas. Usuario representa clientes y administradores. Clase guarda nombre, fecha, hora y capacidad. Reserva relaciona a un usuario con una clase mediante sus identificadores. Así resuelvo una relación muchos a muchos: un usuario puede reservar varias clases y una clase puede tener varios usuarios. Las claves foráneas exigen que ambos existan y un índice único impide repetir la misma pareja. Las plazas libres no se guardan por separado: las calculo restando las reservas a la capacidad.»

Señalar el diagrama de relaciones y localizar las entidades.

### 2:15–3:10 — Reglas y separación del código

«Las pantallas muestran datos y responden a pulsaciones. El formulario señala errores y el gestor vuelve a validar antes de escribir, usando las mismas funciones de ValidacionesClase. Al reservar compruebo usuario, rol, fecha, duplicados y aforo dentro de una transacción. Al cancelar exijo un cliente existente, una reserva propia y una clase futura. Desde su inicio se muestra Finalizada: no permite reservar ni cancelar y conserva las reservas como historial. Uso ese inicio porque el modelo no contiene hora de fin. Las operaciones se ejecutan en segundo plano para mantener fluida la interfaz.»

Mostrar una reserva histórica de prueba y el método del gestor.

### 3:10–4:00 — Administrador, seguridad y QR

«El administrador puede crear, editar y eliminar clases sin reservas, ver inscritos y buscar clientes. No permite reducir la capacidad por debajo de los inscritos. Ve los estados Programada y Finalizada y puede cerrar sesión, vaciando la pila de pantallas. Para autenticar guardo un hash PBKDF2 con una sal aleatoria por usuario y vuelvo a calcularlo al comprobar la contraseña. El QR utiliza un identificador aleatorio persistente, sin incluir nombre ni correo. Se genera una vez y la pestaña solo lo dibuja. Para añadirlo a bases existentes implementé una migración de versión 1 a 2 que conserva los datos anteriores.»

### 4:00–5:00 — Pruebas, decisiones y pendientes

«He separado pruebas unitarias, que se ejecutan en el ordenador, de pruebas instrumentadas, que utilizan Android. Hay 48 unitarias y 48 instrumentadas superadas; estas últimas se ejecutaron durante el desarrollo del Ticket 32. Cubren validaciones, permisos, calendario, próxima reserva, QR, contraseñas, reservas, clases y migración. Los tests de gestores y del resumen utilizan Room en memoria y los de migración una base temporal propia. Registro las pruebas y sus pendientes en el diario. Se comprobó el cliente en ambos temas y orientaciones; el calendario conserva la selección al navegar y girar. Quedan el escaneo físico, más pruebas de accesibilidad y automatizar los accesos rechazados en Inicio del cliente y Perfil. El QR es estático y se puede copiar. He priorizado código sencillo que pueda explicar y mantener.»
