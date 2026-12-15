package studio.quedena.gqgate.starter.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Authenticates GQ Gate with {@code Authorization: Bearer <token>} by comparing the token's SHA-256 with the
 * configured hash in constant time. Not a component: it only runs inside the GQ Gate chain. Never logs the token.
 */
public class GQGateServiceTokenFilter extends OncePerRequestFilter {
    private final byte[] expectedHash;

    public GQGateServiceTokenFilter(String tokenSha256) {
        byte[] parsed = null;
        if (tokenSha256 != null && tokenSha256.trim().matches("[0-9a-fA-F]{64}")) {
            parsed = HexFormat.of().parseHex(tokenSha256.trim().toLowerCase(Locale.ROOT));
        }
        this.expectedHash = parsed;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (expectedHash != null && header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            if (!token.isEmpty() && MessageDigest.isEqual(expectedHash, sha256(token))) {
                var authentication = new UsernamePasswordAuthenticationToken("gqgate", null,
                        List.of(new SimpleGrantedAuthority("ROLE_GQGATE")));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }
        chain.doFilter(request, response);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
