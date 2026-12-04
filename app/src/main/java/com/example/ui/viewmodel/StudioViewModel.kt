package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BatchRecord
import com.example.data.model.DailyBatchDto
import com.example.data.repository.StudioRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface StudioUiState {
    data object Idle : StudioUiState
    data class Generating(val step: Int, val message: String) : StudioUiState
    data class Success(val batch: DailyBatchDto) : StudioUiState
    data class Error(val message: String) : StudioUiState
}

sealed interface BatchesUiState {
    data object Loading : BatchesUiState
    data class Success(val batches: List<BatchRecord>) : BatchesUiState
    data class Error(val message: String) : BatchesUiState
}

class StudioViewModel(
    private val repository: StudioRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow<StudioUiState>(StudioUiState.Idle)
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val savedBatchesState: StateFlow<BatchesUiState> = repository.observeBatches(currentUserId)
        .map<List<BatchRecord>, BatchesUiState> { BatchesUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing saved batches", rootError)
            emit(BatchesUiState.Error(rootError.message ?: "Falha ao carregar histórico na nuvem."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = BatchesUiState.Loading
        )

    fun generateProducts(niche: String, focusKeyword: String) {
        viewModelScope.launch {
            _uiState.value = StudioUiState.Generating(1, "Inicializando geração com IA...")
            try {
                val batch = repository.generateDailyProducts(
                    userId = currentUserId,
                    niche = niche,
                    focusKeyword = focusKeyword
                ) { step, msg ->
                    _uiState.value = StudioUiState.Generating(step, msg)
                }
                _uiState.value = StudioUiState.Success(batch)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Product generation failed", e)
                _uiState.value = StudioUiState.Error(
                    e.localizedMessage ?: "Falha na geração. Tente novamente."
                )
            }
        }
    }

    fun loadBatch(record: BatchRecord) {
        _uiState.value = StudioUiState.Success(
            DailyBatchDto(
                niche = record.niche,
                focusKeyword = record.focusKeyword,
                date = record.date,
                products = record.products
            )
        )
    }

    fun deleteBatch(batchId: String) {
        viewModelScope.launch {
            repository.deleteBatch(currentUserId, batchId)
        }
    }

    fun resetToIdle() {
        _uiState.value = StudioUiState.Idle
    }

    private companion object {
        const val TAG = "StudioViewModel"
    }
}
