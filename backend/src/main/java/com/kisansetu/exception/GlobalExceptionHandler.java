package com.kisansetu.exception;

import org.apache.catalina.connector.ClientAbortException;
import org.hibernate.exception.JDBCConnectionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorDetails> handleResourceNotFoundException(ResourceNotFoundException ex, WebRequest request) {
        ErrorDetails errorDetails = new ErrorDetails(
                LocalDateTime.now(),
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                ex.getMessage(),
                request.getDescription(false).replace("uri=", "")
        );
        return new ResponseEntity<>(errorDetails, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ErrorDetails> handleBadRequestException(BadRequestException ex, WebRequest request) {
        ErrorDetails errorDetails = new ErrorDetails(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                "Bad Request",
                ex.getMessage(),
                request.getDescription(false).replace("uri=", "")
        );
        return new ResponseEntity<>(errorDetails, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ErrorDetails> handleUnauthorizedException(UnauthorizedException ex, WebRequest request) {
        ErrorDetails errorDetails = new ErrorDetails(
                LocalDateTime.now(),
                HttpStatus.UNAUTHORIZED.value(),
                "Unauthorized",
                ex.getMessage(),
                request.getDescription(false).replace("uri=", "")
        );
        return new ResponseEntity<>(errorDetails, HttpStatus.UNAUTHORIZED);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorDetails> handleAccessDeniedException(AccessDeniedException ex, WebRequest request) {
        ErrorDetails errorDetails = new ErrorDetails(
                LocalDateTime.now(),
                HttpStatus.FORBIDDEN.value(),
                "Forbidden",
                ex.getMessage(),
                request.getDescription(false).replace("uri=", "")
        );
        return new ResponseEntity<>(errorDetails, HttpStatus.FORBIDDEN);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorDetails> handleAuthenticationException(AuthenticationException ex, WebRequest request) {
        String msg = (ex instanceof DisabledException)
                ? "Your account has been deactivated. Please contact KisanSetu Administrator."
                : "Invalid username or password.";
        HttpStatus status = (ex instanceof DisabledException) ? HttpStatus.FORBIDDEN : HttpStatus.UNAUTHORIZED;
        ErrorDetails errorDetails = new ErrorDetails(
                LocalDateTime.now(),
                status.value(),
                status.getReasonPhrase(),
                msg,
                request.getDescription(false).replace("uri=", "")
        );
        return new ResponseEntity<>(errorDetails, status);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationExceptions(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });

        Map<String, Object> response = new HashMap<>();
        response.put("timestamp", LocalDateTime.now());
        response.put("status", HttpStatus.BAD_REQUEST.value());
        response.put("error", "Validation Failed");
        response.put("validationErrors", errors);

        return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
    }

    /**
     * Graceful handler for client-initiated socket aborts / request cancellations (navigation, reload, cancelled fetch).
     * Returns null so Spring MVC does not attempt to write a JSON body onto a closed response socket.
     */
    @ExceptionHandler({ ClientAbortException.class, AsyncRequestTimeoutException.class })
    public ResponseEntity<Void> handleClientAbortException(Exception ex, WebRequest request) {
        String uri = request != null ? request.getDescription(false).replace("uri=", "") : "unknown";
        log.debug("Client connection closed/aborted before response completed for {}: {}", uri, ex.getMessage());
        return null;
    }

    /**
     * Graceful handler for database connection pool exhaustion, timeouts, or temporary DB unavailability.
     */
    @ExceptionHandler({
            CannotCreateTransactionException.class,
            DataAccessResourceFailureException.class,
            QueryTimeoutException.class,
            TransientDataAccessException.class,
            JDBCConnectionException.class
    })
    public ResponseEntity<ErrorDetails> handleDatabaseUnavailable(Exception ex, WebRequest request) {
        String uri = request != null ? request.getDescription(false).replace("uri=", "") : "unknown";
        log.warn("Database connection temporarily unavailable at {}: {}", uri, ex.getMessage());
        ErrorDetails errorDetails = new ErrorDetails(
                LocalDateTime.now(),
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                "Database Temporarily Unavailable",
                "Database connection is temporarily busy or unavailable. Please try again in a moment.",
                uri
        );
        return new ResponseEntity<>(errorDetails, HttpStatus.SERVICE_UNAVAILABLE);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorDetails> handleGlobalException(
            Exception ex,
            WebRequest request,
            HttpServletResponse response) {
        String uri = request != null ? request.getDescription(false).replace("uri=", "") : "unknown";

        if (isClientDisconnectException(ex) || (response != null && response.isCommitted())) {
            log.debug("Ignoring exception after client disconnect or committed response for {}: {}", uri, ex.getMessage());
            return null;
        }

        if (isDatabaseConnectivityIssue(ex)) {
            return handleDatabaseUnavailable(ex, request);
        }

        log.error("Unhandled exception at {}: {}", uri, ex.getMessage(), ex);
        ErrorDetails errorDetails = new ErrorDetails(
                LocalDateTime.now(),
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Internal Server Error",
                ex.getMessage(),
                uri
        );
        return new ResponseEntity<>(errorDetails, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private static boolean isDatabaseConnectivityIssue(Throwable ex) {
        Throwable cur = ex;
        int depth = 0;
        while (cur != null && depth < 12) {
            if (cur instanceof CannotCreateTransactionException
                    || cur instanceof DataAccessResourceFailureException
                    || cur instanceof JDBCConnectionException
                    || cur instanceof SQLException) {
                return true;
            }
            String msg = cur.getMessage() != null ? cur.getMessage().toLowerCase() : "";
            if (msg.contains("hikaripool") || msg.contains("connection is not available")) {
                return true;
            }
            cur = cur.getCause();
            depth++;
        }
        return false;
    }

    public static boolean isClientDisconnectException(Throwable ex) {
        Throwable cur = ex;
        int depth = 0;
        while (cur != null && depth < 12) {
            if (cur instanceof ClientAbortException || cur instanceof AsyncRequestTimeoutException) {
                return true;
            }
            if (cur instanceof IOException) {
                String msg = cur.getMessage() != null ? cur.getMessage().toLowerCase() : "";
                if (msg.contains("connection was aborted")
                        || msg.contains("broken pipe")
                        || msg.contains("connection reset by peer")
                        || msg.contains("forcibly closed by the remote host")) {
                    return true;
                }
            }
            cur = cur.getCause();
            depth++;
        }
        return false;
    }
}
