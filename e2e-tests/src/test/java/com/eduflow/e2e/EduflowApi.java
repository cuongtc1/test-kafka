package com.eduflow.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

/** The REST calls the frontend makes, sent to the running services. Tokens are the JWTs user-service signs. */
final class EduflowApi {

	static final String PASSWORD = "Passw0rd!";

	/** "Programming", from course-service's dev seed. */
	private static final String PROGRAMMING = "00000000-0000-7000-8000-000000000101";

	private final HttpClient http = HttpClient.newHttpClient();
	private final EduflowStack stack;

	EduflowApi(EduflowStack stack) {
		this.stack = stack;
	}

	/** Logs in as the seeded admin (user-service dev seed). */
	String admin() throws Exception {
		return login("admin@eduflow.local");
	}

	/** Registers a new student (SCR02) and logs in: every test gets students no other test touched. */
	String newStudent() throws Exception {
		String email = "e2e-" + UUID.randomUUID() + "@eduflow.local";
		send("POST", stack.user.baseUrl() + "/api/auth/register", null, """
				{"fullName": "E2E Student", "email": "%s", "password": "%s"}""".formatted(email, PASSWORD), 201);
		return login(email);
	}

	/** Creates a course (SCR08) and publishes it, so it takes enrollments. */
	UUID publishedCourse(String admin, int seats) throws Exception {
		String created = send("POST", stack.course.baseUrl() + "/api/admin/courses", admin, """
				{"topicId": "%s", "title": "Saga %s", "description": "End-to-end test course.",
				"instructor": "Minh Pham", "price": 1500000, "totalSeats": %d,
				"startsOn": "2028-05-03", "endsOn": "2028-06-14"}""".formatted(PROGRAMMING, UUID.randomUUID(), seats),
				201);
		String id = JsonPath.read(created, "$.id");
		send("POST", stack.course.baseUrl() + "/api/admin/courses/" + id + "/publish", admin, null, 200);
		return UUID.fromString(id);
	}

	/** Seats left, as the course detail (SCR04) shows them to any logged-in user. */
	int seatsLeft(String token, UUID courseId) throws Exception {
		Integer left = JsonPath.read(send("GET", stack.course.baseUrl() + "/api/courses/" + courseId, token, null, 200),
				"$.seatsLeft");
		return left;
	}

	/** The admin setting of payment-service: 0 approves every payment, 1 declines every one. */
	void failureRate(String admin, String rate) throws Exception {
		send("PUT", stack.payment.baseUrl() + "/api/admin/payments/failure-rate", admin,
				"{\"failureRate\": " + rate + "}", 200);
	}

	/** Clicks Enroll (SCR04): answered 202 at once, the saga runs afterwards. */
	UUID enroll(String student, UUID courseId) throws Exception {
		String accepted = send("POST", stack.enrollment.baseUrl() + "/api/enrollments", student,
				"{\"courseId\": \"" + courseId + "\"}", 202);
		assertThat((String) JsonPath.read(accepted, "$.status")).isEqualTo("PENDING");
		return UUID.fromString(JsonPath.read(accepted, "$.id"));
	}

	private String login(String email) throws Exception {
		String answer = send("POST", stack.user.baseUrl() + "/api/auth/login", null,
				"{\"email\": \"" + email + "\", \"password\": \"" + PASSWORD + "\"}", 200);
		return JsonPath.read(answer, "$.accessToken");
	}

	private String send(String method, String url, String token, String json, int expectedStatus) throws Exception {
		var request = HttpRequest.newBuilder(URI.create(url)).method(method,
				json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
		if (json != null) {
			request.header("Content-Type", "application/json");
		}
		if (token != null) {
			request.header("Authorization", "Bearer " + token);
		}
		HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).as("%s %s: %s", method, url, response.body()).isEqualTo(expectedStatus);
		return response.body();
	}
}
