package com.projects.RideShare;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.mysql.MySQLContainer;

@SpringBootTest(properties = {
        "app.jwt.secret=dGhpcy1pcy1hLXRlc3QtMjU2LWJpdC1zZWNyZXQta2V5LTEyMzQ1Njc4OTA=",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true"
})
@EnabledIf("isDockerAvailable")
class RideShareApplicationTests {

    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    static {
        if (isDockerAvailable()) {
            mysql.start();
        }
    }

    static boolean isDockerAvailable() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable ex) {
            return false;
        }
    }

    @Test
    void contextLoadsAndFlywaySchemaValidates() {
        // Verifies Spring Boot context, Flyway migrations, and Hibernate ddl-auto=validate against real MySQL
    }
}
