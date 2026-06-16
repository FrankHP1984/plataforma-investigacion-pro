package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class CreatePhaseRequest {

    @NotBlank(message = ValidationMessages.NOMBRE_FASE_OBLIGATORIO)
    @Size(max = 100, message = ValidationMessages.NOMBRE_FASE_MAX_100)
    private String name;

    @NotNull(message = ValidationMessages.ORDEN_FASE_OBLIGATORIO)
    @Min(value = 1, message = ValidationMessages.ORDEN_FASE_MINIMO_1)
    private Integer phaseOrder;

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private Long groupId;

    public CreatePhaseRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getPhaseOrder() {
        return phaseOrder;
    }

    public void setPhaseOrder(Integer phaseOrder) {
        this.phaseOrder = phaseOrder;
    }

    public LocalDateTime getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDateTime startDate) {
        this.startDate = startDate;
    }

    public LocalDateTime getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDateTime endDate) {
        this.endDate = endDate;
    }

    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }
}
