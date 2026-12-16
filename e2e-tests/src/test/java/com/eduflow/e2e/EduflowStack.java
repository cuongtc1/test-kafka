package com.eduflow.e2e;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * The whole back end for one test class: Kafka and PostgreSQL in containers (the same images as
 * {@code infra/docker-compose.yml}), and the four service jars as separate processes pointed at them.
 *
 * <p>
 * The databases are created by the same script as in development ({@code infra/postgres/init}), and user-service and
 * course-service load their dev seed (accounts, topics), so the test can log in as the seeded admin.
 */
final class EduflowStack implements AutoCloseable {

	private static final String DB_USER = "eduflow";
	private static final String DB_PASSWORD = "eduflow";

	private final PostgreSQLContainer postgres;
	private final KafkaContainer kafka;
	private final List<ServiceProcess> services = new ArrayList<>();

	final ServiceProcess user;
	final ServiceProcess course;
	final ServiceProcess enrollment;
	final ServiceProcess payment;

	private EduflowStack() throws Exception {
		postgres = new PostgreSQLContainer("postgres:18.7-alpine").withUsername(DB_USER).withPassword(DB_PASSWORD)
				.withCopyFileToContainer(MountableFile.forHostPath(property("postgres-init")),
						"/docker-entrypoint-initdb.d/01-create-databases.sql");
		kafka = new KafkaContainer("apache/kafka:4.4.0").withEnv("KAFKA_HEAP_OPTS", "-Xmx256m -Xms256m");
		try {
			postgres.start();
			kafka.start();

			Path logs = Files.createDirectories(Path.of(property("logs-dir")));
			user = start("user-service", "user_db", logs);
			course = start("course-service", "course_db", logs);
			enrollment = start("enrollment-service", "enrollment_db", logs);
			// A 100 ms gateway instead of 2 s: the saga is the same, the test is faster
			payment = start("payment-service", "payment_db", logs, "--eduflow.payment.delay=100ms");
			for (ServiceProcess service : services) {
				service.awaitHealthy(Duration.ofMinutes(2));
			}
		}
		catch (Exception e) {
			close(); // nothing left running when the start fails half-way
			throw e;
		}
	}

	/** Starts everything; the services start in parallel, and this returns once all four are healthy. */
	static EduflowStack start() throws Exception {
		return new EduflowStack();
	}

	/** A plain JDBC connection to one service's database, for checks no API offers yet. */
	Connection database(String name) throws SQLException {
		return DriverManager.getConnection(jdbcUrl(name), DB_USER, DB_PASSWORD);
	}

	@Override
	public void close() throws Exception {
		for (ServiceProcess service : services) {
			service.stop();
		}
		kafka.stop();
		postgres.stop();
	}

	private ServiceProcess start(String name, String database, Path logs, String... extra) throws Exception {
		Path jar = Path.of(property("services-dir"), name, "target", name + "-" + property("version") + ".jar");
		var properties = new ArrayList<>(List.of("--spring.datasource.url=" + jdbcUrl(database),
				"--spring.kafka.bootstrap-servers=" + kafka.getBootstrapServers()));
		properties.addAll(List.of(extra));
		ServiceProcess service = ServiceProcess.start(name, jar, logs, properties);
		services.add(service);
		return service;
	}

	private String jdbcUrl(String database) {
		return "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + database;
	}

	/** Set by the surefire configuration in pom.xml. */
	private static String property(String name) {
		String value = System.getProperty("eduflow.e2e." + name);
		if (value == null) {
			throw new IllegalStateException("Missing system property eduflow.e2e." + name + ": run through Maven");
		}
		return value;
	}
}
