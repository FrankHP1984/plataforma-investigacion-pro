package com.research.experimentplatform.dto;

import com.research.experimentplatform.model.ExperimentStatus;
import com.research.experimentplatform.model.InvitationStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class InvitationDTO {

    private Long id;
    private Long experimentId;
    private String experimentTitle;
    private String consentText;
    private String invitedEmail;
    private Long groupId;
    private String groupName;
    private String token;
    private InvitationStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private Long consentVersionId;
    private String consentContentSha256;

    // Lo que la persona invitada necesita para decidir con informacion antes de registrarse.
    private String studySummary;
    private String researcherName;
    // Texto libre del perfil del investigador: es lo que declara, no algo que Epistelaris avale.
    private String researcherInstitution;
    // Lo que si esta avalado: entidades verificadas cuyo representante aprobo el estudio.
    private List<VerifiedOrganizationDTO> verifiedOrganizations = List.of();
    private ExperimentStatus experimentStatus;
    private LocalDateTime experimentStartDate;
    private LocalDateTime experimentEndDate;
    private String consentTitle;
    private String consentContent;
    private Integer consentVersionNumber;

    // Solo en la respuesta de creacion: si el correo con el enlace llego al servidor SMTP.
    private Boolean emailSent;
}
