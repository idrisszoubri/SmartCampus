package smartcampus

import java.time.LocalDateTime

// Representamos una estacion con sus datos.
case class Station(
  id: String,
  name: String,
  lat: Double,
  lon: Double,
  zone: String
)

// Representamos un viaje con sus datos ya interpretados.
case class Trip(
  id: String,
  startTime: String,
  origin: String,
  destination: String,
  durationMin: Int,
  distanceKm: Option[Double],
  userType: String,
  vehicleType: String,
  costEur: Double,
  status: String,
  dataQuality: String
) {

  // Obtenemos la fecha del viaje para poder relacionarla con la meteorologia.
  def date: String = startTime.take(10)
}

// Representamos los datos meteorologicos de un dia.
case class Weather(
  date: String,
  meanTempC: Double,
  rainMm: Double,
  windKmh: Double
)
// Representamos un sensor y los datos que necesitamos para identificarlo.
case class Device(
  id: String,
  kind: String,
  building: String,
  floor: Int,
  unit: String
)

// Representamos una medicion sin incluir en ella las reglas que se le aplican.
case class Event(
  id: String,
  timestamp: LocalDateTime,
  deviceId: String,
  kind: String,
  value: Double,
  quality: String
)

// Guardamos el limite y el ambito en el que se aplica cada politica.
case class Policy(
  kind: String,
  scope: String,
  operator: String,
  threshold: Double,
  severity: String
)

// Representamos el resultado de una medicion que incumple una politica.
case class Alert(
  eventId: String,
  deviceId: String,
  building: String,
  kind: String,
  value: Double,
  threshold: Double,
  severity: String,
  timestamp: LocalDateTime
)

// Representamos un periodo en el que un sensor no debe generar alertas ordinarias.
case class Maintenance(
  id: String,
  start: LocalDateTime,
  deviceId: String,
  operation: String,
  durationMin: Int
) {

  // Calculamos el final a partir del inicio y la duracion, sin duplicar datos.
  def end: LocalDateTime = start.plusMinutes(durationMin.toLong)
}

// Reunimos la configuracion necesaria para evaluar los eventos.
case class RuleContext(
  globalPolicies: List[Policy],
  contextualPolicies: List[Policy],
  maintenance: List[Maintenance]
)
