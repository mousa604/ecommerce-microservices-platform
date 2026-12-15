package com.mousamart.catalogservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.MountableFile;

@SpringBootTest(properties = {
        "spring.config.import=optional:file:../../config-repo/catalog-service.yml",
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "MOUSAMART_JWT_SECRET=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=",
        "MOUSAMART_INTERNAL_SERVICE_KEY=test-internal-key"
})
@Testcontainers
class CatalogServiceApplicationTests {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4")
            .withDatabaseName("catalog_db")
            .withCopyFileToContainer(
                    MountableFile.forHostPath("../../docker/mysql-init/catalog_db.sql"),
                    "/docker-entrypoint-initdb.d/schema.sql");

    @Test
    void contextLoads() {
    }
}
