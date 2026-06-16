package com.research.experimentplatform.validation.designtype;

import com.research.experimentplatform.model.DesignType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class DesignTypeRulesRegistry {

    private final Map<DesignType, DesignTypeRules> rulesByType;

    public DesignTypeRulesRegistry(List<DesignTypeRules> rules) {
        this.rulesByType = rules.stream()
                .collect(Collectors.toMap(DesignTypeRules::type, Function.identity()));
    }

    public DesignTypeRules get(DesignType type) {
        DesignTypeRules rules = rulesByType.get(type);
        if (rules == null) {
            throw new IllegalStateException("No hay reglas registradas para el diseño " + type);
        }
        return rules;
    }
}
