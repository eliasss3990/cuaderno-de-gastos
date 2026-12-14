// Los colores de la app. Ninguna pantalla usa un color suelto.
package com.eliasgonzalez.cuadernodegastos.ui.tema

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class Colores(
    /** El fondo de todas las pantallas. */
    val fondo: Color = Color(0xFFF5F3EE),
    /** Tarjetas, campos y hojas. */
    val superficie: Color = Color(0xFFFFFFFF),
    /** El texto principal. */
    val tinta: Color = Color(0xFF14213D),
    /** El texto secundario. */
    val apagado: Color = Color(0xFF5C6478),
    /** La etiqueta de un campo: más oscura que el texto secundario, para que se lea antes que el dato. */
    val etiqueta: Color = Color(0xFF4B5563),
    /** Lo cargado en un campo: oscuro pero sin el peso de los títulos. */
    val dato: Color = Color(0xFF374151),
    /** El texto de ayuda de un campo vacío. */
    val ayuda: Color = Color(0xFF5C6478),
    /** La acción principal y su fondo suave. */
    val principal: Color = Color(0xFF0E4F5C),
    val principalSuave: Color = Color(0xFFDDEEEC),
    /** El botón de cargar. */
    val acento: Color = Color(0xFFC4401A),
    val acentoSuave: Color = Color(0xFFFCE6DA),
    /** Bien, aviso y error, cada uno con su fondo suave. */
    val bien: Color = Color(0xFF15703F),
    val bienSuave: Color = Color(0xFFDFF2E7),
    val aviso: Color = Color(0xFF9A5B00),
    val avisoSuave: Color = Color(0xFFFFEFC9),
    val error: Color = Color(0xFFC62F2F),
    val errorSuave: Color = Color(0xFFFCE4E1),
    /** El texto de los avisos informativos (sobre el fondo suave de la acción principal). */
    val tintaDelAviso: Color = Color(0xFF0B3A44),
    /** Bordes y separadores. */
    val linea: Color = Color(0xFFE8E4DA),
    /** El borde de lo que se toca o se escribe (campos, chips). */
    val bordeDeCampo: Color = Color(0xFF847D70),
    /** El fondo de las barras de progreso y de los selectores. */
    val pista: Color = Color(0xFFECE9E1),
    /** La escala del presupuesto: de verde a amarillo hasta el 79 %, rojo desde el 80 %, violeta al pasarse. */
    val escalaVerde: Color = Color(0xFF2A8A45),
    val escalaAmarilla: Color = Color(0xFF9C7A00),
    val escalaRoja: Color = Color(0xFFD32F2F),
    val escalaSuperada: Color = Color(0xFF6B2FA0),
    val superadoSuave: Color = Color(0xFFF0E5FA),
)
