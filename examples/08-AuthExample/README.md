# 08 — Auth Example

본문 [08장 사용자 인증](../../docs/08-authentication.md)의 JWT + Spring Security 7 + JJWT 0.13.0 패턴을 H2 + Flyway 환경으로 모은 프로젝트.

## 본 디렉토리에 포함된 것

- `build.gradle.kts` (Spring Security + JJWT 0.13.0 + H2)
- `settings.gradle.kts`
- `AuthExampleApplication.kt`
- `application.yml`
- `db/migration/V1__create_users.sql`

## 추가로 작성할 코드

본문 8장의 다음 파일을 `src/main/kotlin/com/example/authexample/` 아래 패키지별로 복사하세요. (본문은 `com.example.auth.*` 패키지로 작성됨 — 복사 시 **모든 파일의 `package com.example.auth.* → com.example.authexample.*`로 변경**)

| 본문 위치 | 복사 대상 경로 (본 예제 안) |
|----------|----------------------------|
| 8.3 User.kt | `user/User.kt` |
| 8.3 UserRepository (없으면 추가 필요) | `user/UserRepository.kt` |
| 8.4 AuthDtos | `user/AuthDtos.kt` (SignupRequest, LoginRequest, TokenResponse, UserResponse 한 파일) |
| 8.10 AuthController | `user/AuthController.kt` |
| ❌ ~~8.10 AuthExceptions~~ | **이미 골격으로 포함되어 있음 — 본문 코드를 다시 복사하지 말 것** (중복 정의로 빌드 실패) |
| 8.6.2 JwtProperties | `security/JwtProperties.kt` |
| 8.7 JwtService | `security/JwtService.kt` |
| 8.8 JwtAuthenticationFilter | `security/JwtAuthenticationFilter.kt` |
| 8.5 PasswordEncoderConfig | `security/PasswordEncoderConfig.kt` |
| 8.9 SecurityConfig | `security/SecurityConfig.kt` |
| 8.10.2 GlobalExceptionHandler | `common/GlobalExceptionHandler.kt` (`import com.example.authexample.user.DuplicateEmailException` 등으로 패키지 변경) |

> **빌드 충돌 주의**: `AuthExceptions.kt`는 이미 골격에 포함되어 있습니다. 본문 8.10에서 등장하는 `DuplicateEmailException`/`InvalidCredentialsException`은 그대로 골격을 사용하시고, 본문 코드를 별도 파일로 또 복사하지 마세요.

## 실행

```bash
# JWT 시크릿 생성
export JWT_SECRET=$(openssl rand -base64 32)

gradle wrapper --gradle-version=8.14.5
./gradlew bootRun
```

## 동작 검증 (요약)

```bash
# 회원가입
curl -i -X POST http://localhost:8080/api/v1/auth/signup \
    -H "Content-Type: application/json" \
    -d '{"email":"a@b.com","password":"password123","name":"A"}'

# 로그인 → 토큰
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
    -H "Content-Type: application/json" \
    -d '{"email":"a@b.com","password":"password123"}' | jq -r .accessToken)

# 보호된 엔드포인트
curl -i http://localhost:8080/api/v1/auth/me \
    -H "Authorization: Bearer $TOKEN"
```
