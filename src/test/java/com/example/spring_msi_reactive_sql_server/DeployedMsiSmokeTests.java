package com.example.spring_msi_reactive_sql_server;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Remote end-to-end verification against an instance deployed to Azure with
 * Managed Identity enabled. Run from your workstation:
 *
 * <pre>
 * mvnw test -Dtest=DeployedMsiSmokeTests -Dapp.baseUrl=https://&lt;your-app-host&gt;
 * </pre>
 */
@EnabledIfSystemProperty(named = "app.baseUrl", matches = "https?://.+")
class DeployedMsiSmokeTests {

	private final WebTestClient client = WebTestClient.bindToServer()
		.baseUrl(System.getProperty("app.baseUrl"))
		.responseTimeout(Duration.ofSeconds(90))
		.build();

	@Test
	void verifiesManagedIdentityDiagnosticsActuatorAndCrud() {
		client.get()
			.uri("/diagnostics/env")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.authMode").isEqualTo("ActiveDirectoryManagedIdentity");

		client.get()
			.uri("/actuator/health")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.status").isEqualTo("UP");

		client.get()
			.uri("/diagnostics/db")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.authMode").isEqualTo("ActiveDirectoryManagedIdentity")
			.jsonPath("$.principal").isNotEmpty()
			.jsonPath("$.databaseName").isNotEmpty()
			.jsonPath("$.spid").isNumber();

		DemoReactiveRow created = client.post()
			.uri("/demoreactive")
			.bodyValue(new DemoReactiveRow(null, "msi-smoke-hello"))
			.exchange()
			.expectStatus().isCreated()
			.expectBody(DemoReactiveRow.class)
			.returnResult()
			.getResponseBody();

		try {
			client.get()
				.uri("/demoreactive/{id}", created.id())
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.note").isEqualTo("msi-smoke-hello");

			client.put()
				.uri("/demoreactive/{id}", created.id())
				.bodyValue(new DemoReactiveRow(null, "msi-smoke-updated"))
				.exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.note").isEqualTo("msi-smoke-updated");

			client.delete()
				.uri("/demoreactive/{id}", created.id())
				.exchange()
				.expectStatus().isNoContent();

			client.get()
				.uri("/demoreactive/{id}", created.id())
				.exchange()
				.expectStatus().isNotFound();
		}
		catch (AssertionError | RuntimeException failure) {
			client.delete().uri("/demoreactive/{id}", created.id()).exchange();
			throw failure;
		}

		client.get()
			.uri("/diagnostics/pool")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.pooled").isEqualTo(true);

		client.get()
			.uri("/actuator/metrics/r2dbc.pool.acquired")
			.exchange()
			.expectStatus().isOk();
	}

}
