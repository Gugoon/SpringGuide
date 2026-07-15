# 05. 라우팅과 JSON 요청/응답

> **이 챕터의 목표**
> - Spring MVC의 라우팅 어노테이션을 모두 익힌다.
> - 경로/쿼리/헤더/바디로 들어오는 데이터를 Kotlin 타입으로 받아오는 방법을 마스터한다.
> - JSON 직렬화·검증·에러 응답을 일관된 방식으로 작성한다.

---

## 5.1 라우팅 기본 복습

### 5.1.1 가장 단순한 컨트롤러

```kotlin
@RestController
class HelloController {

    @GetMapping("/hello")
    fun hello(): String = "Hello!"
}
```

- `@RestController` = `@Controller` + `@ResponseBody`. 메서드 반환값이 응답 바디로 직렬화됨.
- `@GetMapping("/hello")` = HTTP **GET** 메서드 + 경로 `/hello`.

### 5.1.2 HTTP 메서드별 매핑

| 어노테이션 | 메서드 | 멱등성 |
|------------|--------|--------|
| `@GetMapping` | GET | ✓ |
| `@PostMapping` | POST | ✗ |
| `@PutMapping` | PUT | ✓ |
| `@PatchMapping` | PATCH | ✗ |
| `@DeleteMapping` | DELETE | ✓ |
| `@RequestMapping(method = [HEAD])` | HEAD | ✓ |
| `@RequestMapping(method = [OPTIONS])` | OPTIONS | ✓ |

`@RequestMapping`은 모든 메서드의 메타 어노테이션이며, 위 5개의 단축형 어노테이션은 가독성을 위해 만들어진 것입니다. 두 메서드를 한 핸들러로 묶으려면 명시적으로 `@RequestMapping`을 씁니다.

```kotlin
@RequestMapping("/items", method = [RequestMethod.GET, RequestMethod.HEAD])
fun listOrHead(): List<Item> = ...
```

### 5.1.3 클래스 레벨 prefix와 그룹화

`@RequestMapping`을 클래스에 붙이면 **모든 메서드의 prefix**가 됩니다.

```kotlin
@RestController
@RequestMapping("/api/v1/users")
class UserController {

    @GetMapping              // GET /api/v1/users
    fun list(): List<User> = ...

    @GetMapping("/{id}")     // GET /api/v1/users/{id}
    fun get(@PathVariable id: UUID): User = ...

    @PostMapping             // POST /api/v1/users
    fun create(@RequestBody body: CreateUserRequest): User = ...
}
```

이 방식으로 RESTful 자원 단위로 컨트롤러를 묶는 게 관례입니다.

### 5.1.4 슬래시 끝 처리

Spring Boot 3.0부터 trailing slash 매칭이 **기본 비활성화**입니다. 즉 `/users`와 `/users/`는 서로 다른 경로로 취급됩니다(이전 버전은 자동 매칭). Spring Boot 4(Framework 7)에서는 이 옵션 자체가 제거되어 `WebMvcConfigurer`로 다시 켤 수 없습니다. 호환성이 꼭 필요하면 `UrlHandlerFilter` 빈으로 처리하고(`UrlHandlerFilter.trailingSlashHandler("/**").wrapRequest().build()`), 권장 패턴은 경로를 **하나로 통일**해서 사용하는 것입니다.

---

## 5.2 경로 파라미터

### 5.2.1 동적 경로 선언

```kotlin
@GetMapping("/users/{id}")
fun get(@PathVariable id: Long): User = ...
```

`{id}` 자리에 들어오는 문자열을 `@PathVariable`이 자동으로 Kotlin 함수 매개변수에 바인딩합니다. 이름이 같으면 어노테이션의 `value` 인자를 생략할 수 있습니다.

### 5.2.2 타입 변환

Spring이 기본 지원하는 타입은 모두 자동 변환됩니다.

```kotlin
@GetMapping("/posts/{id}")
fun byLong(@PathVariable id: Long): Post = ...

@GetMapping("/orders/{uuid}")
fun byUuid(@PathVariable uuid: UUID): Order = ...

@GetMapping("/files/{path}")
fun byString(@PathVariable path: String): File = ...
```

변환 실패(예: `id`에 `"abc"` 같은 문자열)는 자동으로 **400 Bad Request**로 처리됩니다.

### 5.2.3 여러 파라미터

```kotlin
@GetMapping("/users/{userId}/posts/{postId}")
fun userPost(
    @PathVariable userId: UUID,
    @PathVariable postId: Long,
): Post = ...
```

### 5.2.4 어노테이션 이름 명시

함수 매개변수 이름과 경로 변수 이름이 다를 때 명시할 수 있습니다.

```kotlin
@GetMapping("/users/{userId}")
fun get(@PathVariable("userId") id: UUID): User = ...
```

### 5.2.5 Optional 경로 파라미터는 없다

REST 관례상 경로 파라미터는 **필수**입니다. "있을 수도 없을 수도 있는" 값은 쿼리 파라미터로 표현하세요.

---

## 5.3 경로 패턴 — 와일드카드와 캐치올

Spring Boot 3+의 기본 매처는 **PathPattern**(`AntPathMatcher`의 후속)입니다. PathPattern은 Ant 문법과 거의 동일하되, 다음의 명확한 규칙을 갖습니다.

### 5.3.1 `?` — 한 글자

```kotlin
@GetMapping("/file?.txt")        // /fileA.txt, /fileB.txt 매칭, /fileAB.txt는 안 됨
```

### 5.3.2 `*` — 한 세그먼트의 문자열

```kotlin
@GetMapping("/users/*/profile")  // /users/alice/profile, /users/bob/profile 매칭
                                 // /users/alice/extra/profile 은 안 됨 (한 세그먼트만)
```

### 5.3.3 `**` — 0개 이상의 세그먼트 (패턴의 끝에서만)

```kotlin
@GetMapping("/static/**")        // /static/, /static/css/main.css, /static/img/a/b/c.png 모두 매칭
```

> **주의**: PathPattern에서는 **`**`은 패턴의 마지막에만 올 수 있습니다.** `/foo/**/bar` 같은 형태는 허용되지 않습니다(AntPathMatcher와의 차이점).

### 5.3.4 `{*name}` — 다중 세그먼트 캡처

```kotlin
@GetMapping("/files/{*path}")
fun file(@PathVariable path: String): Resource {
    // /files/a/b/c.txt → path = "/a/b/c.txt"
    return resourceFor(path)
}
```

### 5.3.5 정규식 제약

```kotlin
@GetMapping("/users/{id:\\d+}")  // 숫자만 허용
fun byNumeric(@PathVariable id: Long): User = ...
```

---

## 5.4 쿼리 파라미터

### 5.4.1 단일 값

```kotlin
@GetMapping("/users")
fun list(@RequestParam page: Int): List<User> = ...
// GET /users?page=2
```

### 5.4.2 기본값 + 선택적

```kotlin
@GetMapping("/users")
fun list(
    @RequestParam(defaultValue = "0") page: Int,
    @RequestParam(defaultValue = "20") size: Int,
    @RequestParam(required = false) keyword: String?,
): List<User> = ...
// GET /users               (page=0, size=20, keyword=null)
// GET /users?page=1&keyword=alice
```

`required = false`로 두면 누락을 허용하고 Kotlin 측은 `String?`으로 받습니다. `defaultValue`를 주면 누락 시 그 값이 들어옵니다(`required`도 자동으로 false).

### 5.4.3 여러 값

```kotlin
@GetMapping("/posts")
fun byTags(@RequestParam tags: List<String>): List<Post> = ...
// GET /posts?tags=kotlin&tags=spring  → ["kotlin", "spring"]
// GET /posts?tags=kotlin,spring       → ["kotlin", "spring"]  (콤마 분리도 자동)
```

### 5.4.4 객체로 한 번에 받기

여러 쿼리 파라미터를 객체에 모으는 방법.

```kotlin
data class UserSearchQuery(
    val page: Int = 0,
    val size: Int = 20,
    val sort: String = "createdAt,desc",
    val keyword: String? = null,
)

@GetMapping("/users")
fun list(@ModelAttribute query: UserSearchQuery): Page<User> = ...
// GET /users?page=1&size=10&sort=name,asc&keyword=alice
```

`@ModelAttribute`는 GET·POST의 form/쿼리 데이터를 객체에 바인딩합니다(`@RequestBody`와 다릅니다 — 그건 JSON 바디용). 이름이 헷갈려서 생략할 수도 있지만, 명시하는 게 가독성이 좋습니다.

> **Spring Data JPA의 `Pageable`을 쓰면** 위 같은 보일러플레이트 없이 `page`, `size`, `sort`를 자동으로 받습니다(06장 참고).

```kotlin
@GetMapping("/users")
fun list(pageable: Pageable, @RequestParam keyword: String?): Page<User> = ...
```

---

## 5.5 요청 헤더

### 5.5.1 단일 헤더 읽기

```kotlin
@GetMapping("/info")
fun info(
    @RequestHeader("X-Request-Id") requestId: String,
    @RequestHeader("Accept-Language", defaultValue = "ko") lang: String,
    @RequestHeader("User-Agent", required = false) ua: String?,
): InfoResponse = ...
```

### 5.5.2 모든 헤더 한 번에

```kotlin
@GetMapping("/debug")
fun debug(@RequestHeader headers: HttpHeaders): Map<String, String> =
    headers.toSingleValueMap()
```

### 5.5.3 인증 헤더

```kotlin
@GetMapping("/me")
fun me(@RequestHeader("Authorization") auth: String): User {
    // "Bearer xxx..." 형태에서 토큰만 추출
    val token = auth.removePrefix("Bearer ").trim()
    ...
}
```

08장 인증 챕터에서는 이 헤더를 직접 파싱하지 않고 Spring Security 필터가 처리한 결과(`SecurityContext`)를 받아오는 방식으로 바꿉니다.

---

## 5.6 요청 바디 — `@RequestBody` + DTO

### 5.6.1 개념

POST/PUT/PATCH 요청의 JSON 바디를 Kotlin `data class`로 받아오려면 `@RequestBody`를 씁니다.

```kotlin
data class CreateUserRequest(
    val email: String,
    val name: String,
    val age: Int? = null,
)

@PostMapping("/users")
fun create(@RequestBody body: CreateUserRequest): User = ...
```

요청:

```bash
curl -X POST http://localhost:8080/users \
    -H "Content-Type: application/json" \
    -d '{"email":"a@b.com","name":"Alice","age":30}'
```

### 5.6.2 Jackson과 Kotlin

Spring Boot 4.0의 기본 직렬화 라이브러리는 **Jackson 3**입니다. `jackson-module-kotlin`(Initializr가 자동 추가)이 다음을 처리합니다.

- `data class`의 기본 생성자가 없어도 모든 매개변수가 있는 생성자를 자동으로 사용
- Kotlin의 nullable 정보(`String?` vs `String`)를 인식하여 검증
- 기본값(`val age: Int? = null`)이 있는 필드는 JSON에 누락되어도 OK

> **Jackson 3 패키지 변경 주의**: Jackson 3는 `com.fasterxml.jackson.*` → `tools.jackson.*`로 패키지가 바뀌었습니다. 단 **어노테이션 모듈만은 호환을 위해 `com.fasterxml.jackson.annotation` 그대로 유지**됩니다. 즉 `import com.fasterxml.jackson.annotation.JsonProperty`는 Spring Boot 4.0에서도 정확합니다.

### 5.6.3 응답 인코딩

`@RestController` 메서드의 반환값은 자동으로 JSON으로 직렬화됩니다.

```kotlin
data class UserResponse(
    val id: UUID,
    val email: String,
    val name: String,
    val createdAt: Instant,
)

@GetMapping("/users/{id}")
fun get(@PathVariable id: UUID): UserResponse = UserResponse(
    id = id,
    email = "a@b.com",
    name = "Alice",
    createdAt = Instant.now(),
)
```

응답:

```json
{
    "id": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
    "email": "a@b.com",
    "name": "Alice",
    "createdAt": "2026-05-05T09:00:00.000Z"
}
```

### 5.6.4 모델 vs DTO

운영 가능한 코드에서는 **JPA 엔티티를 컨트롤러에서 직접 반환하지 마세요.** 다음 이유 때문입니다.

1. **순환 참조** — 양방향 관계(`User ↔ Post`)에서 무한 루프
2. **N+1 문제** — Lazy 필드를 직렬화하다 추가 쿼리 폭발
3. **계약 깨짐** — DB 스키마가 바뀔 때마다 API 응답도 바뀜
4. **민감 필드 노출** — `passwordHash`까지 같이 직렬화될 위험

대신 **DTO(Data Transfer Object)** 를 정의하고 매핑합니다.

```kotlin
@Entity
class User(
    var email: String,
    var passwordHash: String,    // 절대 응답에 포함 X
    var name: String,
) {
    @Id @GeneratedValue
    var id: UUID? = null

    var createdAt: Instant = Instant.now()
}
// 06장에서 자세히 — entity는 data class가 아닌 일반 class, 모든 프로퍼티는 var

data class UserResponse(
    val id: UUID,
    val email: String,
    val name: String,
    val createdAt: Instant,
) {
    companion object {
        fun from(entity: User) = UserResponse(
            id = entity.id!!,
            email = entity.email,
            name = entity.name,
            createdAt = entity.createdAt,
        )
    }
}
```

이 패턴은 06·07장에서 본격적으로 보여집니다.

---

## 5.7 Jackson 커스터마이징

### 5.7.1 날짜 포맷

기본 Jackson 설정으로 `Instant`/`LocalDateTime` 등 `java.time`은 ISO 8601 문자열로 직렬화됩니다(`2026-05-05T09:00:00Z`). 관련 `application.yml` 설정:

```yaml
spring:
  jackson:
    date-format: yyyy-MM-dd HH:mm:ss   # java.util.Date/Calendar 에만 적용됨 (java.time 에는 영향 없음)
    time-zone: Asia/Seoul
    datatype:
      datetime:
        write-dates-as-timestamps: false   # 기본 false (ISO 문자열). true면 epoch 정수
```

> **주의**: `spring.jackson.date-format`은 레거시 `java.util.Date`/`Calendar` 직렬화에만 적용됩니다. `Instant`/`LocalDateTime`/`LocalDate` 같은 `java.time` 타입은 `DateTimeFormatter` 기반으로 직렬화되어 이 속성의 영향을 받지 않습니다. `java.time` 타입의 출력 포맷을 바꾸려면 아래의 필드별 `@JsonFormat`(또는 커스텀 직렬화기)을 사용하세요. 또한 Spring Boot 4(Jackson 3)에서는 `write-dates-as-timestamps`가 `spring.jackson.datatype.datetime.*` 아래로 이동했습니다(옛 `spring.jackson.serialization.write-dates-as-timestamps`는 기동 시 바인딩 오류를 냅니다).

특정 필드만 다른 포맷이 필요하면 어노테이션:

```kotlin
import com.fasterxml.jackson.annotation.JsonFormat   // (Jackson 3에서도 이 패키지 그대로)

data class EventResponse(
    val id: UUID,
    @JsonFormat(pattern = "yyyy-MM-dd")
    val date: LocalDate,
    val createdAt: Instant,
)
```

### 5.7.2 snake_case ↔ camelCase

JSON 키를 snake_case로 통일하고 싶을 때:

```yaml
spring:
  jackson:
    property-naming-strategy: SNAKE_CASE
```

이렇게 하면 `data class UserResponse(val createdAt: Instant)` 가 `{"created_at":"..."}`로 직렬화됩니다. 역직렬화에서도 양방향으로 동작합니다.

특정 필드만 다른 키 이름이 필요하면 `@JsonProperty`:

```kotlin
import com.fasterxml.jackson.annotation.JsonProperty

data class TokenResponse(
    @JsonProperty("access_token")
    val accessToken: String,
    @JsonProperty("expires_in")
    val expiresIn: Long,
)
```

### 5.7.3 직렬화 시 null 필드 제거

```yaml
spring:
  jackson:
    default-property-inclusion: non_null    # null 필드 자동 제외
```

```kotlin
@JsonInclude(JsonInclude.Include.NON_NULL)   // 클래스 단위로 적용
data class PartialUserResponse(
    val id: UUID,
    val email: String?,
    val name: String?,
)
```

### 5.7.4 JsonMapper 빈 직접 등록 (드물게)

전체 동작을 더 세밀하게 제어해야 하면 `ObjectMapper`(Jackson 2) 또는 `JsonMapper`(Jackson 3) 빈을 직접 등록합니다.

```kotlin
@Configuration
class JacksonConfig {

    @Bean
    fun jsonMapper(): tools.jackson.databind.json.JsonMapper =
        tools.jackson.databind.json.JsonMapper.builder()
            .addModule(tools.jackson.module.kotlin.kotlinModule())
            // Jackson 3부터 java.time 지원(옛 jackson-datatype-jsr310)이 jackson-databind에 내장되어 별도 모듈 등록이 필요 없습니다.
            // WRITE_DATES_AS_TIMESTAMPS는 SerializationFeature에서 DateTimeFeature로 이동했고, 기본값이 이미 false(ISO)라 아래 줄은 생략해도 됩니다.
            .configure(tools.jackson.databind.cfg.DateTimeFeature.WRITE_DATES_AS_TIMESTAMPS, false)
            .build()
}
```

> 학습 단계에서는 거의 필요 없습니다. `application.yml` 설정으로 충분합니다.

---

## 5.8 응답 상태 코드

### 5.8.1 `@ResponseStatus` — 정적

```kotlin
@PostMapping("/users")
@ResponseStatus(HttpStatus.CREATED)
fun create(@RequestBody body: CreateUserRequest): UserResponse = ...
```

생성 성공이면 항상 201을 반환합니다.

### 5.8.2 `ResponseEntity` — 동적

상태 코드와 헤더를 동적으로 결정해야 할 때.

```kotlin
@PostMapping("/users")
fun create(@RequestBody body: CreateUserRequest): ResponseEntity<UserResponse> {
    val saved = userService.create(body)
    val location = URI.create("/users/${saved.id}")
    return ResponseEntity.created(location).body(UserResponse.from(saved))
    // 201 Created + Location 헤더
}

@DeleteMapping("/users/{id}")
fun delete(@PathVariable id: UUID): ResponseEntity<Unit> {
    userService.delete(id)
    return ResponseEntity.noContent().build()       // 204 No Content
}
```

### 5.8.3 자주 쓰는 상태 코드 빌더

| 빌더 | 상태 코드 |
|------|-----------|
| `ResponseEntity.ok(body)` | 200 |
| `ResponseEntity.created(uri).body(body)` | 201 + Location |
| `ResponseEntity.accepted().build()` | 202 |
| `ResponseEntity.noContent().build()` | 204 |
| `ResponseEntity.badRequest().body(error)` | 400 |
| `ResponseEntity.notFound().build()` | 404 |
| `ResponseEntity.status(HttpStatus.CONFLICT).body(error)` | 409 |

---

## 5.9 에러 처리

### 5.9.1 `ResponseStatusException` — 즉시 반환

핸들러 한복판에서 던지면 Spring이 잡아서 응답으로 변환합니다.

```kotlin
@GetMapping("/users/{id}")
fun get(@PathVariable id: UUID): UserResponse {
    val user = userRepository.findById(id).orElseThrow {
        ResponseStatusException(HttpStatus.NOT_FOUND, "User not found")
    }
    return UserResponse.from(user)
}
```

### 5.9.2 도메인 예외 + 글로벌 핸들러

`ResponseStatusException`을 컨트롤러마다 직접 던지는 대신, **도메인 예외**를 만들고 **글로벌 핸들러**가 일괄 변환하는 패턴이 더 깔끔합니다.

도메인 예외:

```kotlin
class UserNotFoundException(val userId: UUID) :
    RuntimeException("User not found: $userId")

class DuplicateEmailException(val email: String) :
    RuntimeException("Email already used: $email")
```

서비스에서:

```kotlin
fun get(id: UUID): User =
    userRepository.findById(id).orElseThrow { UserNotFoundException(id) }
```

### 5.9.3 `@RestControllerAdvice` + ProblemDetail (RFC 9457)

**ProblemDetail**은 API 에러 응답을 표준 JSON 형식(`type`, `title`, `status`, `detail`, `instance`)으로 통일하는 [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457.html) (구 7807) 명세입니다. 클라이언트가 모든 에러를 같은 구조로 파싱할 수 있어, 응답마다 다른 형태의 에러 JSON을 만드는 수고를 덜어줍니다.

Spring Framework 6+ / Spring Boot 3+ 부터 이를 표준 1급 시민으로 지원합니다.

```kotlin
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(UserNotFoundException::class)
    fun handleUserNotFound(ex: UserNotFoundException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.message ?: "User not found").apply {
            title = "User Not Found"
            setProperty("userId", ex.userId)
        }

    @ExceptionHandler(DuplicateEmailException::class)
    fun handleDuplicateEmail(ex: DuplicateEmailException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.message!!).apply {
            title = "Duplicate Email"
            setProperty("email", ex.email)
        }
}
```

응답 예 (404 케이스):

```http
HTTP/1.1 404 Not Found
Content-Type: application/problem+json

{
    "type": "about:blank",
    "title": "User Not Found",
    "status": 404,
    "detail": "User not found: f47ac10b-...",
    "instance": "/api/v1/users/f47ac10b-...",
    "userId": "f47ac10b-..."
}
```

`Content-Type: application/problem+json`이 자동으로 설정됩니다. RFC 9457 표준 필드(`type`, `title`, `status`, `detail`, `instance`)와 추가 필드(`userId` 등)가 함께 직렬화됩니다.

### 5.9.4 검증 오류 자동 처리

`@Valid` 검증 실패는 Spring Boot가 자동으로 `MethodArgumentNotValidException`을 던지고, 다음 설정만 켜면 ProblemDetail로 응답합니다.

```yaml
spring:
  mvc:
    problemdetails:
      enabled: true
```

이 한 줄로 검증 오류·404·405 등 Spring 내부 예외도 모두 ProblemDetail 형식으로 통일됩니다.

---

## 5.10 검증 (Bean Validation 3)

### 5.10.1 의존성 추가

`build.gradle.kts`:

```kotlin
implementation("org.springframework.boot:spring-boot-starter-validation")
```

이 한 줄로 Jakarta Bean Validation 3 + Hibernate Validator가 들어옵니다.

### 5.10.2 DTO에 어노테이션 부착

```kotlin
import jakarta.validation.constraints.*

data class CreateUserRequest(
    @field:Email(message = "올바른 이메일 형식이 아닙니다")
    @field:NotBlank
    val email: String,

    @field:NotBlank
    @field:Size(min = 2, max = 30, message = "이름은 2~30자")
    val name: String,

    @field:Min(0)
    @field:Max(150)
    val age: Int? = null,
)
```

> **`@field:` 접두어가 매우 중요**합니다. Kotlin의 `data class` 프로퍼티는 기본적으로 어노테이션이 **getter**에 적용되는데, Bean Validation은 **field**에서 어노테이션을 찾습니다. `@field:` 또는 `@get:`을 명시적으로 붙여야 검증이 동작합니다.

### 5.10.3 컨트롤러에 `@Valid`

```kotlin
@PostMapping("/users")
fun create(@Valid @RequestBody body: CreateUserRequest): UserResponse = ...
```

검증 실패 시 자동으로 400 + ProblemDetail로 응답됩니다(`spring.mvc.problemdetails.enabled=true` 활성화 시).

```http
HTTP/1.1 400 Bad Request
Content-Type: application/problem+json

{
    "type": "about:blank",
    "title": "Bad Request",
    "status": 400,
    "detail": "Invalid request content.",
    "instance": "/users",
    "errors": [
        {
            "field": "email",
            "rejectedValue": "not-an-email",
            "message": "올바른 이메일 형식이 아닙니다"
        }
    ]
}
```

> Spring Boot 4.0의 기본 ProblemDetail 출력은 위 정확한 형태와 살짝 다를 수 있어, 통합 응답 형식을 강제하려면 `@RestControllerAdvice`에서 `MethodArgumentNotValidException`도 직접 핸들링하는 게 안전합니다(아래 참고).

### 5.10.4 검증 오류 커스텀 매핑

```kotlin
@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException): ProblemDetail {
        val errors = ex.bindingResult.fieldErrors.map { fieldError ->
            mapOf(
                "field" to fieldError.field,
                "rejected" to fieldError.rejectedValue,
                "reason" to fieldError.defaultMessage,
            )
        }
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed").apply {
            title = "Validation Failed"
            setProperty("errors", errors)
        }
    }
}
```

### 5.10.5 자주 쓰는 검증 어노테이션

| 어노테이션 | 의미 |
|-----------|------|
| `@NotNull` | null 금지 |
| `@NotBlank` | null/빈 문자열/공백만 금지 (String 전용) |
| `@NotEmpty` | null/빈 컬렉션·String 금지 |
| `@Email` | 이메일 형식 |
| `@Size(min, max)` | 길이/개수 |
| `@Min(n)`, `@Max(n)` | 숫자 범위 |
| `@Positive`, `@PositiveOrZero` | 양수 |
| `@Negative`, `@NegativeOrZero` | 음수 |
| `@Pattern(regexp = ...)` | 정규식 |
| `@Past`, `@Future` | 시점 비교 |
| `@DecimalMin`, `@DecimalMax` | BigDecimal 범위 |

---

## 5.11 콘텐츠 협상 (Content Negotiation)

### 5.11.1 Produces / Consumes

```kotlin
@RestController
@RequestMapping("/api/v1/users", produces = ["application/json"])
class UserController {

    @PostMapping(consumes = ["application/json"])
    fun create(@RequestBody body: CreateUserRequest): UserResponse = ...
}
```

`produces`는 응답이 만들 수 있는 미디어 타입, `consumes`는 받아들일 수 있는 요청 미디어 타입. 클라이언트의 `Accept` 헤더와 매칭됩니다.

### 5.11.2 동일 경로, 다른 응답 타입

`Accept` 헤더에 따라 다른 응답을 주는 패턴:

```kotlin
@GetMapping("/users/{id}", produces = ["application/json"])
fun getJson(@PathVariable id: UUID): UserResponse = ...

@GetMapping("/users/{id}", produces = ["application/xml"])
fun getXml(@PathVariable id: UUID): UserResponse = ...
```

> XML 응답을 위해서는 `jackson-dataformat-xml` 의존성도 추가해야 하며, 본 가이드 범위는 JSON만 다룹니다.

---

## 5.12 CORS 설정

### 5.12.1 컨트롤러 레벨

```kotlin
@RestController
@CrossOrigin(origins = ["https://myapp.com"], maxAge = 3600)
class UserController { ... }
```

### 5.12.2 메서드 레벨

```kotlin
@CrossOrigin(origins = ["*"])
@GetMapping("/public")
fun publicData(): PublicResponse = ...
```

### 5.12.3 전역 설정 (가장 권장)

```kotlin
@Configuration
class WebConfig : WebMvcConfigurer {

    override fun addCorsMappings(registry: CorsRegistry) {
        registry.addMapping("/api/**")
            .allowedOrigins("https://myapp.com", "http://localhost:3000")
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(true)
            .maxAge(3600)
    }
}
```

Spring Security와 함께 쓸 때는 보안 필터에서 CORS를 처리하도록 추가 설정이 필요합니다(08장에서 다룸).

---

## 5.13 정리 — 미니 컨트롤러 예제

지금까지 배운 모든 요소를 한 컨트롤러에 모아본 예입니다.

```kotlin
package com.example.hellospring

import com.fasterxml.jackson.annotation.JsonFormat
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.net.URI
import java.time.Instant
import java.util.UUID

@RestController
@RequestMapping("/api/v1/users")
class UserController(private val service: UserService) {

    @GetMapping
    fun list(pageable: Pageable, @RequestParam(required = false) keyword: String?): Page<UserResponse> =
        service.search(keyword, pageable).map(UserResponse::from)

    @GetMapping("/{id}")
    fun get(@PathVariable id: UUID): UserResponse =
        UserResponse.from(service.get(id))

    @PostMapping
    fun create(@Valid @RequestBody body: CreateUserRequest): ResponseEntity<UserResponse> {
        val saved = service.create(body)
        return ResponseEntity
            .created(URI.create("/api/v1/users/${saved.id}"))
            .body(UserResponse.from(saved))
    }

    @PatchMapping("/{id}")
    fun patch(@PathVariable id: UUID, @Valid @RequestBody body: UpdateUserRequest): UserResponse =
        UserResponse.from(service.update(id, body))

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: UUID) {
        service.delete(id)
    }
}

data class CreateUserRequest(
    @field:Email @field:NotBlank val email: String,
    @field:NotBlank @field:Size(min = 2, max = 30) val name: String,
)

data class UpdateUserRequest(
    @field:Size(min = 2, max = 30) val name: String? = null,
)

data class UserResponse(
    val id: UUID,
    val email: String,
    val name: String,
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    val createdAt: Instant,
) {
    companion object {
        fun from(u: User) = UserResponse(u.id!!, u.email, u.name, u.createdAt)
    }
}

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(UserNotFoundException::class)
    fun notFound(ex: UserNotFoundException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.message ?: "Not found").apply {
            title = "User Not Found"
        }
}
```

여기 등장하는 `User`/`UserService`/`UserNotFoundException`은 06~07장에서 차례로 정의합니다. 지금 단계에서는 라우팅·바인딩·검증·에러 처리의 형태가 익으면 충분합니다.

---

## 5.14 이 챕터 요약

- HTTP 메서드별 어노테이션(`@GetMapping` 등)과 클래스 prefix(`@RequestMapping`)로 라우팅을 구성한다.
- 입력은 `@PathVariable`(필수), `@RequestParam`(선택 가능), `@RequestHeader`, `@RequestBody` 네 곳에서 받는다.
- 응답은 `@RestController`가 Jackson으로 자동 직렬화. 상태 코드는 `@ResponseStatus` 또는 `ResponseEntity`로.
- 에러는 도메인 예외 + `@RestControllerAdvice`로 글로벌 처리. **ProblemDetail (RFC 9457)** 가 표준 응답 형식.
- 검증은 `spring-boot-starter-validation` + Jakarta `@NotBlank`/`@Email` 등 + `@Valid`로. Kotlin `data class`에서는 **`@field:` 접두어 필수**.
- Jackson 3는 패키지가 `tools.jackson.*`로 바뀌었지만, **어노테이션은 여전히 `com.fasterxml.jackson.annotation.*`** 패키지에 있다.
- 다음 챕터에서 데이터베이스 연동(JPA)을 다룬다.

---

← [04. 첫 프로젝트](04-first-project.md) | 다음 문서로 이동: **[06. Spring Data JPA와 데이터베이스 연동 →](06-jpa-database.md)**
