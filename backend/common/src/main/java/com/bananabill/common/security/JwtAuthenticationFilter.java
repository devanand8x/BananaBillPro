package com.bananabill.common.security;

import com.bananabill.common.model.User;
import com.bananabill.common.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import jakarta.servlet.http.Cookie;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtTokenProvider tokenProvider;
    private final UserRepository userRepository;
    private final TokenBlacklistService blacklistService;

    public JwtAuthenticationFilter(JwtTokenProvider tokenProvider, UserRepository userRepository,
            TokenBlacklistService blacklistService) {
        this.tokenProvider = tokenProvider;
        this.userRepository = userRepository;
        this.blacklistService = blacklistService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        try {
            String jwt = getJwtFromRequest(request);

            if (StringUtils.hasText(jwt) && tokenProvider.validateToken(jwt)) {
                // SECURITY: Check if token is blacklisted (logout)
                String jti = tokenProvider.getJtiFromToken(jwt);
                if (blacklistService.isBlacklisted(jti)) {
                    logger.warn("Attempt to use blacklisted token: {}", jti);
                    filterChain.doFilter(request, response);
                    return;
                }
                // SECURITY: Only accept ACCESS tokens, not REFRESH tokens
                String tokenType = tokenProvider.getTokenType(jwt);
                if (!"ACCESS".equals(tokenType)) {
                    logger.warn("Attempt to use non-ACCESS token for authentication");
                    filterChain.doFilter(request, response);
                    return;
                }

                // PERFORMANCE: Extract user info from JWT claims instead of DB query
                // This eliminates 1 MongoDB round-trip per API request!
                String mobileNumber = tokenProvider.getMobileNumberFromToken(jwt);
                String userId = tokenProvider.getUserIdFromToken(jwt);
                List<String> roles = tokenProvider.getRolesFromToken(jwt);

                if (userId != null && mobileNumber != null) {
                    // Build a lightweight User object from JWT claims (no DB hit!)
                    String name = tokenProvider.getNameFromToken(jwt);
                    User user = new User();
                    user.setId(userId);
                    user.setName(name);
                    user.setMobileNumber(mobileNumber);
                    user.setRoles(roles != null ? roles : Collections.singletonList("USER"));

                    List<SimpleGrantedAuthority> authorities = user.getRoles().stream()
                            .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                            .collect(Collectors.toList());

                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(user,
                            null, authorities);
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        } catch (Exception ex) {
            logger.error("Could not set user authentication in security context", ex);
            // Don't block request - authentication will fail naturally if required
        }

        filterChain.doFilter(request, response);
    }

    private String getJwtFromRequest(HttpServletRequest request) {
        // 1. Try to get from Cookies (preferred for security)
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("accessToken".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }

        // 2. Fallback to Authorization header
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
