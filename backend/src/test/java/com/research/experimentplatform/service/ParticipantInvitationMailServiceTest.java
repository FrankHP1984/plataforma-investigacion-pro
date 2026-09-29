package com.research.experimentplatform.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ParticipantInvitationMailServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final ParticipantInvitationMailService service =
            new ParticipantInvitationMailService(mailSender, "https://app.test",
                    "Epistelaris <registro@epistelaris.com>");

    @Test
    void envia_elEnlaceDeLaInvitacionAlCorreoInvitado() {
        boolean enviado = service.sendParticipantInvitation("p@test.com", "Ana Ruiz", "ana@uni.test",
                "Estudio X", "tok-1", LocalDateTime.of(2026, 10, 6, 12, 0));

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage mail = captor.getValue();

        assertTrue(enviado);
        assertEquals("Epistelaris <registro@epistelaris.com>", mail.getFrom());
        assertEquals("ana@uni.test", mail.getReplyTo());
        assertArrayEquals(new String[]{"p@test.com"}, mail.getTo());
        assertTrue(mail.getSubject().contains("Estudio X"));
        assertTrue(mail.getText().contains("https://app.test/invite/tok-1"));
        assertTrue(mail.getText().contains("Ana Ruiz te invita"));
        assertTrue(mail.getText().contains("6 de octubre de 2026"));
    }

    @Test
    void siElSmtpFalla_noPropagaLaExcepcionYDevuelveFalse() {
        doThrow(new MailSendException("sin SMTP")).when(mailSender).send(any(SimpleMailMessage.class));

        assertFalse(service.sendParticipantInvitation("p@test.com", null, null, "Estudio X", "tok-1", null));
    }
}
