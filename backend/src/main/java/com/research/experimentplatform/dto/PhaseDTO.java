package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.MeasurementRole;

import java.time.LocalDateTime;
import java.util.List;

public class PhaseDTO {

    private Long id;
    private String name;
    private Integer phaseOrder;
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private Long experimentId;
    private long questionCount;
    private Long groupId;
    private String groupName;
    private MeasurementRole measurementRole;
    private String measurementKey;
    private List<Long> prerequisitePhaseIds;

    public PhaseDTO() {
    }

    public PhaseDTO(Long id, String name, Integer phaseOrder, LocalDateTime startDate,
                    LocalDateTime endDate, Long experimentId, long questionCount,
                    Long groupId, String groupName, MeasurementRole measurementRole,
                    String measurementKey, List<Long> prerequisitePhaseIds) {
        this.id = id;
        this.name = name;
        this.phaseOrder = phaseOrder;
        this.startDate = startDate;
        this.endDate = endDate;
        this.experimentId = experimentId;
        this.questionCount = questionCount;
        this.groupId = groupId;
        this.groupName = groupName;
        this.measurementRole = measurementRole;
        this.measurementKey = measurementKey;
        this.prerequisitePhaseIds = prerequisitePhaseIds;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public Long getExperimentId() {
        return experimentId;
    }

    public void setExperimentId(Long experimentId) {
        this.experimentId = experimentId;
    }

    public long getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(long questionCount) {
        this.questionCount = questionCount;
    }

    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public MeasurementRole getMeasurementRole() { return measurementRole; }
    public void setMeasurementRole(MeasurementRole measurementRole) { this.measurementRole = measurementRole; }
    public String getMeasurementKey() { return measurementKey; }
    public void setMeasurementKey(String measurementKey) { this.measurementKey = measurementKey; }
    public List<Long> getPrerequisitePhaseIds() { return prerequisitePhaseIds; }
    public void setPrerequisitePhaseIds(List<Long> prerequisitePhaseIds) { this.prerequisitePhaseIds = prerequisitePhaseIds; }
}
