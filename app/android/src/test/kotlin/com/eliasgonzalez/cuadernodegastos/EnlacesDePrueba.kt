package com.eliasgonzalez.cuadernodegastos

/** El servidor y el esquema con los que se compiló la app (gradle.properties): las pruebas no los escriben a mano. */
internal object Enlaces {
    val SERVIDOR: String = BuildConfig.SERVIDOR.trimEnd('/')

    /** El mismo servidor con el otro esquema (http si es https y al revés): un enlace así no cuenta. */
    val SERVIDOR_CON_OTRO_ESQUEMA: String = if (SERVIDOR.startsWith("https://")) SERVIDOR.replaceFirst("https://", "http://") else SERVIDOR.replaceFirst("http://", "https://")
    val ESQUEMA: String = BuildConfig.ESQUEMA_DE_INVITACION
}
