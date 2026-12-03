package com.dorm.informationsystem.security;

import com.dorm.informationsystem.entity.AppUser;
import com.dorm.informationsystem.repository.AppUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/** Checks the JWT in the cookie, checks the user in the database and sets up the session. */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AppUserRepository userRepository;

    public JwtAuthFilter(JwtService jwtService, AppUserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String token = readToken(request);
        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                Jwt jwt = jwtService.parse(token);
                Long userId = Long.valueOf(jwt.getSubject());
                Number version = jwt.getClaim("ver");

                AppUser u = userRepository.findById(userId).orElse(null);
                // the account still exists, has a password and the token is not older than a logout / reset
                boolean valid = u != null
                        && u.getPasswordHash() != null
                        && version != null
                        && version.intValue() == u.getTokenVersion();
                if (valid) {
                    AuthUser principal = new AuthUser(u.getId(), u.getEmail(), u.getRole());
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(principal, null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name())));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (JwtException | ClassCastException | NumberFormatException ignored) {
                // invalid token: the request continues without a user, a protected endpoint answers 401
            }
        }
        chain.doFilter(request, response);
    }

    private String readToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if (AuthCookieService.NAME.equals(c.getName()) && !c.getValue().isBlank()) return c.getValue();
        }
        return null;
    }
}