# Pingerprint Server

39기 PLAY SOPT 앱잼 Pingerprint 서버

## 기술 스택

Java 21 · Spring Boot 4.1.4 · Spring Data JPA · MySQL · Gradle

## 로컬 실행

Docker를 실행한 상태에서 아래 명령어를 실행합니다.
`compose.yaml`의 MySQL이 자동으로 켜지므로 DB나 환경변수를 따로 준비하지 않아도 됩니다.

```bash
./gradlew bootRun
```

- 프로필을 지정하지 않으면 `local`로 실행됩니다. 서버에 배포할 때는 프로필을 반드시 지정합니다.
- DB 툴로 접속할 때는 `localhost:3307`, 데이터베이스·계정·비밀번호 모두 `pingerprint`를 사용합니다.
- 로컬 DB를 초기화하려면 `docker compose down -v`를 실행합니다.

## API 문서

서버를 실행한 뒤 [Swagger UI](http://localhost:8080/swagger-ui/index.html)에서 확인합니다.

## DB 마이그레이션

테이블은 Flyway로 관리하며, 서버를 실행하거나 DB 테스트를 돌릴 때 자동으로 적용됩니다.

- 엔티티를 추가하거나 바꾸면 `src/main/resources/db/migration`에 SQL 파일을 함께 추가합니다.
- 파일명은 `V번호__설명.sql` 형식입니다. (예: `V1__create_member_table.sql`)
- `develop`에 머지된 파일은 수정하지 않고, 새 번호로 추가합니다.

## 테스트

Docker를 실행한 상태에서 아래 명령어를 실행합니다.
Testcontainers가 테스트용 MySQL을 자동으로 띄우므로 DB나 환경변수를 따로 준비하지 않아도 됩니다.

```bash
./gradlew test
```

DB를 사용하는 테스트에는 `@ActiveProfiles("test")`와 `@Import(TestcontainersConfiguration.class)`를 붙입니다.
