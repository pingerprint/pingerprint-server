package org.sopt.pingerprint;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class TimeZoneTest {

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  @DisplayName("서버와 DB 연결은 모두 한국 시간을 쓴다")
  void koreanTime() {
    Integer dbOffsetHours =
        jdbcTemplate.queryForObject(
            "SELECT TIMESTAMPDIFF(HOUR, UTC_TIMESTAMP(), NOW())", Integer.class);

    assertThat(ZoneId.systemDefault()).isEqualTo(ZoneId.of("Asia/Seoul"));
    assertThat(dbOffsetHours).isEqualTo(9);
  }
}
