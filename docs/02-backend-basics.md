# 02. 백엔드 기본 용어 정리

> **이 챕터의 목표**
> - 백엔드 개발에서 반복 등장하는 용어를 한 번에 정리한다.
> - Android 앱 개발 경험에 대응시켜 설명한다.
> - 이후 챕터에서 별도 설명 없이 사용될 용어들의 레퍼런스 역할을 한다.

> **읽는 방법**
> 처음부터 끝까지 읽어도 좋고, 이후 챕터에서 모르는 용어가 나올 때 해당 섹션을 찾아보는 사전처럼 써도 좋습니다.

---

## 2.1 가장 기본: 클라이언트와 서버

### 2.1.1 클라이언트 / 서버

- **클라이언트(Client)**: 요청을 보내는 쪽. Android 앱, 웹 브라우저, 다른 서버도 될 수 있음.
- **서버(Server)**: 요청을 받아 처리하고 응답을 돌려주는 프로그램. 그 프로그램이 동작하는 컴퓨터(장비) 역시 서버라고 부릅니다.

Android 개발 관점: `OkHttpClient`나 `Retrofit`이 만들어낸 HTTP 호출의 발신자가 클라이언트, 그 URL이 가리키는 호스트에서 돌아가는 Spring Boot JVM 프로세스가 서버입니다.

### 2.1.2 백엔드 / 프론트엔드

- **프론트엔드(Frontend)**: 사용자가 직접 보는 화면. Android 앱, iOS 앱, 웹 페이지.
- **백엔드(Backend)**: 눈에 보이지 않는 서버 측 로직, DB, 인증, 비즈니스 규칙.

Spring Boot는 **백엔드 프레임워크**이며, 이 가이드의 관심사입니다.

### 2.1.3 API

**API**는 Application Programming Interface의 약자로, 서로 다른 소프트웨어가 통신하기 위한 규약입니다. 백엔드 문맥에서 "API"는 거의 항상 **HTTP 기반 웹 API**를 의미합니다(이 가이드에서도 마찬가지).

> API를 "계약서"라고 생각하면 좋습니다. "이런 URL로 이런 데이터를 보내면, 이런 형식의 응답이 온다"는 약속.

Android에서 Retrofit 인터페이스를 떠올리면 됩니다. 인터페이스의 메서드 시그니처가 곧 API의 계약입니다.

```kotlin
interface UserApi {
    @GET("/users/{id}")
    suspend fun getUser(@Path("id") id: String): UserResponse
}
```

이 인터페이스가 정의하는 "GET /users/{id}는 UserResponse를 반환한다"는 약속이 곧 백엔드의 API입니다. 이번 가이드에서 우리는 그 약속의 **반대쪽(서버)** 을 만듭니다.

### 2.1.4 프로토콜

통신 규약. HTTP, HTTPS, WebSocket, TCP, UDP, gRPC 등이 있습니다. 이 가이드는 주로 **HTTP(S)** 만 다룹니다.

---

## 2.2 HTTP — 웹의 통신 규약

### 2.2.1 HTTP란

**HyperText Transfer Protocol**. 클라이언트와 서버가 텍스트 기반으로 주고받는 규약. HTTP는 **요청(Request)** 과 **응답(Response)** 이 한 쌍으로 오가는 단순한 모델입니다.

```
클라이언트 ──요청(Request)──▶ 서버
클라이언트 ◀──응답(Response)── 서버
```

### 2.2.2 HTTP vs HTTPS

- **HTTP**: 평문 통신. 중간에서 가로챌 수 있음.
- **HTTPS**: TLS로 암호화된 HTTP. 현재 웹에서는 사실상 필수.

Spring Boot 자체는 기본적으로 HTTP로 동작하고, 프로덕션에서는 **Nginx 같은 리버스 프록시**나 **클라우드 로드 밸런서**(AWS ALB, Cloudflare 등)가 앞단에서 HTTPS 처리를 담당하는 구조가 일반적입니다(배포 챕터에서 다룸). 직접 인증서를 들여 Spring Boot가 HTTPS를 종단하도록 구성할 수도 있지만, 권장 패턴은 아닙니다.

### 2.2.3 HTTP 메시지 구조

모든 HTTP 요청과 응답은 동일한 구조입니다.

**요청(Request):**
```
POST /users HTTP/1.1          ← 시작줄 (메서드, 경로, 버전)
Host: api.example.com         ← 헤더
Content-Type: application/json
Authorization: Bearer xxx...
Content-Length: 52
                               ← 빈 줄
{"email":"a@b.com","name":"Alice"}   ← 바디
```

**응답(Response):**
```
HTTP/1.1 201 Created          ← 시작줄 (버전, 상태 코드, 상태 텍스트)
Content-Type: application/json ← 헤더
Content-Length: 68
                               ← 빈 줄
{"id":"uuid-xxx","email":"a@b.com","name":"Alice","createdAt":"..."}  ← 바디
```

구조는 동일하게 **시작줄 → 헤더 → 빈 줄 → 바디** 입니다.

### 2.2.4 헤더(Header)

요청/응답의 메타데이터. 키-값 쌍으로 표현됩니다. 자주 만나는 헤더:

| 헤더 | 의미 | 예시 |
|------|------|------|
| `Content-Type` | 바디의 형식 | `application/json`, `multipart/form-data` |
| `Content-Length` | 바디 바이트 수 | `512` |
| `Authorization` | 인증 정보 | `Bearer eyJhbGc...` |
| `Accept` | 응답으로 원하는 형식 | `application/json` |
| `User-Agent` | 요청 보낸 클라이언트 정보 | `okhttp/5.0.0` |
| `Cookie` | 쿠키 값 | `session=abc123` |
| `Set-Cookie` | 쿠키 설정(응답) | `session=abc123; HttpOnly` |
| `Cache-Control` | 캐싱 정책 | `no-cache`, `max-age=3600` |
| `Access-Control-Allow-Origin` | CORS 허용 출처 | `*`, `https://example.com` |

### 2.2.5 바디(Body)

실제 데이터가 들어가는 부분. 주로 JSON. Android에서 OkHttp `RequestBody`에 담겨 가는 것과 같습니다.

## 2.3 HTTP 메서드

메서드는 "이 요청이 자원에 대해 뭘 하고 싶은가"를 나타냅니다.

| 메서드 | 의미 | 관례적 용도 | 바디 |
|--------|------|--------------|------|
| `GET` | 조회 | 자원 읽기 | 보통 없음 |
| `POST` | 생성 | 새 자원 만들기, 일반 데이터 제출 | 있음 |
| `PUT` | 전체 교체 | 자원 통째로 교체 | 있음 |
| `PATCH` | 부분 수정 | 자원 일부 필드 수정 | 있음 |
| `DELETE` | 삭제 | 자원 제거 | 보통 없음 |
| `HEAD` | 헤더만 받기 | 자원 존재 확인 | 없음 |
| `OPTIONS` | 허용 메서드 조회 | CORS preflight 등 | 없음 |

CRUD와의 매핑은 다음이 관례입니다.

| CRUD | HTTP 메서드 |
|------|-------------|
| Create | POST |
| Read | GET |
| Update | PUT / PATCH |
| Delete | DELETE |

Spring에서는 각각 `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping` 어노테이션으로 표현합니다.

### 2.3.1 멱등성(Idempotency)

같은 요청을 여러 번 보내도 **서버 상태**가 한 번 보낸 것과 동일한가? 를 묻는 속성. (응답 자체가 매번 동일하다는 뜻이 아닙니다. 예: 첫 번째 `DELETE`는 200/204를 반환하고 두 번째는 404를 반환할 수 있지만, 서버의 최종 상태는 같음.)

- `GET`, `PUT`, `DELETE`, `HEAD`, `OPTIONS`는 멱등
- `GET`, `HEAD`, `OPTIONS`는 **safe**이기도 함(서버 상태를 바꾸지 않음)
- `POST`, `PATCH`는 비멱등(매 호출마다 상태가 달라질 수 있음)

이 구분은 리트라이(재시도) 설계에서 중요합니다. 타임아웃 시 멱등 메서드는 안전하게 재시도할 수 있습니다(OkHttp의 `retryOnConnectionFailure`도 같은 사상).

## 2.4 URL과 URI의 구조

### 2.4.1 URL 구성

```
https://api.example.com:8080/users/42?include=posts&limit=10#section
│ │    │               │    │          │                     │
│ │    │               │    │          │                     └── 프래그먼트(fragment)
│ │    │               │    │          └── 쿼리 스트링(query string)
│ │    │               │    └── 경로(path)
│ │    │               └── 포트(port)
│ │    └── 호스트(host)
│ └── 스키마(scheme)
```

Spring 라우팅에서 자주 다루는 세 요소:

- **경로(path)**: `/users/42` — 라우트 매칭
- **경로 파라미터(path parameter)**: 경로의 일부가 변수. 예: `/users/{id}` → `id = 42` (Spring은 중괄호 표기)
- **쿼리(query)**: `?include=posts&limit=10` — 선택적·필터·정렬용

### 2.4.2 URI vs URL

- **URI(Uniform Resource Identifier)**: 자원 식별자의 총칭
- **URL(Uniform Resource Locator)**: 위치까지 포함한 URI

실무에서는 거의 구분 없이 씁니다. "URL"이라 말하면 통합니다.

## 2.5 HTTP 상태 코드

서버가 응답에 붙이는 3자리 숫자. 앞자리가 의미를 나타냅니다.

| 범위 | 의미 |
|------|------|
| 1xx | 정보 (거의 쓰지 않음) |
| 2xx | 성공 |
| 3xx | 리다이렉트 |
| 4xx | 클라이언트 오류 |
| 5xx | 서버 오류 |

자주 쓰는 것만 외워두면 됩니다.

| 코드 | 이름 | 언제 쓰나 |
|------|------|-----------|
| 200 | OK | 일반 성공 |
| 201 | Created | POST로 자원 생성 성공 |
| 204 | No Content | 성공했지만 바디 없음(DELETE 등) |
| 301 | Moved Permanently | 영구 이동 |
| 302 | Found | 임시 이동 |
| 400 | Bad Request | 잘못된 요청(유효성 검증 실패 등) |
| 401 | Unauthorized | 인증되지 않음(로그인 필요) |
| 403 | Forbidden | 인증은 됐지만 권한 없음 |
| 404 | Not Found | 자원 없음 |
| 405 | Method Not Allowed | 해당 경로에 허용되지 않은 메서드 |
| 409 | Conflict | 충돌(중복 이메일 가입 등) |
| 422 | Unprocessable Content (구 Unprocessable Entity) | 형식은 맞지만 의미적으로 오류 |
| 429 | Too Many Requests | 레이트 리밋 초과 |
| 500 | Internal Server Error | 서버 내부 오류 |
| 502 | Bad Gateway | 프록시 뒤의 서버가 응답 실패 |
| 503 | Service Unavailable | 일시적 서버 불가 |

> **401과 403의 차이**는 자주 헷갈립니다.
> - 401: "너 누구야? 로그인부터 해."
> - 403: "네가 누군지 아는데, 이건 접근 권한이 없어."

Spring에서는 `ResponseStatusException(HttpStatus.NOT_FOUND)`처럼 던지거나, `@ResponseStatus(HttpStatus.CREATED)`를 핸들러에 붙이거나, `ResponseEntity.status(HttpStatus.CONFLICT).body(...)`로 감싸는 방식 중 골라 씁니다(05장에서 상세).

## 2.6 REST와 RESTful API

### 2.6.1 REST란

**REST**(Representational State Transfer)는 Roy Fielding이 2000년 박사 학위 논문에서 제안한 웹 아키텍처 스타일입니다. 핵심은 **자원(Resource)** 을 URL로 식별하고, HTTP 메서드로 행위를 표현하는 것.

### 2.6.2 RESTful한 API 설계 관례

"RESTful"이란 REST의 원칙을 따르는 API를 말합니다. 다음 원칙이 흔한 관례입니다.

- **자원은 명사로 표현**: `/users`, `/posts` (동사 아님)
- **계층 구조 URL**: `/users/42/posts` (유저 42의 글)
- **HTTP 메서드로 행위 표현**:
  - `GET /users` — 목록
  - `GET /users/42` — 단건
  - `POST /users` — 생성
  - `PUT /users/42` — 교체
  - `PATCH /users/42` — 부분 수정
  - `DELETE /users/42` — 삭제
- **복수형 사용**: `/user`보다 `/users` (일관성)
- **쿼리로 필터·정렬·페이지네이션**: `/users?ageGte=20&sort=name&page=2`
- **의미 있는 상태 코드**: 201 Created, 404 Not Found 등

### 2.6.3 주의: "REST"라는 단어의 현실

학술적 REST의 완전한 정의(HATEOAS 등)를 엄격히 따르는 API는 드뭅니다. 현업의 "REST API"는 거의 "HTTP + JSON으로 CRUD를 표현하는 API" 정도의 의미입니다. 이 가이드도 그 실용적 의미로 씁니다.

## 2.7 JSON과 데이터 형식

### 2.7.1 JSON

**JavaScript Object Notation**. 키-값 쌍과 배열로 이루어진 텍스트 형식. API 교환 형식의 사실상 표준.

```json
{
  "id": "abc-123",
  "email": "dev@example.com",
  "active": true,
  "tags": ["kotlin", "spring"],
  "createdAt": "2026-05-05T09:00:00Z"
}
```

Spring Boot 4.0의 **Jackson 3**가 자동으로 Kotlin `data class`와 JSON을 양방향 변환해줍니다. Android에서 Moshi/Gson으로 하던 일과 사상은 같습니다.

### 2.7.2 XML, YAML, Protobuf

- **XML**: JSON 이전에 쓰이던 형식. Spring 생태계는 SOAP·일부 레거시 통합에서만.
- **YAML**: 설정 파일(`application.yml`)에 주로. 데이터 교환엔 잘 안 씀.
- **Protobuf**: Google이 만든 바이너리 형식. gRPC에서 씀. 매우 효율적이지만 사람이 읽기 어려움.

이 가이드는 **JSON만** 사용합니다.

## 2.8 쿼리 파라미터, 경로 파라미터, 바디

어디에 데이터를 담는지 정리합니다.

| 위치 | 언제 쓰나 | Spring 어노테이션 | 예시 |
|------|-----------|---------------------|------|
| 경로 파라미터 | 자원 식별자(id 등) | `@PathVariable` | `GET /users/42` → `42` |
| 쿼리 파라미터 | 선택적 필터·정렬·페이지 | `@RequestParam` | `GET /users?age=20&sort=name` |
| 바디(JSON) | 생성/수정할 데이터 | `@RequestBody` | `POST /users` + `{"name":"Alice"}` |
| 헤더 | 메타데이터·인증 | `@RequestHeader` | `Authorization: Bearer xxx` |

규칙:
- 민감한 데이터는 **쿼리에 넣지 않는다** (URL은 로그·프록시 캐시·CDN에 남음). 바디나 헤더 사용.
- 경로 파라미터는 **필수**, 쿼리는 **선택**이 관례.

## 2.9 미들웨어 — Spring에서는 Filter / Interceptor

### 2.9.1 개념

요청과 응답 사이에 끼어드는 코드. 여러 단계가 파이프라인처럼 연결되고, 요청은 하나씩 통과하며 처리됩니다.

```
요청 → [Servlet Filter] → [HandlerInterceptor] → [Controller] → [HandlerInterceptor 후처리] → [Filter 후처리] → 응답
        │                  │                     │
        └ 보안·로깅·CORS    └ 컨트롤러 진입 직전 │
                                                 └ 비즈니스 로직
```

### 2.9.2 Filter vs Interceptor

Spring에는 두 계층이 있습니다.

- **Servlet Filter** (`jakarta.servlet.Filter`, 또는 더 편한 `OncePerRequestFilter`): 모든 요청이 거치는 가장 바깥 계층. **JWT 검증, CORS, 압축, 보안 헤더** 등 컨트롤러와 무관한 처리에 적합. Spring Security가 내부적으로 다수의 Filter를 사용합니다.
- **HandlerInterceptor** (`org.springframework.web.servlet.HandlerInterceptor`): Spring MVC가 컨트롤러를 호출하기 직전·직후에 끼어드는 계층. **컨트롤러 메서드 정보**(어떤 핸들러가 매칭됐는지)에 접근할 수 있어, 핸들러 어노테이션 기반 처리에 적합.

### 2.9.3 용도

- 로깅
- 인증·인가 체크 (JWT 필터는 보통 Filter)
- CORS 헤더 추가 (Spring Boot의 `CorsFilter` 또는 `@CrossOrigin`)
- 요청 바디 파싱 (Spring이 자동 처리)
- 에러 핸들링 (`@ControllerAdvice` + `@ExceptionHandler`가 더 흔함)
- 요청 제한(rate limit)

08장에서 JWT 인증을 `OncePerRequestFilter`로 직접 구현합니다.

## 2.10 라우팅과 엔드포인트

### 2.10.1 라우팅

요청의 **메서드 + 경로**를 특정 핸들러 메서드에 연결하는 것. Spring에서는 어노테이션으로 선언합니다.

```kotlin
@RestController
class UserController {

    @GetMapping("/users/{id}")
    fun get(@PathVariable id: String): UserResponse = ...    // GET /users/{id}

    @PostMapping("/users")
    fun create(@RequestBody body: CreateUserRequest): UserResponse = ...    // POST /users
}
```

### 2.10.2 엔드포인트

클라이언트가 호출하는 하나의 API 단위. 예: "`POST /users` 엔드포인트", "`GET /users/{id}` 엔드포인트". "라우트"와 거의 동의어로 쓰입니다.

### 2.10.3 라우트 vs 컨트롤러 vs 핸들러

- **라우트(Route)**: 메서드 + 경로
- **핸들러(Handler)**: 라우트에 매칭되는 함수/메서드 (Spring에선 컨트롤러의 메서드)
- **컨트롤러(Controller)**: 여러 핸들러를 모아놓은 클래스. Spring에선 `@RestController` 또는 `@Controller` 클래스

## 2.11 데이터베이스

### 2.11.1 DB의 분류

| 분류 | 예시 | 특징 |
|------|------|------|
| 관계형 DB (RDB) | PostgreSQL, MySQL, SQLite, MariaDB, H2 | 스키마 고정, SQL, ACID 강함 |
| NoSQL — 문서 | MongoDB, Couchbase | 스키마 유연, JSON 유사 |
| NoSQL — 키밸류 | Redis, DynamoDB | 초고속 조회 |
| NoSQL — 컬럼 | Cassandra, ScyllaDB | 대규모 쓰기 |
| 그래프 DB | Neo4j | 관계 중심 |
| 시계열 | InfluxDB, TimescaleDB | 로그·메트릭 |

이 가이드는 **관계형 DB(H2, MySQL, PostgreSQL)** 만 다룹니다. Spring Data 모듈은 이외 거의 모든 DB도 지원하지만, 학습용 범위는 RDB로 한정합니다.

### 2.11.2 스키마(Schema)

테이블의 구조. 어떤 컬럼이 있고, 어떤 타입이며, 어떤 제약조건이 있는가.

```
users 테이블
┌─────────┬──────────────┬──────┬──────────┐
│ 컬럼명  │ 타입         │ NULL │ 기본값   │
├─────────┼──────────────┼──────┼──────────┤
│ id      │ UUID         │ NO   │ gen_uuid │
│ email   │ VARCHAR(255) │ NO   │          │
│ name    │ VARCHAR(100) │ NO   │          │
│ created │ TIMESTAMP    │ NO   │ now()    │
└─────────┴──────────────┴──────┴──────────┘
```

### 2.11.3 마이그레이션(Migration)

DB 스키마 변경을 **코드로 기록**하는 것. 팀 전체가 같은 스키마를 쓰게 하고, 배포 시 자동 적용할 수 있게 합니다. Spring 진영의 표준 도구는 **Flyway** 또는 **Liquibase**입니다(이 가이드는 Flyway 사용).

> Spring Boot 4.x에서는 `flyway-core` 의존성만 추가해선 자동 구성이 트리거되지 않습니다. 반드시 `org.springframework.boot:spring-boot-starter-flyway`를 추가해야 합니다(06장에서 상세).

Flyway 마이그레이션은 보통 **순수 SQL**로 작성합니다. `src/main/resources/db/migration/V1__create_users.sql`처럼 `V<번호>__<이름>.sql` 규칙을 따릅니다.

```sql
-- V1__create_users.sql
CREATE TABLE users (
    id          UUID         PRIMARY KEY,
    email       VARCHAR(255) NOT NULL UNIQUE,
    name        VARCHAR(100) NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);
```

> 학습 초반에는 마이그레이션을 쓰지 않고 `spring.jpa.hibernate.ddl-auto=update`로 엔티티에서 스키마를 자동 생성하는 게 더 편합니다. 다만 운영에서는 절대 권장되지 않으며, 종합 예제(10·11장)부터는 Flyway를 사용합니다.

### 2.11.4 ORM

**Object Relational Mapper**. DB의 테이블과 프로그래밍 언어의 객체를 연결해주는 라이브러리. 직접 SQL을 쓰지 않고도 쿼리를 작성할 수 있게 합니다.

Spring 진영의 표준 ORM은 **Spring Data JPA + Hibernate**. JPA는 Java 표준 인터페이스이고, **Hibernate**는 그 구현체입니다. **Spring Data JPA**는 Hibernate 위에 얹혀, "리포지토리 인터페이스만 선언하면 자동으로 구현체를 만들어주는" 강력한 자동화 계층입니다.

```kotlin
// Spring Data JPA 예 — 인터페이스만 선언하면 끝
interface UserRepository : JpaRepository<User, UUID> {
    fun findByEmail(email: String): User?
}

// 호출
val user = userRepository.findByEmail("a@b.com")
```

정리하면 Spring 진영 ORM은 다음 3계층입니다.

| 계층 | 역할 |
|------|------|
| **JPA** (`jakarta.persistence.*`) | 자바 표준 ORM 인터페이스 |
| **Hibernate** | JPA 구현체. 실제로 SQL을 만들고 실행 |
| **Spring Data JPA** | 위 둘 위에 얹혀, "리포지토리 인터페이스만 선언하면 자동 구현체를 만들어주는" 자동화 레이어 |

Android에서 Room에 비유하면, Room의 `@Entity`/`@Dao` 어노테이션이 비슷한 역할을 합니다(`@Dao` ≈ Spring `@Repository`).

### 2.11.5 SQL 기본

ORM을 써도 SQL 개념은 알아둬야 합니다.

- **SELECT**: 조회
- **INSERT**: 삽입
- **UPDATE**: 수정
- **DELETE**: 삭제
- **JOIN**: 테이블 결합
- **WHERE**: 조건
- **ORDER BY**: 정렬
- **LIMIT / OFFSET**: 페이지네이션
- **GROUP BY / HAVING**: 집계
- **TRANSACTION**: 원자적 처리

JPA는 자체 쿼리 언어 **JPQL**(Java Persistence Query Language)을 갖고 있습니다. 엔티티 이름을 사용하는 SQL이라 생각하면 됩니다.

```kotlin
@Query("SELECT u FROM User u WHERE u.email = :email")
fun findByEmail(@Param("email") email: String): User?
```

### 2.11.6 관계

테이블 간 연결.

- **1:1**: 한 유저 ↔ 한 프로필 — JPA `@OneToOne`
- **1:N**: 한 유저 ↔ 여러 글 — JPA `@OneToMany` / `@ManyToOne`
- **N:M**: 여러 글 ↔ 여러 태그 (중간 테이블 필요) — JPA `@ManyToMany` 또는 명시적 중간 엔티티

### 2.11.7 인덱스

검색을 빠르게 하기 위한 자료구조. 자주 조회하는 컬럼에 걸어둡니다. 단, 쓰기 성능은 약간 저하됩니다. JPA에서는 `@Table(indexes = [Index(...)])`로 선언하거나, Flyway 마이그레이션에서 `CREATE INDEX`로 직접 추가합니다.

### 2.11.8 트랜잭션

여러 DB 작업을 **하나의 원자 단위**로 묶는 것. 전부 성공하거나 전부 실패하거나. 계좌 이체(A에서 빼기 + B에 더하기)가 대표적.

ACID 속성: Atomicity(원자성), Consistency(일관성), Isolation(격리성), Durability(지속성).

Spring은 `@Transactional` 어노테이션으로 트랜잭션을 메서드 단위에 선언합니다. 메서드가 정상 종료되면 커밋, **`RuntimeException`** 이나 `Error`가 던져지면 자동 롤백입니다. Kotlin에는 체크 예외 개념이 없지만 예외 클래스 계층은 Java와 동일하므로, `IOException` 같은 (Java 기준) 체크 예외를 던지면 롤백되지 않습니다. 모든 예외에서 롤백하려면 `@Transactional(rollbackFor = [Exception::class])`를 사용하세요.

```kotlin
@Service
class TransferService(private val accountRepo: AccountRepository) {

    @Transactional
    fun transfer(fromId: UUID, toId: UUID, amount: BigDecimal) {
        val from = accountRepo.findById(fromId).orElseThrow()
        val to = accountRepo.findById(toId).orElseThrow()
        from.withdraw(amount)
        to.deposit(amount)
        // 둘 중 하나만 실패해도 전부 롤백
    }
}
```

## 2.12 인증과 인가

### 2.12.1 Authentication vs Authorization

- **인증(Authentication)**: "너 누구야?" — 신원 확인
- **인가(Authorization)**: "너 이거 해도 돼?" — 권한 확인

**인증 → 인가** 순서로 이뤄집니다. 상태 코드도 각각 401(인증 실패), 403(인가 실패)입니다.

Spring Security는 두 단계를 명시적으로 분리합니다. `Authentication` 객체가 만들어진 뒤, `AccessDecisionManager`/`AuthorizationManager`가 인가를 결정합니다.

### 2.12.2 인증 방식

| 방식 | 설명 | 용례 |
|------|------|------|
| Basic Auth | 헤더에 `user:pass` Base64로 전송 | 단순 API, 개발용 |
| Bearer Token | 헤더에 토큰 전송 | 모바일 앱, SPA |
| Session Cookie | 서버가 세션 유지, 쿠키로 ID 전달 | 전통 웹 |
| API Key | 고정된 키를 헤더/쿼리로 | 서비스 간 통신 |
| OAuth 2.0 | 제3자 인증(구글, 애플 등) | 소셜 로그인 |

이 가이드는 **Bearer Token + JWT** 조합을 씁니다. 모바일 앱 백엔드에서 가장 보편적입니다.

### 2.12.3 JWT (JSON Web Token)

서명된 토큰 형식. **Base64URL 인코딩된 세 부분**이 점(`.`)으로 연결된 구조:

```
eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJhYmMiLCJleHAiOjE3NjAwMDAwMDB9.SflKxwRJSMeKKF2...
└──── Header ─────┘ └──── Payload ─────────────────────────┘ └── Signature ──┘
```

- **Header**: 알고리즘 정보 (예: HS256)
- **Payload**: 데이터(클레임). 예: 사용자 ID, 만료 시간
- **Signature**: Header + Payload를 서버의 비밀 키로 서명한 값

검증 방식(순서 중요):
1. **먼저 Signature로 위변조 검증** — 서명이 맞아야 Payload를 신뢰할 수 있음
2. 서명이 유효하면 Payload의 클레임으로 사용자 식별
3. `exp` 같은 시간 클레임도 함께 검증

특징:
- **Stateless**: 서버가 토큰을 저장하지 않음 → 수평 확장 쉬움
- **만료 시간(exp)** 을 반드시 설정해야 함
- 위조는 불가능하지만 **훔치면 그대로 통과**되므로 HTTPS 필수

이 가이드에서는 자바 진영에서 가장 널리 쓰이는 **JJWT 0.13.0** 라이브러리(`io.jsonwebtoken:jjwt-api/-impl/-jackson`)를 사용합니다.

### 2.12.4 표준 JWT 클레임

| 클레임 | 뜻 |
|--------|----|
| `iss` | Issuer, 발급자 |
| `sub` | Subject, 대상(보통 사용자 ID) |
| `aud` | Audience, 대상 수신자 |
| `exp` | Expiration, 만료 시각(Unix timestamp) |
| `nbf` | Not Before, 이 시각 이전엔 무효 |
| `iat` | Issued At, 발급 시각 |
| `jti` | JWT ID, 토큰 고유 ID |

### 2.12.5 BCrypt — 비밀번호 해싱

비밀번호는 **절대** 평문으로 저장하지 않습니다. **단방향 해시 함수**로 변환해서 저장하고, 로그인 시 입력값을 해시해서 비교합니다.

- 단순 해시(SHA-256 등)는 너무 빨라서 brute-force에 약함
- **BCrypt**는 의도적으로 느리게 설계되어 brute-force에 강함
- **Salt**(임의 값)를 함께 섞어 같은 비밀번호여도 결과 해시가 달라지게 함 → 레인보우 테이블 방어

Spring Security는 `BCryptPasswordEncoder`를 통해 이를 제공합니다.

```kotlin
val encoder = BCryptPasswordEncoder()
val hash = encoder.encode("plain-password")          // 저장
val ok = encoder.matches("plain-password", hash)     // 검증
```

> 더 최신 권장은 `Argon2PasswordEncoder` 또는 `DelegatingPasswordEncoder`입니다. 다만 BCrypt는 충분히 안전하고 호환성이 가장 넓어 이 가이드의 기본 선택입니다(08장에서 상세).

### 2.12.6 세션 vs 토큰

| 항목 | 세션 | JWT |
|------|------|-----|
| 저장 위치 | 서버 메모리/DB | 클라이언트 |
| 확장성 | 세션 스토어 공유 필요 | 스테이트리스 → 쉬움 |
| 즉시 무효화 | 쉽다(서버에서 삭제) | 어렵다(블랙리스트 필요) |
| 모바일 친화성 | 쿠키 관리 필요 | 헤더에 넣기 간편 |

이 가이드는 모바일 중심이므로 **JWT**.

## 2.13 CORS

### 2.13.1 Same-Origin Policy

브라우저는 기본적으로 "다른 출처(도메인·포트·스키마가 다른 곳)"의 리소스를 스크립트로 가져오는 것을 막습니다. 보안 정책이지만 API 개발 시 제약이 됩니다.

### 2.13.2 CORS

**Cross-Origin Resource Sharing**. 서버가 "이 출처는 허용할게"라고 응답 헤더로 알려주면 브라우저가 허용합니다. 서버 측 헤더:

```
Access-Control-Allow-Origin: https://myapp.com
Access-Control-Allow-Methods: GET, POST, PUT, DELETE
Access-Control-Allow-Headers: Content-Type, Authorization
```

Spring Boot에서는 다음 중 하나로 설정합니다.

- **컨트롤러 단위**: `@CrossOrigin(origins = ["https://myapp.com"])`
- **전역**: `WebMvcConfigurer.addCorsMappings(...)` 빈 등록
- **Spring Security가 있다면**: `http.cors { ... }` DSL로 통합

### 2.13.3 Android 앱은 CORS와 무관

CORS는 **브라우저 전용 정책**입니다. Android 앱에서 OkHttp/Retrofit으로 호출하면 CORS 체크가 없습니다. 하지만 웹 클라이언트(SPA, 관리자 페이지 등)와 연동한다면 반드시 고려해야 합니다.

## 2.14 환경 변수와 외부 설정

### 2.14.1 왜 필요한가

DB 비밀번호, JWT 시크릿 같은 **민감한 값**을 코드에 박으면 유출 위험이 큽니다. 배포 환경마다 값이 달라야 할 때도 많습니다(개발 DB, 운영 DB).

**환경 변수**는 OS 수준에서 프로세스에 주입되는 값이라, 코드 변경 없이 환경마다 다르게 설정할 수 있습니다.

### 2.14.2 Spring의 외부 설정 메커니즘

Spring Boot는 환경 변수 외에 여러 소스를 통합해서 다룹니다(우선순위 높은 순):

1. 명령줄 인자 (`--server.port=9090`)
2. JVM 시스템 프로퍼티 (`-Dserver.port=9090`)
3. **OS 환경 변수** (`SERVER_PORT=9090`)
4. `application-{profile}.yml` (활성 프로필)
5. `application.yml` / `application.properties`
6. `@PropertySource` / 코드 기본값

이 모든 값을 단일 `Environment` 객체에서 일관된 방식으로 읽을 수 있습니다.

### 2.14.3 Spring Profiles

Spring은 `.env` 파일 대신 **프로필(profile)** 개념으로 환경별 설정을 관리합니다. `application-dev.yml`, `application-prod.yml`처럼 파일을 쪼개고, 실행 시 활성 프로필을 지정합니다.

```yaml
# application.yml — 공통 기본값
spring:
  application:
    name: my-api

# application-dev.yml — 개발용
spring:
  datasource:
    url: jdbc:h2:mem:testdb
```

```bash
# 개발 프로필로 실행
./gradlew bootRun --args='--spring.profiles.active=dev'

# 또는 환경 변수로
export SPRING_PROFILES_ACTIVE=prod
java -jar app.jar
```

### 2.14.4 Spring에서 값 주입

```kotlin
@Component
class JwtConfig(
    @Value("\${jwt.secret}") private val secret: String,
    @Value("\${jwt.expirationMinutes:60}") private val expirationMinutes: Long,
) { ... }
```

타입 안전한 방식은 `@ConfigurationProperties`입니다.

```kotlin
@ConfigurationProperties(prefix = "jwt")
data class JwtProperties(
    val secret: String,
    val expirationMinutes: Long = 60,
)
```

```yaml
jwt:
  secret: ${JWT_SECRET}             # 환경 변수에서 가져오기
  expiration-minutes: 60
```

> Spring Boot의 **relaxed binding**으로 `JWT_SECRET` 환경 변수가 자동으로 `jwt.secret` 키와 매칭됩니다. 별도 매핑 코드가 필요 없습니다.

### 2.14.5 .env는?

Spring Boot 자체에는 `.env` 파일을 자동으로 읽는 기능이 없습니다. 대신:
- 운영: 진짜 OS 환경 변수 또는 시크릿 매니저 사용
- 로컬 개발: `application-local.yml`에 평범하게 두거나, **IntelliJ Run Configuration**에서 환경 변수 입력
- Docker Compose: `environment:` 또는 `env_file:` 절을 사용해 컨테이너에 주입

09장 배포 챕터에서 환경별 시크릿 관리 패턴을 다룹니다.

## 2.15 포트, IP, DNS

### 2.15.1 IP 주소

네트워크상의 장비 식별자.
- IPv4: `192.168.1.10`처럼 4개의 옥텟
- IPv6: `2001:db8::1` 같은 128비트 주소 형식 (루프백은 `::1`로 축약 표기)

개발 중 `127.0.0.1` 또는 `localhost`는 "이 컴퓨터 자신"을 가리킵니다.

### 2.15.2 포트

한 IP 안에서 프로그램들을 구분하는 번호. 0~65535.
- 80: HTTP 기본
- 443: HTTPS 기본
- 8080: 개발용 HTTP 흔히 사용 (**Spring Boot 기본**)
- 5432: PostgreSQL 기본
- 3306: MySQL 기본
- 6379: Redis 기본

Spring Boot는 기본적으로 `http://0.0.0.0:8080`에서 시작합니다(모든 인터페이스에서 listen). `application.yml`에서 `server.port: 9090`처럼 변경할 수 있습니다.

### 2.15.3 DNS

사람이 기억하기 어려운 IP(`172.217.14.238`)를 `google.com` 같은 이름으로 매핑하는 시스템. 도메인을 구매한 뒤 DNS 레코드를 설정해서 서버 IP와 연결합니다.

## 2.16 컨테이너와 Docker

### 2.16.1 배경 — "내 컴퓨터에선 되는데"

개발 장비와 서버의 환경 차이 때문에 생기는 문제. Linux 버전, 라이브러리 버전, JVM 버전 차이 등. 이를 해결하기 위해 **컨테이너** 기술이 등장했습니다.

### 2.16.2 컨테이너

애플리케이션과 그 실행 환경(OS 라이브러리, JVM, 의존성 등)을 함께 패키징한 **경량 가상 실행 단위**. VM과 달리 호스트 커널을 공유해서 훨씬 가볍습니다.

### 2.16.3 Docker

가장 널리 쓰이는 컨테이너 플랫폼.

- **이미지(Image)**: 컨테이너를 만드는 **청사진**. 불변.
- **컨테이너(Container)**: 이미지로 만든 **실행 인스턴스**.
- **Dockerfile**: 이미지를 만드는 **레시피 텍스트 파일**.
- **docker-compose.yml**: 여러 컨테이너(앱 + DB 등)의 관계를 정의하는 파일.
- **레지스트리(Registry)**: 이미지 저장소(Docker Hub, AWS ECR, GitHub Container Registry 등).

Android 비유: 이미지 = APK, 컨테이너 = 실행 중인 앱 인스턴스.

배포 챕터(09)에서 Spring Boot 앱을 Docker로 컨테이너화하는 방법을 다룹니다. **Spring Boot Buildpacks**(`./gradlew bootBuildImage`)를 쓰면 Dockerfile 없이도 최적화된 이미지를 만들 수 있습니다.

## 2.17 리버스 프록시와 로드 밸런서

### 2.17.1 리버스 프록시

클라이언트 요청을 받아 **뒤에 있는 서버**로 전달하는 중계 서버. 대표적으로 **Nginx**, **Caddy**, **Traefik**.

역할:
- HTTPS 종단(TLS termination)
- 정적 파일 서빙
- 캐싱
- 보안(공격 차단, 헤더 조작)
- 여러 앱에 경로 기반 분기(`/api`는 Spring Boot로, `/static`은 파일 서버로)

### 2.17.2 로드 밸런서

여러 서버 인스턴스에 트래픽을 분산. AWS의 ALB(Application Load Balancer), Google Cloud Load Balancing 등.

수평 확장을 위해 Spring Boot를 여러 인스턴스로 실행하고, 앞에 로드 밸런서를 두는 것이 기본 패턴입니다.

> **참고**: Spring Cloud(Eureka·Ribbon 등)는 마이크로서비스 환경에서의 클라이언트 사이드 로드 밸런싱을 다룹니다. 이 가이드 범위 밖입니다.

## 2.18 CI / CD

- **CI (Continuous Integration)**: 코드를 저장소에 푸시할 때마다 자동으로 빌드·테스트.
- **CD (Continuous Deployment/Delivery)**: 그 결과물을 자동으로 스테이징 또는 운영에 배포.

도구: GitHub Actions, GitLab CI, CircleCI, Jenkins 등. 이 가이드는 배포 챕터에서 GitHub Actions로 Docker 이미지를 빌드해서 Railway 또는 컨테이너 레지스트리에 배포하는 간단한 예제를 언급합니다.

## 2.19 로깅과 모니터링

### 2.19.1 로그

서버가 남기는 실행 기록. 레벨로 중요도를 구분합니다.

| 레벨 | 용도 |
|------|------|
| TRACE | 매우 상세한 디버깅 |
| DEBUG | 개발 중 디버깅 |
| INFO | 일반 동작 기록 |
| WARN | 주의 필요 |
| ERROR | 오류 발생 |

> 참고: 일부 다른 생태계(Apple `swift-log`)에는 `NOTICE`, `CRITICAL`이 추가로 있지만, **SLF4J/Logback** 표준은 위 5단계입니다. Spring Boot는 SLF4J를 통해 Logback을 기본 로깅 구현으로 씁니다.

```kotlin
private val log = LoggerFactory.getLogger(MyService::class.java)

log.info("user {} logged in", userId)
log.warn("rate limit near for {}", userId)
log.error("payment failed", exception)
```

Kotlin에서는 `LoggerFactory.getLogger(this::class.java)`나 라이브러리(KotlinLogging)를 쓰는 패턴도 흔합니다.

### 2.19.2 모니터링

운영 중인 서버의 상태(CPU, 메모리, 응답 시간, 에러율)를 관찰. Grafana, Prometheus, New Relic, Datadog 등이 대표적.

Spring Boot는 **Spring Boot Actuator**라는 모듈을 통해 `/actuator/health`, `/actuator/metrics` 같은 운영용 엔드포인트를 자동 제공합니다. **Micrometer**(메트릭 facade)와 결합하면 Prometheus·Datadog·CloudWatch 등 어디로든 메트릭을 보낼 수 있습니다(12장에서 다룸).

## 2.20 테스트 용어

| 용어 | 설명 | Spring 도구 |
|------|------|-------------|
| 단위 테스트(Unit Test) | 함수/클래스 단위 | JUnit 6 + MockK / Mockito |
| 슬라이스 테스트 | Spring MVC, JPA 등 일부 계층만 띄움 | `@WebMvcTest`, `@DataJpaTest` |
| 통합 테스트(Integration Test) | 여러 컴포넌트 결합 (예: 실제 DB 포함) | `@SpringBootTest` + Testcontainers |
| E2E(End-to-End) | 실제 API를 HTTP로 호출 | `@SpringBootTest(webEnvironment = RANDOM_PORT)` + `TestRestTemplate`/`WebTestClient` |
| 픽스처(Fixture) | 테스트용 준비 데이터 | `@Sql`, `@BeforeEach` |
| 모킹(Mock) | 실제 의존성을 가짜로 대체 | **`@MockitoBean`**(Spring Boot 4부터 표준; 구 `@MockBean`은 4.0에서 제거), MockK |

Spring Boot는 `spring-boot-starter-test`로 JUnit 6, AssertJ, Mockito 등을 한 번에 가져옵니다(Boot 4.0.x는 junit-jupiter 6.0.x를 관리하며, API는 JUnit 5와 거의 호환됩니다. JUnit 4 vintage 지원은 더 이상 전이 의존성으로 포함되지 않습니다). 종합 예제(10·11장)에서 통합 테스트 작성을 다룹니다.

## 2.21 자주 혼동되는 용어 짝

| 쌍 | 구분 |
|----|------|
| **URI** vs **URL** | URI가 상위 개념, 실무에선 URL로 통일 |
| **인증** vs **인가** | Authentication(신원) vs Authorization(권한) |
| **PUT** vs **PATCH** | 전체 교체 vs 부분 수정 |
| **동기** vs **비동기** | 호출 후 대기 vs 대기 없이 나중에 결과 |
| **프로세스** vs **스레드** | 독립 공간 vs 공유 공간 |
| **세션** vs **쿠키** vs **토큰** | 세션=서버 저장, 쿠키=브라우저 저장, 토큰=보통 JWT |
| **401** vs **403** | 로그인 필요 vs 권한 없음 |
| **이미지** vs **컨테이너** | 청사진 vs 실행 인스턴스 |
| **JPA** vs **Hibernate** vs **Spring Data JPA** | 자바 표준 인터페이스 vs 그 구현체 vs 자동화 레이어 |
| **Bean** vs **Component** | Bean=Spring 컨테이너가 관리하는 객체 / Component=Bean 등록 어노테이션 (구체화 어노테이션 `@Service`, `@Repository`, `@Controller` 포함) |
| **Filter** vs **Interceptor** | 서블릿 컨테이너 레벨 vs Spring MVC 레벨 |

## 2.22 이 챕터 요약

- 백엔드는 HTTP 요청을 받아 처리하고 응답을 돌려주는 프로그램이다.
- HTTP 메시지는 메서드/경로/헤더/바디로 구성되며, 상태 코드로 결과를 표현한다.
- REST API는 자원을 URL, 행위를 메서드로 표현하는 설계 스타일이다.
- DB는 관계형(우리가 쓸 것)과 NoSQL로 나뉘며, JPA/Hibernate/Spring Data로 타입 안전하게 접근할 수 있다.
- 인증(누구?)과 인가(할 수 있는가?)는 다르다. JWT는 스테이트리스 인증의 표준 형식이다.
- Spring은 `.env` 대신 **프로필 + `application.yml` + 환경 변수**로 외부 설정을 다룬다.
- Docker 컨테이너는 배포 환경 일관성을 보장한다.
- 이 용어들은 이후 챕터에서 반복 등장하므로, 막히면 이 챕터로 돌아와 찾아본다.

---

← [01. Spring Boot 소개](01-introduction.md) | 다음 문서로 이동: **[03. 설치 가이드 →](03-installation.md)**
