package org.sopt.pingerprint.global.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.sopt.pingerprint.global.common.code.ErrorCode;
import org.sopt.pingerprint.global.common.code.GlobalErrorCode;
import org.sopt.pingerprint.global.common.response.BaseResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(BaseException.class)
  public ResponseEntity<BaseResponse<Void>> handleBaseException(
      BaseException e, HttpServletRequest request) {
    ErrorCode errorCode = e.getErrorCode();
    if (errorCode.getHttpStatus().is5xxServerError()) {
      log.error(
          "[BaseException] {} {} code={}",
          request.getMethod(),
          request.getRequestURI(),
          errorCode.getCode(),
          e);
    } else {
      log.warn(
          "[BaseException] {} {} code={}, message={}",
          request.getMethod(),
          request.getRequestURI(),
          errorCode.getCode(),
          e.getMessage());
    }
    return failure(errorCode);
  }

  /** {@code @RequestBody}, {@code @ModelAttribute} 객체의 검증 실패. */
  @ExceptionHandler(BindException.class)
  public ResponseEntity<BaseResponse<Map<String, String>>> handleBindException(
      BindException e, HttpServletRequest request) {
    logClientError(e, request);
    Map<String, String> errors = new LinkedHashMap<>();
    e.getFieldErrors().forEach(error -> errors.putIfAbsent(error.getField(), toMessage(error)));
    return invalidRequest(errors);
  }

  /** {@code @RequestParam}, {@code @PathVariable} 등 메서드 파라미터의 검증 실패. */
  @ExceptionHandler(HandlerMethodValidationException.class)
  public ResponseEntity<?> handleMethodValidation(
      HandlerMethodValidationException e, HttpServletRequest request) {
    // 반환값 검증 실패는 클라이언트가 아니라 서버의 문제다.
    if (e.isForReturnValue()) {
      return handleUnexpectedException(e, request);
    }

    logClientError(e, request);
    Map<String, String> errors = new LinkedHashMap<>();
    e.getParameterValidationResults()
        .forEach(
            result ->
                result
                    .getResolvableErrors()
                    .forEach(
                        error -> {
                          if (error instanceof FieldError fieldError) {
                            errors.putIfAbsent(fieldError.getField(), toMessage(fieldError));
                          } else {
                            errors.putIfAbsent(
                                result.getMethodParameter().getParameterName(),
                                error.getDefaultMessage());
                          }
                        }));
    return invalidRequest(errors);
  }

  @ExceptionHandler({
    ConstraintViolationException.class,
    HttpMessageNotReadableException.class,
    MethodArgumentTypeMismatchException.class,
    MissingRequestHeaderException.class,
    MissingServletRequestParameterException.class
  })
  public ResponseEntity<BaseResponse<Void>> handleInvalidRequest(
      Exception e, HttpServletRequest request) {
    logClientError(e, request);
    return failure(GlobalErrorCode.INVALID_REQUEST);
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<BaseResponse<Void>> handleNoResourceFound(
      NoResourceFoundException e, HttpServletRequest request) {
    logClientError(e, request);
    return failure(GlobalErrorCode.RESOURCE_NOT_FOUND);
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<BaseResponse<Void>> handleMethodNotSupported(
      HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
    logClientError(e, request);
    return failure(GlobalErrorCode.METHOD_NOT_ALLOWED);
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<BaseResponse<Void>> handleMediaTypeNotSupported(
      HttpMediaTypeNotSupportedException e, HttpServletRequest request) {
    logClientError(e, request);
    return failure(GlobalErrorCode.UNSUPPORTED_MEDIA_TYPE);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<BaseResponse<Void>> handleUnexpectedException(
      Exception e, HttpServletRequest request) {
    log.error("[UnexpectedException] {} {}", request.getMethod(), request.getRequestURI(), e);
    return failure(GlobalErrorCode.INTERNAL_SERVER_ERROR);
  }

  private ResponseEntity<BaseResponse<Void>> failure(ErrorCode errorCode) {
    return ResponseEntity.status(errorCode.getHttpStatus()).body(BaseResponse.failure(errorCode));
  }

  private ResponseEntity<BaseResponse<Map<String, String>>> invalidRequest(
      Map<String, String> errors) {
    ErrorCode errorCode = GlobalErrorCode.INVALID_REQUEST;
    return ResponseEntity.status(errorCode.getHttpStatus())
        .body(BaseResponse.failure(errorCode, errors));
  }

  /** 타입 변환 실패의 기본 메시지에는 내부 클래스명이 담기므로 응답에 노출하지 않는다. */
  private String toMessage(FieldError error) {
    return error.isBindingFailure() ? "요청 값의 형식이 올바르지 않습니다." : error.getDefaultMessage();
  }

  /** 예외 메시지에는 사용자가 입력한 값이 담길 수 있어 예외 종류만 남긴다. */
  private void logClientError(Exception e, HttpServletRequest request) {
    log.warn(
        "[{}] {} {}", e.getClass().getSimpleName(), request.getMethod(), request.getRequestURI());
  }
}
