package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MarketSearchRepository
import com.example.data.SearchCitation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "MarketAdvisorVM"

data class MarketHistoryItem(
    val id: Long,
    val question: String,
    val answer: String,
    val citations: List<SearchCitation>,
    val usedBudgetContext: Boolean
)

sealed interface MarketQueryState {
    data object Idle : MarketQueryState
    data object Loading : MarketQueryState
    data class Streaming(val question: String, val partialText: String) : MarketQueryState
    data class Error(val question: String, val message: String) : MarketQueryState
}

class MarketAdvisorViewModel(
    private val repository: MarketSearchRepository = MarketSearchRepository()
) : ViewModel() {

    private val _queryState = MutableStateFlow<MarketQueryState>(MarketQueryState.Idle)
    val queryState: StateFlow<MarketQueryState> = _queryState.asStateFlow()

    private val _history = MutableStateFlow<List<MarketHistoryItem>>(emptyList())
    val history: StateFlow<List<MarketHistoryItem>> = _history.asStateFlow()

    fun ask(question: String, budgetContext: String? = null) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        if (_queryState.value is MarketQueryState.Loading || _queryState.value is MarketQueryState.Streaming) {
            return
        }

        viewModelScope.launch {
            _queryState.value = MarketQueryState.Loading
            try {
                val result = repository.askWithSearchStream(
                    query = clean,
                    budgetContext = budgetContext,
                    onStreamingText = { partial ->
                        _queryState.value = MarketQueryState.Streaming(clean, partial)
                    }
                )
                val item = MarketHistoryItem(
                    id = System.currentTimeMillis(),
                    question = clean,
                    answer = result.text,
                    citations = result.citations,
                    usedBudgetContext = !budgetContext.isNullOrBlank()
                )
                _history.value = listOf(item) + _history.value
                _queryState.value = MarketQueryState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Search grounding timed out", e)
                _queryState.value = MarketQueryState.Error(
                    question = clean,
                    message = "زمان پاسخ‌گویی به پایان رسید. اتصال اینترنت را بررسی کرده و دوباره تلاش کنید."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Search grounding failed", e)
                _queryState.value = MarketQueryState.Error(
                    question = clean,
                    message = e.localizedMessage ?: "خطا در استعلام اطلاعات از جستجوی گوگل."
                )
            }
        }
    }

    fun dismissError() {
        _queryState.value = MarketQueryState.Idle
    }

    fun clearHistory() {
        _history.value = emptyList()
        _queryState.value = MarketQueryState.Idle
    }
}
