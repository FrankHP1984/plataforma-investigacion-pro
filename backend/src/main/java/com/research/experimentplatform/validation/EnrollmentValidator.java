package com.research.experimentplatform.validation;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.EnrollmentStatus;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class EnrollmentValidator {

    private static final Map<EnrollmentStatus, Set<EnrollmentStatus>> VALID_TRANSITIONS = Map.of(
            EnrollmentStatus.PENDING, Set.of(EnrollmentStatus.ACTIVE, EnrollmentStatus.WITHDRAWN),
            EnrollmentStatus.ACTIVE, Set.of(EnrollmentStatus.COMPLETED, EnrollmentStatus.WITHDRAWN),
            EnrollmentStatus.COMPLETED, Set.of(),
            EnrollmentStatus.WITHDRAWN, Set.of()
    );

    private final StatusTransitionValidator statusTransitionValidator;

    public EnrollmentValidator(StatusTransitionValidator statusTransitionValidator) {
        this.statusTransitionValidator = statusTransitionValidator;
    }

    public void validateStatusTransition(EnrollmentStatus currentStatus, EnrollmentStatus newStatus) {
        if (!statusTransitionValidator.isAllowed(currentStatus, newStatus, VALID_TRANSITIONS)) {
            throw new BadRequestException(
                    ValidationMessages.transicionEnrollmentNoPermitida(currentStatus, newStatus));
        }
    }
}
