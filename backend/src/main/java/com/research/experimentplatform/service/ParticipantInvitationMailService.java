package com.research.experimentplatform.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Correo que recibe una persona invitada a participar en un estudio.
//
// Mismo criterio que CollaborationMailService: el correo es un canal de entrega, no la invitacion.
// La invitacion ya esta guardada y el investigador puede copiar el enlace desde la aplicacion, asi
// que si el SMTP no esta configurado (MAIL_HOST vacio) o falla, no se deshace nada: se devuelve
// false para que la interfaz le diga al investigador que tiene que enviar el enlace el mismo.
//
// El texto no revela el grupo o brazo asignado ni detalles del diseno: solo lo necesario para que
// la persona sepa quien la invita, a que estudio y como empezar.
@Service
public class ParticipantInvitationMailService {

    private static final Logger log = LoggerFactory.getLogger(ParticipantInvitationMailService.class);

    private static final DateTimeFormatter FECHA =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-ES"));

    private final JavaMailSender mailSender;
    private final String appUrl;
    private final String fromEmail;

    public ParticipantInvitationMailService(JavaMailSender mailSender,
                                            @Value("${app.public-url:https://epistelaris.com}") String appUrl,
                                            @Value("${app.mail.from:}") String fromEmail) {
        this.mailSender = mailSender;
        this.appUrl = appUrl;
        this.fromEmail = fromEmail;
    }

    /**
     * Devuelve true si el correo se entrego al servidor SMTP. Las respuestas van al investigador
     * (researcherEmail), no al buzon automatico: asi la persona invitada puede preguntar sus dudas.
     */
    public boolean sendParticipantInvitation(String toEmail, String researcherName, String researcherEmail,
                                             String studyTitle, String token, LocalDateTime expiresAt) {
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            if (!fromEmail.isBlank()) mail.setFrom(fromEmail);
            if (researcherEmail != null && !researcherEmail.isBlank()) mail.setReplyTo(researcherEmail);
            mail.setTo(toEmail);
            mail.setSubject("Invitación para participar en el estudio \"" + studyTitle + "\"");
            mail.setText(buildBody(researcherName, studyTitle, inviteUrl(token), expiresAt));
            mailSender.send(mail);
            return true;
        } catch (RuntimeException e) {
            log.warn("No se pudo enviar la invitacion de participante a {} (el enlace sigue disponible en la app)",
                    toEmail, e);
            return false;
        }
    }

    String inviteUrl(String token) {
        return appUrl + "/invite/" + token;
    }

    private String buildBody(String researcherName, String studyTitle, String url, LocalDateTime expiresAt) {
        String quien = researcherName != null && !researcherName.isBlank()
                ? researcherName + " te invita"
                : "Te invitan";
        String caducidad = expiresAt != null
                ? "La invitación es válida hasta el " + FECHA.format(expiresAt) + ".\n\n"
                : "";
        return "Hola:\n\n"
                + quien + " a participar en el estudio de investigación \"" + studyTitle + "\".\n\n"
                + "Para conocer el estudio y decidir si quieres participar, abre este enlace:\n"
                + url + "\n\n"
                + "Allí verás, antes de comprometerte a nada:\n"
                + "  1. En qué consiste el estudio y quién lo realiza.\n"
                + "  2. El consentimiento informado completo.\n"
                + "  3. Cómo crear tu cuenta (o entrar con la que ya tengas) para participar.\n\n"
                + "Participar es voluntario y puedes retirarte en cualquier momento.\n"
                + caducidad
                + "Si tienes dudas sobre el estudio, responde a este correo y le llegará al equipo investigador.\n"
                + "Si no esperabas este mensaje, puedes ignorarlo o rechazar la invitación desde el enlace.\n";
    }
}
