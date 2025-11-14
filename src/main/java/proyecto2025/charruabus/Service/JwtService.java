package proyecto2025.charruabus.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import proyecto2025.charruabus.Constants.ApplicationConstants;
import proyecto2025.charruabus.Model.Usuario;
import proyecto2025.charruabus.Repository.TokenRepository;
import proyecto2025.charruabus.Type.TipoDispositivo;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class JwtService {
    private final TokenRepository tokenRepository;

    @Value("${application.security.jwt.secret-key}")
    private String secretKey;

    @Value("${application.security.jwt.expiration}")
    private long jwtExpiration;

    @Value("${application.security.jwt.refresh-token.expiration}")
    private long jwtRefreshTokenExpiration;

    public String generateToken(Usuario user, TipoDispositivo tipoDispositivo) {
        return buildToken(user, jwtExpiration, tipoDispositivo);
    }

    public String generateRefreshToken(Usuario user, TipoDispositivo tipoDispositivo) {
        return buildToken(user, jwtRefreshTokenExpiration, tipoDispositivo);
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public boolean isValid(String token, UserDetails user) {
        String username = extractUsername(token);

        boolean validToken = tokenRepository
                .findByToken(token)
                .map(t -> !t.isRevocado())
                .orElse(false);

        return (username.equals(user.getUsername())) && !isTokenExpired(token) && validToken;
    }

    public boolean isValidGeneral(String token) {
        String authHeader =token;
        token = authHeader.substring(7);
        String username = extractUsername(token);

        boolean validToken = tokenRepository
                .findByToken(token)
                .map(t -> !t.isRevocado())
                .orElse(false);

        return (!isTokenExpired(token) && validToken);
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> resolver) {
        Claims claims = extractAllClaims(token);
        return resolver.apply(claims);
    }

    public String extractDevice(String token) {
        Claims claims = extractAllClaims(token);
        return (String) claims.get("tipoDispositivo");
    }

    public Long extractId(String token) {
        Claims claims = extractAllClaims(token);
        Object idObject = claims.get("id");

        if (idObject instanceof Long) {
            return (Long) idObject;
        } else if (idObject instanceof Integer) {
            return ((Integer) idObject).longValue();
        } else if (idObject instanceof String) {
            return Long.parseLong((String) idObject);
        } else {
            throw new IllegalArgumentException("El ID no es un tipo válido para conversión a Long");
        }
    }

    protected Claims extractAllClaims(String token) {
        return Jwts
                .parser()
                .verifyWith(getSigninKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private String buildToken(Usuario user, long expiration, TipoDispositivo tipoDispositivo) {
        return Jwts
                .builder()
                .subject(user.getUsername())
                .issuer(ApplicationConstants.JWT_ISSUER)
                .claim("id", user.getId().toString())
                .claim("name", user.getNombre() + ' ' + user.getApellido())
                .claim("role", user.getRol().toString())
                .claim("tipoDispositivo", tipoDispositivo.name())
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(getSigninKey())
                .compact();
    }

    private SecretKey getSigninKey() {
        byte[] keyBytes = Decoders.BASE64URL.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
