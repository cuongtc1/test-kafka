package com.eduflow.common.security;

import com.eduflow.common.message.MessageResolver;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

/**
 * Makes every EduFlow API a stateless OAuth2 resource server: each request must carry
 * {@code Authorization: Bearer <jwt>}, signed with HS256 by user-service. Spring Security's
 * {@code BearerTokenAuthenticationFilter} checks the signature, the issuer and the expiry, then {@link JwtUserConverter}
 * builds the {@link AuthenticatedUser}.
 *
 * <p>
 * Role checks stay next to the code they protect: {@code @PreAuthorize("hasRole('ADMIN')")} on a controller method.
 * A service that needs different rules can declare its own {@link SecurityFilterChain} bean.
 */
@AutoConfiguration(before = {ServletWebSecurityAutoConfiguration.class, OAuth2ResourceServerAutoConfiguration.class,
		UserDetailsServiceAutoConfiguration.class})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(EduflowSecurityProperties.class)
@EnableWebSecurity
@EnableMethodSecurity
public class EduflowSecurityAutoConfiguration {

	@Bean
	@ConditionalOnMissingBean
	public JwtDecoder jwtDecoder(EduflowSecurityProperties properties) {
		var key = new SecretKeySpec(properties.jwt().secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
		NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
		// Default validators (expiry, with 60 s clock skew) plus "the token was issued by EduFlow"
		decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.jwt().issuer()));
		return decoder;
	}

	@Bean
	@ConditionalOnMissingBean
	public SecurityErrorResponder securityErrorResponder(MessageResolver messageResolver, Clock clock,
			JsonMapper jsonMapper) {
		return new SecurityErrorResponder(messageResolver, clock, jsonMapper);
	}

	@Bean
	@ConditionalOnMissingBean(SecurityFilterChain.class)
	public SecurityFilterChain eduflowSecurityFilterChain(HttpSecurity http, EduflowSecurityProperties properties,
			SecurityErrorResponder errors) throws Exception {
		return http
				// No cookies, no session: each request proves who it is with its token, so CSRF does not apply
				.csrf(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> {
					auth.requestMatchers("/error", "/actuator/health/**").permitAll();
					properties.publicPaths().forEach(path -> auth.requestMatchers(path).permitAll());
					auth.anyRequest().authenticated();
				})
				.oauth2ResourceServer(server -> server
						.jwt(jwt -> jwt.jwtAuthenticationConverter(new JwtUserConverter()))
						.authenticationEntryPoint(errors)
						.accessDeniedHandler(errors))
				.exceptionHandling(handling -> handling.authenticationEntryPoint(errors).accessDeniedHandler(errors))
				.build();
	}
}
