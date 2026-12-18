package smartcampus

import java.time.LocalDateTime

object Main {

  def main(args: Array[String]): Unit = {
    // Comprobamos los tres casos de distancia de F5: conocida, ausente e invalida.
    val rowDistance = List("T1", "2026-10-01T08:00:00", "S01", "S02", "10", "1.5", "student", "bike", "2.0", "completed", "ok")
    val rowWithoutDistance = List("T2", "2026-10-01T09:00:00", "S01", "S03", "12", "", "student", "bike", "3.0", "completed", "ok")
    val rowInvalidDistance = List("T3", "2026-10-01T10:00:00", "S02", "S03", "15", "abc", "student", "bike", "3.0", "completed", "ok")
    assert(Parsers.trip(rowDistance).exists(_.distanceKm.contains(1.5)))
    assert(Parsers.trip(rowWithoutDistance).exists(_.distanceKm.isEmpty))
    assert(Parsers.trip(rowInvalidDistance).isEmpty)
    assert(Parsers.weather(List("2026-10-01", "15.0", "2.0", "10.0")).isDefined)

    // Conservamos las pruebas de movilidad, distancia y meteorologia de F5.
    val testTrips = List(
      Trip("T1", "2026-10-01T08:00:00", "S01", "S02", 10, Some(1.0), "student", "bike", 2.0, "completed", "ok"),
      Trip("T2", "2026-10-01T14:00:00", "S01", "S03", 20, None, "student", "bike", 3.0, "completed", "ok"),
      Trip("T3", "2026-10-02T18:00:00", "S02", "S01", 30, Some(3.0), "subscriber", "ebike", 4.0, "completed", "ok"),
      Trip("T4", "2026-10-02T19:00:00", "S03", "S01", 15, Some(10.0), "subscriber", "scooter", 1.5, "cancelled", "ok")
    )
    val testWeather = List(
      Weather("2026-10-01", 15.0, 2.0, 10.0),
      Weather("2026-10-02", 16.0, 0.0, 8.0),
      Weather("2026-10-03", 14.0, 5.0, 12.0),
      Weather("2026-10-04", 13.0, 0.0, 9.0)
    )
    // La distancia ausente no elimina el viaje, pero no se incluye en la media.
    assert(Queries.completed(testTrips).size == 3)
    assert(Queries.averageKnownDistance(testTrips).contains(2.0))
    assert(Queries.tripsByVehicle(testTrips) == Map("bike" -> 2, "ebike" -> 1))
    assert(Queries.averageTripsByRainClass(testTrips, testWeather) == Map("rainy" -> 1.0, "dry" -> 0.5))
    assert(Queries.vehiclesOnRainyDays(testTrips, testWeather) == Map("bike" -> 2))
    assert(GenericQueries.frequencyBy(List("sol", "mar", "casa", "perro"))(_.length) == Map(3 -> 2, 4 -> 1, 5 -> 1))

    // Cargamos los CSV de F5 y conservamos solo los objetos validos mediante flatMap.
    val trips = Csv.readRows("datos/trips.csv").flatMap(Parsers.trip)
    val stations = Csv.readRows("datos/stations.csv").flatMap(Parsers.station)
    val weather = Csv.readRows("datos/weather.csv").flatMap(Parsers.weather)
    val stationById = stations.map(s => s.id -> s).toMap

    // Mostramos los resultados anteriores para demostrar que F5 sigue funcionando.
    println("Numero de viajes completados: " + Queries.completed(trips).size)
    println("\nTop 3 estaciones de origen:")
    Queries.topOrigins(trips, 3).foreach {
      case (id, count) =>
        // Con get buscamos la estación por su id. Si falta, mostramos "desconocida".
        val name = stationById.get(id).map(_.name).getOrElse("desconocida")
        println(s"$id ($name): $count")
    }
    // Con Some(distance) mostramos la media. Con None avisamos de que no hay distancias conocidas.
    Queries.averageKnownDistance(trips) match {
      case Some(distance) => println("\nDistancia media conocida: " + distance + " km")
      case None => println("\nNo hay distancias conocidas.")
    }
    println("\nMedia de viajes por clase de lluvia:")
    Queries.averageTripsByRainClass(trips, weather).toList.sortBy(_._1).foreach {
      case (rainClass, average) => println(rainClass + ": " + average)
    }
    println("\nVehiculos en dias lluviosos:")
    Queries.vehiclesOnRainyDays(trips, weather).toList.sortBy(_._1).foreach {
      case (vehicle, count) => println(vehicle + ": " + count)
    }
    println("\nTop 3 dias con mas lluvia:")
    Queries.rainiestDaysWithTrips(trips, weather, 3).foreach {
      case (day, count) => println(day.date + ": " + day.rainMm + " mm -> " + count + " viajes")
    }

    // Comprobamos y ejecutamos el nuevo subsistema de F6.
    testSensors()
    runSensors()
    println("\nTodos los assert se han superado correctamente.")
  }

  // Buscamos el sensor y conservamos el Some solo si coincide la magnitud.
  private def validDeviceFor(e: Event, devices: Map[String, Device]): Option[Device] = {
    Engine.findDevice(e, devices).filter(d => Engine.isCoherentKind(e, d))
  }

  // Probamos el motor con datos pequenos sin depender de los CSV.
  private def testSensors(): Unit = {
    val time = LocalDateTime.parse("2026-10-01T10:00:00")
    val device = Device("D1", "noise", "LIB", 0, "dB")
    val otherDevice = Device("D2", "noise", "LAB", 0, "dB")
    val devices = List(device, otherDevice).map(d => d.id -> d).toMap
    val event = Event("E1", time, "D1", "noise", 65.0, "ok")
    val global = Policy("noise", "global", "max", 70.0, "warning")
    val contextual = Policy("noise", "LIB", "max", 55.0, "warning")
    val minimum = global.copy(operator = "min")

    // Usamos copy para variar un campo sin modificar el objeto original.
    assert(validDeviceFor(event.copy(deviceId = "desconocido"), devices).isEmpty)
    assert(validDeviceFor(event.copy(kind = "temp"), devices).isEmpty)
    assert(validDeviceFor(event, devices).contains(device))

    // Comprobamos max, min, igualdad con el limite y operador desconocido.
    assert(Engine.alertsForGlobal(event.copy(value = 71.0), device, List(global)).size == 1)
    assert(Engine.alertsForGlobal(event.copy(value = 70.0), device, List(global)).isEmpty)
    assert(Engine.violates(event, minimum))
    assert(!Engine.violates(event, global.copy(operator = "otro")))

    // Comprobamos la prioridad contextual y el fallback a global.
    val ctx = RuleContext(List(global), List(contextual), List.empty[Maintenance])
    assert(Engine.policiesFor(event, device, ctx) == List(contextual))
    assert(Engine.alertsFor(event, device, ctx).exists(_.threshold == 55.0))
    assert(Engine.policiesFor(event.copy(deviceId = otherDevice.id), otherDevice, ctx) == List(global))

    // Incluimos el inicio del mantenimiento y excluimos el final.
    val maintenance = Maintenance("M1", time, "D1", "calibration", 30)
    val ctxMaintenance = ctx.copy(maintenance = List(maintenance))
    assert(Engine.isUnderMaintenance(event, ctxMaintenance))
    assert(!Engine.isUnderMaintenance(event.copy(timestamp = maintenance.end), ctxMaintenance))
    assert(Engine.alertsFor(event, device, ctxMaintenance).isEmpty)
  }

  // Cargamos los datos de sensores y ejecutamos las dos iteraciones de F6.
  private def runSensors(): Unit = {
    val devices = Csv.readRows("datos/devices.csv").flatMap(Parsers.device)
    // De cada fila obtenemos un Option[Event]. Con flatMap reunimos los eventos en una List[Event].
    val events = Csv.readRows("datos/events.csv").flatMap(Parsers.event)
    val globalPolicies = Csv.readRows("datos/policies.csv").flatMap(Parsers.policy)
    // Usamos el id como clave del Map para buscar el sensor sin recorrer la lista en cada consulta.
    val deviceById: Map[String, Device] = devices.map(d => d.id -> d).toMap

    // Asociamos cada evento valido con su sensor; flatMap descarta los None.
    val validEvents: List[(Event, Device)] = events.flatMap { e =>
      // Con map transformamos Some(d) en Some((e, d)). Si recibimos None, seguimos teniendo None.
      validDeviceFor(e, deviceById).map(d => (e, d))
    }

    // Iteracion A: aplicamos las politicas globales a los pares (Event, Device).
    val globalAlerts = validEvents.flatMap {
      // Con case (e, d) separamos la tupla en el evento y el dispositivo que lo registró.
      case (e, d) => Engine.alertsForGlobal(e, d, globalPolicies)
    }
    println("\nFASE 6 - Alertas globales")
    println("Eventos parseados: " + events.size)
    println("Eventos validos: " + validEvents.size)
    println("Eventos descartados por validacion: " + (events.size - validEvents.size))
    println("Alertas globales: " + globalAlerts.size)
    globalAlerts.take(5).foreach(a => println(a))

    // Iteracion B: reunimos las politicas y mantenimientos en un contexto explicito.
    val contextualPolicies = Csv.readRows("datos/context_policies.csv").flatMap(Parsers.policy)
    val maintenance = Csv.readRows("datos/maintenance.csv").flatMap(Parsers.maintenance)
    val ctx = RuleContext(globalPolicies, contextualPolicies, maintenance)

    // Separamos los eventos en mantenimiento antes de evaluar las politicas.
    val maintainedEvents = validEvents.filter { case (e, _) => Engine.isUnderMaintenance(e, ctx) }
    // Con case (e, _) ignoramos el segundo elemento porque e ya contiene el id del sensor.
    val activeEvents = validEvents.filterNot { case (e, _) => Engine.isUnderMaintenance(e, ctx) }
    val alerts = activeEvents.flatMap { case (e, d) => Engine.alertsFor(e, d, ctx) }
    println("\nFASE 6 - Alertas con contexto")
    println("Eventos en mantenimiento: " + maintainedEvents.size)
    println("Eventos evaluados: " + activeEvents.size)
    println("Alertas finales: " + alerts.size)
    alerts.take(5).foreach(a => println(a))

    // Buscamos un evento con politica contextual, preferiblemente con alerta.
    val contextualEvents = activeEvents.filter {
      case (e, d) => contextualPolicies.exists(p => p.scope == d.building && p.kind == e.kind)
    }
    // Con find buscamos una lectura con alerta. Si no la hay, usamos la primera disponible, si existe.
    val contextualExample = contextualEvents.find {
      case (e, d) => Engine.alertsFor(e, d, ctx).nonEmpty
    }.orElse(contextualEvents.headOption)
    println("\nEjemplo de politica contextual:")
    // Con Some((e, d)) sacamos el evento y su sensor del Option. Si la lista estaba vacía, tenemos None.
    contextualExample match {
      case Some((e, d)) =>
        println(s"Evento ${e.id}, edificio ${d.building}, magnitud ${e.kind}, valor ${e.value}")
        println("Politicas aplicadas: " + Engine.policiesFor(e, d, ctx).mkString(", "))
        println("Alertas con politica global: " + Engine.alertsForGlobal(e, d, globalPolicies).size)
        println("Alertas con politica contextual: " + Engine.alertsFor(e, d, ctx).size)
      case None => println("No hay eventos activos con politica contextual en estos datos.")
    }

    // Buscamos un evento en mantenimiento que generaba alerta con las reglas globales.
    val globalAlertIds = globalAlerts.map(_.eventId).toSet
    val maintenanceExample = maintainedEvents.find {
      case (e, _) => globalAlertIds.contains(e.id)
    }.orElse(maintainedEvents.headOption)
    println("\nEjemplo de evento en mantenimiento:")
    maintenanceExample match {
      case Some((e, d)) =>
        println(s"Evento ${e.id}, sensor ${d.id}, instante ${e.timestamp}, valor ${e.value}")
        // Localizamos y mostramos el intervalo activo [start,end).
        maintenance.find { m =>
          m.deviceId == e.deviceId && !e.timestamp.isBefore(m.start) && e.timestamp.isBefore(m.end)
        }.foreach(m => println(s"Mantenimiento ${m.id}: ${m.start} hasta ${m.end} (fin excluido)"))
        println("Alertas globales de este evento: " + globalAlerts.count(_.eventId == e.id))
        println("Alertas finales de este evento: " + alerts.count(_.eventId == e.id))
      case None => println("No hay eventos validos en mantenimiento en estos datos.")
    }
  }
}
