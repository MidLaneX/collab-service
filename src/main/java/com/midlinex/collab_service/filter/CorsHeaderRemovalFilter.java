package com.midlinex.collab_service.filter;

import java.io.IOException;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;

/**
 * Filter to remove CORS headers from WebSocket endpoints
 * since API Gateway handles all CORS
 */
@Component
@Order(Integer.MIN_VALUE) // Execute this filter first
public class CorsHeaderRemovalFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        
        // Only apply to WebSocket endpoints
        if (httpRequest.getRequestURI().startsWith("/ws")) {
            // Wrap the response to intercept header setting
            CorsHeaderRemovingResponseWrapper wrappedResponse = 
                new CorsHeaderRemovingResponseWrapper(httpResponse);
            chain.doFilter(request, wrappedResponse);
        } else {
            chain.doFilter(request, response);
        }
    }
    
    /**
     * Response wrapper that prevents CORS headers from being set
     */
    private static class CorsHeaderRemovingResponseWrapper extends HttpServletResponseWrapper {
        
        public CorsHeaderRemovingResponseWrapper(HttpServletResponse response) {
            super(response);
        }
        
        @Override
        public void setHeader(String name, String value) {
            if (!isCorsHeader(name)) {
                super.setHeader(name, value);
            }
        }
        
        @Override
        public void addHeader(String name, String value) {
            if (!isCorsHeader(name)) {
                super.addHeader(name, value);
            }
        }
        
        private boolean isCorsHeader(String headerName) {
            return headerName != null && (
                headerName.equalsIgnoreCase("Access-Control-Allow-Origin") ||
                headerName.equalsIgnoreCase("Access-Control-Allow-Credentials") ||
                headerName.equalsIgnoreCase("Access-Control-Allow-Methods") ||
                headerName.equalsIgnoreCase("Access-Control-Allow-Headers") ||
                headerName.equalsIgnoreCase("Access-Control-Expose-Headers") ||
                headerName.equalsIgnoreCase("Access-Control-Max-Age")
            );
        }
    }
}
