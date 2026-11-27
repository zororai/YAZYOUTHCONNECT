package com.yaz.youthconnect.security;

import java.io.IOException;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import com.yaz.youthconnect.users.User;
import com.yaz.youthconnect.users.UserRepository;

import io.jsonwebtoken.JwtException;

/**
 * Port of simplejwt's JWTAuthentication. Like DRF, a bad token is rejected
 * with 401 even on public endpoints; a missing header just means anonymous.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // Swagger UI sends the stored token with every request; don't block the docs on it.
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(PREFIX)) {
            chain.doFilter(request, response);
            return;
        }
        String token = header.substring(PREFIX.length()).trim();
        if (token.isEmpty() || token.contains(" ")) {
            SecurityErrorWriter.write(response, 401,
                    "Authorization header must contain two space-delimited values");
            return;
        }

        Long userId;
        try {
            userId = jwtService.parseUserId(token);
        } catch (JwtException | IllegalArgumentException e) {
            SecurityErrorWriter.write(response, 401, "Your session has expired. Please log in to continue.");
            return;
        }

        Optional<User> user = userRepository.findById(userId);
        if (user.isEmpty()) {
            SecurityErrorWriter.write(response, 401, "User not found");
            return;
        }
        if (!user.get().isActive()) {
            SecurityErrorWriter.write(response, 401, "User is inactive");
            return;
        }

        AuthUser principal = new AuthUser(user.get());
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(auth);
        chain.doFilter(request, response);
    }
}
