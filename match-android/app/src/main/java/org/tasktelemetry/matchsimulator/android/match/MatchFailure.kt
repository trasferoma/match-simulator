package org.tasktelemetry.matchsimulator.android.match

data class ErrorSummary(val type: String, val message: String) {

    fun text(): String {
        if (message.isEmpty()) {
            return type
        }
        return "$type: $message"
    }

    companion object {

        fun of(error: Throwable): ErrorSummary = ErrorSummary(error.javaClass.name, error.message.orEmpty())
    }
}

data class MatchFailure(val error: ErrorSummary, val rootCause: ErrorSummary?) {

    companion object {

        fun of(failure: Throwable): MatchFailure {
            val deepest = deepestCauseOf(failure)
            val error = ErrorSummary.of(failure)
            if (deepest === failure) {
                return MatchFailure(error, null)
            }
            val rootCause = ErrorSummary.of(deepest)
            return MatchFailure(error, rootCause)
        }

        private fun deepestCauseOf(failure: Throwable): Throwable = generateSequence(failure) { it.cause }.last()
    }
}
