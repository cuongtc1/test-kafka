package com.eduflow.enrollment.domain;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentInfoRepository extends JpaRepository<StudentInfo, UUID> {
}
