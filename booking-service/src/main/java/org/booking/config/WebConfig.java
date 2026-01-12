package org.booking.config;

import org.common.CorrelationIdFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration
public class WebConfig {

    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {

        // Регистрируем servlet Filter вручную (через FilterRegistrationBean),
        // чтобы фильтр точно работал в booking-service и выполнялся самым первым
        FilterRegistrationBean<CorrelationIdFilter> bean =
                new FilterRegistrationBean<>(new CorrelationIdFilter());

        // Ставим самый высокий приоритет,
        // чтобы X-Request-Id был создан/прочитан до логики контроллеров и до других фильтров
        bean.setOrder(Ordered.HIGHEST_PRECEDENCE);

        // Вешаем на все URL, чтобы любой запрос в сервисе получил корреляционный requestId
        bean.addUrlPatterns("/*");

        return bean;
    }
}
