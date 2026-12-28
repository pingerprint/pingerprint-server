package org.sopt.pingerprint;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PingerprintServerApplication {

	private static final String TIME_ZONE = "Asia/Seoul";

	public static void main(String[] args) {
		// 실행 환경의 시간대와 관계없이 한국 시간을 쓰도록 스프링이 뜨기 전에 고정한다.
		TimeZone.setDefault(TimeZone.getTimeZone(TIME_ZONE));
		SpringApplication.run(PingerprintServerApplication.class, args);
	}

}
