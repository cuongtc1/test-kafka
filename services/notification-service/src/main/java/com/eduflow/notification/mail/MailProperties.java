package com.eduflow.notification.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code eduflow.notification.mail.*} in application.yml.
 *
 * @param from
 *            the sender of every email, e.g. {@code EduFlow <no-reply@eduflow.local>}
 * @param templateLocation
 *            the folder of the {@link MailTemplate} files, as a Spring resource location ending with "/":
 *            {@code classpath:mail/} (inside the jar) or {@code file:/path/to/mail/} (editable without a rebuild)
 */
@ConfigurationProperties("eduflow.notification.mail")
public record MailProperties(String from, @DefaultValue("classpath:mail/") String templateLocation) {
}
