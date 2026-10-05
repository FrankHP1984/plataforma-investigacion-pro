package com.research.experimentplatform.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;

// Envuelve el emisor de correo de Spring con RecipientFilteringMailSender cuando corresponde
// (fuera de produccion). Asi todos los servicios que envian correo quedan cubiertos sin tocarlos.
@Configuration
public class MailRecipientFilterConfig {

    private static final Logger log = LoggerFactory.getLogger(MailRecipientFilterConfig.class);

    // static: un BeanPostProcessor debe crearse antes que el resto de beans de la configuracion.
    @Bean
    static BeanPostProcessor mailRecipientFilter(Environment env) {
        MailRecipientAllowlist allowlist = new MailRecipientAllowlist(
                AppEnvironment.parse(env.getProperty("app.environment", "production")),
                env.getProperty("app.mail.allowed-recipients", ""));
        if (allowlist.isActive()) {
            log.info("Correo saliente limitado a MAIL_ALLOWED_RECIPIENTS");
        }
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (allowlist.isActive() && bean instanceof JavaMailSender sender
                        && !(bean instanceof RecipientFilteringMailSender)) {
                    return new RecipientFilteringMailSender(sender, allowlist);
                }
                return bean;
            }
        };
    }
}
