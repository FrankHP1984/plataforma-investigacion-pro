package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import com.research.experimentplatform.model.MeasurementRole;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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

    private MeasurementRole measurementRole;

    @Size(max = 100, message = "La clave de medicion no puede superar 100 caracteres")
    private String measurementKey;

    private List<Long> prerequisitePhaseIds = new ArrayList<>();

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

    public MeasurementRole getMeasurementRole() { return measurementRole; }
    public void setMeasurementRole(MeasurementRole measurementRole) { this.measurementRole = measurementRole; }
    public String getMeasurementKey() { return measurementKey; }
    public void setMeasurementKey(String measurementKey) { this.measurementKey = measurementKey; }
    public List<Long> getPrerequisitePhaseIds() { return prerequisitePhaseIds; }
    public void setPrerequisitePhaseIds(List<Long> prerequisitePhaseIds) {
        this.prerequisitePhaseIds = prerequisitePhaseIds == null ? new ArrayList<>() : prerequisitePhaseIds;
    }
}
