package com.yanlisdefteri.app.processing

private const val MAX_NETWORK_FAILURES = 2

/** Tek koşuluk devre kesici; bağlantı yokken her fotoğrafta zaman aşımı beklenmesin. */
internal class VisionCircuit(
    private val problems: LabelProblemStore,
) {
    private var networkFailures = 0
    private var rejected = false

    val isOpen: Boolean
        get() = rejected || networkFailures >= MAX_NETWORK_FAILURES

    fun record(outcome: VisionOutcome<*>) {
        problems.record(outcome)
        when (outcome) {
            VisionOutcome.Offline, VisionOutcome.Temporary, VisionOutcome.Refused -> networkFailures++
            VisionOutcome.Rejected -> rejected = true
            else -> networkFailures = 0
        }
    }
}
