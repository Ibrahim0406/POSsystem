package pl.com.possystem.config;


import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.stereotype.Component;
import pl.com.possystem.domain.AccountStatus;
import pl.com.possystem.domain.StoreStatus;
import pl.com.possystem.domain.UserRole;
import pl.com.possystem.entity.User;
import pl.com.possystem.repository.UserRepository;
import pl.com.possystem.repository.StoreRepository;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.util.Collections;

@Component
public class JWTValidator extends OncePerRequestFilter {

    private final SecretKey key;
    private final UserRepository userRepository;
    private final StoreRepository storeRepository;

    public JWTValidator(
            @Value("${jwt.secret}") String jwtSecret,
            UserRepository userRepository,
            StoreRepository storeRepository) {
        this.key = Keys.hmacShaKeyFor(jwtSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        this.userRepository = userRepository;
        this.storeRepository = storeRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String jwt = request.getHeader(JwtConstant.JWT_HEADER);

        if (jwt != null) {
            try {
                jwt = jwt.substring(7);
                Claims claims = Jwts.parser()
                        .verifyWith(key)
                        .build()
                        .parseSignedClaims(jwt)
                        .getPayload();

                String email = String.valueOf(claims.get("email"));
                User user = userRepository.findWithTenantByEmail(email);
                if (user == null || user.getStatus() != AccountStatus.ACTIVE || !user.isEmailVerified()) {
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Account is unavailable");
                    return;
                }
                Object tokenVersion = claims.get("credentialVersion");
                int credentialVersion = tokenVersion instanceof Number number ? number.intValue() : 0;
                if (credentialVersion != user.getCredentialVersion()) {
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Token is no longer valid");
                    return;
                }
                if (user.getRole() != UserRole.ROLE_ADMIN) {
                    var store = user.getStore() != null
                            ? user.getStore()
                            : user.getBranch() == null ? null : user.getBranch().getStore();
                    if (store == null && user.getRole() == UserRole.ROLE_STORE_ADMIN) {
                        store = storeRepository.findByStoreAdminId(user.getId());
                    }
                    if (store != null && (store.getStatus() == StoreStatus.BLOCKED
                            || store.getStatus() == StoreStatus.SUSPENDED)) {
                        response.sendError(HttpServletResponse.SC_FORBIDDEN, "Store is unavailable");
                        return;
                    }
                }
                GrantedAuthority authority = new SimpleGrantedAuthority(user.getRole().name());
                Authentication auth = new UsernamePasswordAuthenticationToken(
                        email, null, Collections.singletonList(authority));

                SecurityContextHolder.getContext().setAuthentication(auth);

            } catch (Exception exception) {
                SecurityContextHolder.clearContext();
                if (!response.isCommitted()) {
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid token");
                }
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}