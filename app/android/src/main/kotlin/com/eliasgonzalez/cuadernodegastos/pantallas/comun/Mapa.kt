// Abrir un lugar en Google Maps (la app de mapas o, si no hay, el navegador). Sale solo si la persona lo toca.
package com.eliasgonzalez.cuadernodegastos.pantallas.comun

import android.content.Context
import android.content.Intent
import android.net.Uri

/** La dirección de búsqueda de Google Maps para unas coordenadas ("lat,lon") o un nombre. */
fun enlaceDeMapa(que: String): String = "https://www.google.com/maps/search/?api=1&query=" + java.net.URLEncoder.encode(que, "UTF-8")

/** false si no hay con qué abrirlo. */
fun abrirEnMapa(contexto: Context, que: String): Boolean =
    runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(enlaceDeMapa(que))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
