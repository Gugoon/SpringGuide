# 10. 종합 예제 1 — Note API (처음부터 따라하기)

> **이 챕터의 목표**
> - 앞 챕터의 모든 내용(라우팅·JPA·인증·배포)을 결합한 **실제 동작하는 프로젝트**를 처음부터 끝까지 만든다.
> - PostgreSQL + Docker Compose로 개발하고 컨테이너로 패키징한다.
> - 03~09장을 안 읽었어도 **이 챕터만** 따라하면 완성되도록, 모든 단계를 자기완결적으로 작성한다.

---

## 10.1 프로젝트 개요

### 10.1.1 무엇을 만드는가

개인 메모 서비스의 REST API. 회원가입한 사용자가 자기 메모만 CRUD 할 수 있습니다. 다른 사용자의 메모는 보거나 수정할 수 없습니다.

### 10.1.2 기능 요구사항

| 기능 | 메서드 + 경로 | 인증 |
|------|----------------|------|
| 회원가입 | POST `/api/v1/auth/signup` | 공개 |
| 로그인 | POST `/api/v1/auth/login` | 공개 |
| 내 정보 | GET `/api/v1/auth/me` | 필요 |
| 메모 목록 (페이지·검색) | GET `/api/v1/notes` | 필요 |
| 메모 단건 | GET `/api/v1/notes/{id}` | 필요 (소유자만) |
| 메모 생성 | POST `/api/v1/notes` | 필요 |
| 메모 부분 수정 | PATCH `/api/v1/notes/{id}` | 필요 (소유자만) |
| 메모 삭제 | DELETE `/api/v1/notes/{id}` | 필요 (소유자만) |
| 헬스 체크 | GET `/actuator/health` | 공개 |

### 10.1.3 도메인 모델

```
User (1) ─────< (N) Note
  ├─ id          ├─ id
  ├─ email       ├─ user_id (FK)
  ├─ password    ├─ title
  ├─ name        ├─ content
  ├─ createdAt   ├─ createdAt
  └─ updatedAt   └─ updatedAt
```

### 10.1.4 기술 스택 (2026-06-10 기준)

- Spring Boot 4.0.7
- Kotlin 2.2.21 + Java 21
- Spring Data JPA + Hibernate 7.2
- Spring Security 7
- JJWT 0.13.0
- PostgreSQL 17 (Docker Compose)
- Flyway 11 (Boot 4.0.x가 flyway-core 11.14.1을 관리)
- Gradle 8.14 이상(8.x) 또는 9.x, Kotlin DSL

### 10.1.5 최종 디렉토리 구조

```
note-api/
├── build.gradle.kts
├── settings.gradle.kts
├── compose.yaml                            # Docker Compose (개발용 PostgreSQL)
├── .env.example                            # 커밋 OK
├── .env                                    # 커밋 X — .gitignore
├── .gitignore
├── Dockerfile                              # 운영용 컨테이너 빌드
├── .dockerignore
└── src/
    ├── main/
    │   ├── kotlin/com/example/noteapi/
    │   │   ├── NoteApiApplication.kt
    │   │   ├── auth/
    │   │   │   ├── AuthController.kt
    │   │   │   └── AuthDtos.kt
    │   │   ├── user/
    │   │   │   ├── User.kt
    │   │   │   └── UserRepository.kt
    │   │   ├── note/
    │   │   │   ├── Note.kt
    │   │   │   ├── NoteRepository.kt
    │   │   │   ├── NoteService.kt
    │   │   │   ├── NoteController.kt
    │   │   │   └── NoteDtos.kt
    │   │   ├── security/
    │   │   │   ├── JwtProperties.kt
    │   │   │   ├── JwtService.kt
    │   │   │   ├── JwtAuthenticationFilter.kt
    │   │   │   ├── SecurityConfig.kt
    │   │   │   └── PasswordEncoderConfig.kt
    │   │   └── common/
    │   │       ├── DomainExceptions.kt
    │   │       └── GlobalExceptionHandler.kt
    │   └── resources/
    │       ├── application.yml
    │       ├── application-dev.yml
    │       ├── application-prod.yml
    │       └── db/migration/
    │           ├── V1__create_users.sql
    │           └── V2__create_notes.sql
    └── test/
        └── kotlin/com/example/noteapi/
            ├── NoteApiApplicationTests.kt
            └── note/
                └── NoteEndToEndTest.kt
```

---

## 10.2 사전 준비

### 10.2.1 필요한 것

- JDK 21 (03장 참고: SDKMAN으로 `sdk install java 21-tem`)
- Docker (03장 참고: OrbStack 또는 Docker Desktop)
- IntelliJ IDEA 2026.x
- 터미널 (zsh 또는 bash)

### 10.2.2 PostgreSQL — Docker로 띄우기

먼저 작업 디렉토리를 만듭니다(프로젝트 자체는 다음 절에서 생성).

```bash
mkdir -p ~/work/note-api && cd ~/work/note-api
```

이번엔 임시로 컨테이너를 띄워 동작을 확인합시다.

```bash
docker run -d --name noteapi-pg \
    -e POSTGRES_USER=noteapi \
    -e POSTGRES_PASSWORD=noteapi \
    -e POSTGRES_DB=noteapi \
    -p 5432:5432 \
    postgres:17

# 상태 확인
docker ps | grep noteapi-pg

# 연결 가능한지 확인
docker exec -it noteapi-pg pg_isready -U noteapi
# 예상 출력: /var/run/postgresql:5432 - accepting connections
```

진단:

```bash
# 1) 5432 포트가 이미 사용 중이면
lsof -iTCP:5432 -sTCP:LISTEN
# 충돌하면 -p 55432:5432로 다시 띄우고 application-dev.yml의 포트도 55432로 수정

# 2) 기존 컨테이너 완전 제거
docker rm -f noteapi-pg
docker volume prune -f
# 그 후 위 docker run을 다시 실행
```

이 임시 컨테이너는 다음 절의 `compose.yaml`로 대체할 것이므로 일단 띄워둔 채로 둡니다.

---

## 10.3 프로젝트 생성

03·04장에서 다룬 Spring Initializr를 사용합니다.

```bash
cd ~/work/note-api

curl https://start.spring.io/starter.tgz \
    -d type=gradle-project-kotlin \
    -d language=kotlin \
    -d bootVersion=4.0.7 \
    -d javaVersion=21 \
    -d groupId=com.example \
    -d artifactId=note-api \
    -d name=note-api \
    -d packageName=com.example.noteapi \
    -d packaging=jar \
    -d dependencies=web,data-jpa,validation,security,flyway,actuator,postgresql \
    | tar -xzf -

ls
# 예상: HELP.md  build.gradle.kts  gradle/  gradlew  gradlew.bat  settings.gradle.kts  src/
```

> Initializr가 `dependencies=...`를 보고 자동으로 적절한 starter들을 추가합니다. `web`은 Spring Boot 4.0에서 자동으로 `spring-boot-starter-webmvc`가 됩니다.

---

## 10.4 `build.gradle.kts`에 JJWT 추가

Initializr가 만든 `build.gradle.kts`를 열어 다음 두 가지를 추가합니다.

1. `kotlin("plugin.jpa")` 플러그인이 자동 추가되었는지 확인 (data-jpa를 골랐으니 자동)
2. `allOpen` 블록 추가 — `kotlin("plugin.jpa")`는 no-arg 생성자만 만들 뿐 `@Entity` 클래스를 `open`으로 열지 않는다. Hibernate가 지연 로딩 프록시를 만들려면 JPA 애노테이션을 `allOpen`에 등록해야 한다. (`kotlin("plugin.spring")`의 spring 프리셋은 `@Entity`를 열지 않으므로 이 블록이 별도로 필요하다.)
3. JJWT 의존성 추가

수정된 전체 `build.gradle.kts`:

```kotlin
plugins {
    kotlin("jvm") version "2.2.21"
    kotlin("plugin.spring") version "2.2.21"
    kotlin("plugin.jpa") version "2.2.21"
    id("org.springframework.boot") version "4.0.7"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.example"
version = "0.0.1-SNAPSHOT"

allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    // JJWT 0.13.0
    implementation("io.jsonwebtoken:jjwt-api:0.13.0")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.13.0")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.13.0")

    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.security:spring-security-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
```

---

## 10.5 환경 변수 설정

### 10.5.1 `.env.example` (커밋용)

프로젝트 루트의 `.env.example`:

```
SPRING_PROFILES_ACTIVE=dev
DB_USERNAME=noteapi
DB_PASSWORD=noteapi
DB_NAME=noteapi
DB_HOST=localhost
DB_PORT=5432
JWT_SECRET=please-change-this-256-bit-secret-please-change
```

### 10.5.2 `.env` (비커밋)

```bash
cp .env.example .env

# JWT_SECRET을 실제 값으로 교체
openssl rand -base64 32
# 출력 예: x9PqL5cZ8vH3kT4mN7bV2wQ1Y6sR9oUi8aF0gE3jD5p=
# 이 값을 .env의 JWT_SECRET= 뒤에 붙여넣기
```

### 10.5.3 `.gitignore` 확인

Initializr가 만든 `.gitignore`에 다음을 추가:

```
.env
.env.*
!.env.example
application-local.yml
```

---

## 10.6 application.yml 작성

### 10.6.1 `src/main/resources/application.yml` (공통)

기존 `application.properties`를 삭제하고 같은 위치에 `application.yml`을 새로 만듭니다.

```yaml
spring:
  application:
    name: note-api
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
    properties:
      hibernate:
        format_sql: true
  flyway:
    enabled: true
    locations: classpath:db/migration
  mvc:
    problemdetails:
      enabled: true

server:
  port: 8080

management:
  endpoints:
    web:
      exposure:
        include: health,info
  endpoint:
    health:
      show-details: when-authorized

auth:
  jwt:
    secret: ${JWT_SECRET}
    expiration-minutes: 60
```

### 10.6.2 `application-dev.yml` (개발용)

```yaml
spring:
  config:
    activate:
      on-profile: dev

  datasource:
    url: jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:noteapi}
    username: ${DB_USERNAME:noteapi}
    password: ${DB_PASSWORD:noteapi}
  jpa:
    show-sql: true
    properties:
      hibernate:
        format_sql: true

logging:
  level:
    org.springframework.web: INFO
    org.hibernate.SQL: DEBUG
```

### 10.6.3 `application-prod.yml` (운영용)

```yaml
spring:
  config:
    activate:
      on-profile: prod

  datasource:
    url: jdbc:postgresql://${DB_HOST}:${DB_PORT:5432}/${DB_NAME}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
    hikari:
      maximum-pool-size: 10
      minimum-idle: 5
  jpa:
    show-sql: false

logging:
  level:
    root: INFO
    com.example: INFO
```

---

## 10.7 도메인 — User & Note

### 10.7.1 `User.kt`

`src/main/kotlin/com/example/noteapi/user/User.kt`:

```kotlin
package com.example.noteapi.user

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

### 10.7.2 `UserRepository.kt`

`src/main/kotlin/com/example/noteapi/user/UserRepository.kt`:

```kotlin
package com.example.noteapi.user

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface UserRepository : JpaRepository<User, UUID> {
    fun findByEmail(email: String): User?
    fun existsByEmail(email: String): Boolean
}
```

### 10.7.3 `Note.kt`

`src/main/kotlin/com/example/noteapi/note/Note.kt`:

```kotlin
package com.example.noteapi.note

import com.example.noteapi.user.User
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(
    name = "notes",
    indexes = [
        Index(name = "idx_notes_user_id", columnList = "user_id"),
        Index(name = "idx_notes_created_at", columnList = "created_at"),
    ],
)
@EntityListeners(AuditingEntityListener::class)
class Note(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User,

    @Column(nullable = false, length = 200)
    var title: String,

    @Column(nullable = false, columnDefinition = "TEXT")
    var content: String,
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

### 10.7.4 `NoteRepository.kt`

`src/main/kotlin/com/example/noteapi/note/NoteRepository.kt`:

```kotlin
package com.example.noteapi.note

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface NoteRepository : JpaRepository<Note, UUID> {

    @Query(
        """
        SELECT n FROM Note n
        WHERE n.user.id = :userId
          AND (:q IS NULL OR LOWER(n.title) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR LOWER(n.content) LIKE LOWER(CONCAT('%', :q, '%')))
        """
    )
    fun search(
        @Param("userId") userId: UUID,
        @Param("q") q: String?,
        pageable: Pageable,
    ): Page<Note>
}
```

---

## 10.8 마이그레이션 — Flyway SQL

### 10.8.1 `V1__create_users.sql`

`src/main/resources/db/migration/V1__create_users.sql`:

```sql
CREATE TABLE users (
    id            UUID         PRIMARY KEY,
    email         VARCHAR(320) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    name          VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL
);
```

### 10.8.2 `V2__create_notes.sql`

`src/main/resources/db/migration/V2__create_notes.sql`:

```sql
CREATE TABLE notes (
    id         UUID         PRIMARY KEY,
    user_id    UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title      VARCHAR(200) NOT NULL,
    content    TEXT         NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_notes_user_id    ON notes(user_id);
CREATE INDEX idx_notes_created_at ON notes(created_at);
```

---

## 10.9 DTOs

### 10.9.1 `auth/AuthDtos.kt`

`src/main/kotlin/com/example/noteapi/auth/AuthDtos.kt`:

```kotlin
package com.example.noteapi.auth

import com.example.noteapi.user.User
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class SignupRequest(
    @field:Email @field:NotBlank
    val email: String,

    @field:NotBlank @field:Size(min = 8, max = 100)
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
    val expiresIn: Long,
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

### 10.9.2 `note/NoteDtos.kt`

`src/main/kotlin/com/example/noteapi/note/NoteDtos.kt`:

```kotlin
package com.example.noteapi.note

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class CreateNoteRequest(
    @field:NotBlank @field:Size(max = 200)
    val title: String,

    @field:NotBlank
    val content: String,
)

data class UpdateNoteRequest(
    @field:Size(min = 1, max = 200)
    val title: String? = null,

    val content: String? = null,
)

data class NoteResponse(
    val id: UUID,
    val title: String,
    val content: String,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(n: Note) = NoteResponse(n.id, n.title, n.content, n.createdAt, n.updatedAt)
    }
}
```

---

## 10.10 보안 설정

### 10.10.1 `JwtProperties.kt`

`src/main/kotlin/com/example/noteapi/security/JwtProperties.kt`:

```kotlin
package com.example.noteapi.security

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "auth.jwt")
data class JwtProperties(
    val secret: String,
    val expirationMinutes: Long = 60,
)
```

### 10.10.2 `JwtService.kt`

`src/main/kotlin/com/example/noteapi/security/JwtService.kt`:

```kotlin
package com.example.noteapi.security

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

    fun issue(userId: UUID, email: String): String {
        val now = Instant.now()
        return Jwts.builder()
            .issuer("note-api")
            .subject(userId.toString())
            .claim("email", email)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(expirationSeconds)))
            .signWith(secretKey)
            .compact()
    }

    fun parseOrNull(token: String): Claims? = try {
        Jwts.parser()
            .verifyWith(secretKey)
            .build()
            .parseSignedClaims(token)
            .payload
    } catch (_: JwtException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
```

### 10.10.3 `JwtAuthenticationFilter.kt`

`src/main/kotlin/com/example/noteapi/security/JwtAuthenticationFilter.kt`:

```kotlin
package com.example.noteapi.security

import com.example.noteapi.user.UserRepository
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
            val userId = claims?.subject?.let { runCatching { UUID.fromString(it) }.getOrNull() }
            if (userId != null) {
                val user = userRepository.findById(userId).orElse(null)
                if (user != null) {
                    val auth = UsernamePasswordAuthenticationToken(
                        user, null, listOf(SimpleGrantedAuthority("ROLE_USER")),
                    )
                    auth.details = WebAuthenticationDetailsSource().buildDetails(request)
                    SecurityContextHolder.getContext().authentication = auth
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

### 10.10.4 `PasswordEncoderConfig.kt`

`src/main/kotlin/com/example/noteapi/security/PasswordEncoderConfig.kt`:

```kotlin
package com.example.noteapi.security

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

### 10.10.5 `SecurityConfig.kt`

`src/main/kotlin/com/example/noteapi/security/SecurityConfig.kt`:

```kotlin
package com.example.noteapi.security

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.AccessDeniedHandlerImpl
import org.springframework.security.web.authentication.HttpStatusEntryPoint
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter

@Configuration
class SecurityConfig(
    private val jwtAuthenticationFilter: JwtAuthenticationFilter,
) {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            csrf { disable() }
            cors { }
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }

            authorizeHttpRequests {
                authorize(HttpMethod.POST, "/api/v1/auth/signup", permitAll)
                authorize(HttpMethod.POST, "/api/v1/auth/login",  permitAll)
                authorize("/actuator/health",                     permitAll)
                authorize("/actuator/info",                       permitAll)
                authorize(anyRequest, authenticated)
            }

            exceptionHandling {
                authenticationEntryPoint = HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)
                accessDeniedHandler = AccessDeniedHandlerImpl()
            }

            addFilterBefore<UsernamePasswordAuthenticationFilter>(jwtAuthenticationFilter)
        }
        return http.build()
    }
}
```

---

## 10.11 컨트롤러와 서비스

### 10.11.1 `AuthController.kt`

`src/main/kotlin/com/example/noteapi/auth/AuthController.kt`:

```kotlin
package com.example.noteapi.auth

import com.example.noteapi.common.DuplicateEmailException
import com.example.noteapi.common.InvalidCredentialsException
import com.example.noteapi.security.JwtService
import com.example.noteapi.user.User
import com.example.noteapi.user.UserRepository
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
        if (userRepository.existsByEmail(body.email)) throw DuplicateEmailException(body.email)
        val saved = userRepository.save(
            User(
                email = body.email,
                passwordHash = passwordEncoder.encode(body.password),
                name = body.name,
            )
        )
        return UserResponse.from(saved)
    }

    @PostMapping("/login")
    fun login(@Valid @RequestBody body: LoginRequest): TokenResponse {
        val user = userRepository.findByEmail(body.email) ?: throw InvalidCredentialsException()
        if (!passwordEncoder.matches(body.password, user.passwordHash)) throw InvalidCredentialsException()
        return TokenResponse(
            accessToken = jwtService.issue(user.id, user.email),
            expiresIn = jwtService.expirationSeconds(),
        )
    }

    @GetMapping("/me")
    fun me(@AuthenticationPrincipal user: User): UserResponse = UserResponse.from(user)
}
```

### 10.11.2 `NoteService.kt`

`src/main/kotlin/com/example/noteapi/note/NoteService.kt`:

```kotlin
package com.example.noteapi.note

import com.example.noteapi.common.NoteNotFoundException
import com.example.noteapi.user.User
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class NoteService(private val repository: NoteRepository) {

    fun search(user: User, q: String?, pageable: Pageable): Page<Note> =
        repository.search(user.id, q, pageable)

    fun get(user: User, id: UUID): Note {
        val note = repository.findById(id).orElseThrow { NoteNotFoundException(id) }
        if (note.user.id != user.id) throw NoteNotFoundException(id)        // 소유자 아니면 404 (403보다 안전)
        return note
    }

    @Transactional
    fun create(user: User, req: CreateNoteRequest): Note =
        repository.save(Note(user = user, title = req.title, content = req.content))

    @Transactional
    fun update(user: User, id: UUID, req: UpdateNoteRequest): Note {
        val note = get(user, id)
        req.title?.let { note.title = it }
        req.content?.let { note.content = it }
        return note
    }

    @Transactional
    fun delete(user: User, id: UUID) {
        val note = get(user, id)
        repository.delete(note)
    }
}
```

> **소유권 확인이 왜 중요한가**: 다른 사용자의 메모를 가져오려는 시도에 대해 **404 Not Found**를 반환하는 게 일반적입니다(403은 "그 자원이 존재함"을 노출하는 셈). 이 가이드는 일관되게 404로 처리합니다.

### 10.11.3 `NoteController.kt`

`src/main/kotlin/com/example/noteapi/note/NoteController.kt`:

```kotlin
package com.example.noteapi.note

import com.example.noteapi.user.User
import jakarta.validation.Valid
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PageableDefault
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import java.net.URI
import java.util.UUID

@RestController
@RequestMapping("/api/v1/notes")
class NoteController(private val service: NoteService) {

    @GetMapping
    fun list(
        @AuthenticationPrincipal user: User,
        @RequestParam(required = false) q: String?,
        @PageableDefault(size = 20, sort = ["createdAt"]) pageable: Pageable,
    ): Page<NoteResponse> =
        service.search(user, q, pageable).map(NoteResponse::from)

    @GetMapping("/{id}")
    fun get(
        @AuthenticationPrincipal user: User,
        @PathVariable id: UUID,
    ): NoteResponse = NoteResponse.from(service.get(user, id))

    @PostMapping
    fun create(
        @AuthenticationPrincipal user: User,
        @Valid @RequestBody body: CreateNoteRequest,
    ): ResponseEntity<NoteResponse> {
        val saved = service.create(user, body)
        return ResponseEntity
            .created(URI.create("/api/v1/notes/${saved.id}"))
            .body(NoteResponse.from(saved))
    }

    @PatchMapping("/{id}")
    fun update(
        @AuthenticationPrincipal user: User,
        @PathVariable id: UUID,
        @Valid @RequestBody body: UpdateNoteRequest,
    ): NoteResponse = NoteResponse.from(service.update(user, id, body))

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(
        @AuthenticationPrincipal user: User,
        @PathVariable id: UUID,
    ) {
        service.delete(user, id)
    }
}
```

---

## 10.12 도메인 예외와 글로벌 핸들러

### 10.12.1 `common/DomainExceptions.kt`

`src/main/kotlin/com/example/noteapi/common/DomainExceptions.kt`:

```kotlin
package com.example.noteapi.common

import java.util.UUID

class DuplicateEmailException(val email: String) :
    RuntimeException("Email already used: $email")

class InvalidCredentialsException :
    RuntimeException("Invalid credentials")

class NoteNotFoundException(val noteId: UUID) :
    RuntimeException("Note not found: $noteId")
```

### 10.12.2 `common/GlobalExceptionHandler.kt`

`src/main/kotlin/com/example/noteapi/common/GlobalExceptionHandler.kt`:

```kotlin
package com.example.noteapi.common

import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.MethodArgumentNotValidException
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

    @ExceptionHandler(NoteNotFoundException::class)
    fun noteNotFound(ex: NoteNotFoundException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Note ${ex.noteId} not found").apply {
            title = "Note Not Found"
            setProperty("noteId", ex.noteId)
        }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun validation(ex: MethodArgumentNotValidException): ProblemDetail {
        val errors = ex.bindingResult.fieldErrors.map {
            mapOf("field" to it.field, "rejected" to it.rejectedValue, "reason" to it.defaultMessage)
        }
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request").apply {
            title = "Validation Failed"
            setProperty("errors", errors)
        }
    }
}
```

---

## 10.13 메인 클래스

`src/main/kotlin/com/example/noteapi/NoteApiApplication.kt`:

```kotlin
package com.example.noteapi

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication
import org.springframework.data.jpa.repository.config.EnableJpaAuditing

@SpringBootApplication
@ConfigurationPropertiesScan         // JwtProperties 자동 등록
@EnableJpaAuditing                    // @CreatedDate / @LastModifiedDate 활성화
class NoteApiApplication

fun main(args: Array<String>) {
    runApplication<NoteApiApplication>(*args)
}
```

---

## 10.14 Docker Compose로 PostgreSQL 띄우기

10.2에서 임시로 띄운 컨테이너를 정리하고 Compose로 통일합니다.

```bash
docker rm -f noteapi-pg
```

`compose.yaml`:

```yaml
services:
  db:
    image: postgres:17
    container_name: noteapi-pg
    restart: unless-stopped
    environment:
      POSTGRES_USER: ${DB_USERNAME:-noteapi}
      POSTGRES_PASSWORD: ${DB_PASSWORD:-noteapi}
      POSTGRES_DB: ${DB_NAME:-noteapi}
    ports:
      - "${DB_PORT:-5432}:5432"
    volumes:
      - pgdata:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U $${POSTGRES_USER}"]
      interval: 5s
      timeout: 5s
      retries: 5

volumes:
  pgdata:
```

```bash
docker compose up -d
docker compose ps              # db가 healthy인지 확인
```

---

## 10.15 빌드 및 실행

```bash
# .env 파일이 있어야 함 (10.5 참고)
set -a && source .env && set +a
./gradlew bootRun --args='--spring.profiles.active=dev'
```

부팅 로그에서 다음을 확인:
- `Flyway Community Edition x.x.x by Redgate ...`
- `Successfully applied 2 migrations to schema "public"` (V1, V2)
- `Tomcat started on port 8080 (http) ...`

---

## 10.16 수동 테스트 (전 시나리오)

### 10.16.1 회원가입

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/signup \
    -H "Content-Type: application/json" \
    -d '{"email":"alice@example.com","password":"correct-horse-battery-staple","name":"Alice"}'
# HTTP/1.1 201 Created
```

### 10.16.2 로그인 → 토큰 저장

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
    -H "Content-Type: application/json" \
    -d '{"email":"alice@example.com","password":"correct-horse-battery-staple"}' \
    | jq -r .accessToken)
echo "토큰: ${TOKEN:0:30}..."
```

### 10.16.3 내 정보 조회

```bash
curl -s http://localhost:8080/api/v1/auth/me \
    -H "Authorization: Bearer $TOKEN" | jq
```

### 10.16.4 메모 생성

```bash
curl -i -X POST http://localhost:8080/api/v1/notes \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{"title":"첫 메모","content":"안녕 세계"}'
# HTTP/1.1 201 Created
# Location: /api/v1/notes/{uuid}

NOTE_ID=$(curl -s -X POST http://localhost:8080/api/v1/notes \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{"title":"두 번째 메모","content":"오늘 할 일"}' | jq -r .id)
echo "Note ID: $NOTE_ID"
```

### 10.16.5 검색 + 페이지

```bash
curl -s "http://localhost:8080/api/v1/notes?q=메모&size=10&sort=createdAt,desc" \
    -H "Authorization: Bearer $TOKEN" | jq
```

### 10.16.6 부분 수정

```bash
curl -X PATCH "http://localhost:8080/api/v1/notes/$NOTE_ID" \
    -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d '{"content":"바뀐 내용"}'
```

### 10.16.7 다른 사용자 시나리오 (소유권 검증)

```bash
# Bob 회원가입 + 로그인
curl -X POST http://localhost:8080/api/v1/auth/signup \
    -H "Content-Type: application/json" \
    -d '{"email":"bob@example.com","password":"another-strong-password","name":"Bob"}'

BOB_TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
    -H "Content-Type: application/json" \
    -d '{"email":"bob@example.com","password":"another-strong-password"}' \
    | jq -r .accessToken)

# Bob이 Alice의 메모를 조회 시도 → 404
curl -i "http://localhost:8080/api/v1/notes/$NOTE_ID" \
    -H "Authorization: Bearer $BOB_TOKEN"
# HTTP/1.1 404 Not Found
```

### 10.16.8 삭제

```bash
curl -i -X DELETE "http://localhost:8080/api/v1/notes/$NOTE_ID" \
    -H "Authorization: Bearer $TOKEN"
# HTTP/1.1 204 No Content
```

---

## 10.17 통합 테스트 (한 가지 시나리오)

`src/test/kotlin/com/example/noteapi/note/NoteEndToEndTest.kt`:

```kotlin
package com.example.noteapi.note

import tools.jackson.databind.json.JsonMapper
import com.example.noteapi.user.UserRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class NoteEndToEndTest(
    @Autowired val mockMvc: MockMvc,
    @Autowired val mapper: JsonMapper,
    @Autowired val userRepository: UserRepository,
    @Autowired val noteRepository: NoteRepository,
) {

    @BeforeEach
    fun setUp() {
        noteRepository.deleteAll()
        userRepository.deleteAll()
    }

    @Test
    fun `signup login create get`() {
        // 회원가입
        mockMvc.post("/api/v1/auth/signup") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"email":"a@b.com","password":"password123","name":"A"}"""
        }.andExpect { status { isCreated() } }

        // 로그인
        val loginJson = mockMvc.post("/api/v1/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"email":"a@b.com","password":"password123"}"""
        }.andExpect { status { isOk() } }
            .andReturn().response.contentAsString
        val token = mapper.readTree(loginJson).get("accessToken").asText()

        // 메모 생성
        val createJson = mockMvc.post("/api/v1/notes") {
            contentType = MediaType.APPLICATION_JSON
            header("Authorization", "Bearer $token")
            content = """{"title":"테스트","content":"본문"}"""
        }.andExpect { status { isCreated() } }
            .andReturn().response.contentAsString
        val noteId = mapper.readTree(createJson).get("id").asText()

        // 단건 조회
        mockMvc.get("/api/v1/notes/$noteId") {
            header("Authorization", "Bearer $token")
        }.andExpect {
            status { isOk() }
            jsonPath("$.title") { value("테스트") }
        }

        // 삭제
        mockMvc.delete("/api/v1/notes/$noteId") {
            header("Authorization", "Bearer $token")
        }.andExpect { status { isNoContent() } }
    }
}
```

> 위 테스트는 실제 Postgres가 떠있는 상태에서 동작합니다. CI 환경에서 자동화하려면 **Testcontainers**(`org.testcontainers:postgresql`)로 테스트 시작 시 PostgreSQL 컨테이너를 자동 띄우는 패턴이 표준입니다(본 가이드 범위 밖).

---

## 10.18 Docker 이미지 빌드 + 배포

### 10.18.1 Dockerfile

09.5의 Multi-stage Dockerfile을 그대로 프로젝트 루트에 복사. 또는 더 간단하게:

```bash
./gradlew bootBuildImage \
    --imageName=ghcr.io/myorg/note-api:0.0.1-SNAPSHOT
```

### 10.18.2 Railway 배포

09.7 절차 그대로:

1. https://railway.app → New Project → "Deploy from GitHub Repo" → 본 저장소
2. PostgreSQL 서비스 추가
3. Variables에 `JWT_SECRET`, `SPRING_PROFILES_ACTIVE=prod` 추가
4. 자동 배포 완료

### 10.18.3 자동 마이그레이션

운영 환경에서 처음 부팅하면 Flyway가 V1, V2를 자동 적용합니다. 이후 새 마이그레이션은 `V3__...sql`을 추가해 push.

---

## 10.19 이 챕터 요약

- 회원가입/로그인 + JWT + 자기 메모 CRUD가 한 프로젝트에 모였다.
- 각 챕터의 패턴을 그대로 합치는 것만으로도 운영 가능한 작은 API가 만들어진다.
- 핵심: **소유자 기반 접근 제어**(다른 사용자 자원은 404로 처리), **Flyway 마이그레이션**, **PostgreSQL + Docker Compose**.
- 다음 챕터(11)에서는 더 큰 도메인 모델(User-Post-Comment-Tag)과 페이지네이션·검색·정렬을 다룹니다.

---

← [09. 배포](09-deployment.md) | 다음 문서로 이동: **[11. 종합 예제 2 — Blog API →](11-project-blog-api.md)**
