# 07. CRUD 예제 — Todo API

> **이 챕터의 목표**
> - 앞에서 익힌 라우팅·JSON·JPA·검증을 한 번에 묶어 **실전적인 REST API**를 만든다.
> - **Entity → Repository → Service → Controller → DTO** 계층 분리 패턴을 체득한다.
> - 통합 테스트로 행동을 검증한다.

이 챕터에서 만드는 Todo API는 단일 사용자 메모(완료/미완료)를 다룹니다. 인증·권한은 **08장**에서 별도로 추가합니다.

---

## 7.1 프로젝트 개요

### 7.1.1 기능 요구사항

| 기능 | 메서드 + 경로 | 응답 |
|------|----------------|------|
| 헬스 체크 | GET `/health` | 200 + `"ok"` |
| 목록 (필터·페이지·정렬) | GET `/api/v1/todos?completed=&q=&page=&size=&sort=` | 200 + `Page<TodoResponse>` |
| 단건 조회 | GET `/api/v1/todos/{id}` | 200 + `TodoResponse` 또는 404 |
| 생성 | POST `/api/v1/todos` + JSON | 201 + `TodoResponse` + Location 헤더 |
| 부분 수정 | PATCH `/api/v1/todos/{id}` + JSON | 200 + `TodoResponse` |
| 완료 토글 | POST `/api/v1/todos/{id}/toggle` | 200 + `TodoResponse` |
| 삭제 | DELETE `/api/v1/todos/{id}` | 204 |

### 7.1.2 도메인 필드

| 필드 | 타입 | 제약 |
|------|------|------|
| `id` | Long | 자동 생성 |
| `title` | String | NotBlank, 최대 200자 |
| `completed` | Boolean | 기본 false |
| `dueDate` | LocalDate? | 선택. 과거여도 허용 |
| `createdAt` | Instant | 자동, 수정 불가 |
| `updatedAt` | Instant | 자동, 변경 시 갱신 |

---

## 7.2 프로젝트 생성

03·04장 절차를 그대로 따라, 의존성에 **Spring Web**, **Spring Data JPA**, **Validation**, **Flyway Migration**, **H2 Database**를 선택합니다.

```bash
mkdir -p todo-api && curl https://start.spring.io/starter.tgz \
    -d type=gradle-project-kotlin \
    -d language=kotlin \
    -d bootVersion=4.0.7 \
    -d javaVersion=21 \
    -d groupId=com.example \
    -d artifactId=todo-api \
    -d name=todo-api \
    -d packageName=com.example.todoapi \
    -d packaging=jar \
    -d dependencies=web,data-jpa,validation,flyway,h2 \
    | tar -xzf - -C todo-api && cd todo-api
```

### 7.2.1 build.gradle.kts 확인

생성된 `build.gradle.kts`에 다음이 포함되어야 합니다.

```kotlin
plugins {
    kotlin("jvm") version "2.2.21"
    kotlin("plugin.spring") version "2.2.21"
    kotlin("plugin.jpa") version "2.2.21"
    id("org.springframework.boot") version "4.0.7"
    id("io.spring.dependency-management") version "1.1.7"
}

// kotlin("plugin.jpa")는 no-arg 생성자만 생성할 뿐 엔티티를 open으로 만들지 않는다.
// Hibernate가 지연 로딩 프록시를 만들 수 있도록 JPA 애노테이션을 allOpen에 등록한다.
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    // Boot 4에서 H2 콘솔 자동설정은 별도 모듈로 분리됨 (없으면 /h2-console 404)
    implementation("org.springframework.boot:spring-boot-h2console")

    runtimeOnly("com.h2database:h2")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    // Boot 4에서 MockMvc 슬라이스(@AutoConfigureMockMvc)는 별도 스타터
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> { useJUnitPlatform() }
```

> **확인**: `kotlin("plugin.jpa")`가 자동으로 추가되어야 합니다(Initializr가 JPA 의존성을 추가했으므로). 누락되어 있으면 직접 추가하세요(06.2 참고).

---

## 7.3 디렉토리 구조 준비

학습용으로는 패키지를 기능 단위로 나누는 것이 깔끔합니다.

```
src/main/kotlin/com/example/todoapi/
├── TodoApiApplication.kt             ← @SpringBootApplication
├── todo/
│   ├── Todo.kt                       ← 엔티티
│   ├── TodoRepository.kt             ← JPA 리포지토리
│   ├── TodoService.kt                ← 비즈니스 로직
│   ├── TodoController.kt             ← REST 컨트롤러
│   ├── TodoDtos.kt                   ← DTO 클래스 모음
│   └── TodoExceptions.kt             ← 도메인 예외
├── common/
│   └── GlobalExceptionHandler.kt     ← @RestControllerAdvice
└── HealthController.kt               ← /health
```

```
src/main/resources/
├── application.yml
└── db/migration/
    └── V1__create_todos.sql
```

---

## 7.4 엔티티 — `Todo.kt`

`src/main/kotlin/com/example/todoapi/todo/Todo.kt`:

```kotlin
package com.example.todoapi.todo

import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.time.LocalDate

@Entity
@Table(
    name = "todos",
    indexes = [
        Index(name = "idx_todos_completed", columnList = "completed"),
        Index(name = "idx_todos_created_at", columnList = "created_at"),
    ],
)
@EntityListeners(AuditingEntityListener::class)
class Todo(
    @Column(nullable = false, length = 200)
    var title: String,

    @Column(nullable = false)
    var completed: Boolean = false,

    @Column(name = "due_date")
    var dueDate: LocalDate? = null,
) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.EPOCH

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.EPOCH

    /** 완료 토글 */
    fun toggle() {
        completed = !completed
    }
}
```

### 7.4.1 설명

- **`class` (not `data class`)** — 06.3.1 참고
- **모든 비즈니스 필드 `var`** — Hibernate dirty checking
- **`@EntityListeners(AuditingEntityListener::class)`** — `@CreatedDate`/`@LastModifiedDate`가 자동 채워지도록
- **인덱스** — `completed`로 자주 필터링하므로, `created_at`은 정렬용

`@EnableJpaAuditing`은 메인 클래스에 한 번만 추가하면 됩니다.

`src/main/kotlin/com/example/todoapi/TodoApiApplication.kt`:

```kotlin
package com.example.todoapi

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.data.jpa.repository.config.EnableJpaAuditing

@SpringBootApplication
@EnableJpaAuditing
class TodoApiApplication

fun main(args: Array<String>) {
    runApplication<TodoApiApplication>(*args)
}
```

---

## 7.5 DTO — `TodoDtos.kt`

`src/main/kotlin/com/example/todoapi/todo/TodoDtos.kt`:

```kotlin
package com.example.todoapi.todo

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant
import java.time.LocalDate

/** 생성 요청 */
data class CreateTodoRequest(
    @field:NotBlank
    @field:Size(min = 1, max = 200, message = "title은 1~200자")
    val title: String,

    val dueDate: LocalDate? = null,
)

/** 부분 수정 요청 — 모든 필드 nullable, 들어온 필드만 변경 */
data class UpdateTodoRequest(
    @field:Size(min = 1, max = 200, message = "title은 1~200자")
    val title: String? = null,

    val completed: Boolean? = null,

    /** dueDate 변경값 (dueDateProvided=true일 때만 적용). null = 기한 해제 */
    val dueDate: LocalDate? = null,

    /** 클라이언트가 dueDate를 의도적으로 보냈는지 표시 (true면 위 dueDate 값을 적용, false면 무시) */
    val dueDateProvided: Boolean = false,
)

/** 응답 */
data class TodoResponse(
    val id: Long,
    val title: String,
    val completed: Boolean,
    val dueDate: LocalDate?,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(t: Todo) = TodoResponse(
            id = t.id!!,
            title = t.title,
            completed = t.completed,
            dueDate = t.dueDate,
            createdAt = t.createdAt,
            updatedAt = t.updatedAt,
        )
    }
}

/** 검색 쿼리 */
data class TodoSearchQuery(
    val completed: Boolean? = null,
    val q: String? = null,           // title 부분 일치 키워드
)
```

### 7.5.1 PATCH의 nullable 처리에 대해

PATCH 요청에서 "필드를 안 보낸 것"과 "null을 의도적으로 보낸 것"을 구분해야 할 때가 있습니다. 위 `UpdateTodoRequest`는 `dueDateProvided` 플래그로 단순화했지만, 더 표준적인 접근은 **JsonNullable** 라이브러리(`org.openapitools:jackson-databind-nullable`) 또는 **Optional** 패턴입니다. 학습 단계에서는 위 플래그 방식으로 충분합니다.

---

## 7.6 마이그레이션 — `V1__create_todos.sql`

`src/main/resources/db/migration/V1__create_todos.sql`:

```sql
CREATE TABLE todos (
    id          BIGINT       GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    title       VARCHAR(200) NOT NULL,
    completed   BOOLEAN      NOT NULL DEFAULT FALSE,
    due_date    DATE,
    created_at  TIMESTAMP    NOT NULL,
    updated_at  TIMESTAMP    NOT NULL
);

CREATE INDEX idx_todos_completed  ON todos(completed);
CREATE INDEX idx_todos_created_at ON todos(created_at);
```

> **DB 호환성 노트**: `AUTO_INCREMENT`는 H2의 기본(REGULAR)·LEGACY·MySQL·MariaDB 모드에서만 동작하고, **`MODE=PostgreSQL`에서는 문법 오류**로 거부됩니다(본 챕터의 JDBC URL이 바로 PostgreSQL 모드입니다). 그래서 위에서는 표준 SQL의 `GENERATED BY DEFAULT AS IDENTITY`를 썼습니다 — H2의 모든 모드와 실제 PostgreSQL에서 모두 유효하고, 엔티티의 `GenerationType.IDENTITY`와도 맞습니다. (PostgreSQL 모드/실 PostgreSQL에서는 `BIGSERIAL`도 가능합니다.) MySQL 전용 스키마가 필요하다면 별도 환경의 V1 디렉토리(`db/migration/mysql/`)에 `AUTO_INCREMENT` 문법으로 다시 만드는 게 안전합니다.

학습 편의를 위해 **본 챕터는 H2 인메모리 모드**로 진행합니다.

---

## 7.7 Repository — `TodoRepository.kt`

`src/main/kotlin/com/example/todoapi/todo/TodoRepository.kt`:

```kotlin
package com.example.todoapi.todo

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface TodoRepository : JpaRepository<Todo, Long> {

    /** 동적 쿼리: completed/q 둘 다 nullable. JPQL의 LIKE는 lower로 case-insensitive */
    @Query(
        """
        SELECT t FROM Todo t
        WHERE (:completed IS NULL OR t.completed = :completed)
          AND (:q IS NULL OR LOWER(t.title) LIKE LOWER(CONCAT('%', :q, '%')))
        """
    )
    fun search(
        @Param("completed") completed: Boolean?,
        @Param("q") q: String?,
        pageable: Pageable,
    ): Page<Todo>
}
```

> **단순한 동적 쿼리는 위처럼 `:param IS NULL` 트릭으로 충분**합니다. 더 복잡해지면 Querydsl/Specifications/JPA Criteria로 가야 하지만, 학습 단계에서는 이 패턴이 가독성·생산성 모두 좋습니다.

---

## 7.8 Service — `TodoService.kt`

`src/main/kotlin/com/example/todoapi/todo/TodoService.kt`:

```kotlin
package com.example.todoapi.todo

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
@Transactional(readOnly = true)
class TodoService(private val repository: TodoRepository) {

    fun search(query: TodoSearchQuery, pageable: Pageable): Page<Todo> =
        repository.search(query.completed, query.q, pageable)

    fun get(id: Long): Todo =
        repository.findById(id).orElseThrow { TodoNotFoundException(id) }

    @Transactional
    fun create(req: CreateTodoRequest): Todo =
        repository.save(Todo(title = req.title, dueDate = req.dueDate))

    @Transactional
    fun update(id: Long, req: UpdateTodoRequest): Todo {
        val todo = get(id)
        req.title?.let { todo.title = it }
        req.completed?.let { todo.completed = it }
        if (req.dueDateProvided) {
            todo.dueDate = req.dueDate
        }
        return todo                  // dirty checking으로 자동 UPDATE
    }

    @Transactional
    fun toggle(id: Long): Todo {
        val todo = get(id)
        todo.toggle()
        return todo
    }

    @Transactional
    fun delete(id: Long) {
        if (!repository.existsById(id)) throw TodoNotFoundException(id)
        repository.deleteById(id)
    }
}
```

### 7.8.1 핵심 패턴

- **클래스 단위 `@Transactional(readOnly = true)`** + **쓰기 메서드만 `@Transactional`**
- `update`/`toggle`은 별도 `save()` 호출이 없습니다. JPA의 **dirty checking**(영속 상태의 객체 변경을 자동으로 감지해 UPDATE 발사)이 처리.
- `delete`는 `existsById` 체크로 404와 멱등성을 동시 충족.

---

## 7.9 Controller — `TodoController.kt`

`src/main/kotlin/com/example/todoapi/todo/TodoController.kt`:

```kotlin
package com.example.todoapi.todo

import jakarta.validation.Valid
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PageableDefault
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.net.URI

@RestController
@RequestMapping("/api/v1/todos")
class TodoController(private val service: TodoService) {

    @GetMapping
    fun list(
        @ModelAttribute query: TodoSearchQuery,
        @PageableDefault(size = 20, sort = ["createdAt"]) pageable: Pageable,
    ): Page<TodoResponse> =
        service.search(query, pageable).map(TodoResponse::from)

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): TodoResponse =
        TodoResponse.from(service.get(id))

    @PostMapping
    fun create(@Valid @RequestBody body: CreateTodoRequest): ResponseEntity<TodoResponse> {
        val saved = service.create(body)
        return ResponseEntity
            .created(URI.create("/api/v1/todos/${saved.id}"))
            .body(TodoResponse.from(saved))
    }

    @PatchMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @Valid @RequestBody body: UpdateTodoRequest,
    ): TodoResponse =
        TodoResponse.from(service.update(id, body))

    @PostMapping("/{id}/toggle")
    fun toggle(@PathVariable id: Long): TodoResponse =
        TodoResponse.from(service.toggle(id))

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: Long) {
        service.delete(id)
    }
}
```

### 7.9.1 `@PageableDefault`

`@PageableDefault(size = 20, sort = ["createdAt"])` 은 클라이언트가 `page`/`size`/`sort`를 보내지 않아도 합리적 기본값(20개, 생성순)이 적용되도록 합니다. 클라이언트가 보내면 그 값이 우선.

```bash
GET /api/v1/todos?size=10&sort=dueDate,asc&completed=false&q=meet
```

---

## 7.10 도메인 예외 + 글로벌 핸들러

`src/main/kotlin/com/example/todoapi/todo/TodoExceptions.kt`:

```kotlin
package com.example.todoapi.todo

class TodoNotFoundException(val todoId: Long) :
    RuntimeException("Todo not found: $todoId")
```

`src/main/kotlin/com/example/todoapi/common/GlobalExceptionHandler.kt`:

```kotlin
package com.example.todoapi.common

import com.example.todoapi.todo.TodoNotFoundException
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

// spring.mvc.problemdetails.enabled=true 이면 Boot가 @Order(0)인
// ProblemDetailsExceptionHandler를 등록한다. 커스텀 핸들러가 우선하도록
// 명시적으로 더 높은 우선순위를 준다(없으면 LOWEST_PRECEDENCE라 Boot 핸들러에 밀림).
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(TodoNotFoundException::class)
    fun notFound(ex: TodoNotFoundException): ProblemDetail =
        ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Todo ${ex.todoId} not found").apply {
            title = "Todo Not Found"
            setProperty("todoId", ex.todoId)
        }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun validation(ex: MethodArgumentNotValidException): ProblemDetail {
        val errors = ex.bindingResult.fieldErrors.map {
            mapOf(
                "field" to it.field,
                "rejected" to it.rejectedValue,
                "reason" to it.defaultMessage,
            )
        }
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request").apply {
            title = "Validation Failed"
            setProperty("errors", errors)
        }
    }
}
```

---

## 7.11 application.yml

`src/main/resources/application.yml`:

```yaml
spring:
  application:
    name: todo-api

  datasource:
    url: jdbc:h2:mem:tododb;DB_CLOSE_DELAY=-1;MODE=PostgreSQL
    driver-class-name: org.h2.Driver
    username: sa
    password:

  h2:
    console:
      enabled: true
      path: /h2-console

  jpa:
    hibernate:
      ddl-auto: validate           # Flyway가 만든 스키마 검증
    show-sql: true
    properties:
      hibernate:
        format_sql: true
    open-in-view: false            # 권장 — Hibernate Lazy를 컨트롤러까지 끌고 가지 않음

  flyway:
    enabled: true
    locations: classpath:db/migration

  mvc:
    problemdetails:
      enabled: true                # 검증 등 Spring 내부 예외도 ProblemDetail로

server:
  port: 8080

logging:
  level:
    org.springframework.web: INFO
    org.hibernate.SQL: DEBUG
    org.hibernate.orm.jdbc.bind: TRACE     # 바인드 파라미터 디버깅용 (운영에선 OFF)
```

> **`spring.jpa.open-in-view: false`** 는 거의 항상 권장되는 설정입니다. 기본값(`true`)은 컨트롤러가 응답을 만들 때까지 영속성 컨텍스트를 열어두어 lazy 필드 접근을 가능케 하지만, 트랜잭션 경계가 모호해지고 N+1 문제를 숨깁니다.

---

## 7.12 Health Controller

`src/main/kotlin/com/example/todoapi/HealthController.kt`:

```kotlin
package com.example.todoapi

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class HealthController {
    @GetMapping("/health")
    fun health(): String = "ok"
}
```

> 운영 환경에서는 `spring-boot-starter-actuator`를 추가해 `/actuator/health`를 쓰는 게 표준입니다. 이 챕터에서는 단순 학습용으로 위 한 줄짜리.

---

## 7.13 빌드와 실행

```bash
./gradlew bootRun
```

부팅 로그에서 다음을 확인:
- `Flyway Community Edition x.x.x by Redgate ...`
- `Successfully applied 1 migration to schema "PUBLIC"`
- `Tomcat started on port 8080 (http) ...`

---

## 7.14 수동 테스트

### 7.14.1 헬스 체크

```bash
curl http://localhost:8080/health
# 응답: ok
```

### 7.14.2 생성

```bash
curl -i -X POST http://localhost:8080/api/v1/todos \
    -H "Content-Type: application/json" \
    -d '{"title":"우유 사기","dueDate":"2026-05-10"}'

# HTTP/1.1 201 Created
# Location: /api/v1/todos/1
# Content-Type: application/json
# {"id":1,"title":"우유 사기","completed":false,"dueDate":"2026-05-10","createdAt":"...","updatedAt":"..."}
```

### 7.14.3 검증 실패

```bash
curl -i -X POST http://localhost:8080/api/v1/todos \
    -H "Content-Type: application/json" \
    -d '{"title":""}'

# HTTP/1.1 400 Bad Request
# Content-Type: application/problem+json
# {
#   "type":"about:blank",
#   "title":"Validation Failed",
#   "status":400,
#   "detail":"Invalid request",
#   "instance":"/api/v1/todos",
#   "errors":[{"field":"title","rejected":"","reason":"title은 1~200자"}]
# }
```

### 7.14.4 목록 (필터 + 페이지 + 정렬)

```bash
# 미완료만, 키워드 "우유" 포함, 첫 페이지 5개씩
curl "http://localhost:8080/api/v1/todos?completed=false&q=우유&size=5&page=0&sort=createdAt,desc"
```

### 7.14.5 단건 조회

```bash
curl http://localhost:8080/api/v1/todos/1
```

### 7.14.6 부분 수정

```bash
# title만 변경
curl -X PATCH http://localhost:8080/api/v1/todos/1 \
    -H "Content-Type: application/json" \
    -d '{"title":"신선한 우유 사기"}'

# dueDate를 명시적으로 해제 (null로)
curl -X PATCH http://localhost:8080/api/v1/todos/1 \
    -H "Content-Type: application/json" \
    -d '{"dueDate":null,"dueDateProvided":true}'
```

### 7.14.7 완료 토글

```bash
curl -X POST http://localhost:8080/api/v1/todos/1/toggle
```

### 7.14.8 삭제

```bash
curl -i -X DELETE http://localhost:8080/api/v1/todos/1
# HTTP/1.1 204 No Content
```

### 7.14.9 404

```bash
curl -i http://localhost:8080/api/v1/todos/9999
# HTTP/1.1 404
# {"type":"about:blank","title":"Todo Not Found","status":404,...,"todoId":9999}
```

---

## 7.15 통합 테스트

`src/test/kotlin/com/example/todoapi/todo/TodoControllerTest.kt`:

```kotlin
package com.example.todoapi.todo

import tools.jackson.databind.json.JsonMapper
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post

@SpringBootTest
@AutoConfigureMockMvc
class TodoControllerTest(
    @Autowired val mockMvc: MockMvc,
    @Autowired val mapper: JsonMapper,
    @Autowired val repository: TodoRepository,
) {

    @BeforeEach
    fun setUp() {
        repository.deleteAll()
    }

    @Test
    fun `create returns 201 with body`() {
        mockMvc.post("/api/v1/todos") {
            contentType = MediaType.APPLICATION_JSON
            content = mapper.writeValueAsString(mapOf("title" to "테스트 항목"))
        }.andExpect {
            status { isCreated() }
            header { exists("Location") }
            jsonPath("$.title") { value("테스트 항목") }
            jsonPath("$.completed") { value(false) }
        }
    }

    @Test
    fun `create with empty title returns 400`() {
        mockMvc.post("/api/v1/todos") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"title":""}"""
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.title") { value("Validation Failed") }
        }
    }

    @Test
    fun `get not found returns 404 problem detail`() {
        mockMvc.get("/api/v1/todos/9999").andExpect {
            status { isNotFound() }
            jsonPath("$.title") { value("Todo Not Found") }
            jsonPath("$.todoId") { value(9999) }
        }
    }

    @Test
    fun `lifecycle`() {
        // 생성
        val id = repository.save(Todo(title = "할 일")).id!!

        // 부분 수정
        mockMvc.patch("/api/v1/todos/$id") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"title":"바뀐 할 일"}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.title") { value("바뀐 할 일") }
        }

        // 토글
        mockMvc.post("/api/v1/todos/$id/toggle").andExpect {
            status { isOk() }
            jsonPath("$.completed") { value(true) }
        }

        // 삭제
        mockMvc.delete("/api/v1/todos/$id").andExpect {
            status { isNoContent() }
        }

        // 다시 조회 → 404
        mockMvc.get("/api/v1/todos/$id").andExpect {
            status { isNotFound() }
        }
    }
}
```

```bash
./gradlew test
```

다섯 테스트 모두 PASSED 가 보이면 완성입니다.

### 7.15.1 H2를 테스트에서도 사용

기본 설정(`application.yml`)이 H2 인메모리이므로 테스트에서도 그대로 동작합니다. 테스트별로 DB가 격리되도록 `@BeforeEach`에서 `repository.deleteAll()`을 호출합니다(또는 트랜잭션 롤백 — `@Transactional`을 테스트 클래스에 붙이면 자동).

---

## 7.16 다른 DB로 전환

### 7.16.1 PostgreSQL로 전환

`build.gradle.kts`:

```kotlin
runtimeOnly("org.postgresql:postgresql")
implementation("org.flywaydb:flyway-database-postgresql")
```

PostgreSQL용 마이그레이션을 위해 V1을 다음과 같이 수정(또는 별도 폴더):

```sql
CREATE TABLE todos (
    id          BIGSERIAL    PRIMARY KEY,
    title       VARCHAR(200) NOT NULL,
    completed   BOOLEAN      NOT NULL DEFAULT FALSE,
    due_date    DATE,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_todos_completed  ON todos(completed);
CREATE INDEX idx_todos_created_at ON todos(created_at);
```

`application-prod.yml`:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/todoapi
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  jpa:
    database-platform: org.hibernate.dialect.PostgreSQLDialect
```

```bash
SPRING_PROFILES_ACTIVE=prod ./gradlew bootRun
```

### 7.16.2 Docker로 PostgreSQL

```bash
docker run -d --name todo-pg \
    -e POSTGRES_USER=todo \
    -e POSTGRES_PASSWORD=todo \
    -e POSTGRES_DB=todoapi \
    -p 5432:5432 \
    postgres:17

# DB 준비 대기
docker exec todo-pg pg_isready -U todo
```

10·11장 종합 예제에서 Docker Compose로 더 깔끔하게 다룹니다.

---

## 7.17 이 챕터 요약

- Entity → Repository → Service → Controller → DTO 5계층이 표준 패턴.
- 동적 쿼리는 `@Query`의 `:param IS NULL` 트릭이 가장 단순. 더 복잡해지면 Querydsl로.
- Spring Data Auditing(`@CreatedDate`/`@LastModifiedDate`)으로 createdAt/updatedAt 자동.
- ProblemDetail (RFC 9457)이 Spring Boot 4의 표준 에러 응답. `MethodArgumentNotValidException`를 별도로 처리해 검증 에러를 구조화된 형태로.
- `@Valid` + Kotlin은 **`@field:`** 접두어 필수.
- `spring.jpa.open-in-view: false`를 거의 항상 켜두자(Lazy 누수 방지).
- 테스트는 `@SpringBootTest` + `@AutoConfigureMockMvc` + Kotlin DSL로 짧게 작성.

---

← [06. JPA와 데이터베이스](06-jpa-database.md) | 다음 문서로 이동: **[08. 사용자 인증 — JWT와 BCrypt →](08-authentication.md)**
