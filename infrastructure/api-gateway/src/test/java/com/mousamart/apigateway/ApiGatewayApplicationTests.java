package com.mousamart.apigateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		// بنقرا الـ routes الحقيقية من config-repo، فالـ test بيتأكد إن الـ YAML سليم
		"spring.config.import=optional:file:../../config-repo/api-gateway.yml",
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false",
		"MOUSAMART_JWT_SECRET=dGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtMTIzNDU2"
})
class ApiGatewayApplicationTests {

	@Test
	void contextLoads() {
	}
}