package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.EnrollmentStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnrollmentValidatorTest {

    private final EnrollmentValidator enrollmentValidator = new EnrollmentValidator(new StatusTransitionValidator());

    @Test
    void pendingAActive_noLanza() {
        assertDoesNotThrow(() ->
                enrollmentValidator.validateStatusTransition(EnrollmentStatus.PENDING, EnrollmentStatus.ACTIVE));
    }

    @Test
    void pendingAWithdrawn_noLanza() {
        assertDoesNotThrow(() ->
                enrollmentValidator.validateStatusTransition(EnrollmentStatus.PENDING, EnrollmentStatus.WITHDRAWN));
    }

    @Test
    void activeACompleted_noLanza() {
        assertDoesNotThrow(() ->
                enrollmentValidator.validateStatusTransition(EnrollmentStatus.ACTIVE, EnrollmentStatus.COMPLETED));
    }

    @Test
    void pendingACompleted_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                enrollmentValidator.validateStatusTransition(EnrollmentStatus.PENDING, EnrollmentStatus.COMPLETED));
    }

    @Test
    void completedAActive_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                enrollmentValidator.validateStatusTransition(EnrollmentStatus.COMPLETED, EnrollmentStatus.ACTIVE));
    }

    @Test
    void withdrawnAActive_lanzaBadRequest() {
        assertThrows(BadRequestException.class, () ->
                enrollmentValidator.validateStatusTransition(EnrollmentStatus.WITHDRAWN, EnrollmentStatus.ACTIVE));
    }
}
