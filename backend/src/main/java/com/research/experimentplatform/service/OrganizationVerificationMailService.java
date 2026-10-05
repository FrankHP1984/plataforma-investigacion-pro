package com.research.experimentplatform.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

// Correos del circuito de verificacion de entidades.
//
// A diferencia de los avisos de colaboracion, el codigo de confirmacion SI es el canal: sin el
// correo no hay forma de completar la solicitud. Por eso sendEmailCode devuelve si se envio, para
// que la interfaz pueda decirlo en vez de dejar al investigador esperando un codigo que no llega.
// Los avisos (a Epistelaris y al solicitante) siguen siendo un extra: si fallan, la solicitud
// sigue visible en la aplicacion.
@Service
public class OrganizationVerificationMailService {

    private static final Logger log = LoggerFactory.getLogger(OrganizationVerificationMailService.class);

    private final JavaMailSender mailSender;
    private final String appUrl;
    private final String fromEmail;
    private final String reviewTeamEmail;

    public OrganizationVerificationMailService(JavaMailSender mailSender,
                                               @Value("${app.public-url:https://epistelaris.com}") String appUrl,
                                               @Value("${app.mail.from:}") String fromEmail,
                                               @Value("${contact.to-email:info@epistelaris.com}") String reviewTeamEmail) {
        this.mailSender = mailSender;
        this.appUrl = appUrl;
        this.fromEmail = fromEmail;
        this.reviewTeamEmail = reviewTeamEmail;
    }

    public boolean sendEmailCode(String toEmail, String organizationName, String code, int minutesValid) {
        return send(toEmail,
                "Código para verificar tu correo institucional en Epistelaris",
                "Has solicitado ser representante verificado de \"" + organizationName + "\" en Epistelaris.\n\n"
                        + "Tu código de confirmación es: " + code + "\n\n"
                        + "Caduca en " + minutesValid + " minutos.\n\n"
                        + "Si no has solicitado nada, ignora este mensaje: sin el código la solicitud no avanza.\n");
    }

    public void notifyReviewTeam(String organizationName, String applicantEmail) {
        send(reviewTeamEmail,
                "Nueva solicitud de verificación de entidad: " + organizationName,
                applicantEmail + " ha completado una solicitud para representar a \"" + organizationName + "\".\n\n"
                        + "El correo institucional está confirmado y el documento firmado está adjunto en la "
                        + "plataforma. Revísala en:\n"
                        + appUrl + "/admin/verificaciones\n");
    }

    public void notifyDecision(String toEmail, String organizationName, boolean approved, String note) {
        String cuerpo = approved
                ? "Epistelaris ha aprobado tu solicitud: ya eres representante verificado de \""
                        + organizationName + "\".\n\n"
                        + "Desde ahora puedes subir el logo de la entidad y aprobar las afiliaciones de los "
                        + "estudios, que mostrarán el sello \"Entidad verificada\" a sus participantes.\n"
                : "Epistelaris no ha podido aprobar tu solicitud para representar a \"" + organizationName + "\".\n";
        if (note != null && !note.isBlank()) {
            cuerpo += "\nNota del equipo de revisión:\n" + note + "\n";
        }
        cuerpo += "\n" + appUrl + "/organizaciones\n";
        send(toEmail,
                approved ? "Tu entidad ya está verificada en Epistelaris" : "Sobre tu solicitud de verificación en Epistelaris",
                cuerpo);
    }

    public void notifyRevocation(String toEmail, String organizationName, String reason) {
        send(toEmail,
                "Se ha retirado tu autorización como representante en Epistelaris",
                "Epistelaris ha retirado tu autorización como representante de \"" + organizationName + "\".\n\n"
                        + "Motivo:\n" + reason + "\n");
    }

    private boolean send(String toEmail, String subject, String body) {
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            if (!fromEmail.isBlank()) mail.setFrom(fromEmail);
            mail.setTo(toEmail);
            mail.setSubject(subject);
            mail.setText(body);
            mailSender.send(mail);
            return true;
        } catch (RuntimeException e) {
            log.warn("No se pudo enviar el correo de verificacion de entidad a {}", toEmail, e);
            return false;
        }
    }
}
