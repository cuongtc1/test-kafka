package com.eduflow.e2e;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * One service jar running in its own JVM, as in production: its own classpath, its own {@code application.yml}, its own
 * Flyway migrations. Only the addresses (port, database, broker) are overridden on the command line.
 */
final class ServiceProcess {

	private static final HttpClient HTTP = HttpClient.newHttpClient();

	private final String name;
	private final int port;
	private final Path log;
	private final Process process;

	private ServiceProcess(String name, int port, Path log, Process process) {
		this.name = name;
		this.port = port;
		this.log = log;
		this.process = process;
	}

	/**
	 * Starts the jar with the JVM running the tests (Java 25, whatever {@code java} is on the PATH), a 256 MB heap
	 * like every service on the dev machine, and its output in {@code target/e2e-logs/<name>.log}.
	 */
	static ServiceProcess start(String name, Path jar, Path logsDir, List<String> properties) throws IOException {
		int port = freePort();
		Path log = logsDir.resolve(name + ".log");
		List<String> command = new ArrayList<>(List.of(javaExecutable(), "-Xmx256m", "-jar", jar.toString(),
				"--server.port=" + port, "--logging.level.org.hibernate.SQL=info",
				"--logging.level.org.hibernate.orm.jdbc.bind=info"));
		command.addAll(properties);
		Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
		// If the build is aborted (Ctrl+C) before close() runs, do not leave the JVM behind
		Runtime.getRuntime().addShutdownHook(new Thread(process::destroyForcibly));
		return new ServiceProcess(name, port, log, process);
	}

	/** Polls {@code /actuator/health} until the service answers UP: Flyway ran, the web server listens. */
	void awaitHealthy(Duration timeout) throws Exception {
		Instant deadline = Instant.now().plus(timeout);
		var health = HttpRequest.newBuilder(URI.create(baseUrl() + "/actuator/health")).build();
		while (Instant.now().isBefore(deadline)) {
			if (!process.isAlive()) {
				throw new IllegalStateException(name + " stopped with exit code " + process.exitValue() + ", see " + log);
			}
			try {
				if (HTTP.send(health, HttpResponse.BodyHandlers.ofString()).body().contains("\"UP\"")) {
					return;
				}
			}
			catch (IOException notListeningYet) {
				// the web server starts last: keep polling
			}
			Thread.sleep(500);
		}
		throw new IllegalStateException(name + " not healthy after " + timeout + ", see " + log);
	}

	String baseUrl() {
		return "http://localhost:" + port;
	}

	/** Stops the JVM and waits for it, so the next run finds the ports and the log files free. */
	void stop() throws InterruptedException {
		process.destroy();
		if (!process.waitFor(Duration.ofSeconds(20))) {
			process.destroyForcibly().waitFor();
		}
	}

	private static String javaExecutable() {
		return ProcessHandle.current().info().command().orElse("java");
	}

	private static int freePort() throws IOException {
		try (var socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
	}
}
