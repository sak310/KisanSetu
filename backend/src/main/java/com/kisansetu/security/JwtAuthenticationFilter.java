package com.kisansetu.security;

import org.hibernate.exception.JDBCConnectionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private CustomUserDetailsService customUserDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String jwt = getJwtFromRequest(request);

            if (StringUtils.hasText(jwt) && tokenProvider.validateToken(jwt)) {
                Long userId = tokenProvider.getUserIdFromJWT(jwt);

                UserDetails userDetails = customUserDetailsService.loadUserById(userId);
                if (userDetails.isEnabled()) {
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        } catch (UsernameNotFoundException ex) {
            logger.warn("Ignoring stale/unrecognized JWT token subject: " + ex.getMessage());
        } catch (CannotCreateTransactionException | DataAccessException | JDBCConnectionException ex) {
            logger.warn("Database connection temporarily unavailable during JWT authentication for "
                    + request.getRequestURI() + ": " + ex.getMessage());
            SecurityContextHolder.clearContext();
            if (!response.isCommitted()) {
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"status\":503,\"error\":\"Service Unavailable\",\"temporary\":true,"
                        + "\"message\":\"Database connection is temporarily busy or unavailable. Please try again shortly.\"}");
            }
            return;
        } catch (Exception ex) {
            if (isDatabaseConnectionFailure(ex)) {
                logger.warn("Database connection failure during JWT filter for "
                        + request.getRequestURI() + ": " + ex.getMessage());
                SecurityContextHolder.clearContext();
                if (!response.isCommitted()) {
                    response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"status\":503,\"error\":\"Service Unavailable\",\"temporary\":true,"
                            + "\"message\":\"Database connection is temporarily busy or unavailable. Please try again shortly.\"}");
                }
                return;
            }
            logger.error("Could not set user authentication in security context", ex);
        }

        filterChain.doFilter(request, response);
    }

    private boolean isDatabaseConnectionFailure(Throwable ex) {
        Throwable cur = ex;
        int depth = 0;
        while (cur != null && depth < 10) {
            if (cur instanceof CannotCreateTransactionException
                    || cur instanceof DataAccessException
                    || cur instanceof JDBCConnectionException
                    || cur instanceof SQLException) {
                return true;
            }
            String msg = cur.getMessage() != null ? cur.getMessage().toLowerCase() : "";
            if (msg.contains("hikaripool") || msg.contains("connection is not available")
                    || msg.contains("timed out") && msg.contains("connection")) {
                return true;
            }
            cur = cur.getCause();
            depth++;
        }
        return false;
    }

    private String getJwtFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}

