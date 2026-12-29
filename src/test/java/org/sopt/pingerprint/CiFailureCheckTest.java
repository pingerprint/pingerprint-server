package org.sopt.pingerprint;

import static org.assertj.core.api.Assertions.fail;

import org.junit.jupiter.api.Test;

/** CI가 실패를 막는지 확인하는 임시 테스트. 확인 후 삭제. */
class CiFailureCheckTest {

  @Test
  void failOnPurpose() {
    fail("CI 확인을 위해 일부러 실패");
  }
}
