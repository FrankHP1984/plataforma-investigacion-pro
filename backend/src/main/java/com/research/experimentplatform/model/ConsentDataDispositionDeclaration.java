package com.research.experimentplatform.model;

/**
 * The participant's declaration about already collected data. These values are
 * requests/instructions for review, not an automated retention or deletion policy.
 */
public enum ConsentDataDispositionDeclaration {
    RETAIN_AS_PER_PROTOCOL,
    STOP_FUTURE_USE,
    REQUEST_DELETION_REVIEW
}
