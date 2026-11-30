package tn.esprit.insursmart.gateway.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class ClientFallbackFilter extends OncePerRequestFilter {

    private static final List<String> CLIENT_PATHS =
            List.of("/api/clients");

    private static final String FALLBACK_JSON =
            "{\"message\":\"Service Client temporairement indisponible\",\"degraded\":true}";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return CLIENT_PATHS.stream().noneMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            chain.doFilter(request, new HttpServletResponseWrapper(response) {
                @Override
                public void sendError(int sc) throws IOException {
                    if (!writeFallbackIfGatewayError(response, sc)) super.sendError(sc);
                }

                @Override
                public void sendError(int sc, String msg) throws IOException {
                    if (!writeFallbackIfGatewayError(response, sc)) super.sendError(sc, msg);
                }
            });
        } catch (Exception e) {
            if (response.isCommitted()) throw e;
            writeFallback(response);
        }
    }

    private static boolean writeFallbackIfGatewayError(HttpServletResponse response, int status) throws IOException {
        if (status == 502 || status == 503 || status == 504) {
            writeFallback(response);
            return true;
        }
        return false;
    }

    private static void writeFallback(HttpServletResponse response) throws IOException {
        response.reset();
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(FALLBACK_JSON);
    }
}