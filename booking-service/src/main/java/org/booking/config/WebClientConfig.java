package org.booking.config;

import io.netty.channel.ChannelOption;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;

@Configuration
public class WebClientConfig {

    @Bean
    @LoadBalanced
    public WebClient.Builder loadBalancedWebClientBuilder() {
        // Настраиваем netty-клиент:
        // CONNECT_TIMEOUT_MILLIS — чтобы не висеть на установке соединения
        // responseTimeout — чтобы не висеть на ожидании ответа
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 1500)
                .responseTimeout(Duration.ofSeconds(2));

        // Возвращаем builder, чтобы дальше в HotelClient можно было делать baseUrl("lb://HOTEL-SERVICE")
        // + чтобы адрес резолвился через Eureka и учитывались таймауты
        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient));
    }
}
