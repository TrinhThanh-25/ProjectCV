package com.trinhthanh.marketplace.notification.internal.config;

import com.trinhthanh.marketplace.notification.internal.config.properties.FrontendProperties;
import com.trinhthanh.marketplace.notification.internal.config.properties.MailProperties;
import com.trinhthanh.marketplace.notification.internal.integration.MailSender;
import com.trinhthanh.marketplace.notification.internal.integration.SmtpMailSender;
import com.trinhthanh.marketplace.notification.internal.service.ResetLinks;
import java.util.Set;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/** The mail sender and the template engine of our emails. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({MailProperties.class, FrontendProperties.class})
class MailConfiguration {

    @Bean
    MailSender mailSender(JavaMailSender javaMailSender, MailProperties properties) {
        return new SmtpMailSender(javaMailSender, properties.from());
    }

    @Bean
    ResetLinks resetLinks(FrontendProperties frontend) {
        return new ResetLinks(frontend.baseUrl());
    }

    /** Two resolvers under {@code mail/}: {@code *.html} templates in HTML mode, {@code *.txt} ones in text mode. */
    @Bean
    TemplateEngine mailTemplateEngine() {
        TemplateEngine engine = new TemplateEngine();
        engine.addTemplateResolver(resolver(TemplateMode.HTML, "*.html", 1));
        engine.addTemplateResolver(resolver(TemplateMode.TEXT, "*.txt", 2));
        return engine;
    }

    private static ClassLoaderTemplateResolver resolver(TemplateMode mode, String pattern, int order) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("mail/");
        resolver.setResolvablePatterns(Set.of(pattern));
        resolver.setTemplateMode(mode);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(true);
        resolver.setOrder(order);
        return resolver;
    }
}
