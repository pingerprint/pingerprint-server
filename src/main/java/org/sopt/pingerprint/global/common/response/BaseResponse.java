package org.sopt.pingerprint.global.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.sopt.pingerprint.global.common.code.ApiCode;
import org.sopt.pingerprint.global.common.code.ErrorCode;
import org.sopt.pingerprint.global.common.code.SuccessCode;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record BaseResponse<T>(boolean success, String code, String message, T data) {

  public static BaseResponse<Void> success(SuccessCode successCode) {
    return of(true, successCode, null);
  }

  public static <T> BaseResponse<T> success(SuccessCode successCode, T data) {
    return of(true, successCode, data);
  }

  public static BaseResponse<Void> failure(ErrorCode errorCode) {
    return of(false, errorCode, null);
  }

  public static <T> BaseResponse<T> failure(ErrorCode errorCode, T data) {
    return of(false, errorCode, data);
  }

  private static <T> BaseResponse<T> of(boolean success, ApiCode apiCode, T data) {
    return new BaseResponse<>(success, apiCode.getCode(), apiCode.getMessage(), data);
  }
}
