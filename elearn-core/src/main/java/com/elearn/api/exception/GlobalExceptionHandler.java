package com.elearn.api.exception;

import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import com.fasterxml.jackson.annotation.JsonInclude;

@ControllerAdvice
public class GlobalExceptionHandler {

  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record ErrorResponse(
    LocalDateTime timestamp,
    String message,
    int status,
    String bbbMessageKey
  ) {}

  @ExceptionHandler(ResourceNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleEntityNotFound(
    RuntimeException ex
  ) {
    return build(ex.getMessage(), HttpStatus.NOT_FOUND, null);
  }

  @ExceptionHandler({
    UsernameOrEmailTakenException.class,
    InvalidCredentialsException.class
  })
  public ResponseEntity<ErrorResponse> handleUniqueFields(
    RuntimeException ex
  ) {
    return build(ex.getMessage(), HttpStatus.CONFLICT, null);
  }

  @ExceptionHandler(BadRequestException.class)
  public ResponseEntity<ErrorResponse> handleBadRequests(
    RuntimeException ex
  ) {
    return build(ex.getMessage(), HttpStatus.BAD_REQUEST, null);
  }

  @ExceptionHandler(BbbIntegrationException.class)
  public ResponseEntity<ErrorResponse> handleBbbError(
    BbbIntegrationException ex
  ) {
    return build(
      ex.getMessage(),
      HttpStatus.BAD_GATEWAY,
      ex.getBbbMessageKey()
    );
  }

  private ResponseEntity<ErrorResponse> build(
    String message,
    HttpStatus status,
    String bbbMessageKey
  ) {
    ErrorResponse body = new ErrorResponse(
      LocalDateTime.now(),
      message,
      status.value(),
      bbbMessageKey
    );
    return new ResponseEntity<>(body, status);
  }
}
