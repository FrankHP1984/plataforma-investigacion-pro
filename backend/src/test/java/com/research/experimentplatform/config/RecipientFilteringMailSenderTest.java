package com.research.experimentplatform.config;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class RecipientFilteringMailSenderTest {

    private final JavaMailSender delegate = mock(JavaMailSender.class);
    private final RecipientFilteringMailSender sender = new RecipientFilteringMailSender(delegate,
            new MailRecipientAllowlist(AppEnvironment.Name.STAGING, "@pruebas.ejemplo.com"));

    @Test
    void destinatarioPermitido_seEnvia() {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setTo("p1@pruebas.ejemplo.com");

        sender.send(mail);

        ArgumentCaptor<SimpleMailMessage> enviado = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(delegate).send(enviado.capture());
        assertArrayEquals(new String[]{"p1@pruebas.ejemplo.com"}, enviado.getValue().getTo());
    }

    @Test
    void destinatarioReal_noSeEnviaYSeAvisaComoFallo() {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setTo("alguien@gmail.com");

        assertThrows(MailSendException.class, () -> sender.send(mail));
        verify(delegate, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void mezcla_seEnviaSoloALosPermitidos() {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setTo("alguien@gmail.com", "p2@pruebas.ejemplo.com");

        sender.send(mail);

        ArgumentCaptor<SimpleMailMessage> enviado = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(delegate).send(enviado.capture());
        assertArrayEquals(new String[]{"p2@pruebas.ejemplo.com"}, enviado.getValue().getTo());
    }
}
