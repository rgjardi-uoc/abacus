package com.abacus.budget.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.abacus.budget.domain.BudgetError;
import com.abacus.budget.domain.BudgetException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.servlet.NoHandlerFoundException;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void expiredCallerCredentialsReturnABearerChallenge() {
        ResponseEntity<ApiError> response = handler.handleBudgetException(
                new BudgetException(BudgetError.UNAUTHORIZED, "Authentication is required."));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(response.getBody()).isNotNull().extracting(ApiError::code).isEqualTo("UNAUTHORIZED");
    }

    @Test
    void insufficientPermissionsDoNotRequestAnotherAuthentication() {
        ResponseEntity<ApiError> response = handler.handleBudgetException(
                new BudgetException(BudgetError.FORBIDDEN, "Access is denied."));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getHeaders()).doesNotContainKey(HttpHeaders.WWW_AUTHENTICATE);
        assertThat(response.getBody()).isNotNull().extracting(ApiError::code).isEqualTo("FORBIDDEN");
    }

    @Test
    void securityDenialsDoNotExposePermissionDetails() {
        ResponseEntity<ApiError> response = handler.handleForbidden(
                new AccessDeniedException("private permission details"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isEqualTo(new ApiError("FORBIDDEN", "Access is denied.", null));
    }

    @Test
    void unknownEndpointsReturnAnApiErrorInsteadOfTheFrameworkException() {
        ResponseEntity<ApiError> response = handler.handleMissingEndpoint(
                new NoHandlerFoundException("GET", "/unknown-endpoint", HttpHeaders.EMPTY));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isEqualTo(new ApiError("NOT_FOUND", "Endpoint was not found.", null));
    }

    @Test
    void unsupportedContentTypesAdvertiseTheAcceptedType() {
        ResponseEntity<ApiError> response = handler.handleUnsupportedMediaType(
                new HttpMediaTypeNotSupportedException(MediaType.TEXT_PLAIN, List.of(MediaType.APPLICATION_JSON)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(response.getHeaders().getAccept()).containsExactly(MediaType.APPLICATION_JSON);
        assertThat(response.getBody()).isNotNull().extracting(ApiError::code).isEqualTo("UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void unacceptableResponseTypesReturnAnEmptyBodyWithTheSupportedType() {
        ResponseEntity<Void> response = handler.handleUnacceptableMediaType(
                new HttpMediaTypeNotAcceptableException(List.of(MediaType.APPLICATION_JSON)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_ACCEPTABLE);
        assertThat(response.getHeaders().getAccept()).containsExactly(MediaType.APPLICATION_JSON);
        assertThat(response.getBody()).isNull();
    }

    @Test
    void unexpectedFailuresDoNotExposeInternalDetails() {
        ResponseEntity<ApiError> response = handler.handleUnexpected(
                new IllegalStateException("private database details"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody())
                .isEqualTo(new ApiError("INTERNAL_ERROR", "An unexpected error occurred.", null));
    }
}
