package smartcampus

object Engine {

  // Buscamos el sensor mediante su identificador. Si no existe obtenemos None.
  def findDevice(e: Event, devices: Map[String, Device]): Option[Device] = {
    devices.get(e.deviceId)
  }

  // Comprobamos que el sensor y la medicion representan la misma magnitud.
  def isCoherentKind(e: Event, d: Device): Boolean = {
    e.kind == d.kind
  }

  // Seleccionamos las politicas globales que corresponden a la magnitud del evento.
  def policiesForGlobal(e: Event, policies: List[Policy]): List[Policy] = {
    policies.filter(p => p.scope == "global" && p.kind == e.kind)
  }

  // Comprobamos si la medicion incumple el limite de la politica.
  def violates(e: Event, p: Policy): Boolean = {
    p.operator match {
      case "max" => e.value > p.threshold
      case "min" => e.value < p.threshold
      // Si el operador es desconocido no generamos una alerta.
      case _ => false
    }
  }

  // Reutilizamos la misma construccion de alertas en las dos iteraciones.
  private def buildAlerts(e: Event, d: Device, policies: List[Policy]): List[Alert] = {
    // Filtramos las politicas incumplidas y creamos una alerta por cada una.
    policies.filter(p => violates(e, p)).map { p =>
      Alert(e.id, e.deviceId, d.building, e.kind, e.value,
        p.threshold, p.severity, e.timestamp)
    }
  }

  // Iteracion A: evaluamos un evento ya validado utilizando politicas globales.
  def alertsForGlobal(e: Event, d: Device, policies: List[Policy]): List[Alert] = {
    buildAlerts(e, d, policiesForGlobal(e, policies))
  }

  // Iteracion B: comprobamos si el sensor esta en mantenimiento en ese instante.
  def isUnderMaintenance(e: Event, ctx: RuleContext): Boolean = {
    // Con exists basta con que encontremos un mantenimiento activo del mismo sensor.
    ctx.maintenance.exists { m =>
      m.deviceId == e.deviceId &&
      // Con [start, end) incluimos el inicio y dejamos fuera el instante exacto del final.
        !e.timestamp.isBefore(m.start) && e.timestamp.isBefore(m.end)
    }
  }

  // Buscamos primero las politicas especificas del edificio y la magnitud.
  def policiesFor(e: Event, d: Device, ctx: RuleContext): List[Policy] = {
    val contextual = ctx.contextualPolicies.filter { p =>
      p.scope == d.building && p.kind == e.kind
    }

    // Si hay politicas contextuales usamos solo esas, si no usamos las globales.
    if (contextual.nonEmpty) contextual
    else policiesForGlobal(e, ctx.globalPolicies)
  }

  // Evaluamos un evento validado utilizando el contexto que recibimos como parametro.
  def alertsFor(e: Event, d: Device, ctx: RuleContext): List[Alert] = {
    // Evitamos evaluar politicas durante el mantenimiento, incluso si llamamos directamente al motor.
    if (isUnderMaintenance(e, ctx)) List.empty[Alert]
    else buildAlerts(e, d, policiesFor(e, d, ctx))
  }
}
