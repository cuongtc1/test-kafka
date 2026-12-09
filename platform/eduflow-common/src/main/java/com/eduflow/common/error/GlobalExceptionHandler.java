package com.eduflow.common.error;

import com.eduflow.common.error.ApiErrorResponse.FieldViolation;
import com.eduflow.common.message.CommonMessageKey;
import com.eduflow.common.message.MessageKey;
import com.eduflow.common.message.MessageResolver;
import jakarta.validation.ConstraintViolation;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every exception thrown by a controller into an {@link ApiErrorResponse}.
 *
 * <ul>
 * <li>{@link BusinessException}: its own key and an HTTP status from its {@link ErrorType}.</li>
 * <li>Bean Validation failures: {@code common.error.validationFailed} plus one entry per invalid field.</li>
 * <li>Spring MVC errors (bad JSON, unknown URL, wrong HTTP method...): a common key chosen from the HTTP status.</li>
 * <li>Anything else: HTTP 500 with {@code common.error.internal}. Details are logged, never sent to the client.</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
	private static final Pattern TEMPLATE_KEY = Pattern.compile("^\\{([^{}]+)}$");

	private final MessageResolver messages;
	private final Clock clock;

	public GlobalExceptionHandler(MessageResolver messages, Clock clock) {
		this.messages = messages;
		this.clock = clock;
	}

	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<ApiErrorResponse> handleBusiness(BusinessException ex, WebRequest request) {
		HttpStatus status = switch (ex.getType()) {
			case BAD_REQUEST -> HttpStatus.BAD_REQUEST;
			case NOT_FOUND -> HttpStatus.NOT_FOUND;
			case CONFLICT -> HttpStatus.CONFLICT;
			case BUSINESS_RULE -> HttpStatus.UNPROCESSABLE_CONTENT;
		};
		log.debug("Business error {} on {}", ex.getMessageKey().code(), path(request));
		return ResponseEntity.status(status)
				.body(body(status, ex.getMessageKey(), messages.resolve(ex.getMessageKey(), ex.getArgs()), List.of(),
						request));
	}

	/**
	 * A {@code @PreAuthorize} check failed inside a controller. Without this handler the generic one below would turn
	 * it into a 500.
	 */
	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
		log.debug("Access denied on {}", path(request));
		HttpStatus status = HttpStatus.FORBIDDEN;
		return ResponseEntity.status(status).body(body(status, CommonMessageKey.FORBIDDEN, request));
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, WebRequest request) {
		log.error("Unexpected error on {}", path(request), ex);
		HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
		return ResponseEntity.status(status).body(body(status, CommonMessageKey.INTERNAL, request));
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldViolation> violations = ex.getBindingResult().getFieldErrors().stream()
				.map(this::toViolation)
				.toList();
		return validationFailed(violations, headers, request);
	}

	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<FieldViolation> violations = new ArrayList<>();
		for (ParameterValidationResult result : ex.getParameterValidationResults()) {
			String field = result.getMethodParameter().getParameterName();
			for (MessageSourceResolvable error : result.getResolvableErrors()) {
				violations.add(new FieldViolation(field, templateKey(result, error), error.getDefaultMessage()));
			}
		}
		return validationFailed(violations, headers, request);
	}

	/** Every other Spring MVC exception ends up here: pick a common message from the HTTP status. */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		MessageKey key = switch (statusCode.value()) {
			case 404 -> CommonMessageKey.NOT_FOUND;
			case 405 -> CommonMessageKey.METHOD_NOT_ALLOWED;
			case 409 -> CommonMessageKey.CONFLICT;
			default -> statusCode.is4xxClientError() ? CommonMessageKey.BAD_REQUEST : CommonMessageKey.INTERNAL;
		};
		if (statusCode.is5xxServerError()) {
			log.error("Spring MVC error on {}", path(request), ex);
		}
		else {
			log.debug("Client error {} on {}: {}", statusCode.value(), path(request), ex.getMessage());
		}
		HttpStatus status = HttpStatus.valueOf(statusCode.value());
		return new ResponseEntity<>(body(status, key, request), headers, statusCode);
	}

	private ResponseEntity<Object> validationFailed(List<FieldViolation> violations, HttpHeaders headers,
			WebRequest request) {
		HttpStatus status = HttpStatus.BAD_REQUEST;
		MessageKey key = CommonMessageKey.VALIDATION_FAILED;
		return new ResponseEntity<>(body(status, key, messages.resolve(key), violations, request), headers, status);
	}

	/**
	 * The validator has already turned {@code "{common.validation.required}"} into text (via the MessageSource). The
	 * key is recovered from the constraint's message template so the frontend gets both.
	 */
	private FieldViolation toViolation(FieldError error) {
		String key = null;
		if (error.contains(ConstraintViolation.class)) {
			key = keyFromTemplate(error.unwrap(ConstraintViolation.class).getMessageTemplate());
		}
		return new FieldViolation(error.getField(), key, error.getDefaultMessage());
	}

	private static String templateKey(ParameterValidationResult result, MessageSourceResolvable error) {
		try {
			return keyFromTemplate(result.unwrap(error, ConstraintViolation.class).getMessageTemplate());
		}
		catch (IllegalArgumentException notAConstraintViolation) {
			return null;
		}
	}

	private static String keyFromTemplate(String template) {
		Matcher matcher = TEMPLATE_KEY.matcher(template);
		return matcher.matches() && MessageKey.FORMAT.matcher(matcher.group(1)).matches() ? matcher.group(1) : null;
	}

	private ApiErrorResponse body(HttpStatus status, MessageKey key, WebRequest request) {
		return body(status, key, messages.resolve(key), List.of(), request);
	}

	private ApiErrorResponse body(HttpStatus status, MessageKey key, String message, List<FieldViolation> violations,
			WebRequest request) {
		return new ApiErrorResponse(status.value(), key.code(), message, violations, path(request),
				Instant.now(clock));
	}

	private static String path(WebRequest request) {
		return request instanceof ServletWebRequest servlet ? servlet.getRequest().getRequestURI() : "";
	}
}
