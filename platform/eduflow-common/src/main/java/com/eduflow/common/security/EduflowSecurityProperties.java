package com.eduflow.common.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Security settings of a service:
 *
 * <pre>
 * eduflow.security:
 *   jwt:
 *     secret: ${EDUFLOW_JWT_SECRET}   # required, at least 32 characters (HS256 needs a 256-bit key)
 *     issuer: eduflow
 *   public-paths:                     # reachable without a token
 *     - /api/auth/**
 * </pre>
 *
 * The service does not start when the secret is missing or too short.
 */
@Validated
@ConfigurationProperties("eduflow.security")
public record EduflowSecurityProperties(@Valid @DefaultValue Token jwt, @DefaultValue List<String> publicPaths) {

	public record Token(@NotBlank @Size(min = 32) String secret, @DefaultValue("eduflow") String issuer) {
	}
}
