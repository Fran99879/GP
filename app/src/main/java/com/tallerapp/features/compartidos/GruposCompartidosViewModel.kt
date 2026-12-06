package com.tallerapp.features.compartidos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tallerapp.domain.model.ResumenGrupoCompartido
import com.tallerapp.domain.usecase.CrearGrupoCompartidoUseCase
import com.tallerapp.domain.usecase.ObservarGruposCompartidosUseCase
import com.tallerapp.domain.usecase.ResultadoCompartido
import com.tallerapp.domain.validation.GrupoErrores
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GruposCompartidosViewModel(
    observarGrupos: ObservarGruposCompartidosUseCase,
    private val crearGrupo: CrearGrupoCompartidoUseCase,
) : ViewModel() {

    /** null mientras carga, para no mostrar "todavía no hay grupos" por un instante. */
    val grupos: StateFlow<List<ResumenGrupoCompartido>?> =
        observarGrupos().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Crea el grupo y avisa el id creado, o los errores para mostrar en el diálogo. */
    fun crear(nombre: String, personas: List<String>, onErrores: (GrupoErrores) -> Unit, onCreado: (Long) -> Unit) {
        viewModelScope.launch {
            when (val r = crearGrupo(nombre, personas)) {
                is ResultadoCompartido.Exito -> onCreado(r.id)
                is ResultadoCompartido.Invalido -> onErrores(r.errores)
            }
        }
    }
}
