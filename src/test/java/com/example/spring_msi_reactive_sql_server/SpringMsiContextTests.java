package com.example.spring_msi_reactive_sql_server;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Verifies locally (without Azure or a live socket) that Spring Boot wires
 * {@code r2dbc-mssql} in {@code ActiveDirectoryManagedIdentity} mode with
 * {@code r2dbc-pool} and exposes non-DB diagnostic endpoints.
 */
@SpringBootTest(
	webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
	properties = "app.schema.init=false"
)
@AutoConfigureWebTestClient
class SpringMsiContextTests {

	@Autowired
	private WebTestClient client;

	@Test
	void contextWiresManagedIdentityAndExposesLocalDiagnostics() {
		client.get()
			.uri("/diagnostics/env")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.authMode").isEqualTo("ActiveDirectoryManagedIdentity")
			.jsonPath("$.identityType").isNotEmpty()
			.jsonPath("$.endpointMode").isNotEmpty();

		client.get()
			.uri("/diagnostics/pool")
			.exchange()
			.expectStatus().isOk()
			.expectBody()
			.jsonPath("$.pooled").isEqualTo(true)
			.jsonPath("$.maxAllocatedSize").isEqualTo(4);
	}

}
