package clients;

import com.ecwid.consul.v1.health.model.HealthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.typesafe.config.Config;
import integration.consul.ConsulServiceResolver;
import integration.consul.ServiceResolver;
import play.libs.Json;
import repositories.LoyaltyOutboxRepository;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

@Singleton
public class LoyaltyCatalogClient {
	private final ServiceResolver resolver;
	private final String serviceName;
	private final String serviceToken;

	@Inject
	public LoyaltyCatalogClient(ServiceResolver resolver, Config config) {
		this.resolver = resolver;
		this.serviceName = config.getString("catalog.service.name");
		this.serviceToken = config.hasPath("loyalty.catalog.service-token")
				? config.getString("loyalty.catalog.service-token") : "";
	}

	public void earn(LoyaltyOutboxRepository.Event event) throws Exception {
		if (serviceToken.isBlank()) {
			throw new IllegalStateException("Sales-to-Catalog loyalty service token is not configured");
		}
		HealthService instance = resolver.resolve(serviceName)
				.orElseThrow(() -> new UpstreamException(503, "No healthy Catalog Service instance is available"));
		JsonNode payload = Json.parse("{}");
		com.fasterxml.jackson.databind.node.ObjectNode body = (com.fasterxml.jackson.databind.node.ObjectNode) payload;
		body.put("customerId", event.customerId);
		body.put("invoiceId", event.invoiceId);
		body.put("currency", "VND");
		String path;
		if (event.eventType == LoyaltyOutboxRepository.EventType.EARN) {
			body.put("amountPaid", event.amountPaid);
			path = "/internal/loyalty/earn";
		} else {
			body.put("eventId", event.eventId);
			body.put("eventType", event.eventType.name());
			body.put("refundAmount", event.amountPaid);
			path = "/internal/loyalty/reverse";
		}

		URL url = new URL(ConsulServiceResolver.baseUrl(instance) + path);
		HttpURLConnection connection = (HttpURLConnection) url.openConnection();
		connection.setRequestMethod("POST");
		connection.setDoOutput(true);
		connection.setRequestProperty("Content-Type", "application/json");
		connection.setRequestProperty("Authorization", "Bearer " + serviceToken);
		connection.setRequestProperty("X-Request-Id", event.requestId);
		connection.setConnectTimeout(5000);
		connection.setReadTimeout(5000);
		try {
			byte[] requestBody = Json.stringify(body).getBytes(StandardCharsets.UTF_8);
			connection.setFixedLengthStreamingMode(requestBody.length);
			try (OutputStream output = connection.getOutputStream()) {
				output.write(requestBody);
			}
			int status = connection.getResponseCode();
			InputStream responseStream = status >= 200 && status < 300
					? connection.getInputStream() : connection.getErrorStream();
			String response = readResponse(responseStream);
			if (status < 200 || status >= 300) {
				throw new UpstreamException(status,
						response.isBlank() ? "Catalog loyalty request returned HTTP " + status : response);
			}
		} catch (SocketTimeoutException e) {
			throw new UpstreamException(504, "Catalog loyalty request timed out");
		} finally {
			connection.disconnect();
		}
	}

	private String readResponse(InputStream input) throws Exception {
		if (input == null) return "";
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
			StringBuilder response = new StringBuilder();
			String line;
			while ((line = reader.readLine()) != null) response.append(line);
			return response.toString();
		}
	}

	public static final class UpstreamException extends RuntimeException {
		private final int statusCode;

		public UpstreamException(int statusCode, String message) {
			super(message);
			this.statusCode = statusCode;
		}

		public int getStatusCode() { return statusCode; }
	}
}
