# 12. 유틸리티 및 라이브러리 (최신 버전과 사용 예제)

> **이 챕터의 목표**
> - Spring Boot 4.0 환경에서 자주 쓰는 라이브러리·기능을 한 페이지에 모아 **레퍼런스**로 활용한다.
> - 각 항목은 "**의존성 → 최소 설정 → 짧은 코드**" 세 단위로 정리.

---

## 12.1 버전 요약표 (2026-06-10 기준)

| 항목 | 좌표 | 버전 | 비고 |
|------|------|------|------|
| Spring Boot | `org.springframework.boot:spring-boot-starter-*` | 4.0.7 | OSS 지원 ~2026-12-31 |
| Spring Framework | `org.springframework:spring-*` | 7.0.7+ | Spring Boot 4가 동봉 |
| Spring Security | `org.springframework.security:*` | 7.0.x | Spring Boot 4 BOM |
| Spring Data JPA | `org.springframework.data:spring-data-jpa` | 4.0.x | Hibernate 7.2.x |
| Kotlin | `org.jetbrains.kotlin:*` | 2.2.21 | Spring Boot 4 baseline |
| Jackson | `tools.jackson.*` (3.x), 어노테이션은 `com.fasterxml.jackson.annotation` 그대로 | 3.x | Spring Boot 4 기본 |
| JJWT | `io.jsonwebtoken:jjwt-api/-impl/-jackson` | 0.13.0 | 0.12 미만 비호환 |
| Flyway starter | `org.springframework.boot:spring-boot-starter-flyway` | 11.14.1 | Spring Boot 4.0.x가 관리 |
| Flyway PostgreSQL | `org.flywaydb:flyway-database-postgresql` | 자동 | PostgreSQL 별도 의존성 |
| Flyway MySQL | `org.flywaydb:flyway-mysql` | 자동 | MySQL 별도 의존성 |
| springdoc-openapi | `org.springdoc:springdoc-openapi-starter-webmvc-ui` | **3.0.3** | OpenAPI 3.1 (Boot 4 / Framework 7용) |
| AWS SDK v2 | `software.amazon.awssdk:bom` | **2.44.1** | BOM으로 관리 |
| Spring Cloud AWS | `io.awspring.cloud:spring-cloud-aws-dependencies` | 3.x | Spring Boot 통합 |
| Bucket4j | `com.bucket4j:bucket4j-core` / `bucket4j-redis` | 8.x | Rate limiting |
| Redisson | `org.redisson:redisson-spring-boot-starter` | 3.x | Redis 클라이언트 |
| Testcontainers | `org.testcontainers:postgresql/mysql` | 1.x | 통합 테스트용 DB |
| MockK | `io.mockk:mockk` | 1.x | Kotlin 친화 모킹 |
| KotlinLogging | `io.github.oshai:kotlin-logging-jvm` | 7.x | Kotlin DSL 로깅 |

> 위 표는 학습용 레퍼런스입니다. 실 프로젝트에서는 항상 [Spring Initializr](https://start.spring.io)와 [Maven Central](https://central.sonatype.com/)에서 최신 버전을 확인하세요.

---

## 12.2 Spring Boot 내장 유틸 (별도 설치 거의 불필요)

### 12.2.1 비밀번호 해싱 — `BCryptPasswordEncoder` / DelegatingPasswordEncoder

08장 5절 참고. 의존성: `spring-boot-starter-security`.

```kotlin
val encoder: PasswordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder()
val hash = encoder.encode("plain-password")
val ok = encoder.matches("plain-password", hash)
```

`{bcrypt}$2a$10$...` 형식 prefix로 알고리즘이 박혀있어 미래에 Argon2 등으로 자유롭게 마이그레이션 가능.

### 12.2.2 검증 — Jakarta Bean Validation 3

의존성: `spring-boot-starter-validation`. 05·07장에서 다룸.

```kotlin
data class CreateUserRequest(
    @field:Email @field:NotBlank val email: String,
    @field:Size(min = 8, max = 100) val password: String,
)

@PostMapping("/users")
fun create(@Valid @RequestBody body: CreateUserRequest): User = ...
```

자주 쓰는 어노테이션 표는 05.10.5 절 참고.

### 12.2.3 캐싱 — Spring Cache Abstraction

`spring-boot-starter-cache` 의존성 + `@EnableCaching` 한 줄로 동작합니다. 기본 캐시 구현은 ConcurrentHashMap(인메모리).

Redis 백엔드로 바꾸려면 다음 **두 가지**가 필요합니다(자동 전환 아님).

```kotlin
implementation("org.springframework.boot:spring-boot-starter-cache")
implementation("org.springframework.boot:spring-boot-starter-data-redis")
```

```yaml
spring:
  cache:
    type: redis        # 명시적으로 Redis 백엔드 선택
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: 6379
```

```kotlin
@SpringBootApplication
@EnableCaching
class App

@Service
class ProductService(private val repository: ProductRepository) {

    @Cacheable("products")
    fun getById(id: Long): Product = repository.findById(id).orElseThrow()

    @CachePut("products", key = "#product.id")
    fun update(product: Product): Product = repository.save(product)

    @CacheEvict("products", key = "#id")
    fun delete(id: Long) = repository.deleteById(id)
}
```

설정:

```yaml
spring:
  cache:
    type: redis
    redis:
      time-to-live: 600s          # 기본 TTL
```

### 12.2.4 스케줄링 — `@Scheduled`

의존성 추가 불필요. `@EnableScheduling` 한 줄로 활성화.

```kotlin
@SpringBootApplication
@EnableScheduling
class App

@Component
class CleanupJob(private val repository: NoteRepository) {

    @Scheduled(fixedDelayString = "PT1H")                          // 매 1시간 (이전 작업 종료 후 1시간)
    fun deleteOldDrafts() { ... }

    @Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")         // 매일 오전 4시
    fun nightlyReport() { ... }
}
```

> 다중 인스턴스 운영 시 같은 작업이 여러 번 실행되지 않도록 **ShedLock**(`net.javacrumbs.shedlock`)을 함께 쓰는 게 표준입니다.

### 12.2.5 Actuator — 헬스/메트릭

09.2 참고. `spring-boot-starter-actuator`만 추가하면 `/actuator/health`, `/actuator/info`, `/actuator/metrics` 등이 자동 노출.

Prometheus 형식 노출:

```kotlin
implementation("io.micrometer:micrometer-registry-prometheus")
```

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus
```

→ `/actuator/prometheus`로 메트릭 노출.

---

## 12.3 로깅 — SLF4J + Logback

Spring Boot 4의 기본 로깅 구현은 SLF4J 위의 Logback. 별도 의존성 없이 바로 동작.

### 12.3.1 Kotlin 친화 로깅 — KotlinLogging

```kotlin
implementation("io.github.oshai:kotlin-logging-jvm:7.0.0")
```

```kotlin
import io.github.oshai.kotlinlogging.KotlinLogging

private val log = KotlinLogging.logger {}

class UserService {
    fun get(id: UUID) {
        log.info { "fetching user $id" }       // 람다라 메시지 평가가 lazy → 운영 로그 비용 ↓
        log.error(throwable) { "failed for $id" }
    }
}
```

### 12.3.2 구조화 로깅 (JSON)

운영에서는 사람이 읽기 좋은 텍스트보다 **JSON 형식**이 로그 수집기와 호환이 좋습니다.

```yaml
logging:
  pattern:
    console: '{"time":"%d{yyyy-MM-dd HH:mm:ss.SSS}","level":"%-5level","logger":"%logger{36}","thread":"%thread","msg":"%msg","traceId":"%X{traceId:-}","spanId":"%X{spanId:-}"}%n'
```

또는 [Logback의 LogstashEncoder](https://github.com/logfellow/logstash-logback-encoder)를 사용해 더 풍부한 JSON 출력.

### 12.3.3 MDC — Request ID 추적

```kotlin
@Component
class RequestIdFilter : OncePerRequestFilter() {
    override fun doFilterInternal(req: HttpServletRequest, res: HttpServletResponse, chain: FilterChain) {
        val requestId = req.getHeader("X-Request-Id") ?: UUID.randomUUID().toString()
        MDC.put("requestId", requestId)
        try {
            res.setHeader("X-Request-Id", requestId)
            chain.doFilter(req, res)
        } finally {
            MDC.clear()
        }
    }
}
```

MDC에 넣은 값은 로그 패턴의 `%X{requestId}` 자리에 자동 출력됩니다.

---

## 12.4 Redis — 캐시·세션·Pub/Sub

### 12.4.1 의존성

```kotlin
implementation("org.springframework.boot:spring-boot-starter-data-redis")
```

### 12.4.2 application.yml

```yaml
spring:
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      password: ${REDIS_PASSWORD:}
      timeout: 3000ms
```

### 12.4.3 RedisTemplate 사용

```kotlin
@Service
class TokenBlacklistService(private val redisTemplate: StringRedisTemplate) {

    fun blacklist(jti: String, ttlSeconds: Long) {
        redisTemplate.opsForValue().set("blk:$jti", "1", Duration.ofSeconds(ttlSeconds))
    }

    fun isBlacklisted(jti: String): Boolean =
        redisTemplate.hasKey("blk:$jti")
}
```

### 12.4.4 Spring Cache 드라이버로 사용 (12.2.3 참고)

`spring.cache.type: redis` 한 줄로 `@Cacheable` 등이 Redis 백엔드 사용.

### 12.4.5 세션 스토리지 (분산 세션)

```kotlin
implementation("org.springframework.session:spring-session-data-redis")
```

```yaml
spring:
  session:
    store-type: redis
    timeout: 30m
```

JWT를 쓰면 세션이 거의 필요 없지만, 전통 웹·관리자 페이지에서 유용.

### 12.4.6 Pub/Sub

```kotlin
@Component
class NotificationPublisher(private val redisTemplate: StringRedisTemplate) {
    fun publish(channel: String, message: String) {
        redisTemplate.convertAndSend(channel, message)
    }
}

@Component
class NotificationSubscriber : MessageListener {
    override fun onMessage(message: Message, pattern: ByteArray?) {
        val payload = String(message.body)
        // 처리
    }
}

@Configuration
class RedisListenerConfig {
    @Bean
    fun container(connectionFactory: RedisConnectionFactory, sub: NotificationSubscriber): RedisMessageListenerContainer =
        RedisMessageListenerContainer().apply {
            setConnectionFactory(connectionFactory)
            addMessageListener(sub, ChannelTopic("notifications"))
        }
}
```

---

## 12.5 Rate Limiting — Bucket4j

### 12.5.1 의존성

```kotlin
implementation("com.bucket4j:bucket4j-core:8.10.1")
implementation("com.bucket4j:bucket4j-redis:8.10.1")               // 분산 환경
implementation("org.redisson:redisson-spring-boot-starter:3.27.0")  // Redis 클라이언트
```

### 12.5.2 단일 인스턴스 (메모리)

```kotlin
@Component
class RateLimitFilter : OncePerRequestFilter() {

    private val buckets = ConcurrentHashMap<String, Bucket>()

    override fun doFilterInternal(req: HttpServletRequest, res: HttpServletResponse, chain: FilterChain) {
        val key = req.remoteAddr
        val bucket = buckets.computeIfAbsent(key) { newBucket() }

        if (bucket.tryConsume(1)) {
            chain.doFilter(req, res)
        } else {
            res.status = 429   // jakarta.servlet의 HttpServletResponse에는 SC_TOO_MANY_REQUESTS 상수가 없음 (HttpStatus.TOO_MANY_REQUESTS.value()도 가능)
            res.writer.write("""{"title":"Too Many Requests","status":429}""")
        }
    }

    private fun newBucket(): Bucket = Bucket.builder()
        .addLimit(Bandwidth.classic(100, Refill.intervally(100, Duration.ofMinutes(1))))
        .build()
}
```

분당 IP당 100회 허용.

### 12.5.3 분산 환경 (Redis)

여러 앱 인스턴스 사이에서 **동일한 버킷 상태**를 공유해야 정확한 제한이 됩니다. Bucket4j Redis 모듈의 `RedisProxyManager`를 사용합니다(상세 구성은 [Bucket4j 문서](https://bucket4j.com/) 참고 — 코드 분량 문제로 본 가이드 범위 밖).

---

## 12.6 OpenAPI · Swagger UI

### 12.6.1 의존성

```kotlin
implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.0.3")
```

이 한 줄로 끝납니다. 추가 설정 없이도:
- `/v3/api-docs` — OpenAPI 3.1 JSON 스펙 자동 생성
- `/swagger-ui.html` — Swagger UI 자동 활성화

### 12.6.2 메타데이터 어노테이션

```kotlin
@Tag(name = "User", description = "사용자 관련 API")
@RestController
@RequestMapping("/api/v1/users")
class UserController {

    @Operation(summary = "사용자 단건 조회", description = "ID로 사용자를 조회한다")
    @ApiResponses(
        ApiResponse(responseCode = "200", description = "성공"),
        ApiResponse(responseCode = "404", description = "사용자 없음"),
    )
    @GetMapping("/{id}")
    fun get(@PathVariable id: UUID): UserResponse = ...
}
```

### 12.6.3 운영에서 끄기

```yaml
springdoc:
  api-docs:
    enabled: false
  swagger-ui:
    enabled: false
```

또는 프로필별 분리.

---

## 12.7 HTTP 클라이언트 — RestClient + `@HttpExchange`

Spring Boot 3.2부터 **선언적 HTTP 클라이언트**가 일급으로 들어왔습니다. Retrofit과 비슷한 사상.

### 12.7.1 인터페이스 정의

```kotlin
import org.springframework.web.service.annotation.GetExchange
import org.springframework.web.service.annotation.HttpExchange

@HttpExchange("/users")
interface UserApiClient {

    @GetExchange("/{id}")
    fun getUser(@PathVariable id: Long): ExternalUser

    @GetExchange
    fun listUsers(@RequestParam q: String?): List<ExternalUser>
}

data class ExternalUser(val id: Long, val name: String, val email: String)
```

### 12.7.2 클라이언트 생성

```kotlin
@Configuration
class ExternalApiConfig(
    @Value("\${external.api.token}") private val apiToken: String,   // ← 환경 변수 또는 yml에서 주입
) {

    @Bean
    fun userApiClient(builder: RestClient.Builder): UserApiClient {
        val restClient = builder
            .baseUrl("https://api.example.com")
            .defaultHeader("Authorization", "Bearer $apiToken")
            .build()
        val factory = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient)).build()
        return factory.createClient(UserApiClient::class.java)
    }
}
```

`apiToken`은 `application.yml`의 `external.api.token` 키나 환경 변수에서 주입됩니다. 이제 `@Autowired UserApiClient`로 주입받아 호출하면 됩니다. Retrofit 인터페이스를 Spring으로 옮긴 느낌.

### 12.7.3 단순 사용 (RestClient 직접)

```kotlin
val restClient = RestClient.create("https://api.example.com")

val user: ExternalUser = restClient.get()
    .uri("/users/{id}", 42)
    .retrieve()
    .body(ExternalUser::class.java)!!
```

---

## 12.8 이메일 — `spring-boot-starter-mail`

### 12.8.1 의존성

```kotlin
implementation("org.springframework.boot:spring-boot-starter-mail")
```

### 12.8.2 설정

```yaml
spring:
  mail:
    host: smtp.gmail.com
    port: 587
    username: ${SMTP_USERNAME}
    password: ${SMTP_PASSWORD}
    properties:
      mail:
        smtp:
          auth: true
          starttls:
            enable: true
```

### 12.8.3 발송

```kotlin
@Service
class MailService(private val mailSender: JavaMailSender) {

    fun sendWelcome(to: String, name: String) {
        val message = SimpleMailMessage().apply {
            from = "noreply@myapp.com"
            setTo(to)
            subject = "환영합니다, $name!"
            text = "가입을 축하드립니다."
        }
        mailSender.send(message)
    }

    fun sendHtml(to: String, subject: String, html: String) {
        val message = mailSender.createMimeMessage()
        MimeMessageHelper(message, true, "UTF-8").apply {
            setFrom("noreply@myapp.com")
            setTo(to)
            setSubject(subject)
            setText(html, true)              // true = HTML
        }
        mailSender.send(message)
    }
}
```

### 12.8.4 SendGrid · Mailgun

위 SMTP 직접 발송 대신 클라우드 메일 서비스를 쓰면 도달률·해제 추적이 더 좋습니다. Spring 통합은 각 서비스의 SDK를 직접 사용하는 게 가장 단순.

---

## 12.9 AWS — Spring Cloud AWS or AWS SDK v2 직접

### 12.9.1 Spring Cloud AWS (권장 — 자동 구성)

```kotlin
dependencyManagement {
    imports {
        mavenBom("io.awspring.cloud:spring-cloud-aws-dependencies:3.3.0")
    }
}

dependencies {
    implementation("io.awspring.cloud:spring-cloud-aws-starter-s3")
    implementation("io.awspring.cloud:spring-cloud-aws-starter-ses")
}
```

```yaml
spring:
  cloud:
    aws:
      region:
        static: ap-northeast-2
      credentials:
        access-key: ${AWS_ACCESS_KEY_ID}
        secret-key: ${AWS_SECRET_ACCESS_KEY}
```

자동으로 `S3Client`, `SesV2Client` 빈이 등록됩니다.

```kotlin
@Service
class FileUploadService(private val s3: S3Client) {

    fun upload(bucket: String, key: String, bytes: ByteArray): String {
        s3.putObject(
            PutObjectRequest.builder().bucket(bucket).key(key).build(),
            RequestBody.fromBytes(bytes),
        )
        return "https://$bucket.s3.ap-northeast-2.amazonaws.com/$key"
    }
}
```

### 12.9.2 AWS SDK v2 직접 (자동 구성 없이)

```kotlin
dependencyManagement {
    imports {
        mavenBom("software.amazon.awssdk:bom:2.44.1")
    }
}
dependencies {
    implementation("software.amazon.awssdk:s3")
    implementation("software.amazon.awssdk:sesv2")
}
```

```kotlin
@Configuration
class AwsConfig {
    @Bean
    fun s3Client(): S3Client = S3Client.builder().region(Region.AP_NORTHEAST_2).build()

    @Bean
    fun sesV2Client(): SesV2Client = SesV2Client.builder().region(Region.AP_NORTHEAST_2).build()
}
```

자격 증명은 환경 변수(`AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`) 또는 IAM Role 자동 인식.

---

## 12.10 OpenTelemetry · Micrometer Tracing

Spring Boot 4.0의 새 starter:

```kotlin
implementation("org.springframework.boot:spring-boot-starter-opentelemetry")
```

자동으로:
- 트레이스를 OTLP로 export
- 메트릭을 OTLP로 export

```yaml
otel:
  exporter:
    otlp:
      endpoint: http://otel-collector:4318      # OTLP 수신 백엔드 주소
  service:
    name: blog-api                              # 트레이스에 표시될 서비스 이름
```

이 한 줄들이 Jaeger·Tempo·Datadog 등 어디로든 전송 가능. **분산 추적**이 완성됩니다.

> **로컬에서 트레이스 확인**: 가장 빠른 방법은 Jaeger all-in-one 컨테이너 띄우기.
> ```bash
> docker run -d --name jaeger \
>     -p 16686:16686 -p 4318:4318 \
>     jaegertracing/all-in-one:latest
> ```
> 그 후 http://localhost:16686 에서 트레이스 확인. `otel.exporter.otlp.endpoint`를 `http://localhost:4318`로 두면 즉시 동작.

대안으로 **Micrometer Tracing**(Brave/OpenTelemetry 둘 다 지원)을 직접 쓸 수도 있습니다.

```kotlin
implementation("io.micrometer:micrometer-tracing-bridge-otel")
```

---

## 12.11 코루틴 + Spring (선택)

본 가이드 본문은 **동기 + JPA**를 기준으로 작성됐지만, 비동기/논블로킹이 필요하면 코루틴을 쓸 수 있습니다.

### 12.11.1 Spring MVC + 코루틴

```kotlin
@RestController
class AsyncController(private val client: WebClient) {

    @GetMapping("/ext/users/{id}")
    suspend fun getExternal(@PathVariable id: Long): ExternalUser =
        client.get()
            .uri("/users/{id}", id)
            .retrieve()
            .awaitBody<ExternalUser>()
}
```

`suspend` 함수를 컨트롤러 메서드로 그대로 쓸 수 있습니다. Spring이 내부적으로 코루틴 컨텍스트와 서블릿 비동기 처리를 연결합니다.

### 12.11.2 WebFlux + Coroutines

```kotlin
implementation("org.springframework.boot:spring-boot-starter-webflux")
```

WebFlux는 처음부터 논블로킹·반응형. Spring MVC와 양자택일이며, **JPA와는 잘 맞지 않습니다**(JPA가 블로킹). Coroutines가 일급 시민이면서 DB가 R2DBC·MongoDB Reactive 같은 비동기 드라이버여야 진가가 나옵니다.

> **선택 기준**: JPA + 동기는 90%의 비즈니스 앱에 충분. WebFlux + Coroutines + R2DBC는 **고동시성 + I/O 위주** 워크로드(예: API 게이트웨이)에 한해 검토하세요.

---

## 12.12 테스트 보조 — Testcontainers, MockK

### 12.12.1 Testcontainers — 실제 DB로 테스트

`build.gradle.kts`:

```kotlin
testImplementation("org.springframework.boot:spring-boot-testcontainers")
testImplementation("org.testcontainers:postgresql")
testImplementation("org.testcontainers:junit-jupiter")
```

```kotlin
@SpringBootTest
@Testcontainers
class IntegrationTest {

    companion object {
        @Container
        @JvmStatic
        val postgres = PostgreSQLContainer("postgres:17")
            .withDatabaseName("test")
            .withUsername("test")
            .withPassword("test")

        @JvmStatic
        @DynamicPropertySource
        fun setup(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { postgres.jdbcUrl }
            registry.add("spring.datasource.username") { postgres.username }
            registry.add("spring.datasource.password") { postgres.password }
        }
    }

    @Test fun whatever() { ... }
}
```

매 테스트 클래스마다 PostgreSQL 컨테이너가 자동 띄워졌다가 종료됩니다. CI에서 깨끗한 환경을 자동 보장.

### 12.12.2 MockK — Kotlin 친화 모킹

```kotlin
testImplementation("io.mockk:mockk:1.13.12")
testImplementation("com.ninja-squad:springmockk:4.0.2")  // Spring + MockK 통합
```

```kotlin
@WebMvcTest(UserController::class)
class UserControllerTest(@Autowired val mockMvc: MockMvc) {

    @MockkBean
    lateinit var service: UserService

    @Test
    fun `get returns json`() {
        every { service.get(any()) } returns User(email = "a@b.com", name = "A")

        mockMvc.get("/users/1").andExpect {
            status { isOk() }
            jsonPath("$.email") { value("a@b.com") }
        }

        verify(exactly = 1) { service.get(1L) }
    }
}
```

`@MockkBean`은 Spring Boot 4의 `@MockitoBean`(구 `@MockBean`은 4.0에서 제거)과 같은 위치를 차지하면서 **Kotlin final 클래스**를 자연스럽게 모킹합니다(Mockito는 mock-maker-inline 등 추가 설정 필요).

---

## 12.13 추가로 알아두면 좋은 것

| 라이브러리 | 좌표 | 용도 |
|-----------|------|------|
| **Querydsl** | `com.querydsl:querydsl-jpa` | 타입 안전 동적 쿼리 (JPA + Kotlin은 jakarta-jpa-jakarta 변종 사용) |
| **MapStruct** | `org.mapstruct:mapstruct` | DTO ↔ Entity 매핑 자동 (Kotlin은 KSP 기반 대안 권장) |
| **Konvert** | `io.mcarle:konvert` | Kotlin 친화 매핑 (KSP 기반) |
| **Resilience4j** | `io.github.resilience4j:resilience4j-spring-boot3` | Circuit Breaker, Retry, Bulkhead |
| **ShedLock** | `net.javacrumbs.shedlock:shedlock-spring` | 분산 환경 `@Scheduled` 중복 실행 방지 |
| **Wiremock** | `org.wiremock:wiremock-standalone` | 외부 API 모킹 |
| **JUnit 5 Pioneer** | `org.junit-pioneer:junit-pioneer` | JUnit 5 확장(환경 변수, 시간 모킹 등) |
| **Spring Modulith** | `org.springframework.modulith:spring-modulith` | 모듈 경계 강제 |

---

## 12.14 이 챕터 요약

- Spring Boot 자체에 비밀번호 해싱·검증·캐시·스케줄러·Actuator가 전부 들어있다. `starter`만 추가하면 끝.
- 외부 라이브러리도 **Initializr**가 거의 모두 자동 추가해주므로 직접 좌표를 외울 일은 적다.
- 운영 가시성: **Actuator + Micrometer + OpenTelemetry**가 표준 조합.
- API 문서: **springdoc-openapi 3.0.3** 한 줄로 OpenAPI 3.1 + Swagger UI 자동.
- HTTP 클라이언트: **`@HttpExchange`** 인터페이스로 Retrofit 같은 선언적 클라이언트.
- AWS: **Spring Cloud AWS 3.x** 또는 AWS SDK v2 직접.
- 분산 환경: Redis(Cache·Session·PubSub) + Bucket4j(Rate limit) + ShedLock(Scheduled).
- 테스트: Testcontainers로 진짜 DB, MockK로 Kotlin 친화 모킹.

---

## 마치며

여기까지가 본 가이드의 본문입니다. 챕터 01~11까지가 학습 흐름, 챕터 12는 운영을 향해 한 발 더 나아가기 위한 도구 카탈로그입니다.

다음 단계 추천:

- **Spring Modulith**로 모듈 경계 명확히 — 단일 모놀리스를 잘 정리하면 마이크로서비스 없이도 충분히 큰 도메인을 다룰 수 있다.
- **Querydsl 또는 jOOQ**로 복잡한 동적 쿼리 — JPA 기본 도구로 표현이 어려워질 때.
- **Kotlin Multiplatform** + 공유 모듈 — Android 앱과 서버가 DTO·검증 로직을 공유하는 풀 Kotlin 스택.
- **Spring Boot 4.1**(2026년 후반 예정) — `Bean Background Initialization` 등 새 기능 도입 예정.
- **Java 25 LTS**(2025-09) 또는 **Java 27 LTS**(2027 예정)로 업그레이드 — 가상 스레드·패턴 매칭의 성숙.

배운 내용을 바탕으로 자기 도메인에 맞는 백엔드를 만들어보세요. 막히는 부분은 항상 본 가이드의 해당 챕터로 돌아오면 됩니다.

---

← [11. Blog API](11-project-blog-api.md) | [README로 돌아가기](../README.md)
