package com.towalong.app.mvi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One-way data flow:
 *
 *     Intent  ->  handle()  ->  Mutation  ->  reduce()  ->  State
 *                    \------->  Effect (once: navigation, messages)
 *
 * [handle] does the work (calls repositories) and never touches state directly. [reduce] is the only
 * thing that changes state and must be pure, so every state change can be unit tested without
 * coroutines or fakes.
 */
abstract class MviViewModel<I : Any, M : Any, S : Any, E : Any>(initialState: S) : ViewModel() {

    private val mutableState = MutableStateFlow(initialState)
    val state: StateFlow<S> = mutableState.asStateFlow()

    // A channel holds effects until a collector is there, and hands each one over exactly once.
    private val effectChannel = Channel<E>(Channel.UNLIMITED)
    val effects: Flow<E> = effectChannel.receiveAsFlow()

    private val jobs = mutableMapOf<String, Job>()

    fun onIntent(intent: I) = handle(intent)

    protected abstract fun handle(intent: I)

    abstract fun reduce(state: S, mutation: M): S

    protected fun mutate(mutation: M) = mutableState.update { reduce(it, mutation) }

    protected fun emit(effect: E) {
        effectChannel.trySend(effect)
    }

    protected fun launch(block: suspend CoroutineScope.() -> Unit): Job = viewModelScope.launch(block = block)

    /** Cancels whatever was running under [key] first: for loads and searches where only the latest matters. */
    protected fun launchLatest(key: String, block: suspend CoroutineScope.() -> Unit) {
        jobs.remove(key)?.cancel()
        jobs[key] = launch(block)
    }

    /** Ignores the call while [key] is still running: a double tap cannot submit twice. */
    protected fun launchOnce(key: String, block: suspend CoroutineScope.() -> Unit) {
        if (jobs[key]?.isActive == true) return
        jobs[key] = launch(block)
    }
}
