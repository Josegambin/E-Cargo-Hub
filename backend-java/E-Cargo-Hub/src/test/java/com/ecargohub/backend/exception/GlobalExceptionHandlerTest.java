package com.ecargohub.backend.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpInputMessage;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    @Test
    void preservesStatusFromResponseStatusException() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/device-enrollments/claim");

        var response = handler.handleResponseStatus(
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Pairing code is invalid or already used"),
                request);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals(401, response.getBody().get("status"));
        assertEquals("UNAUTHORIZED", response.getBody().get("error"));
        assertEquals("Pairing code is invalid or already used", response.getBody().get("message"));
    }

    @Test
    void reportsUnavailableExternalServicesAs503() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/vehicles/1/commands");

        var response = handler.handleExternalServiceUnavailable(
                new ExternalServiceUnavailableException("GraphHopper routing service is unavailable"), request);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals(503, response.getBody().get("status"));
        assertEquals("SERVICE_UNAVAILABLE", response.getBody().get("error"));
    }

    @Test
    void coversEveryExceptionHandlerAndRequestErrorBranch() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/test");

        assertEquals(HttpStatus.NOT_FOUND,
                handler.handleNotFound(new ResourceNotFoundException("missing"), request).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND,
                handler.handleUnknownEndpoint(mock(NoResourceFoundException.class), request).getStatusCode());
        assertEquals(HttpStatus.CONFLICT,
                handler.handleAlreadyRunning(new VehicleAlreadyRunningException(7L), request).getStatusCode());
        assertEquals(HttpStatus.CONFLICT,
                handler.handleIllegalState(new IllegalStateException("state"), request).getStatusCode());
        assertEquals(HttpStatus.CONFLICT,
                handler.handleDataIntegrity(new DataIntegrityViolationException("data"), request).getStatusCode());

        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "object");
        MethodParameter parameter = mock(MethodParameter.class);
        assertEquals("Validation failed",
                handler.handleValidation(new MethodArgumentNotValidException(parameter, binding), request)
                        .getBody().get("message"));
        binding.addError(new FieldError("object", "name", "required"));
        assertEquals("name: required",
                handler.handleValidation(new MethodArgumentNotValidException(parameter, binding), request)
                        .getBody().get("message"));
        binding.addError(new FieldError("object", "age", "invalid"));
        assertEquals("name: required; age: invalid",
                handler.handleValidation(new MethodArgumentNotValidException(parameter, binding), request)
                        .getBody().get("message"));

        assertEquals("Invalid value for parameter 'id'",
                handler.handleInvalidRequest(new MethodArgumentTypeMismatchException(
                        "bad", Long.class, "id", parameter, new IllegalArgumentException()), request)
                        .getBody().get("message"));
        assertEquals("Required parameter 'id' is missing",
                handler.handleInvalidRequest(new MissingServletRequestParameterException("id", "Long"), request)
                        .getBody().get("message"));
        assertEquals("Required header 'Authorization' is missing",
                handler.handleInvalidRequest(new MissingRequestHeaderException("Authorization", parameter), request)
                        .getBody().get("message"));
        assertEquals("Malformed or unreadable request body",
                handler.handleInvalidRequest(new HttpMessageNotReadableException("bad",
                        mock(HttpInputMessage.class)), request)
                        .getBody().get("message"));

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED,
                handler.handleMethodNotSupported(new HttpRequestMethodNotSupportedException("PATCH"), request)
                        .getStatusCode());
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                handler.handleUnsupportedMediaType(new HttpMediaTypeNotSupportedException("text/plain"), request)
                        .getStatusCode());
        assertEquals(HttpStatus.NOT_ACCEPTABLE,
                handler.handleNotAcceptable(new HttpMediaTypeNotAcceptableException("text/plain"), request)
                        .getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED,
                handler.handleResponseStatus(new ResponseStatusException(HttpStatus.UNAUTHORIZED), request)
                        .getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,
                handler.handleIllegalArg(new IllegalArgumentException("bad"), request).getStatusCode());
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                handler.handleGeneric(new Exception("bad"), request).getStatusCode());
    }
}
