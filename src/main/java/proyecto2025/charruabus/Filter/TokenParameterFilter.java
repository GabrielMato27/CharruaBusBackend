package proyecto2025.charruabus.Filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class TokenParameterFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String requestPath = request.getRequestURI();
        String method = request.getMethod();

        System.out.println("TokenParameterFilter: Procesando " + method + " " + requestPath);

        // Solo aplicar este filtro a los endpoints de PDF con GET
        if ("GET".equals(method) && requestPath.contains("/pdf")) {
            String token = request.getParameter("token");

            System.out.println("Token del parámetro: " + (token != null ? "Presente" : "Ausente"));

            if (token != null && !token.trim().isEmpty()) {
                // Crear un wrapper que agregue el header Authorization
                HttpServletRequestWrapper wrappedRequest = new HttpServletRequestWrapper(request) {
                    private final Map<String, String> customHeaders = new HashMap<>();

                    {
                        customHeaders.put("Authorization", "Bearer " + token);
                    }

                    @Override
                    public String getHeader(String name) {
                        // Si es el header Authorization, devolver el token
                        String customHeader = customHeaders.get(name);
                        if (customHeader != null) {
                            System.out.println("Agregando header Authorization desde token del parámetro");
                            return customHeader;
                        }
                        return super.getHeader(name);
                    }

                    @Override
                    public Enumeration<String> getHeaders(String name) {
                        String customHeader = customHeaders.get(name);
                        if (customHeader != null) {
                            return Collections.enumeration(Collections.singletonList(customHeader));
                        }
                        return super.getHeaders(name);
                    }

                    @Override
                    public Enumeration<String> getHeaderNames() {
                        // Combinar headers originales con los custom
                        Map<String, String> allHeaders = new HashMap<>();

                        // Agregar headers originales
                        Enumeration<String> originalNames = super.getHeaderNames();
                        while (originalNames.hasMoreElements()) {
                            String name = originalNames.nextElement();
                            allHeaders.put(name, super.getHeader(name));
                        }

                        // Agregar headers custom
                        allHeaders.putAll(customHeaders);

                        return Collections.enumeration(allHeaders.keySet());
                    }
                };

                System.out.println("Reenviando request con header Authorization agregado");
                filterChain.doFilter(wrappedRequest, response);
                return;
            } else {
                System.out.println("No hay token en parámetro, continuando con request original");
            }
        }

        filterChain.doFilter(request, response);
    }
}