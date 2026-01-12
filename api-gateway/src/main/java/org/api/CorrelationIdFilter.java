package org.api;

import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Component
// Обеспечивает сквозную корреляцию запросов
public class CorrelationIdFilter implements GlobalFilter, Ordered {

    public static final String REQ_ID = "X-Request-Id";
    public static final String BOOKING_ID = "X-Booking-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        var request = exchange.getRequest();

        // Берём requestId из входного заголовка, чтобы поддержать идемпотентность и трассировку
        var reqId = firstNonBlank(request.getHeaders().getFirst(REQ_ID));

        if (reqId == null) {
            // Если клиент не прислал X-Request-Id, то генерируем, чтобы у каждого запроса был уникальный ключ трассировки
            reqId = UUID.randomUUID().toString();

            // В WebFlux запрос immutable, поэтому трансформируем его копию и добавляем заголовок
            ServerHttpRequest mutated = request.mutate()
                    .header(REQ_ID, reqId)
                    .build();

            // Подменяем request в exchange, чтобы downstream сервисы увидели X-Request-Id
            exchange = exchange.mutate().request(mutated).build();
        }

        // Возвращаем этот же requestId в ответ клиенту, чтобы клиент мог логировать/дебажить по одному идентификатору
        exchange.getResponse().getHeaders().add(REQ_ID, reqId);

        // Ничего не блокируем и не меняем маршрутизацию, только обеспечиваем сквозную корреляцию
        return chain.filter(exchange);
    }

    private String firstNonBlank(String v) {
        // Нормализуем значение - пустые строки считаем как отсутствие заголовка
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    @Override
    public int getOrder() {
        // Чем меньше значение, тем раньше выполняется фильтр (важно создать/подхватить X-Request-Id как можно раньше)
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
