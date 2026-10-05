package com.research.experimentplatform.service;

import com.research.experimentplatform.model.CollaboratorRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

// Avisos por correo de las invitaciones a equipos de investigacion (Fase E del plan).
//
// Dos decisiones deliberadas:
//
// 1. El correo es un AVISO, no el canal de la invitacion. La invitacion vive en la base de datos
//    y se acepta dentro de la aplicacion; el enlace del correo solo lleva a la bandeja. Asi un
//    correo perdido, filtrado como spam o enviado a una direccion equivocada no concede ningun
//    acceso ni bloquea el flujo.
//
// 2. Si el envio falla, la invitacion NO se deshace. En un entorno sin SMTP configurado
//    (MAIL_HOST vacio) la plataforma sigue funcionando exactamente como en la Fase C, con las
//    invitaciones visibles solo dentro de la app. Por eso se traga la excepcion y solo la
//    registra: hacer depender la colaboracion entre investigadores de que el servidor de correo
//    responda seria un mal negocio.
@Service
public class CollaborationMailService {

    private static final Logger log = LoggerFactory.getLogger(CollaborationMailService.class);

    private static final String ROL_COLABORADOR =
            "Colaborador: podras editar fases, preguntas y grupos, y consultar respuestas y estadisticas.";
    private static final String ROL_VISOR =
            "Visor: podras ver el diseno, las respuestas y las estadisticas, sin editar nada.";

    private final JavaMailSender mailSender;
    private final String appUrl;
    private final String fromEmail;

    public CollaborationMailService(JavaMailSender mailSender,
                                    @Value("${app.public-url:https://epistelaris.com}") String appUrl,
                                    @Value("${app.mail.from:}") String fromEmail) {
        this.mailSender = mailSender;
        this.appUrl = appUrl;
        this.fromEmail = fromEmail;
    }

    public void sendCollaboratorInvitation(String toEmail, String inviterName, String experimentTitle,
                                           CollaboratorRole role) {
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            if (!fromEmail.isBlank()) mail.setFrom(fromEmail);
            mail.setTo(toEmail);
            mail.setSubject("Te han invitado a colaborar en un estudio en Epistelaris");
            mail.setText(buildBody(inviterName, experimentTitle, role));
            mailSender.send(mail);
        } catch (RuntimeException e) {
            // La invitacion ya esta guardada y visible en la aplicacion: el correo era un extra.
            log.warn("No se pudo enviar el aviso de invitacion a {} (la invitacion sigue activa en la app)",
                    toEmail, e);
        }
    }

    private String buildBody(String inviterName, String experimentTitle, CollaboratorRole role) {
        String descripcionRol = role == CollaboratorRole.VIEWER ? ROL_VISOR : ROL_COLABORADOR;
        return inviterName + " te ha invitado a formar parte del equipo de investigacion del estudio "
                + "\"" + experimentTitle + "\" en Epistelaris.\n\n"
                + descripcionRol + "\n\n"
                + "La invitacion no concede ningun acceso hasta que la aceptes. Puedes revisarla en:\n"
                + appUrl + "/invitaciones\n\n"
                + "Si no esperabas este mensaje, puedes ignorarlo: sin tu aceptacion no ocurre nada.\n";
    }
}
