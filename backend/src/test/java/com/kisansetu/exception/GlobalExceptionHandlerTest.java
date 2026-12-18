package com.kisansetu.exception;

import org.apache.catalina.connector.ClientAbortException;
import org.hibernate.exception.JDBCConnectionException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.context.request.ServletWebRequest;

import java.io.IOException;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    @Test
    void suppressesJsonWriteOnClientAbortAndDisconnectIOException() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        ServletWebRequest req = new ServletWebRequest(new MockHttpServletRequest("GET", "/api/v1/market/analysis"));
        MockHttpServletResponse res = new MockHttpServletResponse();

        ResponseEntity<Void> directAbort = handler.handleClientAbortException(
                new ClientAbortException(new IOException("An established connection was aborted by the software in your host machine")), req);
        assertNull(directAbort);

        ResponseEntity<ErrorDetails> wrappedAbort = handler.handleGlobalException(
                new RuntimeException("Wrapper", new ClientAbortException("Broken pipe")), req, res);
        assertNull(wrappedAbort);

        ResponseEntity<ErrorDetails> ioAbort = handler.handleGlobalException(
                new IOException("An established connection was aborted by the software in your host machine"), req, res);
        assertNull(ioAbort);
    }

    @Test
    void preservesInternalServerErrorForGenuineApplicationFailure() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        ServletWebRequest req = new ServletWebRequest(new MockHttpServletRequest("GET", "/api/v1/farmer/farm"));
        MockHttpServletResponse res = new MockHttpServletResponse();

        ResponseEntity<ErrorDetails> resp = handler.handleGlobalException(
                new IllegalStateException("Unexpected database constraint failure"), req, res);

        assertNotNull(resp);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals("Unexpected database constraint failure", resp.getBody().getMessage());
    }

    @Test
    void returnsServiceUnavailableForDatabasePoolTimeout() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        ServletWebRequest req = new ServletWebRequest(new MockHttpServletRequest("GET", "/api/v1/market/analysis"));

        CannotCreateTransactionException ex = new CannotCreateTransactionException(
                "Could not open JPA EntityManager for transaction",
                new JDBCConnectionException("HikariPool-KisanSetu - Connection is not available, request timed out after 10000ms",
                        new SQLException("Connection timeout")));

        ResponseEntity<ErrorDetails> resp = handler.handleDatabaseUnavailable(ex, req);
        assertNotNull(resp);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals("Database Temporarily Unavailable", resp.getBody().getError());
    }
}

