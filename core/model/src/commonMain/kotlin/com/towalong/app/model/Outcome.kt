package com.towalong.app.model

/** Everything that can go wrong, as the UI needs to tell it apart. The data layer produces these. */
sealed interface AppError {
    data object Network : AppError
    data object SignedOut : AppError
    data object NotAllowed : AppError

    /** Someone else got there first, or the job moved on. */
    data object Conflict : AppError
    data class Invalid(val problem: Problem) : AppError
    data class Unexpected(val detail: String?) : AppError
}

/** A result that keeps failures in the type, so a screen cannot forget to handle one. */
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val error: AppError) : Outcome<Nothing>
}

inline fun <T, R> Outcome<T>.fold(onSuccess: (T) -> R, onFailure: (AppError) -> R): R = when (this) {
    is Outcome.Success -> onSuccess(value)
    is Outcome.Failure -> onFailure(error)
}

inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}
