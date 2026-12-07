package com.example.notifsolver

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SolvedEntry(
  val id: Long,
  val question: String,
  val answer: String,
  val isError: Boolean,
  val timestampMs: Long = System.currentTimeMillis(),
)

data class SolverStatusState(
  val isNotificationActive: Boolean = false,
  val isProcessing: Boolean = false,
  val history: List<SolvedEntry> = emptyList(),
)

object SolverHistoryStore {
  private val _state = MutableStateFlow(SolverStatusState())
  val state: StateFlow<SolverStatusState> = _state.asStateFlow()

  fun setNotificationActive(active: Boolean) {
    _state.update { it.copy(isNotificationActive = active) }
  }

  fun setProcessing(processing: Boolean) {
    _state.update { it.copy(isProcessing = processing) }
  }

  fun addEntry(question: String, answer: String, isError: Boolean) {
    val entry =
      SolvedEntry(
        id = System.nanoTime(),
        question = question.trim(),
        answer = answer.trim(),
        isError = isError,
      )
    _state.update { current ->
      current.copy(
        isProcessing = false,
        history = (listOf(entry) + current.history).take(15),
      )
    }
  }

  fun clearHistory() {
    _state.update { it.copy(history = emptyList()) }
  }
}
