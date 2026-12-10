package com.eduflow.user.account;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data generates the implementation at startup: save, findById, findAll, count... come for free. */
public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {
}
