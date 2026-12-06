package com.toonlira.infrastructure.security.jwt;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import com.toonlira.application.auth.port.TokenPort;
import com.toonlira.application.user.port.UserRepositoryPort;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Filtro que intercepta requisições HTTP, extrai o token JWT do header
 * Authorization e configura o SecurityContext se o token for válido.
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final TokenPort tokenPort;
    private final UserRepositoryPort users;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String token = extractToken(request);

        if (token != null) {
            tokenPort.readAccessToken(token)
                    .filter(identity -> users.acceptsAccessToken(identity.userId(), identity.generation()))
                    .ifPresent(identity -> authenticate(request, identity));
        }

        filterChain.doFilter(request, response);
    }

    private void authenticate(HttpServletRequest request, TokenPort.AccessIdentity identity) {
        String authority = "ROLE_" + (identity.role() != null ? identity.role().toUpperCase() : "USER");
        var authorities = List.of(new SimpleGrantedAuthority(authority));
        var authentication = new UsernamePasswordAuthenticationToken(identity.userId(), identity.email(), authorities);

        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");

        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }

        return null;
    }
}
