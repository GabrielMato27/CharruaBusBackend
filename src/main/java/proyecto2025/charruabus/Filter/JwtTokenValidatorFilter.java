package proyecto2025.charruabus.Filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import proyecto2025.charruabus.Model.Usuario;
import proyecto2025.charruabus.Repository.UsuarioRepository;
import proyecto2025.charruabus.Service.JwtService;
import proyecto2025.charruabus.Service.UsuarioDetailsService;

import java.io.IOException;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class JwtTokenValidatorFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UsuarioDetailsService usuarioService;
    private final UsuarioRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        if(authHeader == null || !authHeader.startsWith("Bearer ")) { //Verificación del encabezado de autorización
            filterChain.doFilter(request,response);
            return;
        }

        try {
            String token = authHeader.substring(7); //Extracción del token JWT
            String username = jwtService.extractUsername(token);
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

            if (username == null || authentication != null) {
                filterChain.doFilter(request, response);
                return;
            }

            UserDetails userDetails = usuarioService.loadUserByUsername(username);

            if(jwtService.isValid(token, userDetails)) {
                final Optional<Usuario> user = userRepository.findByEmailAndActivoTrue(username);

                if (user.isPresent() && user.get().isActivo()) {
                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                            userDetails, null, userDetails.getAuthorities()
                    );
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                }
            }
        } catch (io.jsonwebtoken.ExpiredJwtException eje) {
            // token expirado → tratar como no autenticado
        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException anyJwtError) {
            // cualquier otro error de JWT → idem
        }

        filterChain.doFilter(request, response);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getServletPath();
        return path.startsWith("/auth/");
    }
}
