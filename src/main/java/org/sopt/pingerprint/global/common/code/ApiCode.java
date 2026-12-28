package org.sopt.pingerprint.global.common.code;

import org.springframework.http.HttpStatus;

public interface ApiCode {

  String getCode();

  HttpStatus getHttpStatus();

  String getMessage();
}
