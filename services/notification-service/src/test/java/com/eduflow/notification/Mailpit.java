package com.eduflow.notification;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.testcontainers.containers.GenericContainer;

/** Reads the test inbox through Mailpit's HTTP API (https://mailpit.axllent.org/docs/api-v1/). */
public final class Mailpit {

	private final HttpClient http = HttpClient.newHttpClient();
	private final String baseUrl;

	public Mailpit(GenericContainer<?> container) {
		this.baseUrl = "http://" + container.getHost() + ":" + container.getMappedPort(8025) + "/api/v1";
	}

	/** One received email. */
	public record Mail(String from, String subject, String text) {
	}

	/** Every email sent to {@code address}, newest first. */
	public List<Mail> inbox(String address) {
		String search = get("/search?query=" + URLEncoder.encode("to:\"" + address + "\"", StandardCharsets.UTF_8));
		List<String> ids = JsonPath.read(search, "$.messages[*].ID");
		return ids.stream().map(this::mail).toList();
	}

	private Mail mail(String id) {
		String json = get("/message/" + id);
		return new Mail(JsonPath.read(json, "$.From.Address"), JsonPath.read(json, "$.Subject"),
				JsonPath.read(json, "$.Text"));
	}

	private String get(String path) {
		try {
			return http.send(HttpRequest.newBuilder(URI.create(baseUrl + path)).build(),
					HttpResponse.BodyHandlers.ofString()).body();
		}
		catch (Exception e) {
			throw new IllegalStateException("Mailpit API " + path, e);
		}
	}
}
