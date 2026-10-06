# GymManager - Proyecto Fin de Grado DAM

## Contexto

Soy estudiante de DAM y este proyecto corresponde a mi Trabajo Fin de Grado.

Estoy aprendiendo desarrollo de aplicaciones y tengo aproximadamente un año
de experiencia programando.

La IA se utiliza como herramienta de apoyo. Yo debo entender, controlar y
poder defender todo el código del proyecto.

## Objetivo

Crear una aplicación Android sencilla para la gestión de un gimnasio.

La aplicación será exclusivamente Android, desarrollada en Java + XML.
No habrá aplicación web ni backend externo.
Los datos se almacenarán localmente en el dispositivo con Room / SQLite.

Será un prototipo funcional centrado en:

- Usuarios
- Clases
- Reservas

No buscamos crear una aplicación comercial compleja, sino una aplicación
funcional, bien estructurada y adecuada para un TFG de DAM.

## Tecnologías

- Android Studio
- Java
- XML
- Componentes nativos de Android
- Room / SQLite para almacenamiento local
- Git y GitHub

No utilizar Kotlin para el código de la aplicación.
No utilizar Jetpack Compose.

## Roles y funcionalidades del alcance definitivo

La aplicación tendrá dos roles: Cliente y Administrador.

Cliente:
- Iniciar sesión.
- Ver clases disponibles.
- Reservar una clase.
- Ver sus reservas.
- Cancelar sus reservas.

Administrador:
- Ver clases.
- Crear clases.
- Editar clases.
- Eliminar clases.
- Ver los usuarios apuntados a cada clase.
- Disponer de una sección de clientes donde pueda:
  - Buscar usuarios.
  - Consultar sus datos.
  - Ver sus reservas.

## Datos principales

Inicialmente existirán tres entidades principales:

- Usuario
- Clase
- Reserva

Reserva relacionará un usuario con una clase.
Usuario representará a los usuarios de ambos roles: Cliente y Administrador.
La sección de clientes utilizará las entidades Usuario y Reserva;
no requiere una entidad Cliente independiente.

## Nivel del código

MUY IMPORTANTE:

El código debe ser apropiado para un estudiante de DAM con aproximadamente
un año de experiencia.

Priorizar siempre:

1. Simplicidad.
2. Legibilidad.
3. Facilidad para explicar el código.
4. Mantenibilidad.
5. Cumplimiento de los requisitos.

Evitar:

- Sobreingeniería.
- Arquitecturas excesivamente complejas.
- Abstracciones innecesarias.
- Patrones avanzados sin necesidad.
- Librerías innecesarias.
- Código excesivamente sofisticado.

Si existen varias soluciones correctas, elegir la más sencilla y fácil
de defender.

Usar nombres claros y descriptivos para clases, métodos y variables.

Cada clase debe tener una responsabilidad fácil de entender.

## Forma de trabajar

NO desarrollar grandes partes de la aplicación de golpe.

Trabajar paso a paso.

Antes de realizar cambios importantes:

1. Analizar el estado actual.
2. Explicar qué se quiere hacer.
3. Indicar qué archivos se modificarán.
4. Implementar únicamente lo necesario.
5. Comprobar que funciona.
6. Explicar de forma sencilla lo realizado.

No cambiar decisiones importantes de arquitectura sin consultarme.

## Regla de defensa

Todo código incluido en el proyecto debe poder ser explicado por mí
durante la defensa del TFG.

Después de cada funcionalidad importante, explicar:

- Qué hemos hecho.
- Qué archivos intervienen.
- Cómo funciona.
- Qué debería saber explicar en la defensa.

Si una solución es difícil de explicar, simplificarla.

## Documentación del TFG

Durante el desarrollo debemos poder registrar:

- Fecha.
- Tarea realizada.
- Tiempo aproximado.
- Problemas encontrados.
- Soluciones aplicadas.
- Decisiones técnicas importantes.
- Pruebas realizadas.

No inventar información para la memoria del TFG.
