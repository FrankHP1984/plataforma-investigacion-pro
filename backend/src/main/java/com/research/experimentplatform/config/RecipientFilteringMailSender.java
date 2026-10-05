package com.research.experimentplatform.config;

import jakarta.mail.Address;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessagePreparator;

import java.io.InputStream;
import java.util.Arrays;

// Envoltorio del emisor de correo que quita los destinatarios no permitidos fuera de produccion
// (ver MailRecipientAllowlist). Si un mensaje se queda sin destinatarios no se envia y se lanza
// MailSendException: los servicios ya tratan ese caso como "no se pudo enviar", asi que la
// interfaz lo dice en vez de dar el correo por enviado.
public class RecipientFilteringMailSender implements JavaMailSender {

    private static final Logger log = LoggerFactory.getLogger(RecipientFilteringMailSender.class);

    private final JavaMailSender delegate;
    private final MailRecipientAllowlist allowlist;

    public RecipientFilteringMailSender(JavaMailSender delegate, MailRecipientAllowlist allowlist) {
        this.delegate = delegate;
        this.allowlist = allowlist;
    }

    @Override
    public void send(SimpleMailMessage simpleMessage) throws MailException {
        SimpleMailMessage filtrado = new SimpleMailMessage(simpleMessage);
        filtrado.setTo(keep(simpleMessage.getTo()));
        filtrado.setCc(keep(simpleMessage.getCc()));
        filtrado.setBcc(keep(simpleMessage.getBcc()));
        if (isEmpty(filtrado.getTo()) && isEmpty(filtrado.getCc()) && isEmpty(filtrado.getBcc())) {
            throw blocked(simpleMessage.getTo());
        }
        delegate.send(filtrado);
    }

    @Override
    public void send(SimpleMailMessage... simpleMessages) throws MailException {
        for (SimpleMailMessage message : simpleMessages) {
            send(message);
        }
    }

    @Override
    public void send(MimeMessage mimeMessage) throws MailException {
        try {
            boolean quedaAlguno = false;
            for (Message.RecipientType tipo : new Message.RecipientType[]{
                    Message.RecipientType.TO, Message.RecipientType.CC, Message.RecipientType.BCC}) {
                Address[] direcciones = mimeMessage.getRecipients(tipo);
                if (direcciones == null) {
                    continue;
                }
                Address[] permitidas = Arrays.stream(direcciones)
                        .filter(a -> allowlist.allows(a.toString()))
                        .toArray(Address[]::new);
                mimeMessage.setRecipients(tipo, permitidas.length == 0 ? null : permitidas);
                quedaAlguno |= permitidas.length > 0;
            }
            if (!quedaAlguno) {
                throw blocked(new String[]{"(mensaje MIME)"});
            }
        } catch (MessagingException e) {
            throw new MailParseException("No se pudieron leer los destinatarios del mensaje", e);
        }
        delegate.send(mimeMessage);
    }

    @Override
    public void send(MimeMessage... mimeMessages) throws MailException {
        for (MimeMessage message : mimeMessages) {
            send(message);
        }
    }

    @Override
    public void send(MimeMessagePreparator mimeMessagePreparator) throws MailException {
        MimeMessage message = createMimeMessage();
        try {
            mimeMessagePreparator.prepare(message);
        } catch (Exception e) {
            throw new MailPreparationException(e);
        }
        send(message);
    }

    @Override
    public void send(MimeMessagePreparator... mimeMessagePreparators) throws MailException {
        for (MimeMessagePreparator preparator : mimeMessagePreparators) {
            send(preparator);
        }
    }

    @Override
    public MimeMessage createMimeMessage() {
        return delegate.createMimeMessage();
    }

    @Override
    public MimeMessage createMimeMessage(InputStream contentStream) throws MailException {
        return delegate.createMimeMessage(contentStream);
    }

    private String[] keep(String[] direcciones) {
        if (direcciones == null) {
            return new String[0];
        }
        String[] permitidas = Arrays.stream(direcciones).filter(allowlist::allows).toArray(String[]::new);
        if (permitidas.length < direcciones.length) {
            log.info("Correo no enviado a {} destinatario(s) fuera de MAIL_ALLOWED_RECIPIENTS",
                    direcciones.length - permitidas.length);
        }
        return permitidas;
    }

    private static boolean isEmpty(String[] direcciones) {
        return direcciones == null || direcciones.length == 0;
    }

    private static MailSendException blocked(String[] originales) {
        log.warn("Correo bloqueado: ningun destinatario esta en MAIL_ALLOWED_RECIPIENTS ({} previstos)",
                originales == null ? 0 : originales.length);
        return new MailSendException("Destinatario no permitido en este entorno (MAIL_ALLOWED_RECIPIENTS)");
    }
}
