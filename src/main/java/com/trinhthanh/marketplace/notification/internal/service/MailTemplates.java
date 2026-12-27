package com.trinhthanh.marketplace.notification.internal.service;

import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

/** Renders an email from its templates: {@code mail/<name>.html} and {@code mail/<name>.txt}, in Vietnamese. */
@Component
public class MailTemplates {

    /** The two bodies of one email. */
    record Rendered(String text, String html) {}

    private static final Locale VIETNAMESE = Locale.forLanguageTag("vi-VN");

    private final TemplateEngine engine;

    MailTemplates(TemplateEngine mailTemplateEngine) {
        this.engine = mailTemplateEngine;
    }

    Rendered render(String name, Map<String, Object> variables) {
        Context context = new Context(VIETNAMESE, variables);
        return new Rendered(engine.process(name + ".txt", context), engine.process(name + ".html", context));
    }
}
