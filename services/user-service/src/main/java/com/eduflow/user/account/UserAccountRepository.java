package com.eduflow.user.account;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data generates the implementation at startup: save, findById, findAll, count... come for free.
 *
 * <p>
 * Methods declared here are <em>derived queries</em>: Spring Data reads the method name and writes the query.
 * {@code existsByEmail} becomes {@code select ... from app_user where email = ? fetch first 1 rows only}. A typo in the
 * property name ({@code existsByEmial}) fails at startup, not at runtime.
 *
 * <p>
 * Pass emails through {@link UserAccount#normalizeEmail(String)} first: the stored form is lower case.
 */
public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

	boolean existsByEmail(String email);

	/** {@code Optional}, not {@code null}, when nobody has this email. */
	Optional<UserAccount> findByEmail(String email);
}
