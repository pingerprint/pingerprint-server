package org.sopt.pingerprint.global.common.code;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum GlobalErrorCode implements ErrorCode {
  INVALID_REQUEST("GLB-E001", HttpStatus.BAD_REQUEST, "잘못된 요청입니다."),
  UNAUTHORIZED("GLB-E002", HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
  FORBIDDEN("GLB-E003", HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
  RESOURCE_NOT_FOUND("GLB-E004", HttpStatus.NOT_FOUND, "리소스를 찾을 수 없습니다."),
  INTERNAL_SERVER_ERROR("GLB-E005", HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),
  METHOD_NOT_ALLOWED("GLB-E006", HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 HTTP 메서드입니다."),
  TOO_MANY_REQUESTS("GLB-E007", HttpStatus.TOO_MANY_REQUESTS, "요청이 너무 많습니다. 잠시 후 다시 시도해주세요."),
  DUPLICATE_RESOURCE("GLB-E008", HttpStatus.CONFLICT, "이미 존재하는 리소스입니다."),
  UNSUPPORTED_MEDIA_TYPE(
      "GLB-E009", HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 Content-Type입니다."),
  PAYLOAD_TOO_LARGE("GLB-E010", HttpStatus.CONTENT_TOO_LARGE, "업로드 가능한 크기를 초과했습니다."),
  NOT_ACCEPTABLE("GLB-E011", HttpStatus.NOT_ACCEPTABLE, "지원하지 않는 응답 형식입니다.");

  private final String code;
  private final HttpStatus httpStatus;
  private final String message;
}
