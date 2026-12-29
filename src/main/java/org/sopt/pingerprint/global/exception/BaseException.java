package org.sopt.pingerprint.global.exception;

import lombok.Getter;
import org.sopt.pingerprint.global.common.code.ErrorCode;

@Getter
public class BaseException extends RuntimeException {

  private final ErrorCode errorCode;

  public BaseException(ErrorCode errorCode) {
    super(errorCode.getMessage());
    this.errorCode = errorCode;
  }

  /** detail은 로그 전용이며 응답에는 미포함. */
  public BaseException(ErrorCode errorCode, String detail) {
    super(detail);
    this.errorCode = errorCode;
  }

  public BaseException(ErrorCode errorCode, Throwable cause) {
    super(errorCode.getMessage(), cause);
    this.errorCode = errorCode;
  }
}
