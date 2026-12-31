package com.suscripciones.calendario

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.cobros.Accion
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Marca
import com.suscripciones.calendario.cobros.Situacion
import com.suscripciones.calendario.cobros.desmarcar
import com.suscripciones.calendario.cobros.marcar
import com.suscripciones.calendario.cobros.situar
import com.suscripciones.calendario.comun.PARADAS
import com.suscripciones.calendario.datos.*
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.fuera.Toque
import com.suscripciones.calendario.patrimonio.Apartado
import com.suscripciones.calendario.patrimonio.Boveda
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.caducado
import com.suscripciones.calendario.patrimonio.libroDelPatrimonio
import com.suscripciones.calendario.patrimonio.patrimonioDeEjemplo
import java.io.IOException
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Pestana(val nombre: String, val icono: String) { CALENDARIO("Mes", "calendario"), LISTA("Cuotas", "lista"), PATRIMONIO("Patrimonio", "patrimonio"), AJUSTES("Ajustes", "ajustes") }
/** Lo que hay abierto encima de la pestaña. */
sealed interface Abierta {
    data class Detalle(val id: String, val dia: LocalDate? = null) : Abierta
    data class DePatrimonio(val hoja: HojaPatrimonio) : Abierta
    /** Un apartado de Ajustes. Lo que se abre desde él va encima, y al cerrarlo se vuelve a él. */
    enum class DeAjustes(val titulo: String) : Abierta { TEMA("Tema"), AVISOS("Avisos"), BLOQUEO("Bloqueo"), DRIVE("Copia en Google Drive"), ARCHIVO("Copia en un archivo"), EXCEL("Exportar a Excel") }
    /** Las que el móvil y la web comparten: las pinta `LoAbierto`. */
    sealed interface Comun : Abierta { val titulo: String }
    /** El formulario: lo escrito está en `Modelo.formulario`. */
    data class Rellenar(override val titulo: String) : Comun
    /** `privada`: puede enseñar el patrimonio. */
    enum class Hoja(override val titulo: String, val privada: Boolean = false) : Comun {
        BUSCAR("Nueva suscripción"), VARIAS("Varias de golpe"), ESTADISTICAS("Estadísticas"), REPASO("Repaso"), TOPE("Tope al mes"), PAGOS("Tarjetas y cuentas"),
        VERSIONES("Versiones anteriores", true), CONTRASENA("Contraseña de la copia"), GUARDAR_COPIA("Guardar en un archivo", true), RESTAURAR("Restaurar copia", true), NOTAS("Novedades"),
    }
}

/** Lo que toca archivos puede fallar por muchos motivos, y ninguno debe cerrar la app. null: ha fallado. */
private fun <T : Any> siSePuede(f: () -> T): T? = try { f() } catch (e: IOException) { e.printStackTrace(); null } catch (e: RuntimeException) { e.printStackTrace(); null }

/** El archivo que se quiere restaurar. `dentro`: null hasta que se escriba su contraseña. */
class Elegido(val texto: String, val dentro: Contenido?)

enum class Excel { NADA, HACIENDO, GUARDADO, FALLO }

/** Cambiarlo al cambiar los datos inventados de las versiones de prueba. Todas las alphas de una versión comparten el mismo, para no perder lo probado. */
private const val MUESTRA = "4.0"

/** Los datos y por dónde se va. `aparato`: lo que pone cada sistema. `ambito`: el de la pantalla. */
class Modelo(private val aparato: Aparato, internal val ambito: CoroutineScope) {
    val prueba = aparato.prueba
    val ejemplo = aparato.ejemplo
    private val caja = aparato.caja
    private val almacen = Almacen(caja, aparato.cifrador("suscripciones"))

    var hoy: LocalDate by mutableStateOf(LocalDate.now()); private set
    var problema by mutableStateOf(""); private set
    var datos by mutableStateOf(empezar()); private set
    private var vista by mutableStateOf(Pestana.CALENDARIO)
    var pestana get() = vista; set(p) { if (!obligada) moverse { vista = p } }
    /** Lo abierto, de abajo arriba: el formulario se abre encima de la ficha y al cerrarlo se vuelve a ella. */
    var pila by mutableStateOf(emptyList<Abierta>()); private set
    val abierta get() = pila.lastOrNull()
    var formulario by mutableStateOf<Formulario?>(null)
    /** El último cambio de moneda que se sabe, y si el último intento de preguntarlo falló. */
    var cambios by mutableStateOf(almacen.cambios); private set
    var sinCambios by mutableStateOf(false); private set
    var permiso by mutableStateOf(Permiso.PREGUNTAR); private set
    /** Hay que pedir permiso para avisar. */
    var pedir by mutableStateOf(false)
    var cerrando by mutableStateOf(false); private set

    private fun empezar(): Datos {
        // los datos inventados de una prueba anterior se cambian por los de esta, que tienen qué enseñar en cada función
        if (prueba && (almacen.sinEstrenar || caja.leer("muestra") != MUESTRA)) return Datos(ejemplo(hoy)).also { almacen.guardar(it); caja.escribir("muestra", MUESTRA) }
        val l = almacen.leer()
        if (l.danados) problema = "Parte de los datos guardados estaba dañada y no se ha podido leer."
        return l.datos
    }
    fun mirarFecha() { LocalDate.now().let { if (it != hoy) { hoy = it; cambiar { d -> d }; ponerFuera() } } }
    fun alVolver(p: Permiso) { permiso = p; mirarFecha(); contarRepaso(); ponerFuera(); mirarVersion(); nube.sincronizar(); patrimonio?.let { if (enPatrimonio && !tapada) it.alMirar() }; if (datos.subs.any { it.tramo.divisa != null && it.situacion == Situacion.ACTIVA }) pedirCambios() }
    /** Los avisos y el widget, que viven fuera de la app, leen lo que hay guardado. */
    private fun ponerFuera() = aparato.enDisco { aparato.ponerFuera()?.let { problema = it } }
    fun permitir(p: Permiso) { permiso = p; ponerFuera() }

    /** El ejemplo, abierto encima de lo tuyo: otro modelo, con datos inventados que solo viven en memoria. */
    var ejemploAbierto by mutableStateOf<Modelo?>(null); private set
    private var vidaDelEjemplo: Job? = null
    /** En el modelo del ejemplo: cómo se sale. */
    private var alSalirDeAqui: (() -> Unit)? = null
    fun verEjemplo() {
        if (ejemplo || ejemploAbierto != null) return
        val vida = SupervisorJob(ambito.coroutineContext[Job]); vidaDelEjemplo = vida
        ejemploAbierto = Modelo(AparatoEjemplo(aparato, hoy, datos.ajustes.tema), CoroutineScope(ambito.coroutineContext + vida)).also {
            it.alSalirDeAqui = ::salirDelEjemplo
            // no hay a quién avisar: así no pide el permiso
            it.permitir(Permiso.SI)
        }
    }
    /** Vale en los dos modelos. */
    fun salirDelEjemplo() {
        alSalirDeAqui?.let { return it() }
        vidaDelEjemplo?.cancel(); vidaDelEjemplo = null; ejemploAbierto = null
    }

    /* El tour por la app. Se enseña sobre el ejemplo, así que aquí solo se lleva por dónde va. */
    /** La parada en la que está, o null si no se está enseñando. */
    var tour by mutableStateOf<Int?>(null); private set
    /** Sin nada guardado todavía: quien ya usa la app y la actualiza no la está estrenando. */
    private val sinEstrenar = !prueba && !ejemplo && caja.leer("tour") == null && almacen.sinEstrenar && caja.leer("wealth") == null
    private var antesDelTour = Pestana.CALENDARIO
    /** La primera vez que se abre, sale solo. */
    fun estrenar() { if (sinEstrenar && tour == null && caja.leer("tour") == null) empezarTour() }
    fun empezarTour() {
        if (ejemplo || tour != null) return
        antesDelTour = pestana; salirDelEjemplo(); verEjemplo(); tour = 0
    }
    fun irEnElTour(i: Int) {
        if (tour == null) return
        val parada = PARADAS[i]; tour = i
        if (parada.deVerdad) salirDelEjemplo() else verEjemplo()
        val visto = if (parada.deVerdad) this else ejemploAbierto ?: return
        // lo abierto en la parada anterior se quita de golpe, y se abre lo de esta
        visto.quitarLoAbierto(); visto.pestana = parada.pestana; parada.dentro?.let(visto::mirar); parada.abre(visto)
    }
    private fun mirar(a: Apartado) { ambito.launch { abierto()?.vista?.apartado = a } }
    private var vaciados = 0
    private fun quitarLoAbierto() = moverse { vaciados++; pila = emptyList(); cerrando = false }
    /** Una hoja del patrimonio, en cuanto se haya podido leer. Si mientras tanto se ha ido a otra parte, ya no. */
    fun ensenar(hoja: HojaPatrimonio) {
        val antes = vaciados
        ambito.launch { if (abierto() != null && antes == vaciados) abrir(Abierta.DePatrimonio(hoja)) }
    }
    /** Acabado o saltado: no vuelve a salir solo, y se queda donde se estaba. */
    fun acabarTour() {
        if (tour == null) return
        tour = null; caja.escribir("tour", "1"); salirDelEjemplo(); pestana = antesDelTour
    }
    fun noSeHaGuardado() { problema = "No se ha podido guardar el último cambio." }
    fun cambiar(f: (Datos) -> Datos) {
        // lo que está en otra moneda se pone al día con el último cambio que se sepa; antes de mirar Drive no, o chocaría con otro móvil
        val nuevos = f(datos).let { d -> cambios?.takeIf { nube.asentada }?.let { d.copy(subs = ponerAlDia(d.subs, it, hoy)) } ?: d }
        if (nuevos == datos) return
        val otras = nuevos.subs != datos.subs || nuevos.ajustes != datos.ajustes
        datos = nuevos
        aparato.enDisco { if (!almacen.guardar(nuevos)) noSeHaGuardado() }
        ponerFuera()
        if (otras) nube.alCambiar()
    }
    fun ajustar(f: (Ajustes) -> Ajustes) = cambiar { it.copy(ajustes = f(it.ajustes)) }
    fun cambiarSub(id: String, f: (Suscripcion) -> Suscripcion) = cambiar { d -> d.copy(subs = d.subs.map { if (it.id == id) f(it) else it }) }

    fun hacer(sub: Suscripcion, a: Accion) = when (a) {
        Accion.EDITAR -> corregir(sub)
        Accion.RENOVAR -> renovarla(sub)
        Accion.PAUSAR -> poner(sub, Situacion.PAUSADA)
        Accion.REACTIVAR -> poner(sub, Situacion.ACTIVA)
        Accion.BAJA -> poner(sub, Situacion.CANCELADA)
    }
    private fun poner(sub: Suscripcion, s: Situacion) = cambiarSub(sub.id) { situar(it, s, hoy) }
    /** Cómo acabó el cobro de ese día. */
    fun apuntar(sub: Suscripcion, dia: LocalDate, x: Marca) = cambiarSub(sub.id) {
        when (x) { Marca.PAGADO -> marcar(it, dia, Estado.PAGADO); Marca.FALLIDO -> marcar(it, dia, Estado.FALLIDO); Marca.DESHACER -> desmarcar(it, dia) }
    }
    fun eliminar(sub: Suscripcion) { cambiar { d -> d.copy(subs = d.subs.filter { it.id != sub.id }) }; cerrar() }

    /** La copia en Google Drive: una sola, con las suscripciones, el patrimonio y los ajustes. */
    val nube: Nube = Nube(object : Aqui {
        override val subs get() = datos.subs
        override val ajustes get() = datos.ajustes
        override suspend fun poner(subs: List<Suscripcion>) = guardar(datos.copy(subs = subs))
        override suspend fun ponerAjustes(a: Ajustes) {
            // quien los trae ya está dentro: el bloqueo empieza a pedir la huella la próxima vez
            if (a.bloqueo && !datos.ajustes.bloqueo) puerta = Puerta.Abierta
            guardar(datos.copy(ajustes = a))
        }
        private suspend fun guardar(nuevos: Datos) {
            datos = nuevos
            if (!withContext(aparato.disco) { almacen.guardar(nuevos) }) throw IOException("no se ha podido guardar")
            ponerFuera()
        }
        override suspend fun patrimonio() = abierto()?.patrimonio
        override val patrimonioAbierto get() = this@Modelo.patrimonio?.patrimonio
        override suspend fun ponerPatrimonio(p: Patrimonio) { (abierto() ?: throw IOException("el patrimonio no se puede abrir")).poner(p) }
        override suspend fun baseDelPatrimonio() = withContext(aparato.disco) { boveda.leerBase() }
        override fun recordarBase(p: Patrimonio?) { aparato.enDisco { boveda.guardarBase(p) } }
        override fun recordar(enlace: Enlace?) { aparato.enDisco { almacen.enlace = enlace }; if (enlace == null) aparato.olvidarCuenta() }
        override fun drive(correo: String) = aparato.drive(aparato.permisoDrive(correo))
        override fun driveCon(permiso: String) = aparato.drive { caducado -> if (caducado != null) throw FalloNube(Motivo.SIN_PERMISO) else permiso }
        override fun alAcabar() = cambiar { it }
        override val parada get() = obligada
    }, almacen.enlace, ambito, aparato.red) { aparato.reloj() }
    private var esperaGoogle: CompletableDeferred<String>? = null
    fun conectar(movil: Movil) = nube.conectar { CompletableDeferred<String>().also { esperaGoogle = it; movil.pedirGoogle() }.await() }
    fun alConectar(r: Result<String>) { esperaGoogle?.let { e -> r.fold(e::complete, e::completeExceptionally) } }
    var historial by mutableStateOf<Historial?>(null); private set
    fun verVersiones(movil: Movil) { historial = Historial(nube, ambito); abrirPrivada(Abierta.Hoja.VERSIONES, movil) }
    init { aparato.alVolverLaRed { if (nube.motivo == Motivo.SIN_RED) nube.sincronizar() } }

    /* La copia en un archivo, para guardarla o traerla a mano */
    /** El texto que está esperando a que se elija dónde guardarlo. */
    var copiaHecha: String? = null; private set
    /** Cómo fue la última vez: para contarlo en Ajustes. */
    var avisoCopia by mutableStateOf<String?>(null); private set
    fun olvidarAvisoCopia() { avisoCopia = null }
    val nombreCopia get() = "Caudal $hoy.caudal"
    /** Prepara el archivo. false si no hay con qué cifrarlo. */
    suspend fun prepararCopia(contrasena: String?): Boolean { avisoCopia = null; copiaHecha = nube.archivo(contrasena); return copiaHecha != null }
    /** `escribir` corre fuera de la pantalla. */
    fun guardarCopiaEn(escribir: (ByteArray) -> Unit, luego: () -> Unit = {}, aviso: String? = "Copia guardada.") {
        val texto = copiaHecha ?: run { avisoCopia = "No se ha guardado. Inténtalo de nuevo."; return }
        aparato.enDisco {
            val bien = siSePuede { escribir(texto.encodeToByteArray()) } != null
            aparato.enPantalla { avisoCopia = if (bien) aviso else "No se ha podido crear el archivo. Prueba en otra carpeta."; if (bien) luego() }
        }
    }
    var elegido by mutableStateOf<Elegido?>(null); private set
    /** `leer` corre fuera de la pantalla y devuelve el texto del archivo. */
    fun elegirCopia(leer: () -> String) {
        avisoCopia = null
        aparato.enDisco {
            val texto = siSePuede(leer)
            aparato.enPantalla {
                if (texto == null) { avisoCopia = "No se ha podido leer ese archivo."; return@enPantalla }
                ambito.launch {
                    try { elegido = Elegido(texto, nube.leerArchivo(texto, null)); abrirDesdeAjustes(Abierta.Hoja.RESTAURAR) }
                    catch (_: FalloNube) { avisoCopia = "Ese archivo no es una copia de Caudal, o es de una versión más nueva." }
                }
            }
        }
    }
    /** false si la contraseña no es. */
    suspend fun abrirElegido(contrasena: String): Boolean {
        val texto = elegido?.texto ?: return false; val dentro = nube.leerArchivo(texto, contrasena) ?: return false
        elegido = Elegido(texto, dentro)
        return true
    }
    suspend fun restaurarElegido(): Boolean {
        val c = elegido?.dentro ?: return false
        if (!nube.restaurar(c)) return false
        avisoCopia = "Copia restaurada."; elegido = null
        return true
    }

    val version: String = aparato.version
    val notas by lazy { leerNotas(aparato.notas()) }

    /* La versión nueva */
    /** Lo último que se supo. Se guarda, para que una obligatoria lo siga siendo sin conexión. */
    var publicada by mutableStateOf(leerPublicada(caja.leer("version-publicada"))); private set
    private var noAhora by mutableStateOf(caja.leer("version-no-ahora"))
    private var mirada = caja.leer("version-mirada"); private var mirandoVersion = false
    val actualizar get() = queHacer(version, publicada, noAhora)
    /** Esta versión ya no se puede usar: solo queda actualizar o sacar una copia. */
    val obligada get() = actualizar == Actualizar.OBLIGAR
    private fun mirarVersion() {
        // si es obligatoria se pregunta siempre: puede que ya no lo sea
        if (mirandoVersion || ejemplo || !(obligada || tocaPreguntarVersion(mirada, System.currentTimeMillis()))) return
        mirandoVersion = true
        ambito.launch {
            val texto = try { withContext(aparato.red) { aparato.versionPublicada() } } finally { mirandoVersion = false }
            val nueva = leerPublicada(texto) ?: return@launch
            if (ida) return@launch
            val cuando = "${System.currentTimeMillis()}"; mirada = cuando; publicada = nueva
            aparato.enDisco { caja.escribir("version-publicada", texto); caja.escribir("version-mirada", cuando) }
        }
    }
    fun dejarVersion() { val v = publicada?.ultima ?: return; noAhora = v; aparato.enDisco { caja.escribir("version-no-ahora", v) } }
    /** Antes se abre el patrimonio: si hay algo en él, la copia pide la huella. */
    fun guardarCopiaAntesDeActualizar() { olvidarAvisoCopia(); ambito.launch { abierto(); abrir(Abierta.Hoja.GUARDAR_COPIA) } }

    private var pidiendo = false; private var ida = false
    fun pedirCambios() {
        if (pidiendo || !anticuado(cambios, System.currentTimeMillis())) return
        pidiendo = true; sinCambios = false
        ambito.launch {
            val nuevos = withContext(aparato.red) { consultarCambios() }
            pidiendo = false
            if (nuevos == null) sinCambios = true
            else if (!ida) { cambios = nuevos; aparato.enDisco { almacen.cambios = nuevos }; cambiar { it } }
        }
    }

    fun nueva(i: Inicio) = rellenar(i.nombre.ifEmpty { "Nueva suscripción" }, formularioNuevo(i, hoy))
    fun corregir(sub: Suscripcion) = rellenar("Editar", formularioDe(sub, false, hoy))
    fun renovarla(sub: Suscripcion) = rellenar("Renovar", formularioDe(sub, true, hoy))
    private fun rellenar(titulo: String, f: Formulario) { formulario = f; Abierta.Rellenar(titulo).let { if (abierta is Abierta.Detalle) encima(it) else abrir(it) }; if (f.moneda != EURO) pedirCambios() }
    fun escribir(f: Formulario) { val otra = f.moneda != formulario?.moneda; formulario = f; if (otra && f.moneda != EURO) pedirCambios() }
    /** Si falta algo, el formulario lo señala; si no, guarda y cierra. */
    fun guardarFormulario() {
        val f = formulario ?: return
        // mientras la hoja baja, otro toque la guardaría dos veces
        if (cerrando) return
        val b = vistaDe(f, datos.subs, datos.ajustes.tope, cambios, hoy).borrador
        if (b == null) { formulario = f.copy(intentos = f.intentos + 1); return }
        if (f.sub == null) cambiar { it.copy(subs = it.subs + crear(UUID.randomUUID().toString(), b)) }
        else cambiarSub(f.sub.id) { if (f.renueva) renovar(it, b) else editar(it, b, hoy) }
        cerrar()
        if (!f.renueva && b.aviso != null && permiso == Permiso.PREGUNTAR) pedir = true
    }

    /* Varias de golpe */
    /** Las marcadas en el buscador; null mientras se elige de una en una. */
    var marcadas by mutableStateOf<List<Inicio>?>(null); private set
    var varias by mutableStateOf<List<Rapida>>(emptyList()); private set
    /** Cuántas veces se ha intentado guardarlas: los errores salen a partir de la primera. */
    var intentosVarias by mutableIntStateOf(0); private set
    fun elegirVarias(si: Boolean) { marcadas = if (si) emptyList() else null }
    fun marcar(i: Inicio) { val antes = marcadas.orEmpty(); marcadas = if (i in antes) antes - i else antes + i }
    fun seguirConLasMarcadas() {
        val elegidas = marcadas.orEmpty(); if (elegidas.isEmpty()) return
        varias = elegidas.map { Rapida(it, dia = hoy) }; intentosVarias = 0; abrir(Abierta.Hoja.VARIAS)
    }
    fun escribirRapida(i: Int, r: Rapida) { varias = varias.mapIndexed { j, x -> if (j == i) r else x } }
    fun quitarRapida(i: Int) { if (varias.size == 1) cerrar() else varias = varias.filterIndexed { j, _ -> j != i } }
    /** O todas o ninguna: si a una le falta algo, se señala. */
    fun guardarVarias() {
        if (cerrando) return
        val borradores = varias.map { borradorDe(it, hoy) ?: run { intentosVarias++; return } }
        cambiar { d -> d.copy(subs = d.subs + borradores.map { crear(UUID.randomUUID().toString(), it) }) }
        cerrar()
        if (permiso == Permiso.PREGUNTAR) pedir = true
    }

    /** Se ha tocado un aviso, su botón «Pagado» o un cobro del widget. */
    fun atender(t: Toque) {
        if (t is Toque.UnCobro && datos.subs.none { it.id == t.sub }) { t.pagado?.let(aparato::quitarAviso); return }
        acabarTour(); salirDelEjemplo(); mirarFecha()
        when (t) {
            is Toque.UnCobro -> {
                // un aviso no debe pedir la huella solo porque se dejó abierto Patrimonio
                if (privado && !datos.ajustes.bloqueo) salirDePatrimonio()
                // con la app bloqueada, se apunta y se abre al desbloquear; mientras, el aviso sigue ahí
                if (t.pagado != null) { if (tapada) porPagar += t else pagar(t) }
                abrirSinTapar(Abierta.Detalle(t.sub, t.dia))
            }
            Toque.Repaso -> { irLimpia(Pestana.LISTA); abrirSinTapar(Abierta.Hoja.REPASO) }
            Toque.Saldos -> {
                irLimpia(Pestana.PATRIMONIO)
                // si mientras se leía ya se ha ido a otra parte, no se le trae de vuelta
                ambito.launch { if (abierto()?.patrimonio?.cuentas?.isNotEmpty() == true && enPatrimonio) abrirSinTapar(Abierta.DePatrimonio(HojaPatrimonio.Saldos)) }
            }
        }
    }
    private fun irLimpia(p: Pestana) = moverse { if (!obligada) vista = p; pila = emptyList(); cerrando = false }
    /** Si hay que pedir la huella, se abre después. */
    private fun abrirSinTapar(que: Abierta) { if (tapada) espera = que else abrir(que) }
    private fun pagar(t: Toque.UnCobro) { t.pagado?.let(aparato::quitarAviso); cambiarSub(t.sub) { saldar(it, t.dia, hoy) } }

    /* El repaso de las suscripciones */
    /** Cuándo se volverá a preguntar, si se sabe. */
    val proximoRepaso: LocalDate? get() = tocaRepaso(datos.subs, datos.ajustes.repasoCada, datos.repasoDesde, datos.repasoAplazado)
    val tocaRepaso get() = proximoRepaso.let { it != null && it <= hoy }
    /** Los meses hasta el primero se cuentan desde que hay algo que preguntar. */
    private fun contarRepaso() { if (datos.repasoDesde == null && repasables(datos.subs).isNotEmpty()) cambiar { it.copy(repasoDesde = hoy) } }
    /** `baja`: ya se ha dado de baja en el servicio, y aquí se apunta. */
    fun repasar(id: String, usa: Boolean, baja: Boolean = false) = cambiarSub(id) { s -> s.copy(repaso = Repaso(hoy, usa)).let { if (baja) situar(it, Situacion.CANCELADA, hoy) else it } }
    fun acabarRepaso() = cambiar { it.copy(repasoDesde = hoy, repasoAplazado = null) }
    fun aplazarRepaso() = cambiar { it.copy(repasoAplazado = hoy) }
    fun ponerTope(tope: Long?) { if (cerrando) return; ajustar { it.copy(tope = tope) }; cerrar() }

    /** El patrimonio, una vez abierta la bóveda: se lee la primera vez que hace falta. */
    var patrimonio by mutableStateOf<ModeloPatrimonio?>(null); private set
    /** Hay un patrimonio guardado que este móvil no puede descifrar. */
    var patrimonioIlegible by mutableStateOf(false); private set
    private val boveda by lazy { Boveda(caja, aparato.cifrador("patrimonio")) }; private var abriendo = false
    fun abrirBoveda() {
        if (patrimonio != null || abriendo) return
        abriendo = true
        aparato.enDisco {
            if (prueba && (caja.leer("wealth") == null || caja.leer("muestra-patrimonio") != MUESTRA)) { boveda.guardar(patrimonioDeEjemplo(hoy)); caja.escribir("muestra-patrimonio", MUESTRA) }
            val l = boveda.leer(); val guardado = LoGuardado(l.patrimonio, boveda.leerMercado(), boveda.leerTapado())
            aparato.enPantalla {
                abriendo = false; if (ida) return@enPantalla
                patrimonioIlegible = l.ilegible
                // si ya hay una comprobación de la copia en marcha (la que ha abierto la bóveda), pedir otra la repetiría entera
                if (!l.ilegible) patrimonio = ModeloPatrimonio(casa, boveda, guardado, ambito, aparato).also { if (enPatrimonio && !tapada) it.alMirar() else if (!nube.ocupada) nube.sincronizar() }
            }
        }
    }
    /** El patrimonio, abriendo la bóveda si hace falta. null: hay uno guardado que no se puede abrir. */
    private suspend fun abierto(): ModeloPatrimonio? {
        abrirBoveda()
        while (abriendo) delay(10)
        return patrimonio
    }
    /** Deja aparte lo que no se puede descifrar y empieza de cero, para poder traer la copia de Drive. */
    fun empezarPatrimonio() { aparato.enDisco { boveda.apartar(); aparato.enPantalla { patrimonioIlegible = false; abrirBoveda() } } }
    private val casa = object : Casa {
        override val hoy get() = this@Modelo.hoy; override val cambios get() = this@Modelo.cambios; override val cuenta get() = nube.enlace?.correo; override val cerrando get() = this@Modelo.cerrando
        override val copiaPorRecuperar get() = nube.motivo == Motivo.CIFRADA
        override fun recuperarCopia() = this@Modelo.abrir(Abierta.Hoja.CONTRASENA)
        override fun alCambiar() { nube.alCambiar(); ponerFuera() }
        override fun alRestaurar() = ponerFuera()
        override val avisarSaldos get() = datos.ajustes.avisarSaldos; override val saldosAplazados get() = datos.saldosAplazados
        override fun aplazarSaldos() = cambiar { it.copy(saldosAplazados = hoy) }
        override fun alPonerSaldo() { if (datos.ajustes.avisarSaldos && permiso == Permiso.PREGUNTAR) pedir = true }
        override fun alMirar() = nube.asomarse()
        override fun pedirCambios() = this@Modelo.pedirCambios()
        override fun abrir(h: HojaPatrimonio) = Abierta.DePatrimonio(h).let { if ((abierta as? Abierta.DePatrimonio)?.hoja is HojaPatrimonio.Inversion) encima(it) else this@Modelo.abrir(it) }
        override fun cerrar() = this@Modelo.cerrar()
        override fun fallo(texto: String) { problema = texto }
    }
    val enPatrimonio get() = pestana == Pestana.PATRIMONIO
    /** Se ve algo del patrimonio: su pestaña, una de sus hojas o, si hay algo en él, una copia que lo lleva. */
    val privado get() = !ejemplo && (enPatrimonio || pila.any { it is Abierta.DePatrimonio || (it is Abierta.Hoja && it.privada && patrimonio?.patrimonio?.vacio == false) })
    fun salirDePatrimonio() = moverse { if (enPatrimonio) vista = Pestana.CALENDARIO; pila = emptyList(); cerrando = false; if (espera is Abierta.DePatrimonio) espera = null }
    /** Salir de Patrimonio cierra su puerta como salir de la app: si se vuelve enseguida no pregunta otra vez. */
    private inline fun moverse(cambiar: () -> Unit) {
        val antes = privado; cambiar()
        if (!datos.ajustes.bloqueo && privado != antes) puerta = if (antes) salir(puerta, ahora()) else entrar(puerta, ahora())
    }

    /** Con el bloqueo puesto, y siempre en Patrimonio, solo se ve la app con la puerta abierta. */
    private var puerta by mutableStateOf<Puerta>(Puerta.Cerrada)
    private val conLlave get() = datos.ajustes.bloqueo || privado
    val tapada get() = conLlave && puerta != Puerta.Abierta
    val cerrada get() = conLlave && puerta == Puerta.Cerrada
    /** El móvil no tiene PIN ni huella: Patrimonio se abre sin preguntar, y conviene decirlo. */
    var sinLlave by mutableStateOf(false); private set
    /** La última vez no se ha abierto. Android ya lo cuenta en su ventana; la web lo dice ella. */
    var negada by mutableStateOf(false); private set
    private var espera: Abierta? = null
    private var porPagar = emptyList<Toque.UnCobro>()
    private var preguntando = false; private var preguntado = -2000L
    private fun ahora() = aparato.reloj()
    private fun pasar(p: Puerta) { puerta = p; if (!tapada) { porPagar.also { porPagar = emptyList() }.forEach(::pagar); espera?.let { espera = null; abrir(it) } } }
    fun alSalir() { puerta = salir(puerta, ahora()) }
    fun alEntrar() { if (conLlave) pasar(entrar(puerta, ahora())) }
    /** Al volver se pregunta sola, salvo que la vuelta sea la de la propia pregunta al cancelarla. */
    fun preguntarSiHaceFalta(movil: Movil) { if (cerrada && !preguntando && ahora() - preguntado > 1000) desbloquear(movil) }
    fun desbloquear(movil: Movil) {
        preguntando = true; negada = false
        movil.pedirLlave(if (datos.ajustes.bloqueo) "Desbloquea Caudal" else "Abre tu patrimonio") { preguntando = false; preguntado = ahora(); sinLlave = it == Respuesta.SIN_LLAVE; negada = it == Respuesta.NO; if (abre(it)) pasar(Puerta.Abierta) }
    }
    /** Quien ponga otra contraseña podría abrir la copia: si ya hay una, o hay patrimonio que copiar, antes se confirma que es el dueño. */
    fun abrirContrasena(movil: Movil) {
        if (!nube.puesta && patrimonio?.patrimonio?.vacio == true) return abrirDesdeAjustes(Abierta.Hoja.CONTRASENA)
        movil.pedirLlave("Contraseña de la copia") { if (abre(it)) abrirDesdeAjustes(Abierta.Hoja.CONTRASENA) }
    }
    fun bloquear(si: Boolean) { puerta = if (si) Puerta.Abierta else salir(puerta, ahora()); ajustar { it.copy(bloqueo = si) } }
    /** Quien espera la huella o el PIN. Aquí, para que no se pierda si Android rehace la pantalla mientras tanto. */
    var alResponder: ((Respuesta) -> Unit)? = null

    var excel by mutableStateOf(Excel.NADA); private set
    fun olvidarExcel() { if (excel != Excel.HACIENDO) excel = Excel.NADA }
    /** El Excel: `hacer` recibe el archivo fuera de la pantalla y lo deja donde toque; `luego` se llama ya en ella. */
    fun exportar(alAcabar: Excel, hacer: (ByteArray) -> Unit, luego: () -> Unit = {}) {
        val subs = datos.subs; val dia = hoy; val dePatrimonio = excelDePatrimonio; val suyo = patrimonio?.patrimonio
        excel = Excel.HACIENDO
        aparato.enDisco {
            val bien = siSePuede { hacer(if (dePatrimonio) libroDelPatrimonio(suyo ?: throw IOException("el patrimonio no está abierto")) else libroDe(subs, dia)) } != null
            aparato.enPantalla { excel = if (bien) alAcabar else Excel.FALLO; if (bien) luego() }
        }
    }
    /** Qué va en el archivo. Se apunta también en el aparato, por si Android cierra la app mientras se elige la carpeta. */
    var excelDePatrimonio by mutableStateOf(caja.leer("excel-patrimonio") != null); private set
    fun elegirExcel(dePatrimonio: Boolean) { olvidarExcel(); excelDePatrimonio = dePatrimonio; caja.escribir("excel-patrimonio", if (dePatrimonio) "1" else null) }
    val nombreExcel get() = "${if (excelDePatrimonio) "Patrimonio" else "Suscripciones"} $hoy.xlsx"

    /** Abre esto y nada más. */
    fun abrir(que: Abierta) = if (obligada && que != Abierta.Hoja.GUARDAR_COPIA) Unit else moverse { if (que == Abierta.Hoja.BUSCAR) marcadas = null; cerrando = false; pila = listOf(que) }
    fun encima(que: Abierta) = moverse { cerrando = false; pila = pila + que }
    /** Encima del apartado de Ajustes que esté abierto, para volver a él al cerrar. */
    fun abrirDesdeAjustes(que: Abierta) = if (abierta is Abierta.DeAjustes) encima(que) else abrir(que)
    /** Una que puede llevar el patrimonio: la llave se pide aquí mismo, porque el navegador solo la deja pedir al tocar algo. */
    fun abrirPrivada(que: Abierta, movil: Movil) { abrirDesdeAjustes(que); preguntarSiHaceFalta(movil) }
    /** Donde se arregla la copia de Drive, desde el aviso de otra pestaña. */
    fun verCopiaDeDrive() { pestana = Pestana.AJUSTES; abrir(Abierta.DeAjustes.DRIVE) }
    fun cerrar() { cerrando = true }
    fun cerrada() = moverse { pila = pila.dropLast(1); cerrando = false }

    /** La app se cierra del todo. */
    fun soltar() { ida = true; aparato.cerrar() }
}
