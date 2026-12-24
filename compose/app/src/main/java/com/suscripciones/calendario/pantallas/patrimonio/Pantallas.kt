package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa

/** La pestaña. Va dentro de la columna que ya se desplaza, con 32 dp entre lo que emita. */
@Composable fun PestanaPatrimonio(m: Mesa): Unit = TODO()
/** Lo de dentro de cada hoja, salvo Inversion, que va en un Pliego del color de `colorDe`. */
@Composable fun ContenidoHoja(h: HojaPatrimonio, m: Mesa): Unit = TODO()
@Composable fun DetalleInversion(a: Activo, m: Mesa): Unit = TODO()
/** El color sin ajustar de una inversión; `Paleta.vivo` lo adapta al tema. */
fun colorDe(a: Activo): Color = TODO()
fun tituloDe(h: HojaPatrimonio, m: Mesa): String = TODO()
/** La sección de Ajustes. */
@Composable fun CopiaPatrimonio(m: Mesa): Unit = TODO()
