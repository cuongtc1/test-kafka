package com.eduflow.common.security;

import com.eduflow.common.error.ApiErrorResponse;
import com.eduflow.common.message.CommonMessageKey;
import com.eduflow.common.message.MessageKey;
import com.eduflow.common.message.MessageResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes security failures in the same {@link ApiErrorResponse} format as every other error. These failures happen in
 * the filter chain, before any controller, so the {@code GlobalExceptionHandler} never sees them.
 * <ul>
 * <li>401 {@code common.error.unauthorized}: no token, or an invalid / expired one.</li>
 * <li>403 {@code common.error.forbidden}: valid token, but the user lacks the required role.</li>
 * </ul>
 */
public class SecurityErrorResponder implements AuthenticationEntryPoint, AccessDeniedHandler {

	private final MessageResolver messages;
	private final Clock clock;
	private final JsonMapper jsonMapper;

	public SecurityErrorResponder(MessageResolver messages, Clock clock, JsonMapper jsonMapper) {
		this.messages = messages;
		this.clock = clock;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException exception) throws IOException {
		response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
		write(request, response, HttpStatus.UNAUTHORIZED, CommonMessageKey.UNAUTHORIZED);
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
			throws IOException {
		write(request, response, HttpStatus.FORBIDDEN, CommonMessageKey.FORBIDDEN);
	}

	private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status, MessageKey key)
			throws IOException {
		var body = new ApiErrorResponse(status.value(), key.code(), messages.resolve(key), List.of(),
				request.getRequestURI(), Instant.now(clock));
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		jsonMapper.writeValue(response.getOutputStream(), body);
	}
}
