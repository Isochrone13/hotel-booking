package org.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient // Подключаемся к Eureka, чтобы маршруты работали через сервис
public class ApiGatewayApplication {

    public static void main(String[] args) {
        // Запускаем Spring Boot приложение gateway (с WebFlux)
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}