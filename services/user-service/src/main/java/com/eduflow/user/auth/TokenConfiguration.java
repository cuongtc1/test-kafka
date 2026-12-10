package com.eduflow.user.auth;

import com.eduflow.common.security.EduflowSecurityProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Signing side of the JWT. It reuses {@code eduflow.security.jwt.secret}, the key every service verifies with (HS256
 * is symmetric: the same secret signs and verifies).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TokenConfiguration.TokenProperties.class)
public class TokenConfiguration {

	@Bean
	public JwtEncoder jwtEncoder(EduflowSecurityProperties security) {
		var key = new SecretKeySpec(security.jwt().secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
		return new NimbusJwtEncoder(new ImmutableSecret<>(key));
	}

	/**
	 * {@code eduflow.user.token.ttl}: how long an access token stays valid. There is no refresh token, so the user
	 * logs in again after this.
	 */
	@ConfigurationProperties("eduflow.user.token")
	public record TokenProperties(@DefaultValue("1h") Duration ttl) {
	}
}
