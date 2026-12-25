package com.suscripciones.calendario.fuera

import java.time.LocalDate

/** PREGUNTAR: todavía se puede pedir. NO: el sistema ya no deja preguntar, solo cambiarlo en sus ajustes. */
enum class Permiso { SI, NO, PREGUNTAR }

/** Un aviso, su botón «Pagado» o un cobro del widget que se ha tocado. */
class Toque(val sub: String, val dia: LocalDate, val pagado: Int?)
