package com.example.lince_track.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.lince_track.R
import com.example.lince_track.data.TipoVehiculo

/** "Sedán", "Van", "Minibús" o "Bus" en el idioma de la app; un tipo nuevo se muestra como lo trae la API. */
@Composable
fun nombreTipoVehiculo(codigo: String): String = when (TipoVehiculo.desde(codigo)) {
    TipoVehiculo.SEDAN -> stringResource(R.string.vehiculo_sedan)
    TipoVehiculo.VAN -> stringResource(R.string.vehiculo_van)
    TipoVehiculo.MINIBUS -> stringResource(R.string.vehiculo_minibus)
    TipoVehiculo.BUS -> stringResource(R.string.vehiculo_bus)
    TipoVehiculo.OTRO -> codigo.trim()
}
