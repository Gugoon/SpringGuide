# 01. Spring Boot 소개 — Android 개발자를 위한 안내

> **이 챕터의 목표**
> - Spring Boot가 무엇인지, 어떤 위치의 프레임워크인지 이해한다.
> - Android 개발 경험이 어떻게 Spring Boot로 그대로 이어지는지 파악한다.
> - 왜 Kotlin으로 백엔드를 만드는가에 대한 관점을 잡는다.

---

## 1.1 Spring Boot란 무엇인가

**Spring Boot**는 Java/Kotlin 진영에서 가장 널리 쓰이는 **오픈소스 백엔드 프레임워크**입니다. 정확히는 거대한 **Spring Framework**의 위에 얹혀, 복잡한 설정 없이 "그냥 실행되는 단일 jar 애플리케이션"을 만들 수 있도록 도와주는 도구입니다.

- 공식 사이트: https://spring.io/projects/spring-boot
- GitHub: https://github.com/spring-projects/spring-boot
- 최초 공개: 2014년 (Spring Framework 자체는 2003년)
- 최신 메이저 버전: Spring Boot 4.0 (이 가이드가 기준으로 삼는 안정 버전, 2026-06 기준 4.0.x 라인 최신 패치는 4.0.7). 참고로 최신 마이너 4.1.0은 2026-06-10 GA로 출시됨
- 라이선스: Apache 2.0

Spring Boot의 위치를 다른 언어의 프레임워크와 대응시키면 아래와 같습니다.

| 언어 / 런타임 | 대표 프레임워크 | Spring Boot와의 유사점 |
|---------------|-----------------|-------------------------|
| JavaScript / Node.js | Express, NestJS | NestJS는 Spring과 사상이 가장 비슷함(IoC/DI/데코레이터) |
| Python | Django, FastAPI | Django는 풀스택 일체형이라는 점이 비슷 |
| Ruby | Ruby on Rails | "관례 우선(Convention over Configuration)" 철학 공유 |
| Go | Echo, Gin, Buffalo | 가벼움은 Go 쪽이 우위, 기능 풍부함은 Spring |
| Swift | Vapor, Hummingbird | 같은 "프레임워크 + ORM + 보안" 통합 사상 |
| **Java/Kotlin** | **Spring Boot, Quarkus, Micronaut, Ktor** | 동일 생태계 |

"NestJS가 사실상 TypeScript판 Spring"이라는 직관이 비교적 잘 들어맞습니다. Spring Boot는 그 본가 격으로, 기능의 폭과 깊이, 그리고 운영에서 검증된 케이스 수가 압도적으로 많습니다.

## 1.2 Spring Boot가 제공하는 것 (범위)

Spring Boot 하나만으로도 다음이 모두 포함됩니다.

- **HTTP 서버**: 내장 Tomcat / Jetty 중 선택. 별도 WAS 설치 불필요 (Undertow 지원은 Servlet 6.1 미지원으로 Spring Boot 4.0에서 제거됨)
- **라우팅**: `@RestController` + `@GetMapping("/path")` 식의 어노테이션 라우팅
- **요청/응답 처리**: Jackson 3 기반 JSON, Form, Multipart 자동 디코딩·인코딩
- **의존성 주입(DI)**: 생성자 주입을 통한 IoC 컨테이너 (Spring Core)
- **Spring Data JPA (ORM)**: H2 / MySQL / PostgreSQL 등 관계형 DB 지원
- **Spring Data 패밀리**: MongoDB, Redis 등은 JPA가 아닌 별도 모듈(Spring Data MongoDB / Spring Data Redis)로 지원
- **Spring Security**: 인증·인가, 폼 로그인, OAuth 2.0, JWT 등
- **Validation**: Jakarta Bean Validation (`@NotBlank`, `@Email` 등) 표준 통합
- **Spring Boot Actuator**: 헬스체크, 메트릭, 로그 레벨 변경 등 운영 엔드포인트 자동 제공
- **테스팅 유틸리티**: `@SpringBootTest`, MockMvc, WebTestClient
- **자동 설정(AutoConfiguration)**: 클래스패스에 라이브러리만 추가하면 합리적 기본 설정이 자동 적용
- **CLI 도구**: `spring init`로 프로젝트 생성 (Groovy 스크립트 실행용 `spring run`은 Spring Boot 3.0에서 제거됨)

즉, **별도 라이브러리 선택으로 시간을 낭비하지 않고** 바로 백엔드를 만들 수 있습니다. "이걸 하려면 라이브러리 5개를 골라 조합해야 한다"는 Node.js 진영의 흔한 부담이 거의 없습니다.

## 1.3 왜 Android 개발자에게 Spring Boot가 유리한가

### 1.3.1 같은 언어, 같은 도구

Android 개발에서 쓰던 도구를 그대로 씁니다.

- **언어**: Kotlin 2.2 이상 (Spring Boot 4.0 baseline)
- **IDE**: IntelliJ IDEA (Android Studio의 모체)
- **빌드 도구**: Gradle (Kotlin DSL — `build.gradle.kts`)
- **JVM**: Java **17 이상** (이 가이드는 Java 21 LTS 사용을 권장)

`venv`, `node_modules`, `Cargo.toml` 같은 것을 새로 배울 필요가 없습니다. `build.gradle.kts` 하나로 모든 의존성이 관리됩니다. Android와 다른 점은 `com.android.application` 플러그인 대신 `org.springframework.boot` 플러그인을 쓴다는 정도입니다.

### 1.3.2 data class와 직렬화가 그대로 통한다

Android에서 Retrofit + Moshi/kotlinx.serialization으로 JSON 매핑할 때 쓰던 `data class`가 Spring Boot에서도 **정확히 같은 방식으로** 동작합니다.

```kotlin
// Android 클라이언트에서 쓰던 모델
data class User(
    val id: UUID,
    val email: String,
    val name: String,
)

// Spring 서버에서도 똑같이 쓸 수 있음
// 별도 어노테이션 불필요 — Jackson이 자동 처리
@RestController
class UserController {
    @GetMapping("/users/{id}")
    fun get(@PathVariable id: UUID): User = ...
}
```

덕분에 **서버와 클라이언트가 같은 모델 코드를 공유**하는 것도 가능합니다(공통 Kotlin 모듈로 분리하거나, Kotlin Multiplatform으로 묶거나).

### 1.3.3 Kotlin Coroutines가 그대로 통한다

Android에서 익숙한 `suspend` 함수와 Coroutines를 Spring에서도 쓸 수 있습니다.

```kotlin
@RestController
class UserController(private val service: UserService) {

    @GetMapping("/users/{id}")
    suspend fun get(@PathVariable id: UUID): User =
        service.findById(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
}
```

다만 한 가지 주의할 점이 있습니다. **JPA(Hibernate)는 본질적으로 동기 블로킹** API라서, Coroutines와 결합할 때 주의가 필요합니다. 이 가이드는 학습 단계에서 혼란을 줄이기 위해 **컨트롤러·서비스를 동기로 작성하는 전통적 스타일**을 기본으로 하고, 12장에서 Coroutines와 WebFlux의 병용을 따로 다룹니다.

> **Tip**: "JPA를 쓸 거면 동기, R2DBC/MongoDB Reactive를 쓸 거면 Coroutines + WebFlux" 라는 분기 기준을 기억해두면 좋습니다.

### 1.3.4 타입 안전성과 Kotlin null safety = 컴파일 타임 안정

Express(Node.js)에서는 `req.params.id`가 `any` 타입이라 런타임에 깨지기 쉽습니다. Spring + Kotlin에서는 타입과 nullability가 강제되어, 잘못된 캐스팅·`null` 누락은 컴파일조차 되지 않습니다. 이는 Android 앱에서 Kotlin null safety를 다뤄온 개발자에게 **자연스러운 환경**입니다.

추가로 Spring Boot 4.0부터 도입된 **JSpecify null-safety 어노테이션**으로 Spring이 반환하는 타입의 null 여부도 IDE가 정확히 알려줍니다.

### 1.3.5 JVM 기반의 검증된 성능

Spring Boot는 **JVM(HotSpot)** 위에서 동작합니다. JVM은 수십 년간 튜닝된 런타임으로, **장기 실행 서버**에서는 JIT 최적화가 적용되어 정적 컴파일된 Go에 근접한 처리량을 보입니다. 단, 시작 시간과 초기 메모리는 Go·Vapor·FastAPI보다 무거운 편입니다.

> Spring Boot 3.0부터 정식 지원되는 **GraalVM Native Image**를 쓰면 시작 시간을 밀리초 단위로 줄일 수 있습니다(Spring Boot 3.2에서 Java 21·가상 스레드와의 통합이 한 번 더 강화됨). 다만 리플렉션·동적 프록시 호환성 제약이 있어 학습 단계에서는 권장하지 않습니다.

## 1.4 왜 Kotlin 백엔드인가 — 현실적인 관점

### 1.4.1 장점

1. **단일 언어 스택**: Android 클라이언트와 서버를 모두 Kotlin으로 작성 가능
2. **모델 공유**: DTO, 유효성 검증 로직 등을 공통 모듈로 분리해 양쪽에서 재사용
3. **학습 비용 최소**: 이미 아는 언어와 패러다임(`data class`, `sealed class`, 확장 함수)
4. **컴파일 타임 안정성**: 타입·null 오류를 빌드 단계에서 발견
5. **Java 생태계 통합**: Java 라이브러리 수십만 개를 그대로 사용
6. **검증된 운영 안정성**: Spring은 20년 넘게 글로벌 엔터프라이즈에서 운영된 실적

### 1.4.2 단점과 현실

정직하게 말하자면, Kotlin + Spring 조합도 **여전히 Java + Spring이 주류**입니다.

- 회사 코드베이스 다수가 Java로 되어 있어, 협업할 때 Java를 읽을 수 있어야 함
- 일부 라이브러리는 Java 친화적으로 설계되어 Kotlin에서 어색한 호출이 필요할 때가 있음(예: `Optional<T>` ↔ `T?`)
- JVM 기동 시간이 길어, 함수형 서비스(AWS Lambda 콜드 스타트)에는 부적합
- 메모리 점유가 Go·Rust·Vapor보다 높음
- 고급 IDE 기능(통합 데이터 도구, Profiler, HTTP Client 등)은 IntelliJ Ultimate 구독 필요 — 단 본 가이드에서 쓰는 Spring/Kotlin 기능은 2025-12 통합 IntelliJ IDEA 출시 이후 모두 무료(03장 참고)

### 1.4.3 그럼에도 Spring Boot를 쓰는 실용적 이유

- **Android 1인 개발 / 소규모 팀**: 모바일·서버를 한 사람이 다뤄야 할 때, 언어를 Kotlin으로 통일해 생산성 확보
- **엔터프라이즈/대규모 시스템**: 트랜잭션·메시징·보안·모니터링 등 운영에 필요한 모든 도구가 Spring 생태계에 이미 있음
- **장기 운영**: Java/Kotlin 채용 풀이 매우 크고, 업계 표준 솔루션이 잘 정리되어 있어 인수인계가 쉬움
- **Kotlin다운 코드**: Spring Boot 3.x부터 Kotlin 지원이 일급 시민으로 격상되어, Java 잔재가 거의 보이지 않게 짤 수 있음

즉, **"Android 개발자가 본격 백엔드까지 다루며 장기 운영을 염두에 두는 시나리오"** 에서 Spring Boot의 가치가 가장 큽니다.

## 1.5 Spring Boot의 핵심 구성 요소

Spring Boot 애플리케이션은 다음 요소들로 이루어집니다. 이 가이드에서 하나씩 자세히 다루지만, 미리 한눈에 보고 가겠습니다.

### 1.5.1 SpringApplication

전체 애플리케이션의 부트스트랩입니다. `main()`에서 `runApplication<DemoApplication>(*args)` 한 줄로 내장 톰캣과 모든 빈(Bean)을 띄웁니다. Android의 `Application` 클래스와 비슷한 위치입니다.

### 1.5.2 @RestController / @RequestMapping

URL 경로와 HTTP 메서드를 핸들러 메서드에 매핑합니다.

```kotlin
@RestController
class HelloController {
    @GetMapping("/hello")
    fun hello() = "Hello!"

    @PostMapping("/users")
    fun create(@RequestBody body: CreateUserRequest): User = ...
}
```

### 1.5.3 HttpServletRequest / ResponseEntity

들어오는 HTTP 요청과 나가는 응답입니다. Android의 `OkHttpClient`의 `Request` / `Response`에 대응됩니다. 직접 다룰 일은 많지 않고, 대부분 `@RequestBody`·`@PathVariable`·`ResponseEntity<T>`로 추상화해서 다룹니다.

### 1.5.4 Jackson과 DTO (Data Transfer Object)

HTTP 메시지의 바디를 Kotlin 타입으로 인·디코딩하는 라이브러리. `data class`를 그대로 받아 자동 매핑합니다. Spring Boot 4.0은 **Jackson 3.x를 기본**으로 합니다.

### 1.5.5 Filter / Interceptor

요청과 응답 사이에 개입하는 코드 블록. 로깅, 인증 체크, CORS 헤더 삽입 등이 여기서 구현됩니다. Vapor의 Middleware, Express의 middleware, NestJS의 Interceptor에 해당합니다. Spring에서는 두 가지 계층(서블릿 Filter, MVC Interceptor)이 있어 상황에 맞게 선택합니다.

### 1.5.6 Spring Data JPA / Hibernate

ORM(Object Relational Mapper). Kotlin 엔티티 클래스를 DB 테이블에 매핑합니다. 직접 SQL을 쓰지 않고도 타입 안전하게 쿼리를 작성합니다. 더 복잡한 쿼리는 JPQL 또는 Querydsl로 작성합니다.

### 1.5.7 @Service / @Repository

비즈니스 로직(`@Service`)과 데이터 접근(`@Repository`)을 담는 계층. 강제는 아니지만 컨벤션입니다. Spring Data JPA를 쓰면 `@Repository`는 인터페이스 선언만으로 자동 구현됩니다.

### 1.5.8 @Configuration / @Bean

직접 빈을 등록하거나 외부 설정을 자바 코드로 표현할 때 사용합니다. `@ConfigurationProperties`로 `application.yml`의 값을 type-safe 하게 묶어 받을 수도 있습니다.

## 1.6 Spring Boot 3 vs 4

2026년 7월 기준 현황입니다.

- **Spring Boot 3.5.x**: 여전히 운영 환경에 광범위하게 쓰이는 직전 마이너. OSS 지원은 **2026년 6월 30일**까지(이후에는 상용 확장 지원만).
- **Spring Boot 4.0.x**: 2025년 11월 GA로 출시된 안정 메이저(2026-07 기준 4.0.x 라인 최신 패치는 4.0.7). **Jakarta EE 11**, **Servlet 6.1**, **JSpecify null-safety**, **Jackson 3 기본**, Spring Framework 7, Spring Security 7 기반. Java 17 최소 요건이며 Java 26까지 호환. OSS 지원은 2026년 12월 31일까지.
- **Spring Boot 4.1**: 4.1.0이 2026-06-10 GA로 출시되어 현재 start.spring.io 기본 버전이자 최신 마이너. OSS 지원은 2027-07-31까지. (이 가이드는 4.0.x 라인을 기준으로 작성됨)

**이 가이드는 Spring Boot 4.0.7 기준으로 작성되었습니다.** Spring Boot는 LTS를 별도로 지정하지 않고, 모든 마이너 버전이 동일한 12개월 OSS 지원 사이클을 갖습니다(6개월마다 새 마이너). 새 메이저로 이주할 때 핵심 개념(IoC, MVC, JPA)은 그대로 유지되므로, 4.0 학습은 미래 버전에도 거의 그대로 적용됩니다.

## 1.7 다른 백엔드 프레임워크와의 비교

### 1.7.1 Spring Boot vs Express (Node.js)

| 항목 | Spring Boot | Express |
|------|-------------|---------|
| 언어 | Kotlin / Java | JavaScript / TypeScript |
| 타입 시스템 | 정적 타입 + null safety | 기본 동적(TypeScript로 정적) |
| 비동기 모델 | 동기(JPA) 또는 Coroutines/WebFlux | async/await (libuv) |
| 기본 ORM | Spring Data JPA 포함 | 없음 (Sequelize/Prisma 별도) |
| 성능 | JIT 후 매우 높음 | 충분히 빠름 |
| 시작 시간 | 1~5초 | 200ms 미만 |
| 생태계 크기 | 매우 큼(엔터프라이즈) | 매우 큼(스타트업·풀스택) |

**언제 Spring Boot가 유리한가**: 트랜잭션·복잡한 도메인·운영 도구·장기 유지보수가 중요할 때.
**언제 Express가 유리한가**: 빠른 프로토타입, 풀스택 개발(같은 JS 생태계), 콜드스타트가 중요한 서버리스.

### 1.7.2 Spring Boot vs Vapor (Swift)

| 항목 | Spring Boot | Vapor |
|------|-------------|-------|
| 무게감 | 대형 프레임워크 | 경량 |
| 런타임 | JVM (HotSpot/GraalVM) | SwiftNIO |
| 시작 시간 | 초~수십 초 | 밀리초 단위 |
| 메모리 사용량 | 높음(GC) | 낮음 |
| 러닝 커브 | 가파름 | 완만 |
| 운영 검증 | 매우 높음 | 제한적 |

**언제 Spring Boot가 유리한가**: 대규모 엔터프라이즈, 이미 JVM 기반 조직, 트랜잭션·메시지 큐·캐싱 등 통합이 필요한 시스템.
**언제 Vapor가 유리한가**: 소규모·빠른 시작·저메모리·iOS 생태계와의 코드 공유.

### 1.7.3 Spring Boot vs FastAPI (Python)

| 항목 | Spring Boot | FastAPI |
|------|-------------|---------|
| 언어 | Kotlin / Java | Python |
| 성능 | 더 높음 (JIT 컴파일 언어) | 훌륭하지만 Spring보다 낮음 |
| 자동 OpenAPI | 별도(springdoc-openapi) | 기본 내장 |
| 타입 기반 검증 | Bean Validation | Pydantic |
| 머신러닝 통합 | 약함 (gRPC로 분리 권장) | 매우 강함 |

**언제 Spring Boot가 유리한가**: 트랜잭션 일관성, 대규모 트래픽, 엄격한 타입 안전, 장기 운영.
**언제 FastAPI가 유리한가**: 데이터·ML 파이프라인 결합, 빠른 프로토타입, 자동 OpenAPI 문서화 우선.

### 1.7.4 Spring Boot vs Ktor (Kotlin)

같은 Kotlin 진영의 경량 프레임워크입니다.

| 항목 | Spring Boot | Ktor |
|------|-------------|------|
| 운영 검증 | 매우 풍부 | 늘어나는 중 |
| 자동 설정 | 매우 폭넓음 | 명시적 구성 |
| 코루틴 친화도 | 동기가 기본 | 코루틴이 일급 시민 |
| 라이브러리 풀 | 사실상 무한 | 더 작음 |
| 학습 곡선 | 가파름 | 완만 |

**언제 Spring Boot가 유리한가**: 트랜잭션·보안·메시지 큐 등 엔터프라이즈 인프라 통합이 필요할 때.
**언제 Ktor가 유리한가**: 코루틴 친화 마이크로서비스, "Spring은 무겁다"고 느끼는 경량 API.

## 1.8 이 가이드의 구성과 학습 흐름

앞으로 다음 순서로 배웁니다.

1. **개념**: 백엔드 기본 용어(02) — 용어의 혼란을 제거합니다.
2. **환경 구축**: 설치(03) → 첫 프로젝트(04) — 실제로 동작하는 서버를 띄워봅니다.
3. **Spring 핵심**: 라우팅/JSON(05) → JPA/DB(06) → CRUD(07) → 인증(08) — 각 기능을 독립 실습으로 익힙니다.
4. **운영**: 배포(09) — 실제 서버에 올립니다.
5. **종합**: Note API(10), Blog API(11) — 앞서 배운 것을 조합하여 **전체 프로젝트를 처음부터** 만들어봅니다.

각 챕터에는 다음이 포함됩니다.

- **개념 설명**: 용어·원리
- **최소 예제 코드**: 해당 개념만 보여주는 짧은 스니펫
- **실습 예제**: 직접 타이핑해서 돌려볼 수 있는 코드
- **설명 주석**: 코드 안에 한국어 주석으로 이유 설명
- **참고 링크**: 공식 문서 등 1차 자료

## 1.9 전제 지식과 준비물

### 1.9.1 알고 있어야 하는 것

- **Kotlin 기초**: null safety(`?`, `!!`), 람다, 확장 함수, `data class`, `sealed class`, `object`
- **Kotlin Coroutines** (선택): `suspend` 개념(이 가이드 본문은 동기 기준이지만 12장에서 코루틴을 다룸)
- **Android 또는 다른 클라이언트 경험**: Retrofit·OkHttp로 REST API를 호출해본 경험이면 충분
- **Java 기초 친숙도**: Spring 라이브러리는 결국 Java 위에서 돌아가므로, 예외 처리와 컬렉션 정도는 읽을 수 있어야 함

### 1.9.2 몰라도 괜찮은 것 (이 가이드에서 설명)

- HTTP 메서드, 상태 코드
- REST / RESTful
- DB / SQL / ORM / Migration
- JWT / BCrypt / 세션
- Docker / 컨테이너 / 배포
- IoC / DI / Bean / `@Component`

### 1.9.3 준비물

- **하드웨어**: macOS, Linux, 또는 Windows. M 시리즈 Mac 권장이지만 무엇이든 무방
- **소프트웨어**:
  - JDK 17 이상 — 이 가이드는 **JDK 21 LTS** 사용을 권장 (Eclipse Temurin 또는 Amazon Corretto)
  - Kotlin 2.2 이상 (IntelliJ가 자동 관리)
  - **IntelliJ IDEA 2026.1** 이상 (2025-12 통합 출시 이후 Java/Kotlin/Spring Boot 개발은 무료)
  - Git, Terminal
- **선택 도구**:
  - API 테스트: [Bruno](https://www.usebruno.com/), [Postman](https://www.postman.com/), [HTTPie](https://httpie.io/), 또는 `curl`
  - DB 관리: [DBeaver](https://dbeaver.io/), [TablePlus](https://tableplus.com/)
  - Docker Desktop 또는 OrbStack (배포 챕터에서 사용)

설치 절차는 03장에서 자세히 다룹니다.

## 1.10 자주 묻는 질문

**Q. Spring Boot로 만든 서비스가 실제로 운영되고 있나요?**
네. **Netflix, Google Cloud, Amazon**의 다수 내부 시스템부터 국내 **카카오, 토스, 네이버, 쿠팡**의 핵심 백엔드 상당수가 Spring 기반입니다. JVM 진영에서 사실상의 표준입니다.

**Q. Kotlin을 모르는데 이 가이드를 따라갈 수 있나요?**
권장하지 않습니다. 먼저 [Kotlin 공식 투어](https://kotlinlang.org/docs/kotlin-tour-welcome.html) 또는 [Atomic Kotlin](https://www.atomickotlin.com/) 첫 절반을 읽고 오시길 권합니다. Java만 안다면 Kotlin은 1~2일이면 따라잡을 수 있습니다.

**Q. Java로 작성된 자료를 Kotlin으로 가져와도 되나요?**
대부분 그대로 통합니다. Kotlin은 Java와 100% 상호운용되며, Spring 자체가 Java 친화적이지만 Kotlin DSL과 확장 함수를 적극 제공합니다. 다만 `Optional<T>`, 체크 예외, `null` 다루기 같은 부분은 Kotlin식으로 다듬는 게 좋습니다.

**Q. Mac 없이도 가능한가요?**
네, 완전히 OS 무관합니다. JVM은 Windows/Linux/macOS 모두에서 동일하게 동작합니다. 이 가이드의 명령어는 macOS/Linux 기준 `bash`/`zsh`로 표기되며, Windows 사용자는 WSL2 또는 PowerShell로 약간 변형해서 실행하시면 됩니다.

**Q. Spring Boot 2.x / 3.x 자료를 참고해도 되나요?**
3.x는 거의 호환됩니다(패키지가 `javax.*` → `jakarta.*`로 바뀐 것 외에 본질적 차이는 작음). 2.x는 `javax.*` 시절 자료라 그대로 옮기면 컴파일이 안 됩니다. 가능하면 **3.2 이후 또는 4.x 자료**를 참고하세요.

**Q. 학습에 얼마나 걸리나요?**
하루 2~3시간 투자 기준, 01~09장 기초 학습은 3~4주, 종합 예제(10, 11장)까지 포함하면 약 6주 정도가 현실적인 페이스입니다. Spring은 Vapor·Express보다 학습 표면적이 넓다는 점을 고려하세요.

## 1.11 이 챕터 요약

- Spring Boot는 Kotlin/Java로 백엔드를 만드는 **업계 표준급 프레임워크**다.
- Android 개발에서 쓰던 Kotlin, IntelliJ, Gradle, `data class`, Coroutines가 그대로 이어진다.
- 장점은 검증된 운영 안정성, 풍부한 생태계, 단일 언어 스택. 단점은 가파른 학습 곡선과 무거운 메모리·시작 시간.
- 집필 시점 기준 Spring Boot 4.0.x 라인의 최신 패치는 4.0.7이며, 이 가이드는 4.0 기준이다.
- 다음 챕터에서 백엔드의 기본 용어를 정리한 뒤, 환경 구축으로 넘어간다.

---

← [README로 돌아가기](../README.md) | 다음 문서로 이동: **[02. 백엔드 기본 용어 정리 →](02-backend-basics.md)**
