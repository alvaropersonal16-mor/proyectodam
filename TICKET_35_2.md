# Ticket 35.2 — Gestión de bonos en la ficha del cliente

Fecha: 28/10/2026. Tiempo de trabajo: no registrado.

## Funcionamiento y decisiones

- La ficha administrativa conserva sus datos y funciones anteriores y añade una tarjeta con el estado de hoy y los datos del último bono. Son conceptos distintos: el último bono puede ser una renovación futura mientras otro sigue activo.
- Sin historial se ofrece **Asignar bono**; con historial se ofrece **Renovar bono**, también si ya caducó. Solo se ofrece la acción para clientes activos, igual que exige el gestor.
- Un diálogo XML permite elegir uno de los cuatro tipos, escribir o seleccionar la fecha y escribir el importe. Se aceptan coma o punto decimal, sin separadores de miles, con un máximo de dos decimales. Se admite cero. Se rechazan negativos, exponentes y cantidades fuera de `long`.
- `ValidacionesBono` utiliza `BigDecimal`, desplaza dos posiciones decimales y llama a `longValueExact()`. No usa `double`, redondeos ni multiplicaciones en coma flotante. Las fechas se leen estrictamente como `dd/MM/aaaa` y se convierten a `LocalDate`.
- Los avisos de los campos se limpian al editar con un `TextWatcher`. Así desaparece el aviso anterior al corregir el valor y no se interpone en la siguiente pulsación de Continuar.
- Antes de guardar se muestra una confirmación con cliente, tipo, inicio efectivo, fin exclusivo e importe. Cancelarla vuelve al formulario sin guardar. Cancelar el formulario tampoco escribe.
- La Activity utiliza `calcularInicioRenovacion` y `crearBono` para la previsualización. La asignación o renovación real se delega en `GestorBonos`; la política de renovación de 35.1 no se reproduce en la pantalla.
- El guardado deshabilita el botón y usa un indicador para ignorar una doble pulsación. Además, `guardarDesdeFicha` comprueba dentro de una transacción el identificador del último bono que se confirmó. Una petición repetida o una confirmación desactualizada se rechaza sin añadir otra renovación. Se reutilizan `asignar` y `renovar`.
- Las lecturas y escrituras de Room usan el ejecutor de datos existente de la ficha. Al terminar se vuelve a consultar la ficha. Los diálogos se cierran al salir o recrear la pantalla: no se reabre una confirmación ni se repite automáticamente el guardado.
- `ActividadProtegida` mantiene la ficha restringida al administrador. El gestor vuelve a validar sesión, rol y cliente al guardar, aunque los datos o permisos hayan cambiado mientras estaba abierto el formulario.

## Archivos

- `FichaClienteActivity.java`: presentación, formulario, confirmación y llamadas en segundo plano.
- `activity_ficha_cliente.xml`: tarjeta de bono, respetando los estilos actuales y el desplazamiento vertical.
- `dialogo_bono.xml` y `strings.xml`: campos, selector, ayudas y mensajes.
- `ValidacionesBono.java`: conversión exacta y fechas de presentación.
- `GestorBonos.java`: comprobación transaccional del último bono confirmado; sin cambiar las duraciones ni el historial de 35.1.
- `ValidacionesBonoTest.java`, `BonosFichaClienteTest.java` y ampliación de `GestorBonosTest.java`.

No cambia el esquema Room ni se requiere otra migración. Se conservan las modificaciones locales anteriores, incluidos los archivos del ticket 35.1. No se cambia Mi perfil, reservas, QR ni Word. Sin commit ni push.

## Pruebas

- JVM debug: 103 casos; release: 105 casos. Todos correctos. Incluyen cinco pruebas nuevas de importes exactos, límites, formatos inválidos y fechas estrictas.
- Compilación debug y de APK de pruebas correcta.
- Las pruebas de pantalla exigen el paquete `com.example.gymmanager.ticket352` antes de abrir Room. Sus usuarios tienen identificadores propios y su limpieza elimina únicamente los bonos y usuarios creados por la prueba.
- Evidencias locales y herramientas temporales en `build/ticket35-2/`, excluido de Git.
- Instrumentadas: 18 casos distintos superados entre las ejecuciones. La primera batería ejecutó 18 casos (gestor 7/7, regresión de contraseñas 5/5 y ficha 4/6). Se corrigieron dos selectores de ventanas en las pruebas: el desplegable requiere su raíz de popup y la confirmación debe distinguirse del formulario que queda debajo. La repetición de la ficha pasó 5/6 y detectó el aviso de error que permanecía al corregir el importe. Tras añadir la limpieza al editar, el caso completo de validación, cancelación, asignación y doble pulsación pasó 1/1, y la comprobación final de la ficha pasó **6/6**.
- La primera orden de instrumentación se adelantó al final de la instalación y no ejecutó casos. El AVD de pruebas reutilizado tardó en instalar; se cerró y se creó `GymManagerTicket352` (API 36, puerto 5584) dentro de `build`. Allí la instalación normal terminó correctamente. El emulador original no se abrió ni se instaló ningún APK en él.
- La revisión automática rechazó detener Play Store y desactivar la verificación de APK por considerar que suponía debilitar la seguridad sin autorización expresa. Esas acciones no se aplicaron. Se continuó en el AVD nuevo con la seguridad predeterminada.
- Pendiente verificar API 24, presentación en otras dimensiones, modo oscuro y accesibilidad de forma manual.

## Para la defensa

Explicar por qué no se usa `double` para dinero, qué diferencia hay entre último bono y estado actual, cómo se previsualiza sin duplicar reglas de negocio, por qué se pide confirmación, cómo se evita repetir una renovación y por qué Room se ejecuta fuera del hilo de interfaz. Ocultar un botón no sustituye comprobar permisos en el gestor.
