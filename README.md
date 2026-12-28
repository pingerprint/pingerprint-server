# Pingerprint Server

39기 PLAY SOPT 앱잼 Pingerprint 서버

## 기술 스택

Java 21 · Spring Boot 4.1.4 · Spring Data JPA · MySQL · Gradle

## 로컬 실행

MySQL을 실행하고 `pingerprint` 데이터베이스를 생성합니다.
`DB_USERNAME`, `DB_PASSWORD` 환경변수를 설정한 뒤 실행합니다.

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

기본 DB 주소는 `localhost:3306`이며, 다른 주소를 사용하는 경우 `DB_URL`을 설정합니다.

## 테스트

Docker를 실행한 상태에서 아래 명령어를 실행합니다.
Testcontainers가 테스트용 MySQL을 자동으로 띄우므로 DB나 환경변수를 따로 준비하지 않아도 됩니다.

```bash
./gradlew test
```

DB를 사용하는 테스트에는 `@ActiveProfiles("test")`와 `@Import(TestcontainersConfiguration.class)`를 붙입니다.
