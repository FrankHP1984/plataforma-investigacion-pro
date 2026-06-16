package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.exception.BadRequestException;
import com.research.experimentplatform.model.DesignType;
import com.research.experimentplatform.model.Experiment;
import com.research.experimentplatform.model.Group;
import com.research.experimentplatform.model.Phase;
import com.research.experimentplatform.validation.ValidationMessages;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class LongitudinalRules implements DesignTypeRules {

    @Override
    public DesignType type() {
        return DesignType.LONGITUDINAL;
    }

    @Override
    public void validateStructureForActivation(Experiment experiment, List<Phase> phases, List<Group> groups) {
        if (phases.size() < 2) {
            throw new BadRequestException(ValidationMessages.cantidadFasesLongitudinal(phases.size()));
        }
        boolean allHaveDates = phases.stream().allMatch(p -> p.getStartDate() != null);
        if (!allHaveDates) {
            throw new BadRequestException(ValidationMessages.LONGITUDINAL_TODAS_LAS_FASES_CON_FECHA);
        }
    }

    @Override
    public boolean isTimeGated() {
        return true;
    }

    @Override
    public boolean usesSingleTimeline() {
        return true;
    }
}
