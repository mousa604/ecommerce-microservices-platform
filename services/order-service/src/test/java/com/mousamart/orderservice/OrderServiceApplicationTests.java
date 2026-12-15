package com.mousamart.orderservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.MountableFile;

@SpringBootTest(properties = {
        "spring.config.import=optional:file:../../config-repo/order-service.yml",
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "MOUSAMART_JWT_SECRET=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=",
        "MOUSAMART_INTERNAL_SERVICE_KEY=test-internal-key"
})
@Testcontainers
class OrderServiceApplicationTests {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4")
            .withDatabaseName("order_db")
            .withCopyFileToContainer(
                    MountableFile.forHostPath("../../docker/mysql-init/order_db.sql"),
                    "/docker-entrypoint-initdb.d/schema.sql");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management");

    @Test
    void contextLoads() {
    }
}
