package com.mousamart.userservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.MountableFile;

@SpringBootTest(properties = {
		// بنقرا الـ config مباشرة من الملف بدل الـ Config Server
		"spring.config.import=optional:file:../../config-repo/user-service.yml",
		"spring.cloud.config.enabled=false",
		"eureka.client.enabled=false",
		// قيم الأسرار للـ test بس
		"MOUSAMART_JWT_SECRET=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=",
		"MOUSAMART_INTERNAL_SERVICE_KEY=test-internal-key"
})
@Testcontainers
class UserServiceApplicationTests {

	@Container
	@ServiceConnection
	static MySQLContainer mysql = new MySQLContainer("mysql:8.4")
			.withDatabaseName("user_db")
			.withCopyFileToContainer(
					MountableFile.forHostPath("../../docker/mysql-init/user_db.sql"),
					"/docker-entrypoint-initdb.d/schema.sql");

	@Test
	void contextLoads() {
	}
}