package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import com.research.experimentplatform.model.MeasurementRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public class UpdatePhaseRequest {

    @NotBlank(message = ValidationMessages.NOMBRE_FASE_OBLIGATORIO)
    @Size(max = 100, message = ValidationMessages.NOMBRE_FASE_MAX_100)
    private String name;

    private Integer phaseOrder;

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private Long groupId;

    private boolean clearGroup;

    private MeasurementRole measurementRole;

    @Size(max = 100, message = "La clave de medicion no puede superar 100 caracteres")
    private String measurementKey;

    private boolean clearMeasurementRole;

    private boolean clearMeasurementKey;

    private List<Long> prerequisitePhaseIds;

    public UpdatePhaseRequest() {
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getPhaseOrder() { return phaseOrder; }
    public void setPhaseOrder(Integer phaseOrder) { this.phaseOrder = phaseOrder; }

    public LocalDateTime getStartDate() { return startDate; }
    public void setStartDate(LocalDateTime startDate) { this.startDate = startDate; }

    public LocalDateTime getEndDate() { return endDate; }
    public void setEndDate(LocalDateTime endDate) { this.endDate = endDate; }

    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }

    public boolean isClearGroup() { return clearGroup; }
    public void setClearGroup(boolean clearGroup) { this.clearGroup = clearGroup; }
    public MeasurementRole getMeasurementRole() { return measurementRole; }
    public void setMeasurementRole(MeasurementRole measurementRole) { this.measurementRole = measurementRole; }
    public String getMeasurementKey() { return measurementKey; }
    public void setMeasurementKey(String measurementKey) { this.measurementKey = measurementKey; }
    public boolean isClearMeasurementRole() { return clearMeasurementRole; }
    public void setClearMeasurementRole(boolean clearMeasurementRole) { this.clearMeasurementRole = clearMeasurementRole; }
    public boolean isClearMeasurementKey() { return clearMeasurementKey; }
    public void setClearMeasurementKey(boolean clearMeasurementKey) { this.clearMeasurementKey = clearMeasurementKey; }
    public List<Long> getPrerequisitePhaseIds() { return prerequisitePhaseIds; }
    public void setPrerequisitePhaseIds(List<Long> prerequisitePhaseIds) { this.prerequisitePhaseIds = prerequisitePhaseIds; }
}
