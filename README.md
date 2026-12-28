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

## 테스트

`pingerprint_test` 데이터베이스를 생성하고
`TEST_DB_USERNAME`, `TEST_DB_PASSWORD` 환경변수를 설정합니다.

```bash
./gradlew test
```

기본 DB 주소는 `localhost:3306`이며, 다른 주소를 사용하는 경우 `DB_URL`, `TEST_DB_URL`을 설정합니다.
