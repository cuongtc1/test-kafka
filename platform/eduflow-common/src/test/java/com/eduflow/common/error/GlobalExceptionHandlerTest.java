package com.eduflow.common.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.eduflow.common.message.CommonMessageKey;
import com.eduflow.common.message.CommonValidation;
import com.eduflow.common.message.MessageResolver;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

	private static final Instant NOW = Instant.parse("2026-12-08T10:15:30Z");

	private final MockMvc mvc = buildMockMvc();

	@Test
	void businessExceptionUsesItsKeyAndStatus() throws Exception {
		mvc.perform(get("/test/items/42"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.messageKey").value("common.error.notFound"))
				.andExpect(jsonPath("$.message").value("The requested data was not found."))
				.andExpect(jsonPath("$.path").value("/test/items/42"))
				.andExpect(jsonPath("$.timestamp").value("2026-12-08T10:15:30Z"))
				.andExpect(jsonPath("$.fieldErrors").doesNotExist());
	}

	@Test
	void invalidBodyListsEveryInvalidFieldWithKeyAndText() throws Exception {
		mvc.perform(post("/test/items").contentType(MediaType.APPLICATION_JSON).content("""
				{ "name": "", "code": "TOOLONG" }
				"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.messageKey").value("common.error.validationFailed"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(2)))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'name')].messageKey").value("common.validation.required"))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'name')].message").value("This field is required."))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'code')].messageKey").value("common.validation.tooLong"))
				.andExpect(jsonPath("$.fieldErrors[?(@.field == 'code')].message").value("Must be at most 5 characters."));
	}

	@Test
	void invalidRequestParameterIsReportedLikeAField() throws Exception {
		mvc.perform(get("/test/search").param("q", "TOOLONG"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.messageKey").value("common.error.validationFailed"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("q"))
				.andExpect(jsonPath("$.fieldErrors[0].messageKey").value("common.validation.tooLong"))
				.andExpect(jsonPath("$.fieldErrors[0].message").value("Must be at most 5 characters."));
	}

	@Test
	void malformedJsonIsABadRequest() throws Exception {
		mvc.perform(post("/test/items").contentType(MediaType.APPLICATION_JSON).content("{ not json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.messageKey").value("common.error.badRequest"))
				.andExpect(jsonPath("$.message").value("The request is invalid."));
	}

	@Test
	void wrongHttpMethodKeepsTheAllowHeader() throws Exception {
		mvc.perform(delete("/test/items/42"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(header().exists("Allow"))
				.andExpect(jsonPath("$.messageKey").value("common.error.methodNotAllowed"));
	}

	@Test
	void unknownUrlIsNotFound() throws Exception {
		mvc.perform(get("/does-not-exist"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.messageKey").value("common.error.notFound"));
	}

	@Test
	void unexpectedErrorHidesItsDetails() throws Exception {
		mvc.perform(get("/test/boom"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.messageKey").value("common.error.internal"))
				.andExpect(jsonPath("$.message").value("Something went wrong. Please try again later."))
				.andExpect(content().string(not(containsString("db-password"))));
	}

	@Test
	void businessRuleViolationIsUnprocessable() throws Exception {
		mvc.perform(get("/test/rule"))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.messageKey").value("common.error.conflict"))
				.andExpect(jsonPath("$.fieldErrors").doesNotExist());
	}

	@Test
	void accessDeniedIsForbiddenNotInternal() throws Exception {
		mvc.perform(get("/test/admin-only"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.messageKey").value("common.error.forbidden"))
				.andExpect(jsonPath("$.message").value("You do not have permission to do this."));
	}

	record ItemRequest(@NotBlank(message = CommonValidation.REQUIRED) String name,
			@Size(max = 5, message = CommonValidation.TOO_LONG) String code) {
	}

	/**
	 * No class-level {@code @Validated}: it would switch Spring MVC from its built-in method validation (which reports
	 * {@code HandlerMethodValidationException}) to the AOP-based one, and {@code @RequestParam @Size} would be ignored.
	 */
	@RestController
	static class TestController {

		@GetMapping("/test/items/{id}")
		String find(@PathVariable String id) {
			throw BusinessException.notFound(CommonMessageKey.NOT_FOUND, id);
		}

		@PostMapping("/test/items")
		String create(@Valid @RequestBody ItemRequest request) {
			return "created";
		}

		@GetMapping("/test/search")
		String search(@RequestParam @Size(max = 5, message = CommonValidation.TOO_LONG) String q) {
			return q;
		}

		@GetMapping("/test/boom")
		String boom() {
			throw new IllegalStateException("Connection refused, db-password=secret");
		}

		@GetMapping("/test/rule")
		String rule() {
			throw BusinessException.businessRule(CommonMessageKey.CONFLICT);
		}

		/** What a failed {@code @PreAuthorize} throws. */
		@GetMapping("/test/admin-only")
		String adminOnly() {
			throw new AccessDeniedException("Access Denied");
		}
	}

	private static MockMvc buildMockMvc() {
		ResourceBundleMessageSource messageSource = new ResourceBundleMessageSource();
		messageSource.setBasenames("messages-common");
		messageSource.setDefaultEncoding("UTF-8");
		messageSource.setFallbackToSystemLocale(false);

		// Same behaviour as Spring Boot: "{common.validation.required}" is resolved from the MessageSource
		LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
		validator.setValidationMessageSource(messageSource);
		validator.afterPropertiesSet();

		Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
		return MockMvcBuilders.standaloneSetup(new TestController())
				.setControllerAdvice(new GlobalExceptionHandler(new MessageResolver(messageSource), clock))
				.setValidator(validator)
				.build();
	}
}
