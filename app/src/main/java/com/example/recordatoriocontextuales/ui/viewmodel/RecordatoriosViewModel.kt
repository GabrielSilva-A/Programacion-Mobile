package com.example.recordatoriocontextuales.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.recordatoriocontextuales.data.InMemoryRecordatorioRepository
import com.example.recordatoriocontextuales.data.RecordatorioRepository
import com.example.recordatoriocontextuales.model.Recordatorio
import com.example.recordatoriocontextuales.model.EstadoRecordatorio
import com.example.recordatoriocontextuales.model.Categoria
import com.example.recordatoriocontextuales.model.Prioridad
import com.example.recordatoriocontextuales.ui.state.CreacionUiState
import com.example.recordatoriocontextuales.ui.state.DetalleUiState
import com.example.recordatoriocontextuales.ui.state.ListaUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RecordatoriosViewModel(
    private val repositorio: RecordatorioRepository = InMemoryRecordatorioRepository(),
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) : ViewModel(scope) {
    val erroresSincronizacion = repositorio.observarErroresSincronizacion()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    private val _lista = MutableStateFlow<ListaUiState>(ListaUiState.Cargando)
    val lista = _lista.asStateFlow()
    private val _creacion = MutableStateFlow(CreacionUiState())
    val creacion = _creacion.asStateFlow()
    private val _detalle = MutableStateFlow<DetalleUiState>(DetalleUiState.Inicial)
    val detalle = _detalle.asStateFlow()
    private val _operacion = MutableStateFlow<OperacionCrudUiState>(OperacionCrudUiState.Inicial)
    val operacion = _operacion.asStateFlow()
    private val _filtroEstado = MutableStateFlow<EstadoRecordatorio?>(null)
    val filtroEstado = _filtroEstado.asStateFlow()

    private var cargaLista: Job? = null
    private var cargaDetalle: Job? = null

    init { cargarLista() }

    fun cargarLista() {
        cargaLista?.cancel()
        _lista.value = ListaUiState.Cargando
        cargaLista = viewModelScope.launch {
            try {
                val flujo = _filtroEstado.value?.let { repositorio.observarPorEstado(it) } ?: repositorio.observarTodos()
                flujo.collect { datos ->
                    _lista.value = if (datos.isEmpty()) ListaUiState.Vacia else ListaUiState.Datos(datos)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _lista.value = ListaUiState.Error("No se pudieron cargar los recordatorios")
            }
        }
    }

    fun cargarDetalle(id: Int) {
        cargaDetalle?.cancel()
        _detalle.value = DetalleUiState.Cargando
        cargaDetalle = viewModelScope.launch {
            try {
                val dato = repositorio.obtenerPorId(id)
                _detalle.value = if (dato == null) DetalleUiState.NoEncontrado else DetalleUiState.Datos(dato)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _detalle.value = DetalleUiState.Error("No se pudo cargar el recordatorio")
            }
        }
    }

    private fun editar(cambio: (CreacionUiState) -> CreacionUiState) {
        val actual = _creacion.value
        if (!actual.guardando && actual.idGuardado == null) {
            _creacion.value = cambio(actual).copy(errorGuardado = null)
        }
    }

    fun cambiarTitulo(valor: String) = editar { it.copy(titulo = valor) }
    fun cambiarDescripcion(valor: String) = editar { it.copy(descripcion = valor) }
    fun cambiarCategoria(valor: Categoria) = editar { it.copy(categoria = valor) }
    fun cambiarPrioridad(valor: Prioridad) = editar { it.copy(prioridad = valor) }

    fun reiniciarCreacion() {
        if (!_creacion.value.guardando) _creacion.value = CreacionUiState()
    }

    fun guardar() {
        val actual = _creacion.value
        if (!actual.puedeGuardar) return
        val categoria = actual.categoria ?: return
        val prioridad = actual.prioridad ?: return
        _creacion.value = actual.copy(guardando = true, errorGuardado = null)
        viewModelScope.launch {
            try {
                val nuevo = repositorio.crear(actual.titulo.trim(), actual.descripcion, categoria, prioridad)
                _creacion.value = actual.copy(idGuardado = nuevo.id)
                cargarLista()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _creacion.value = actual.copy(errorGuardado = "No se pudo guardar el recordatorio")
            }
        }
    }

    fun filtrarPorEstado(estado: EstadoRecordatorio?) {
        _filtroEstado.value = estado
        cargarLista()
    }

    fun reiniciarOperacion() {
        if (_operacion.value != OperacionCrudUiState.Procesando) {
            _operacion.value = OperacionCrudUiState.Inicial
        }
    }

    fun actualizarRecordatorio(recordatorio: Recordatorio) =
        ejecutarOperacion(recordatorio.id, false) { repositorio.actualizar(recordatorio) }

    fun cambiarEstado(recordatorio: Recordatorio, estado: EstadoRecordatorio) =
        actualizarRecordatorio(recordatorio.copy(estado = estado))

    fun eliminarRecordatorio(id: Int) =
        ejecutarOperacion(id, true) { repositorio.eliminar(id) }

    private fun ejecutarOperacion(id: Int, eliminar: Boolean, accion: suspend () -> Boolean) {
        if (_operacion.value == OperacionCrudUiState.Procesando) return
        _operacion.value = OperacionCrudUiState.Procesando
        viewModelScope.launch {
            try {
                if (!accion()) {
                    _operacion.value = OperacionCrudUiState.Error("El recordatorio no existe")
                    return@launch
                }
                cargarLista()
                val actual = _detalle.value
                if (actual is DetalleUiState.Datos && actual.recordatorio.id == id) {
                    if (eliminar) _detalle.value = DetalleUiState.NoEncontrado
                    else cargarDetalle(id)
                }
                _operacion.value = OperacionCrudUiState.Exito(id, eliminar)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _operacion.value = OperacionCrudUiState.Error(e.message ?: "Datos inválidos")
            } catch (e: Exception) {
                _operacion.value = OperacionCrudUiState.Error("No se pudo completar la operación")
            }
        }
    }
}

sealed interface OperacionCrudUiState {
    data object Inicial : OperacionCrudUiState
    data object Procesando : OperacionCrudUiState
    data class Exito(val id: Int, val eliminado: Boolean) : OperacionCrudUiState
    data class Error(val mensaje: String) : OperacionCrudUiState
}
