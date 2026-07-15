# 10 — Note API (종합 예제 1)

본문 [10장 종합 예제 1](../../docs/10-project-note-api.md)의 골격입니다. PostgreSQL + JWT + 메모 CRUD + 소유자 기반 접근 제어.

## 본 디렉토리에 포함된 것

- `build.gradle.kts` (Spring Security + JJWT + JPA + Flyway + PostgreSQL)
- `settings.gradle.kts`
- `NoteApiApplication.kt`
- `application.yml` / `application-dev.yml`
- `db/migration/V1__create_users.sql`, `V2__create_notes.sql`
- `compose.yaml` (PostgreSQL 17)
- `.env.example`

## 추가로 작성할 코드

본문 10장의 다음 파일을 `src/main/kotlin/com/example/noteapi/` 아래 패키지별로 복사하세요.

- `auth/AuthDtos.kt`, `AuthController.kt`
- `user/User.kt`, `UserRepository.kt`
- `note/Note.kt`, `NoteRepository.kt`, `NoteService.kt`, `NoteController.kt`, `NoteDtos.kt`
- `security/JwtProperties.kt`, `JwtService.kt`, `JwtAuthenticationFilter.kt`, `PasswordEncoderConfig.kt`, `SecurityConfig.kt`
- `common/DomainExceptions.kt`, `GlobalExceptionHandler.kt`

## 실행

```bash
# 1) 환경 변수 설정
cp .env.example .env

# 2) JWT_SECRET을 실제 값으로 교체 (필수 — 누락 시 부팅 실패)
#    application.yml의 auth.jwt.secret이 ${JWT_SECRET}만 참조하고 기본값이 없어
#    이 변수가 없으면 "Could not resolve placeholder 'JWT_SECRET'"으로 시작 실패합니다.
JWT_SECRET=$(openssl rand -base64 32)

# macOS (BSD sed) — 빈 문자열 인자 ''가 필수
sed -i '' "s|^JWT_SECRET=.*|JWT_SECRET=$JWT_SECRET|" .env

# Linux (GNU sed) — 빈 문자열 인자 없음
# sed -i "s|^JWT_SECRET=.*|JWT_SECRET=$JWT_SECRET|" .env

# 또는 OS 무관하게 직접 .env 파일을 편집기로 열어 JWT_SECRET 값을 교체해도 됨

# 3) PostgreSQL 컨테이너 시작 (compose의 healthcheck 사용)
docker compose up -d

# 4) DB가 healthy 될 때까지 대기 (race condition 방지). 60초 타임아웃.
WAIT=0
until docker compose ps db | grep -q "(healthy)"; do
    if [ $WAIT -ge 60 ]; then
        echo "DB가 60초 안에 healthy 되지 않음. 진단:"
        docker compose logs db
        exit 1
    fi
    echo "waiting for postgres..."
    sleep 2
    WAIT=$((WAIT + 2))
done

# 5) 환경 변수를 셸에 export (.env의 모든 KEY=VALUE를 현재 셸 환경 변수로 등록)
#    set -a: 이후 정의되는 모든 변수를 자동으로 export
#    set +a: 자동 export 해제
set -a && source .env && set +a

# 6) Gradle Wrapper 생성 (한 번만)
#    Initializr가 만든 프로젝트에는 이미 호환 래퍼(Gradle 9.5.1)가 포함되어 있으므로
#    보통 이 단계는 건너뛰어도 된다. 재생성이 필요하면 Boot 4.0.x 플러그인이
#    요구하는 Gradle 8.14 이상(8.x) 또는 9.x 를 지정해야 한다.
gradle wrapper --gradle-version=8.14.5

# 7) 부팅
./gradlew bootRun --args='--spring.profiles.active=dev'
```

> **race condition 주의**: `docker compose up -d`는 컨테이너를 **시작하기만** 하지 PostgreSQL이 연결 가능한 상태가 되었는지를 보장하지 않습니다. 위 4단계처럼 healthcheck를 기다리거나, Spring Boot의 `spring.datasource.hikari.connection-timeout`과 `initialization-fail-timeout`을 길게 설정해 자동 재시도하도록 두는 방법도 있습니다.

> **JWT_SECRET 누락 동작**: 부팅 시 `Failed to bind properties under 'auth.jwt' to ...` 오류로 시작 실패. 본문 [8.6.3](../../docs/08-authentication.md#863-시크릿-생성과-저장) 참고.

## 동작 검증

본문 [10.16 절](../../docs/10-project-note-api.md#1016-수동-테스트-전-시나리오)을 그대로 따라가면 됩니다.
