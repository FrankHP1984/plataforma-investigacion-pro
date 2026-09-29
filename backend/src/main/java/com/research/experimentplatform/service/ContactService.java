package com.research.experimentplatform.service;

import com.research.experimentplatform.dto.ContactRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class ContactService {

    private final JavaMailSender mailSender;
    private final String toEmail;
    private final String fromEmail;

    public ContactService(JavaMailSender mailSender, @Value("${contact.to-email}") String toEmail,
                          @Value("${app.mail.from:}") String fromEmail) {
        this.mailSender = mailSender;
        this.toEmail = toEmail;
        this.fromEmail = fromEmail;
    }

    public void send(ContactRequest request) {
        SimpleMailMessage mail = new SimpleMailMessage();
        if (!fromEmail.isBlank()) mail.setFrom(fromEmail);
        mail.setTo(toEmail);
        mail.setReplyTo(request.email());
        mail.setSubject("[Contacto Epistelaris] " + request.subject());
        mail.setText(
                "Nombre: " + request.name() + "\n"
                        + "Email: " + request.email() + "\n\n"
                        + request.message()
        );
        mailSender.send(mail);
    }
}
