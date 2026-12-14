// Los datos que casi nunca hace falta tocar: el día al que cuenta y la nota.
package com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.partes

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.eliasgonzalez.cuadernodegastos.R
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.AccionesDeCargarGasto
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.CORTO
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.CargarGastoEstado
import com.eliasgonzalez.cuadernodegastos.pantallas.cargargasto.LARGO
import com.eliasgonzalez.cuadernodegastos.pantallas.comun.CampoDeDia
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoDeTexto
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.CampoParaElegir
import com.eliasgonzalez.cuadernodegastos.ui.componentes.campos.ElegirFecha

@Composable
fun MasDatos(estado: CargarGastoEstado, acciones: AccionesDeCargarGasto) {
    CampoDeDia(estado.diaImputado, estado.hoy, estado.finDelViaje, stringResource(R.string.gasto_dia), stringResource(R.string.gasto_dia_pregunta), stringResource(R.string.gasto_dia_ayuda), acciones.alElegirDia)
    CampoDeTexto(stringResource(R.string.gasto_nota), estado.nota, acciones.alCambiarNota, ayuda = stringResource(R.string.gasto_nota_ayuda), unaLinea = false, lineasMinimas = 2, accion = ImeAction.Default, largoMaximo = LARGO)
}
