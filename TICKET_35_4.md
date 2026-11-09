# Ticket 35.4 — Reservas condicionadas al bono

Fecha: 29/10/2026. Tiempo de trabajo: no registrado.

## Revisión y comportamiento

El bloqueo estaba pendiente: `GestorReservas` no consultaba los bonos.

- Para crear una reserva, el mismo bono debe estar activo hoy y cubrir el día de la clase. Se conserva el inicio inclusivo y el fin exclusivo de los tickets anteriores.
- Un bono futuro no permite reservar antes de su inicio. Una renovación futura tampoco amplía la cobertura del bono activo hoy; al llegar su inicio puede utilizarse para nuevas reservas.
- Sin bono vigente se siguen consultando las clases y las reservas. Cancelar una reserva futura propia no exige bono, pero mantiene las comprobaciones de sesión, propietario y fecha.
- No se borran ni modifican reservas anteriores cuando caduca el bono.
- Se conservan las validaciones de usuario, sesión, rol, existencia de clase, fecha/hora, clase comenzada, duplicados y aforo, con su orden y mensajes anteriores.
- Se distinguen los mensajes de bono caducado, ausencia de bono activo hoy y fecha de clase fuera de cobertura. `DetalleClaseActivity` ya muestra el resultado del gestor mediante un aviso; no necesita cambios.

## Archivos y defensa

- `GestorBonos.java`: consulta el bono activo hoy usando `BonoDao.obtenerActivo`, reutiliza el estado existente para explicar el rechazo y comprueba la cobertura con `cubreFecha`.
- `GestorReservas.java`: llama a esa comprobación dentro de `runInTransaction`, después de las validaciones anteriores y antes de insertar. La llamada de producción obtiene el reloj dentro de la transacción; la sobrecarga de pruebas sigue aceptando una hora fija. Ambas fechas se interpretan en la zona local del dispositivo.
- `CoberturaBonoTest.java`: pruebas JVM de inicio inclusivo, fin exclusivo, cambio de año y ausencia de bono o fecha.
- `ReservasBonosTest.java`: pruebas directas del gestor con Room en memoria, bonos activos, inexistentes, caducados, primer bono futuro, renovaciones, huecos entre periodos, bono ajeno, consulta previa a la caducidad y cancelaciones sin vigencia.
- `GestorReservasTest.java` y `RecordatoriosClaseTest.java`: se añaden bonos válidos a los datos de prueba que necesitan crear reservas. Se conservan sus comprobaciones anteriores.

Para la defensa: la interfaz comunica el resultado, pero la regla se decide al guardar. La lectura del bono y la inserción comparten la transacción, de modo que una consulta anterior de la pantalla no autoriza por sí sola la reserva. El fin del bono no está incluido: si termina el 20/10, el último día válido es el 19/10. La cancelación no crea una reserva nueva y no necesita comprobar el bono.

No cambia el esquema Room ni se añade una migración o dependencia.

## Comprobaciones y entorno

- JVM debug: 109 pruebas correctas; release: 111 correctas. Sin fallos, errores ni omitidas.
- Compilación de la aplicación debug y APK instrumentado correcta.
- Instrumentadas: **89/89 correctas** en una sola ejecución (209,881 segundos), sin omitidas: 14 de `ReservasBonosTest`, 25 de `GestorReservasTest`, 12 de `GestorBonosTest`, 14 de `GestorClasesTest`, 4 de `SeguridadSesionTest` y 20 de `RecordatoriosClaseTest`.
- AVD nuevo `GymManagerTicket354`, API 36/Android 16, puerto 5588. Se comprueban el nombre del AVD y el identificador del APK antes de instalar.
- Paquetes exclusivos `com.example.gymmanager.ticket354` y `com.example.gymmanager.ticket354.test`. Solo se concede `POST_NOTIFICATIONS` a la copia aislada para probar los recordatorios.
- Se apaga el AVD temporal al terminar; se conservan sus archivos y las evidencias.
- Los gestores se prueban con Room en memoria. La configuración Gradle temporal, APK, registros e informes se guardan en `build/ticket35-4/`, excluido de Git. La configuración temporal también separa los directorios de compilación.
- Problemas del entorno: Gradle necesitó acceso a su caché local fuera del sandbox; el primer arranque del AVD quedó bloqueado y se reiniciaron exclusivamente sus procesos fuera del sandbox para utilizar la virtualización de Windows.
- Los cambios previos en los once archivos tracked ajenos se comparan con la captura anterior y se conservan. De los archivos previos sin seguimiento solo se amplía `GestorBonos.java` para este ticket.
- QR, Word y el emulador original no se modifican. Sin commit ni push.

Pendiente de comprobación adicional: API 24 y revisión manual de los avisos en pantalla. No se ha ejecutado toda la batería de pantallas de otros tickets.
