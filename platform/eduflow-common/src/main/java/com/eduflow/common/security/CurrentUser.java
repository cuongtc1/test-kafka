package com.eduflow.common.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * Injects the logged-in user into a controller method:
 *
 * <pre>
 * &#64;GetMapping("/api/enrollments/mine")
 * List&lt;EnrollmentResponse&gt; mine(&#64;CurrentUser AuthenticatedUser user) { ... }
 * </pre>
 *
 * A shortcut for Spring Security's {@link AuthenticationPrincipal}: the principal is the {@link AuthenticatedUser}
 * built by {@link JwtUserConverter}.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal
public @interface CurrentUser {
}
