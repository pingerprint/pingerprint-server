package org.sopt.pingerprint.global.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.sopt.pingerprint.global.common.code.ErrorCode;
import org.sopt.pingerprint.global.common.code.GlobalErrorCode;
import org.sopt.pingerprint.global.common.response.BaseResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.stereotype.Controller;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingRequestCookieException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingRequestValueException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final String MISSING_VALUE_MESSAGE = "필수 요청 값입니다.";
  private static final String INVALID_FORMAT_MESSAGE = "요청 값의 형식이 올바르지 않습니다.";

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
    // 클래스에 붙인 검증처럼 특정 필드에 속하지 않는 오류는 객체 이름을 키로 쓴다.
    e.getGlobalErrors()
        .forEach(error -> errors.putIfAbsent(error.getObjectName(), error.getDefaultMessage()));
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

  /**
   * {@code @Validated}를 붙인 클래스나 엔티티의 검증 실패.
   *
   * <p>컨트롤러로 들어온 값이 잘못된 경우만 클라이언트 오류이고, 서비스나 엔티티에서 발생했다면 서버 오류다.
   */
  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<?> handleConstraintViolation(
      ConstraintViolationException e, HttpServletRequest request) {
    Set<ConstraintViolation<?>> violations = e.getConstraintViolations();
    if (CollectionUtils.isEmpty(violations)
        || !violations.stream().allMatch(this::isControllerParameterViolation)) {
      return handleUnexpectedException(e, request);
    }

    logClientError(e, request);
    Map<String, String> errors = new LinkedHashMap<>();
    violations.forEach(
        violation ->
            errors.putIfAbsent(
                StringUtils.unqualify(violation.getPropertyPath().toString()),
                violation.getMessage()));
    return invalidRequest(errors);
  }

  /** 필수 파라미터, 헤더, 쿠키, 경로 변수가 없는 경우. */
  @ExceptionHandler(MissingRequestValueException.class)
  public ResponseEntity<?> handleMissingRequestValue(
      MissingRequestValueException e, HttpServletRequest request) {
    // 경로 변수가 변환 전부터 없으면 @PathVariable 이름이 URL과 다른 서버 코드의 문제다.
    if (e instanceof MissingPathVariableException && !e.isMissingAfterConversion()) {
      return handleUnexpectedException(e, request);
    }

    logClientError(e, request);
    String name =
        switch (e) {
          case MissingServletRequestParameterException ex -> ex.getParameterName();
          case MissingRequestHeaderException ex -> ex.getHeaderName();
          case MissingRequestCookieException ex -> ex.getCookieName();
          case MissingPathVariableException ex -> ex.getVariableName();
          default -> null;
        };
    return name == null
        ? failure(GlobalErrorCode.INVALID_REQUEST)
        : invalidRequest(Map.of(name, MISSING_VALUE_MESSAGE));
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<BaseResponse<Map<String, String>>> handleTypeMismatch(
      MethodArgumentTypeMismatchException e, HttpServletRequest request) {
    logClientError(e, request);
    return invalidRequest(Map.of(e.getName(), INVALID_FORMAT_MESSAGE));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<BaseResponse<Void>> handleMessageNotReadable(
      HttpMessageNotReadableException e, HttpServletRequest request) {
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

  private boolean isControllerParameterViolation(ConstraintViolation<?> violation) {
    return violation.getExecutableParameters() != null
        && AnnotatedElementUtils.hasAnnotation(violation.getRootBeanClass(), Controller.class);
  }

  /** 타입 변환 실패의 기본 메시지에는 내부 클래스명이 담기므로 응답에 노출하지 않는다. */
  private String toMessage(FieldError error) {
    return error.isBindingFailure() ? INVALID_FORMAT_MESSAGE : error.getDefaultMessage();
  }

  /** 예외 메시지에는 사용자가 입력한 값이 담길 수 있어 예외 종류만 남긴다. */
  private void logClientError(Exception e, HttpServletRequest request) {
    log.warn(
        "[{}] {} {}", e.getClass().getSimpleName(), request.getMethod(), request.getRequestURI());
  }
}
