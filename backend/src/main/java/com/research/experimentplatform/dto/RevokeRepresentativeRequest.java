package com.research.experimentplatform.dto;

import com.research.experimentplatform.validation.ValidationMessages;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Retirada de la autorizacion de un representante.
//
// revokeApprovals distingue los dos motivos habituales: si la persona simplemente ha dejado su
// cargo, las afiliaciones que aprobo siguen siendo legitimas (false); si era una suplantacion,
// hay que anularlas para que esos estudios pierdan el sello (true).
public record RevokeRepresentativeRequest(

        @NotBlank(message = ValidationMessages.VERIFICACION_NOTA_OBLIGATORIA)
        @Size(max = 2000, message = ValidationMessages.VERIFICACION_TEXTO_DEMASIADO_LARGO)
        String reason,

        boolean revokeApprovals) {
}
