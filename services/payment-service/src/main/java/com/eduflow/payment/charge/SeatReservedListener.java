package com.eduflow.payment.charge;

import com.eduflow.contracts.EventEnvelope;
import com.eduflow.contracts.EventTopics;
import com.eduflow.contracts.event.SeatReserved;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes {@code eduflow.course.events} in the {@code payment-service} group and charges each reserved seat.
 *
 * <p>
 * The gateway call (about 2 s) runs <em>outside</em> any database transaction: holding a transaction, and a pooled
 * connection, while waiting for a remote system would starve the pool under load. Only the result is written, in a
 * short transaction ({@link PaymentService#record}). If the service dies between the two, Kafka redelivers the record
 * and the gateway is called again: a real gateway would recognise the enrollment id as an idempotency key.
 */
@Component
public class SeatReservedListener {

	private static final Logger log = LoggerFactory.getLogger(SeatReservedListener.class);

	private final PaymentGateway gateway;
	private final PaymentService payments;

	public SeatReservedListener(PaymentGateway gateway, PaymentService payments) {
		this.gateway = gateway;
		this.payments = payments;
	}

	/** The topic also carries CoursePublished, CourseUpdated and SeatRejected: this step ignores them. */
	@KafkaListener(topics = EventTopics.COURSE_EVENTS)
	public void on(EventEnvelope<?> event) {
		if (!(event.payload() instanceof SeatReserved seat)) {
			return;
		}
		if (payments.alreadyCharged(seat.enrollmentId())) {
			log.info("Skipping SeatReserved {}: enrollment {} already charged", event.eventId(), seat.enrollmentId());
			return;
		}
		PaymentGateway.Result result = gateway.charge(seat.enrollmentId(), seat.price());
		payments.record(event.eventId(), seat, result);
	}
}
