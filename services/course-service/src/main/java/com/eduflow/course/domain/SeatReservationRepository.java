package com.eduflow.course.domain;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeatReservationRepository extends JpaRepository<SeatReservation, UUID> {
}
