package dev.seenu.prism.core.result

/**
 * Sealed result type for all Prism operations that can fail.
 *
 * All cross-module operations in Prism return [PrismResult] rather than throwing
 * exceptions. This ensures callers explicitly handle both success and error cases.
 *
 * @param T The type of the success value.
 */
sealed class PrismResult<out T> {

    /**
     * Represents a successful operation with the resulting [data].
     *
     * @param T The type of the success value.
     * @property data The result of the successful operation.
     */
    data class Success<T>(val data: T) : PrismResult<T>()

    /**
     * Represents a failed operation with a [PrismException] describing the failure.
     *
     * @property exception The exception describing what went wrong.
     */
    data class Error(val exception: PrismException) : PrismResult<Nothing>()

    /**
     * Returns the success value or null if this is an [Error].
     */
    fun getOrNull(): T? = when (this) {
        is Success -> data
        is Error -> null
    }

    /**
     * Returns the success value or throws the contained [PrismException].
     *
     * @throws PrismException if this is an [Error] result.
     */
    fun getOrThrow(): T = when (this) {
        is Success -> data
        is Error -> throw exception
    }

    /**
     * Transforms the success value using the given [transform] function.
     *
     * @param R The type of the transformed value.
     * @param transform The transformation to apply to the success value.
     * @return A new [PrismResult] with the transformed value, or the original [Error].
     */
    inline fun <R> map(transform: (T) -> R): PrismResult<R> = when (this) {
        is Success -> Success(transform(data))
        is Error -> this
    }

    /**
     * Transforms the success value using a function that itself returns a [PrismResult].
     *
     * @param R The type of the transformed value.
     * @param transform The transformation to apply, returning a new [PrismResult].
     * @return The result of [transform] if this is [Success], or the original [Error].
     */
    inline fun <R> flatMap(transform: (T) -> PrismResult<R>): PrismResult<R> = when (this) {
        is Success -> transform(data)
        is Error -> this
    }
}
