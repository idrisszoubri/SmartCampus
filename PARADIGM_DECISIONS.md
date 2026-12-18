# Decisiones Multiparadigma - SmartCampus

## 1. Uso de Case Class y Parsers frente a colecciones de Strings posicionales
* **Problema que aparece:** En las primeras fases, los datos se representaban como `List[String]`. Las consultas dependían de índices numéricos (ej. `row(7)`) para acceder a las columnas. Esto acoplaba toda la lógica del programa al formato exacto del CSV, haciendo el código frágil ante cambios y difícil de leer.
* **Alternativas consideradas:** Mantener las listas de texto y utilizar constantes para identificar las posiciones de cada columna. Sin embargo, seguiríamos trabajando con cadenas de texto y tendríamos que realizar las conversiones necesarias en cada consulta.
* **Decisión adoptada:** Implementar un modelo de dominio usando `case class` (`Trip`, `Station`) y establecer una frontera de seguridad mediante funciones de parsing (`Parsers.trip`, `Parsers.station`) que devuelven `Option[T]`.
* **Por qué encaja con el paradigma:** Aprovecha la Programación Orientada a Objetos para agrupar datos relacionados bajo entidades con significado (dominio) y la Programación Funcional (tipos `Option` y bloques `for/yield`) para manejar la ausencia de datos o fallos de conversión de forma inmutable y segura.
* **Consecuencias:** 
  * *Facilita:* El código de las consultas es mucho más legible (`trip.vehicleType` en lugar de `row(7)`) y fuertemente tipado. El conocimiento del esquema del CSV queda aislado en una única capa (el parser).
  * *Coste:* Introduce la necesidad de procesar y transformar la colección inicial antes de operar con ella, obligando a gestionar los casos `None` mediante operaciones funcionales como `flatMap`.

## 2. Reutilización mediante algoritmos genéricos y funciones selectoras
* **Problema que aparece:** Las consultas de la Fase 3 que calculaban rankings (orígenes, destinos, vehículos) duplicaban el mismo algoritmo de agrupación, conteo y ordenación, cambiando únicamente el campo utilizado como clave.
* **Alternativas consideradas:** Mantener funciones separadas para cada caso, o bien pasar un índice numérico por parámetro a una función privada (como `topBy` en F3), lo cual mantenía la dependencia estructural de los datos.
* **Decisión adoptada:** Hemos creado el objeto `GenericQueries` con las funciones genéricas de orden superior `frequencyBy[A, K]` y `topNBy[A, K]`. Ambas reciben una colección y una función selectora `key: A => K` que nos permite indicar el criterio de agrupación.
* **Por qué encaja con el paradigma:** Es una aplicación directa de la Programación Funcional Genérica. Trata a las funciones como ciudadanos de primera clase (pasando la función selectora como argumento) y abstrae el tipo de dato, separando el "qué hacer" (algoritmo genérico) del "con qué hacerlo" (función selectora específica del dominio).
* **Consecuencias:** 
  * *Facilita:* Reutilización masiva del código. El algoritmo genérico se puede testear independientemente del dominio (ej. usando `String`) y el código de negocio queda muy declarativo.
  * *Coste:* Tenemos que comprender qué representan los tipos genéricos `A` y `K`, así como la función que utilizamos para obtener la clave de agrupación de cada elemento.

## 3. Separación de Event, RuleContext y Engine

* **Problema que aparece:** Una misma medición puede generar alertas diferentes dependiendo del edificio, de las políticas disponibles o de si el sensor está en mantenimiento.
* **Alternativas consideradas:** Guardar las políticas y los mantenimientos dentro de cada `Event` o introducir directamente los límites y los edificios en las condiciones del motor. La primera alternativa supondría repetir información y la segunda nos obligaría a modificar el código cada vez que cambiasen las políticas.
* **Decisión adoptada:** Hemos mantenido `Event` como la representación de una medición y hemos agrupado las políticas y los mantenimientos en `RuleContext`, que pasamos de forma explícita a las funciones de `Engine`. Primero comprobamos que el dispositivo existe y que su magnitud es coherente, después comprobamos el mantenimiento y finalmente seleccionamos la política correspondiente.
* **Por qué encaja con el paradigma:** Combinamos la programación orientada a objetos mediante las `case class` que representan los datos y la programación funcional mediante funciones que reciben estos datos y devuelven resultados sin modificar los objetos originales.
* **Consecuencias:**
  * *Facilita:* Podemos cambiar las políticas y los mantenimientos sin modificar el motor ni los eventos. Además, podemos evaluar una misma medición con distintos contextos y comprobar cómo cambia el resultado.
  * *Coste:* Tenemos que construir el contexto y pasarlo como parámetro a las funciones que lo necesitan.