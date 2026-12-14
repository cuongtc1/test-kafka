package com.eduflow.payment;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * The whole service against real PostgreSQL and Kafka containers ({@link TestcontainersConfiguration}). Use this
 * annotation alone, without extra properties or mock beans: any difference creates a second context, with its own
 * containers.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = "eduflow.payment.delay=0s") // the simulated gateway answers at once in tests
@Import(TestcontainersConfiguration.class)
public @interface IntegrationTest {
}
