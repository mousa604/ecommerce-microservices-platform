package com.mousamart.configserver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"spring.cloud.config.server.native.search-locations=file:../../config-repo"
})
class ConfigServerApplicationTests {

	@Test
	void contextLoads() {
	}
}