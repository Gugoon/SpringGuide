# 08. 사용자 인증 — JWT와 BCrypt

> **이 챕터의 목표**
> - Spring Security 7과 JJWT 0.13.0으로 **stateless JWT 인증**을 구현한다.
> - 비밀번호는 BCrypt(또는 Argon2)로 안전하게 해싱한다.
> - 보호된 엔드포인트와 공개 엔드포인트를 분리한다.

> **이 챕터에서 채택하는 인증 흐름**
> 1. 사용자가 `/signup`으로 가입 → 비밀번호는 BCrypt 해시로 저장
> 2. 사용자가 `/login`으로 이메일+비밀번호 → 서버는 JWT(Access Token) 발급
> 3. 클라이언트는 이후 모든 요청에 `Authorization: Bearer <token>` 헤더 첨부
> 4. 서버의 **JWT 인증 필터**가 모든 요청에서 토큰을 검증하고 SecurityContext에 인증 정보 등록
> 5. 보호된 엔드포인트는 `SecurityContext`에서 사용자 정보를 꺼내 사용

---

## 8.1 인증 전략 개관

### 8.1.1 흐름도

```
[클라이언트]                                     [서버]
    │
    │  POST /signup  {email,password,name}        │
    ├──────────────────────────────────────────► │ ① 비밀번호 BCrypt 해시 → DB save
    │                                              │
    │  POST /login   {email,password}              │
    ├──────────────────────────────────────────► │ ② 해시 비교 → JWT 발급
    │  ◄─────────────────────────────  200 + accessToken
    │
    │  GET /me   Authorization: Bearer <token>     │
    ├──────────────────────────────────────────► │ ③ 필터: 서명 검증 + Claims에서 userId
    │                                              │ ④ SecurityContext.setAuthentication
    │  ◄─────────────────────────────  200 + UserResponse
```

### 8.1.2 왜 JWT인가

- **Stateless**: 서버에 세션 저장 불필요 → 수평 확장 쉬움
- **모바일 친화**: 쿠키 관리 없이 헤더에 넣기 간편
- **표준 형식**: 라이브러리·게이트웨이 호환성 풍부

단점도 짚어둡니다.

- **즉시 무효화 어려움**: 발급된 토큰을 만료 전 차단하려면 블랙리스트(Redis 등) 필요
- **만료 시간 짧게 + Refresh Token** 패턴 필수

본 가이드는 단순함을 위해 **Access Token만** 다룹니다(만료 1시간). 운영용 Refresh Token 패턴은 12장에서 가볍게 언급합니다.

---

## 8.2 의존성 추가

`build.gradle.kts`:

```kotlin
dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")     // (1)
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    // JJWT 0.13.0
    implementation("io.jsonwebtoken:jjwt-api:0.13.0")                           // (2)
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.13.0")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.13.0")

    runtimeOnly("com.h2database:h2")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")     // (3)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
```

### 8.2.1 한 줄씩 해설

**(1) `spring-boot-starter-security`** — Spring Security 7 + 자동 구성. 이걸 추가한 순간부터 **모든 엔드포인트가 인증을 요구**합니다(나중에 SecurityFilterChain에서 설정 변경).

**(2) JJWT 의존성 3개**:
- `jjwt-api`: 컴파일 타임에 보이는 API
- `jjwt-impl`: 실행 시점에 동작하는 구현 (signer, parser 내부)
- `jjwt-jackson`: Jackson 기반 JSON 직렬화

JJWT는 일부러 API와 구현을 분리해 의도치 않은 내부 API 사용을 막습니다.

**(3) `spring-security-test`** — 테스트에서 `@WithMockUser` 등 보안 컨텍스트 모킹.

### 8.2.2 JJWT 0.13.0 — 이전 버전과의 비호환

JJWT 0.13.0은 **0.12 이전 코드를 그대로 가져오면 빌드가 깨집니다.** 주요 변경:

| 0.11 이전 | 0.12 ~ 0.13 (현행) |
|-----------|---------------------|
| `Jwts.parser().setSigningKey(key).parseClaimsJws(token).getBody()` | `Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload()` |
| `Jwts.parserBuilder()` | `Jwts.parser()` (0.13.0에서 이게 빌더를 반환) |
| `SignatureAlgorithm.HS256` | 키만 넘기면 자동 결정 (또는 `Jwts.SIG.HS256`) |
| `parseClaimsJws()` / `getBody()` | `parseSignedClaims()` / `getPayload()` |

이 가이드는 **0.13.0 기준의 새 API**를 사용합니다. 인터넷 자료의 90%는 여전히 옛 API를 쓰니 학습 시 주의하세요.

---

## 8.3 User 엔티티

`src/main/kotlin/com/example/auth/user/User.kt`:

```kotlin
package com.example.auth.user

import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(
    name = "users",
    indexes = [Index(name = "idx_users_email", columnList = "email", unique = true)],
)
@EntityListeners(AuditingEntityListener::class)
class User(
    @Column(nullable = false, length = 320)
    var email: String,

    @Column(name = "password_hash", nullable = false, length = 100)
    var passwordHash: String,

    @Column(nullable = false, length = 100)
    var name: String,
) {
    @Id
    @Column(columnDefinition = "UUID")
    var id: UUID = UUID.randomUUID()

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.EPOCH

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.EPOCH
}
```

ID로 UUID를 사용해 토큰의 `sub` 클레임으로 그대로 쓸 수 있게 합니다(연속된 정수 ID는 enumeration attack 위험).

`UserRepository`:

```kotlin
package com.example.auth.user

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface UserRepository : JpaRepository<User, UUID> {
    fun findByEmail(email: String): User?
    fun existsByEmail(email: String): Boolean
}
```

마이그레이션 (`V1__create_users.sql`):

```sql
CREATE TABLE users (
    id            UUID         PRIMARY KEY,
    email         VARCHAR(320) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    name          VARCHAR(100) NOT NULL,
    created_at    TIMESTAMP    NOT NULL,
    updated_at    TIMESTAMP    NOT NULL
);
```

---

## 8.4 DTO 정의

```kotlin
package com.example.auth.user

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class SignupRequest(
    @field:Email @field:NotBlank
    val email: String,

    @field:NotBlank @field:Size(min = 8, max = 100, message = "비밀번호는 8~100자")
    val password: String,

    @field:NotBlank @field:Size(min = 1, max = 100)
    val name: String,
)

data class LoginRequest(
    @field:Email @field:NotBlank
    val email: String,

    @field:NotBlank
    val password: String,
)

data class TokenResponse(
    val accessToken: String,
    val tokenType: String = "Bearer",
    val expiresIn: Long,         // 초 단위
)

data class UserResponse(
    val id: UUID,
    val email: String,
    val name: String,
    val createdAt: Instant,
) {
    companion object {
        fun from(u: User) = UserResponse(u.id, u.email, u.name, u.createdAt)
    }
}
```

---

## 8.5 비밀번호 해싱 — BCrypt와 DelegatingPasswordEncoder

### 8.5.1 PasswordEncoder 빈 등록

```kotlin
package com.example.auth.security

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.factory.PasswordEncoderFactories
import org.springframework.security.crypto.password.PasswordEncoder

@Configuration
class PasswordEncoderConfig {

    @Bean
    fun passwordEncoder(): PasswordEncoder =
        PasswordEncoderFactories.createDelegatingPasswordEncoder()
}
```

`PasswordEncoderFactories.createDelegatingPasswordEncoder()`는 **DelegatingPasswordEncoder**를 반환합니다. 저장되는 해시 형식은 다음과 같습니다.

```
{bcrypt}$2a$10$abcdef...        ← 알고리즘 prefix가 포함됨
```

이 prefix 덕분에 **나중에 알고리즘을 BCrypt → Argon2로 바꿔도 기존 사용자는 그대로 로그인** 가능합니다(검증 시 prefix를 보고 적합한 알고리즘으로 검증).

### 8.5.2 사용

```kotlin
val encoder: PasswordEncoder = ... // 위 빈 주입

val hash = encoder.encode("plain-password")
// → "{bcrypt}$2a$10$..."

val ok: Boolean = encoder.matches("plain-password", hash)
```

### 8.5.3 Argon2로 바꾸기 (선택)

```kotlin
@Bean
fun passwordEncoder(): PasswordEncoder {
    val idForEncode = "argon2"
    val encoders = mapOf(
        "argon2" to Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8(),
        "bcrypt" to BCryptPasswordEncoder(),
    )
    return DelegatingPasswordEncoder(idForEncode, encoders)
}
```

새 가입은 Argon2로 해시되고, 기존 BCrypt 사용자는 그대로 검증됩니다.

> **본 가이드 본문은 BCrypt를 기본**으로 사용합니다. Argon2가 더 신선한 PHC(Password Hashing Competition) 우승 알고리즘이지만, BCrypt도 충분히 안전하고 호환성이 압도적으로 넓습니다.

### 8.5.4 안전성

- BCrypt의 cost(`$10$`)가 **10**이면 한 번 검증에 ~50 ms (2026년 표준 머신 기준). 너무 낮으면 brute-force, 너무 높으면 로그인 지연.
- Salt는 자동으로 hash에 포함되어 있어 별도 관리 불필요.
- **HTTPS 필수**: 비밀번호와 토큰이 평문 통신을 거치면 무용지물.

---

## 8.6 JWT 설정

### 8.6.1 application.yml

```yaml
auth:
  jwt:
    secret: ${JWT_SECRET:please-change-this-256-bit-secret-and-keep-it-secret}
    expiration-minutes: 60
```

### 8.6.2 ConfigurationProperties

```kotlin
package com.example.auth.security

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "auth.jwt")
data class JwtProperties(
    val secret: String,
    val expirationMinutes: Long = 60,
)
```

메인 클래스에 `@ConfigurationPropertiesScan` 추가:

```kotlin
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableJpaAuditing
class AuthApplication

fun main(args: Array<String>) {
    runApplication<AuthApplication>(*args)
}
```

### 8.6.3 시크릿 생성과 저장

HMAC-SHA256(`HS256`)이 안전하려면 시크릿이 **256 비트(32 바이트) 이상**이어야 합니다.

```bash
# 32 바이트 랜덤 → Base64
openssl rand -base64 32
# 예: "x9PqL5cZ8vH3kT4mN7bV2wQ1Y6sR9oUi8aF0gE3jD5p="
```

#### 시크릿 주입 방법 — 어느 것을 쓸지

| 환경 | 권장 방법 | 비고 |
|------|-----------|------|
| **로컬 개발 (1순위)** | **IntelliJ Run Configuration → Environment variables** | IDE에서 ▶ 실행 시 자동 주입. Git에 안 들어감 |
| 로컬 개발 (대안) | `.env` 파일 + 셸에서 `set -a && source .env && set +a` | 종합 예제(10·11)에서 사용 |
| 로컬 개발 (대안) | `application-local.yml` 에 평범하게 두고 `.gitignore`에 추가 | yml에 박아두는 가장 간단한 방법 |
| **CI** | **GitHub Actions Secrets** (`secrets.JWT_SECRET`) | 워크플로 환경 변수로 주입 |
| **운영** | **AWS Secrets Manager / GCP Secret Manager / HashiCorp Vault** | 자동 회전 가능 |
| 운영 (간단) | Railway/Fly.io/AWS의 Variables UI에 직접 입력 | 자동 회전은 직접 |

```bash
# 셸 환경 변수 직접 주입 (가장 단순한 검증용)
export JWT_SECRET="x9PqL5cZ8vH3kT4mN7bV2wQ1Y6sR9oUi8aF0gE3jD5p="
./gradlew bootRun
```

> **운영에서 시크릿은 절대 코드/Git에 넣지 마세요.** 한 번이라도 들어가면 즉시 회전(rotate)해야 합니다.

---

## 8.7 JWT 발급·검증 서비스

### 8.7.1 토큰 서비스

`src/main/kotlin/com/example/auth/security/JwtService.kt`:

```kotlin
package com.example.auth.security

import io.jsonwebtoken.Claims
import io.jsonwebtoken.JwtException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.Date
import java.util.UUID
import javax.crypto.SecretKey

@Component
class JwtService(properties: JwtProperties) {

    private val secretKey: SecretKey = Keys.hmacShaKeyFor(properties.secret.toByteArray(Charsets.UTF_8))
    private val expirationSeconds: Long = properties.expirationMinutes * 60

    fun expirationSeconds(): Long = expirationSeconds

    /** 토큰 발급 */
    fun issue(userId: UUID, email: String): String {
        val now = Instant.now()
        return Jwts.builder()
            .issuer("hello-spring")
            .subject(userId.toString())
            .claim("email", email)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(expirationSeconds)))
            .signWith(secretKey)                    // HS256 (키 길이로 자동 결정)
            .compact()
    }

    /** 검증. 실패 시 JwtException 또는 IllegalArgumentException 발생 */
    fun parse(token: String): Claims =
        Jwts.parser()                                // 0.13.0: parserBuilder가 아니라 parser
            .verifyWith(secretKey)                   // 0.12+ 권장. 이전: setSigningKey
            .build()
            .parseSignedClaims(token)                // 이전: parseClaimsJws
            .payload                                 // 이전: getBody()

    /** 안전 추출 — 검증 실패 시 null 반환 */
    fun parseOrNull(token: String): Claims? = try {
        parse(token)
    } catch (_: JwtException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
```

### 8.7.2 발급 예

```kotlin
val token = jwtService.issue(user.id, user.email)
// "eyJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJoZWxsby1zcHJpbmciLCJzdWIiOiI..."
```

### 8.7.3 검증 예

```kotlin
val claims = jwtService.parseOrNull(token) ?: return  // null이면 인증 실패
val userId = UUID.fromString(claims.subject)
val email = claims["email"] as String
```

---

## 8.8 JWT 인증 필터

### 8.8.1 OncePerRequestFilter

`src/main/kotlin/com/example/auth/security/JwtAuthenticationFilter.kt`:

```kotlin
package com.example.auth.security

import com.example.auth.user.UserRepository
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.util.UUID

@Component
class JwtAuthenticationFilter(
    private val jwtService: JwtService,
    private val userRepository: UserRepository,
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val token = extractToken(request)

        if (token != null && SecurityContextHolder.getContext().authentication == null) {
            val claims = jwtService.parseOrNull(token)
            if (claims != null) {
                val userId = runCatching { UUID.fromString(claims.subject) }.getOrNull()
                if (userId != null) {
                    val user = userRepository.findById(userId).orElse(null)
                    if (user != null) {
                        val auth = UsernamePasswordAuthenticationToken(
                            user,                                              // principal
                            null,                                              // credentials (이미 검증됨)
                            listOf(SimpleGrantedAuthority("ROLE_USER")),       // authorities
                        )
                        auth.details = WebAuthenticationDetailsSource().buildDetails(request)
                        SecurityContextHolder.getContext().authentication = auth
                    }
                }
            }
        }

        filterChain.doFilter(request, response)
    }

    private fun extractToken(request: HttpServletRequest): String? {
        val header = request.getHeader("Authorization") ?: return null
        if (!header.startsWith("Bearer ", ignoreCase = true)) return null
        return header.substring(7).trim().ifEmpty { null }
    }
}
```

### 8.8.2 핵심 패턴

- **OncePerRequestFilter**: 같은 요청에 대해 한 번만 호출되도록 보장 (스프링 내부 forward·include 시 중복 방지)
- **principal로 User 엔티티를 그대로 저장**: 컨트롤러에서 `@AuthenticationPrincipal User`로 받아쓸 수 있음
- **null/실패 시 응답을 직접 만들지 않음**: 다음 필터가 실행되고, 보호된 엔드포인트는 어차피 401로 끝나므로 "통과만 시킴"

---

## 8.9 Spring Security 설정 — SecurityFilterChain

`src/main/kotlin/com/example/auth/security/SecurityConfig.kt`:

```kotlin
package com.example.auth.security

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter

@Configuration
class SecurityConfig(
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
) {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            csrf { disable() }                                                      // (1)
            cors { }                                                                 // (2) WebMvc 설정의 CorsRegistry 사용
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }   // (3)

            authorizeHttpRequests {                                                  // (4)
                authorize(HttpMethod.POST, "/api/v1/auth/signup", permitAll)
                authorize(HttpMethod.POST, "/api/v1/auth/login",  permitAll)
                authorize("/health",                              permitAll)
                authorize("/h2-console/**",                       permitAll)         // 학습용
                authorize(anyRequest, authenticated)
            }

            headers { frameOptions { sameOrigin = true } }                           // (5) H2 콘솔용

            exceptionHandling {                                                      // (6)
                authenticationEntryPoint = org.springframework.security.web.authentication.HttpStatusEntryPoint(
                    org.springframework.http.HttpStatus.UNAUTHORIZED
                )
                accessDeniedHandler = org.springframework.security.web.access.AccessDeniedHandlerImpl()
            }

            addFilterBefore<UsernamePasswordAuthenticationFilter>(jwtAuthenticationFilter)   // (7)
        }
        return http.build()
    }
}
```

> **Kotlin DSL 핵심**: `import org.springframework.security.config.annotation.web.invoke` 가 매우 중요합니다. 이 import가 없으면 `http { ... }` 람다 문법이 동작하지 않고 자바식 빌더 호출이 강요됩니다.

### 8.9.1 한 줄씩 해설

**(1) `csrf { disable() }`** — REST API + JWT 조합에선 CSRF가 의미 없음(쿠키 기반 세션이 아니므로). 비활성화.

**(2) `cors { }`** — Spring Security가 CORS 설정을 인식하도록 활성화. 실제 CORS 규칙은 `WebMvcConfigurer`나 `CorsConfigurationSource` 빈에 둠.

**(3) `sessionCreationPolicy = STATELESS`** — Spring이 세션을 생성하거나 사용하지 않음. JWT 인증의 핵심.

**(4) `authorizeHttpRequests`** — 경로 매칭. 위에서 아래로 평가되며, 첫 매칭이 승. 마지막 `anyRequest, authenticated`로 그 외 모든 경로는 인증 필요.

**(5) `headers { frameOptions { sameOrigin = true } }`** — H2 콘솔이 iframe을 사용하므로. 프로덕션에서는 제거.

**(6) `exceptionHandling`** — 인증 실패 시 401, 권한 부족 시 403을 반환하도록.

**(7) `addFilterBefore<UsernamePasswordAuthenticationFilter>(jwtAuthenticationFilter)`** — 우리 JWT 필터를 표준 인증 필터(`UsernamePasswordAuthenticationFilter`) **앞**에 삽입.

### 8.9.2 CORS 빈 (선택)

```kotlin
@Configuration
class WebConfig : WebMvcConfigurer {
    override fun addCorsMappings(registry: CorsRegistry) {
        registry.addMapping("/api/**")
            .allowedOrigins("https://myapp.com", "http://localhost:3000")
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .exposedHeaders("Location")
            .allowCredentials(true)
            .maxAge(3600)
    }
}
```

---

## 8.10 AuthController

먼저 도메인 예외를 별도 파일로 분리합니다.

`src/main/kotlin/com/example/auth/user/AuthExceptions.kt`:

```kotlin
package com.example.auth.user

class DuplicateEmailException(val email: String) :
    RuntimeException("Email already used: $email")

class InvalidCredentialsException :
    RuntimeException("Invalid credentials")
```

그 다음 컨트롤러:

`src/main/kotlin/com/example/auth/user/AuthController.kt`:

```kotlin
package com.example.auth.user

import com.example.auth.security.JwtService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtService: JwtService,
) {

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    fun signup(@Valid @RequestBody body: SignupRequest): UserResponse {
        if (userRepository.existsByEmail(body.email)) {
            throw DuplicateEmailException(body.email)
        }
        val user = User(
            email = body.email,
            passwordHash = passwordEncoder.encode(body.password),
            name = body.name,
        )
        val saved = userRepository.save(user)
        return UserResponse.from(saved)
    }

    @PostMapping("/login")
    fun login(@Valid @RequestBody body: LoginRequest): TokenResponse {
        val user = userRepository.findByEmail(body.email)
            ?: throw InvalidCredentialsException()

        if (!passwordEncoder.matches(body.password, user.passwordHash)) {
            throw InvalidCredentialsException()
        }

        val token = jwtService.issue(user.id, user.email)
        return TokenResponse(
            accessToken = token,
            expiresIn = jwtService.expirationSeconds(),
        )
    }

    @GetMapping("/me")
    fun me(@AuthenticationPrincipal user: User): UserResponse =
        UserResponse.from(user)
}
```

### 8.10.1 `@AuthenticationPrincipal`

JWT 필터에서 `UsernamePasswordAuthenticationToken`의 principal로 `User` 엔티티를 넣었기 때문에, 컨트롤러에서 `@AuthenticationPrincipal user: User`로 바로 받아쓸 수 있습니다. Spring Security가 자동으로 `SecurityContext`에서 꺼내 줍니다.

### 8.10.2 글로벌 핸들러에 추가

`src/main/kotlin/com/example/auth/common/GlobalExceptionHandler.kt`(이미 5·7장에서 작성했다면 거기에 메서드만 추가):

```kotlin
package com.example.auth.common

import com.example.auth.user.DuplicateEmailException
import com.example.auth.user.InvalidCredentialsException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(DuplicateEmailException::class)
    fun duplicateEmail(ex: DuplicateEmailException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Email already used").apply {
            title = "Duplicate Email"
            setProperty("email", ex.email)
        }

    @ExceptionHandler(InvalidCredentialsException::class)
    fun invalidCredentials(ex: InvalidCredentialsException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Invalid credentials").apply {
            title = "Invalid Credentials"
        }

    // 검증 실패 등 다른 예외 핸들러는 5장·7장 패턴 그대로
}
```

> **로그인 실패 메시지를 너무 구체적으로 주지 마세요**: "이메일이 없습니다" / "비밀번호가 틀렸습니다"를 분리하면 사용자 enumeration 공격에 노출됩니다. 둘 다 401 + "Invalid credentials"로 통일.

---

## 8.11 보호된 엔드포인트 — 형태만 보기

다른 컨트롤러에서 인증된 사용자를 `@AuthenticationPrincipal`로 받는 패턴입니다(`NoteService`/`Note`/`NoteResponse`/`CreateNoteRequest` 등은 정의하지 않은 가상의 타입 — **10장 종합 예제에서 실제로 구현**).

```kotlin
@RestController
@RequestMapping("/api/v1/notes")
class NoteController(private val service: NoteService) {

    @GetMapping
    fun list(@AuthenticationPrincipal user: User): List<NoteResponse> =
        service.findByUser(user.id).map(NoteResponse::from)

    @PostMapping
    fun create(
        @AuthenticationPrincipal user: User,
        @Valid @RequestBody body: CreateNoteRequest,
    ): NoteResponse =
        NoteResponse.from(service.create(user.id, body))
}
```

`SecurityFilterChain`에 `permitAll`로 등록되지 않은 모든 경로는 자동으로 인증을 요구합니다.

---

## 8.12 수동 테스트

### 8.12.1 회원가입

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/signup \
    -H "Content-Type: application/json" \
    -d '{"email":"alice@example.com","password":"correct-horse-battery-staple","name":"Alice"}'

# HTTP/1.1 201 Created
# {"id":"...","email":"alice@example.com","name":"Alice","createdAt":"..."}
```

### 8.12.2 로그인 → 토큰

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
    -H "Content-Type: application/json" \
    -d '{"email":"alice@example.com","password":"correct-horse-battery-staple"}'

# HTTP/1.1 200 OK
# {"accessToken":"eyJhbGc...","tokenType":"Bearer","expiresIn":3600}
```

토큰을 변수에 저장:

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
    -H "Content-Type: application/json" \
    -d '{"email":"alice@example.com","password":"correct-horse-battery-staple"}' \
    | jq -r .accessToken)
echo $TOKEN
```

### 8.12.3 보호된 엔드포인트

```bash
# 토큰 없이
curl -i http://localhost:8080/api/v1/auth/me
# HTTP/1.1 401 Unauthorized

# 토큰 있음
curl -i http://localhost:8080/api/v1/auth/me \
    -H "Authorization: Bearer $TOKEN"
# HTTP/1.1 200 OK
# {"id":"...","email":"alice@example.com","name":"Alice","createdAt":"..."}
```

### 8.12.4 잘못된 비밀번호

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
    -H "Content-Type: application/json" \
    -d '{"email":"alice@example.com","password":"wrong"}'

# HTTP/1.1 401 Unauthorized
# {"type":"about:blank","title":"Invalid Credentials","status":401,...}
```

### 8.12.5 만료된 토큰

토큰을 발급받고 1시간 이상 기다린 뒤 사용하면 자동으로 401. 또는 expiration을 짧게(`expiration-minutes: 0` → 즉시 만료) 설정해 검증 가능.

---

## 8.13 통합 테스트

`src/test/kotlin/com/example/auth/user/AuthControllerTest.kt`:

```kotlin
package com.example.auth.user

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest(
    @Autowired val mockMvc: MockMvc,
    @Autowired val mapper: ObjectMapper,
    @Autowired val userRepository: UserRepository,
) {

    @BeforeEach
    fun setUp() {
        userRepository.deleteAll()
    }

    @Test
    fun `signup then login then me`() {
        // 회원가입
        mockMvc.post("/api/v1/auth/signup") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"email":"a@b.com","password":"password123","name":"A"}"""
        }.andExpect { status { isCreated() } }

        // 로그인
        val tokenJson = mockMvc.post("/api/v1/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"email":"a@b.com","password":"password123"}"""
        }.andExpect { status { isOk() } }
            .andReturn().response.contentAsString

        val token = mapper.readTree(tokenJson).get("accessToken").asText()

        // me
        mockMvc.get("/api/v1/auth/me") {
            header("Authorization", "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.email") { value("a@b.com") }
        }
    }

    @Test
    fun `me without token returns 401`() {
        mockMvc.get("/api/v1/auth/me").andExpect {
            status { isUnauthorized() }
        }
    }
}
```

---

## 8.14 트러블슈팅

### 8.14.1 모든 요청이 401

`SecurityFilterChain`에서 `/api/v1/auth/login` 경로를 `permitAll`로 명시했는지 확인.

### 8.14.2 `Could not resolve placeholder 'auth.jwt.secret'`

`application.yml`의 `auth.jwt.secret` 키가 누락이거나, 환경 변수 `JWT_SECRET`이 미설정. 8.6.1·8.6.3 참고.

### 8.14.3 `WeakKeyException: The signing key's size is X bits which is not secure enough`

JWT 시크릿이 짧습니다. HS256은 256비트(32바이트) 이상 필요. 8.6.3에서 `openssl rand -base64 32`로 새로 생성하세요.

### 8.14.4 `JwtException` 또는 `MalformedJwtException`

토큰 형식이 깨졌거나 다른 시크릿으로 발급된 토큰. `parseOrNull`이 null을 반환해 401로 흘러가는 게 정상.

### 8.14.5 토큰이 유효한데도 `@AuthenticationPrincipal user`가 null

필터가 `SecurityContextHolder`에 인증 정보를 설정하지 않았거나, 필터가 등록되지 않음. `@Component`가 `JwtAuthenticationFilter`에 붙어 있고 `SecurityConfig`에서 `addFilterBefore`로 등록되었는지 확인.

### 8.14.6 IntelliJ의 `Cannot resolve symbol 'invoke'`

`SecurityConfig.kt`에 `import org.springframework.security.config.annotation.web.invoke` 누락. Kotlin DSL 사용 시 필수 import입니다.

### 8.14.7 H2 콘솔이 X-Frame-Options 차단됨

`headers { frameOptions { sameOrigin = true } }`가 설정에 있는지 확인. 운영에서는 H2를 사용하지 않으므로 이 옵션도 제거.

---

## 8.15 운영을 향해

학습용 구현이 완성되었습니다. 운영에 가까이 가려면 다음을 추가합니다(본 가이드 범위 밖, 12장에서 일부 언급).

- **Refresh Token + Access Token 분리**: Access는 짧게(15~30분), Refresh는 길게(7~30일)
- **블랙리스트**: 로그아웃이나 강제 만료를 위한 Redis 기반 토큰 차단 리스트
- **Rate limiting**: 로그인 시도 횟수 제한 (Spring Security + Bucket4j)
- **OAuth 2.0 / OIDC**: 자체 인증 대신 Google·Apple로 위임
- **MFA**: TOTP·WebAuthn

---

## 8.16 이 챕터 요약

- `spring-boot-starter-security` 추가 즉시 모든 엔드포인트가 인증 필요. `SecurityFilterChain`으로 `permitAll`/`authenticated`을 정의해 분리.
- 비밀번호는 `DelegatingPasswordEncoder`로 해시. 형식 `{bcrypt}$2a$10$...` 덕분에 미래에 알고리즘 교체 자유.
- JJWT 0.13.0의 핵심 API: `Jwts.builder().signWith(key).compact()` / `Jwts.parser().verifyWith(key).build().parseSignedClaims(token).payload`.
- JWT 필터는 `OncePerRequestFilter`로 작성, principal로 User 엔티티를 그대로 저장 → 컨트롤러에서 `@AuthenticationPrincipal`로 받아쓰기.
- 시크릿은 환경 변수로, 256 비트 이상으로.
- 운영에서는 Refresh Token, 블랙리스트, Rate limiting, HTTPS가 필수.

---

← [07. CRUD 예제 — Todo API](07-crud-example.md) | 다음 문서로 이동: **[09. 배포 가이드 →](09-deployment.md)**
