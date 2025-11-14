package proyecto2025.charruabus.Config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.web.cors.CorsConfiguration;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Filter.TokenParameterFilter;
import proyecto2025.charruabus.Service.UsuarioDetailsService;
import proyecto2025.charruabus.Util.ConfigUtils;

import java.util.Arrays;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {
    private final UsuarioDetailsService usuarioService;
    private final JwtTokenValidatorFilter jwtAuthFilter;
    private final TokenParameterFilter tokenParameterFilter;
    private final CustomLogoutHandler logoutHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        CorsConfiguration corsConfig = new CorsConfiguration();
        corsConfig.applyPermitDefaultValues();
        corsConfig.setAllowedOrigins(Arrays.asList(
                ConfigUtils.get("BASE_URL"),
                ConfigUtils.get("URL_FRONT"),
                "smtp.gmail.com"
        ));
        corsConfig.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        corsConfig.setAllowedHeaders(Arrays.asList("*"));
        corsConfig.setAllowCredentials(true);

        return http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(cors -> cors.configurationSource(request -> corsConfig))
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/**","/v3/**", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/webhooks/**", "/redirect-pago/**")
                        .permitAll()
                        .requestMatchers("/usuarios/**").hasAnyRole("VENDEDOR", "CLIENTE", "ADMIN")
                        .requestMatchers("/configuraciones/**").hasAnyRole("VENDEDOR", "CLIENTE", "ADMIN")
                        .requestMatchers("/localidades/**").hasAnyRole("VENDEDOR", "CLIENTE")
                        .requestMatchers("/omnibus/**").hasRole("VENDEDOR")
                        .requestMatchers("/mantenimientos/**").hasRole("VENDEDOR")
                        .requestMatchers("/compra/**").hasAnyRole("VENDEDOR", "CLIENTE")
                        .requestMatchers("/pasaje/**").hasAnyRole("VENDEDOR", "CLIENTE")
                        .requestMatchers("/movimiento-omnibus/**").hasRole("VENDEDOR")
                        .requestMatchers("/viajes/**").hasAnyRole("VENDEDOR", "CLIENTE")
                        .requestMatchers("/notificaciones/stream").permitAll()
                        .requestMatchers("/notificaciones/pendientes/count").hasRole("CLIENTE")
                        .requestMatchers("/notificaciones/marcar-leidas").hasRole("CLIENTE")
                        .requestMatchers("/notificaciones/all").hasRole("CLIENTE")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(tokenParameterFilter, LogoutFilter.class)
                .addFilterAfter(jwtAuthFilter, TokenParameterFilter.class)
                .userDetailsService(usuarioService)
                .logout(logout -> logout
                        .logoutUrl("/auth/logout")
                        .addLogoutHandler(logoutHandler)
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.OK))
                        .invalidateHttpSession(true)
                )
                .exceptionHandling(e -> e
                        .accessDeniedHandler((request, response, accessDeniedException) -> response.setStatus(403))
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                )
                .build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}