package org.common;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;

import java.io.IOException;
import java.util.UUID;

public class CorrelationIdFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req  = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        String requestId = trimToNull(req.getHeader(Headers.X_REQUEST_ID));
        if (requestId == null) {
            requestId = UUID.randomUUID().toString();
        }
        String bookingId = trimToNull(req.getHeader(Headers.X_BOOKING_ID));

        MDC.put(LogKeys.REQUEST_ID, requestId);
        if (bookingId != null) {
            MDC.put(LogKeys.BOOKING_ID, bookingId);
        }

        try {
            // отдадим клиенту X-Request-Id для корреляции
            res.setHeader(Headers.X_REQUEST_ID, requestId);
            chain.doFilter(request, response);
        } finally {
            MDC.remove(LogKeys.REQUEST_ID);
            MDC.remove(LogKeys.BOOKING_ID);
        }
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}

