package org.sopt.pingerprint.global.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.sopt.pingerprint.global.common.code.ErrorCode;
import org.sopt.pingerprint.global.common.code.GlobalErrorCode;
import org.sopt.pingerprint.global.common.response.BaseResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.stereotype.Controller;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.MissingRequestCookieException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingRequestValueException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.databind.exc.MismatchedInputException;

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

  @ExceptionHandler(BindException.class)
  public ResponseEntity<BaseResponse<Map<String, String>>> handleBindException(
      BindException e, HttpServletRequest request) {
    logClientError(e, request);
    Map<String, String> errors = new LinkedHashMap<>();
    e.getFieldErrors().forEach(error -> errors.putIfAbsent(error.getField(), toMessage(error)));
    // 특정 필드에 속하지 않는 오류는 객체 이름을 키로 사용
    e.getGlobalErrors()
        .forEach(error -> errors.putIfAbsent(error.getObjectName(), error.getDefaultMessage()));
    return invalidRequest(errors);
  }

  @ExceptionHandler(HandlerMethodValidationException.class)
  public ResponseEntity<?> handleMethodValidation(
      HandlerMethodValidationException e, HttpServletRequest request) {
    // 반환값 검증 실패는 서버 오류
    if (e.isForReturnValue()) {
      return serverError(e, request);
    }

    logClientError(e, request);
    Map<String, String> errors = new LinkedHashMap<>();
    e.getParameterValidationResults()
        .forEach(
            result ->
                result
                    .getResolvableErrors()
                    .forEach(
                        error ->
                            errors.putIfAbsent(
                                ValidationErrorKey.of(result, error),
                                error instanceof FieldError fieldError
                                    ? toMessage(fieldError)
                                    : error.getDefaultMessage())));
    return invalidRequest(errors);
  }

  /** 컨트롤러 파라미터 검증 실패만 400, 서비스·엔티티 검증 실패는 500. */
  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<?> handleConstraintViolation(
      ConstraintViolationException e, HttpServletRequest request) {
    Set<ConstraintViolation<?>> violations = e.getConstraintViolations();
    if (CollectionUtils.isEmpty(violations)
        || !violations.stream().allMatch(this::isControllerParameterViolation)) {
      return serverError(e, request);
    }

    logClientError(e, request);
    Map<String, String> errors = new LinkedHashMap<>();
    violations.forEach(
        violation ->
            errors.putIfAbsent(ValidationErrorKey.of(violation), violation.getMessage()));
    return invalidRequest(errors);
  }

  @ExceptionHandler(MissingRequestValueException.class)
  public ResponseEntity<?> handleMissingRequestValue(
      MissingRequestValueException e, HttpServletRequest request) {
    // 변환 전부터 없는 경로 변수는 @PathVariable 이름이 URL과 다른 서버 오류
    if (e instanceof MissingPathVariableException && !e.isMissingAfterConversion()) {
      return serverError(e, request);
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

  @ExceptionHandler(MissingServletRequestPartException.class)
  public ResponseEntity<BaseResponse<Map<String, String>>> handleMissingRequestPart(
      MissingServletRequestPartException e, HttpServletRequest request) {
    logClientError(e, request);
    return invalidRequest(Map.of(e.getRequestPartName(), MISSING_VALUE_MESSAGE));
  }

  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<BaseResponse<Void>> handleMaxUploadSizeExceeded(
      MaxUploadSizeExceededException e, HttpServletRequest request) {
    logClientError(e, request);
    return failure(GlobalErrorCode.PAYLOAD_TOO_LARGE);
  }

  @ExceptionHandler(MultipartException.class)
  public ResponseEntity<BaseResponse<Void>> handleMultipart(
      MultipartException e, HttpServletRequest request) {
    logClientError(e, request);
    return failure(GlobalErrorCode.INVALID_REQUEST);
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<BaseResponse<Map<String, String>>> handleTypeMismatch(
      MethodArgumentTypeMismatchException e, HttpServletRequest request) {
    logClientError(e, request);
    return invalidRequest(Map.of(e.getName(), INVALID_FORMAT_MESSAGE));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<?> handleMessageNotReadable(
      HttpMessageNotReadableException e, HttpServletRequest request) {
    logClientError(e, request);
    // JSON 문법 오류처럼 특정 필드를 알 수 없으면 사유 생략
    if (e.getCause() instanceof MismatchedInputException cause && !cause.getPath().isEmpty()) {
      return invalidRequest(Map.of(ValidationErrorKey.of(cause), INVALID_FORMAT_MESSAGE));
    }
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
    ErrorCode errorCode = GlobalErrorCode.METHOD_NOT_ALLOWED;
    return ResponseEntity.status(errorCode.getHttpStatus())
        .headers(e.getHeaders())
        .body(BaseResponse.failure(errorCode));
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<BaseResponse<Void>> handleMediaTypeNotSupported(
      HttpMediaTypeNotSupportedException e, HttpServletRequest request) {
    logClientError(e, request);
    return failure(GlobalErrorCode.UNSUPPORTED_MEDIA_TYPE);
  }

  /** 예외에 지정된 HTTP 상태가 4xx면 유지하고, 그 외에는 500. */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<BaseResponse<Void>> handleException(
      Exception e, HttpServletRequest request) {
    HttpStatusCode status = resolveStatus(e);
    if (!status.is4xxClientError()) {
      return serverError(e, request);
    }

    logClientError(e, request);
    // Accept 헤더와 관계없이 공통 형식으로 응답
    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_JSON)
        .body(BaseResponse.failure(toErrorCode(status)));
  }

  private ResponseEntity<BaseResponse<Void>> serverError(Exception e, HttpServletRequest request) {
    log.error("[UnexpectedException] {} {}", request.getMethod(), request.getRequestURI(), e);
    return failure(GlobalErrorCode.INTERNAL_SERVER_ERROR);
  }

  private HttpStatusCode resolveStatus(Exception e) {
    if (e instanceof ErrorResponse errorResponse) {
      return errorResponse.getStatusCode();
    }
    ResponseStatus responseStatus =
        AnnotatedElementUtils.findMergedAnnotation(e.getClass(), ResponseStatus.class);
    return responseStatus == null ? HttpStatus.INTERNAL_SERVER_ERROR : responseStatus.code();
  }

  private ErrorCode toErrorCode(HttpStatusCode status) {
    return Arrays.stream(GlobalErrorCode.values())
        .filter(errorCode -> errorCode.getHttpStatus().isSameCodeAs(status))
        .findFirst()
        .orElse(GlobalErrorCode.INVALID_REQUEST);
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

  /** 타입 변환 실패의 기본 메시지는 내부 클래스명이 포함되어 응답에서 제외. */
  private String toMessage(FieldError error) {
    return error.isBindingFailure() ? INVALID_FORMAT_MESSAGE : error.getDefaultMessage();
  }

  /** 예외 메시지에 사용자 입력값이 포함될 수 있어 예외 종류만 기록. */
  private void logClientError(Exception e, HttpServletRequest request) {
    log.warn(
        "[{}] {} {}", e.getClass().getSimpleName(), request.getMethod(), request.getRequestURI());
  }
}
