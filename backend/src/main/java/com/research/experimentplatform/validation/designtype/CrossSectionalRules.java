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
public class CrossSectionalRules implements DesignTypeRules {

    @Override
    public DesignType type() {
        return DesignType.CROSS_SECTIONAL;
    }

    @Override
    public void validateStructureForActivation(Experiment experiment, List<Phase> phases, List<Group> groups) {
        if (phases.size() != 1) {
            throw new BadRequestException(ValidationMessages.cantidadFasesTransversal(phases.size()));
        }
    }

    @Override
    public boolean isTimeGated() {
        return true;
    }
}
