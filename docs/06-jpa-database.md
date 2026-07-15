# 06. Spring Data JPA와 데이터베이스 연동 (H2 / MySQL / PostgreSQL)

> **이 챕터의 목표**
> - Spring Data JPA로 데이터베이스 테이블을 Kotlin 엔티티로 다루는 방법을 익힌다.
> - 마이그레이션(Flyway)으로 스키마를 코드처럼 관리한다.
> - 같은 코드로 H2(개발) / MySQL / PostgreSQL을 자유롭게 전환할 수 있다.

---

## 6.1 JPA란

**JPA(Jakarta Persistence API)** 는 자바 표준 ORM 인터페이스, **Hibernate**는 그 가장 널리 쓰이는 구현체입니다. **Spring Data JPA**는 그 위에 얹혀, "리포지토리 인터페이스만 선언하면 자동 구현체를 만들어주는" 자동화 레이어입니다.

대응 관계 한 번 더:

| 계층 | 표준/구현 | 역할 |
|------|-----------|------|
| **JPA** | `jakarta.persistence.*` 표준 인터페이스 | Entity·Query API·트랜잭션 명세 |
| **Hibernate** | 7.2.x (Spring Boot 4.0 동봉) | JPA 구현체 + JPA를 넘어선 추가 기능 |
| **Spring Data JPA** | 4.0.x (Spring Boot 4.0 동봉) | 리포지토리 자동 구현, 페이지네이션, 메서드 이름 기반 쿼리 |
| **HikariCP** | 7.x (Spring Boot 4.0 동봉) | 커넥션 풀(기본) |

### 6.1.1 무엇을 해주는가

```kotlin
@Entity
@Table(name = "users")
class User(
    @Id @GeneratedValue
    var id: Long? = null,
    @Column(unique = true, nullable = false)
    var email: String,
    var name: String,
)

interface UserRepository : JpaRepository<User, Long> {
    fun findByEmail(email: String): User?
    fun findByNameContainingIgnoreCase(keyword: String): List<User>
}

// 사용
val saved = userRepository.save(User(email = "a@b.com", name = "Alice"))
val found = userRepository.findByEmail("a@b.com")
val matches = userRepository.findByNameContainingIgnoreCase("ali")
```

이 한 화면 분량으로 다음이 모두 처리됩니다.

- 테이블 자동 생성(`spring.jpa.hibernate.ddl-auto=update` 시)
- INSERT, SELECT, UPDATE, DELETE SQL 자동 생성
- **메서드 이름**(`findByEmail`)을 파싱해서 적절한 SQL 생성
- 트랜잭션·커넥션 풀 자동 처리

### 6.1.2 직접 SQL 쓰기와의 비교

|  | 직접 SQL (JdbcTemplate) | Spring Data JPA |
|--|--|--|
| 보일러플레이트 | 많음 | 거의 없음 |
| 단순 CRUD | 직접 작성 | 자동 |
| 복잡 쿼리·집계 | 직접 SQL이 더 명확할 때 많음 | JPQL 또는 Querydsl 필요 |
| 학습 곡선 | 낮음(SQL 그대로) | 가파름(JPA·Hibernate 동작 모델 이해 필요) |
| 성능 제어 | 정밀 | N+1·과도 fetch 등 함정 |

본 가이드는 단일 기술로 일관성 있게 학습하기 위해 **Spring Data JPA만** 다룹니다. 운영에선 두 도구를 적절히 혼합하는 게 흔한 패턴입니다.

---

## 6.2 의존성 추가

`build.gradle.kts`:

```kotlin
plugins {
    kotlin("jvm") version "2.2.21"
    kotlin("plugin.spring") version "2.2.21"
    kotlin("plugin.jpa") version "2.2.21"                    // (1) 신규 — JPA 엔티티에 no-arg 생성자
    id("org.springframework.boot") version "4.0.7"
    id("io.spring.dependency-management") version "1.1.7"
}

// kotlin("plugin.jpa")는 no-arg 생성자만 추가할 뿐 엔티티를 open으로 만들지 않는다.
// Hibernate가 to-one 지연 로딩용 프록시를 만들려면 @Entity 등이 open이어야 하므로 직접 등록.
allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")    // (2) 신규
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    // 마이그레이션 (선택)
    implementation("org.springframework.boot:spring-boot-starter-flyway")     // (3) Spring Boot 4.x 필수
    implementation("org.flywaydb:flyway-database-postgresql")                  // (4) PostgreSQL용

    // DB 드라이버 (런타임)
    runtimeOnly("com.h2database:h2")                                           // (5) 개발/테스트용
    runtimeOnly("org.postgresql:postgresql")                                   // (6) 운영용
    // runtimeOnly("com.mysql:mysql-connector-j")                              // MySQL을 쓰면 추가

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
```

### 6.2.1 한 줄씩 해설

**(1) `kotlin("plugin.jpa")`** — Kotlin은 기본 `final`인데, JPA는 entity 클래스가 final이면 안 됩니다. 이 플러그인이 다음 어노테이션이 붙은 클래스에 자동으로 **합성 no-arg 생성자**를 추가합니다.
  - `@Entity`
  - `@Embeddable`
  - `@MappedSuperclass`
  - 단, 이 플러그인은 **no-arg 생성자만** 추가할 뿐 클래스를 `open`으로 만들지 않습니다. `kotlin("plugin.spring")`(allopen의 'spring' 프리셋)도 `@Component`/`@Service`/`@Transactional` 같은 **Spring 스테레오타입만** open으로 열 뿐 `@Entity`는 건드리지 않습니다. 따라서 Hibernate의 to-one lazy 프록시가 동작하려면 위 build 스크립트처럼 `allOpen { annotation("jakarta.persistence.Entity") ... }` 블록을 **직접** 추가해 `@Entity`/`@MappedSuperclass`/`@Embeddable`을 open으로 열어야 합니다.

**(2) `spring-boot-starter-data-jpa`** — JPA + Hibernate + Spring Data JPA + HikariCP를 한 번에. 의존성 그래프에 200+ 라이브러리가 트랜지티브로 포함되지만 BOM이 모든 버전을 관리.

**(3) `spring-boot-starter-flyway`** — **Spring Boot 4.x 핵심 변경**. 4.x부터는 `flyway-core` 단일 의존성만으론 자동 구성이 트리거되지 않습니다. **반드시 starter를 써야** 합니다(이걸 빼먹는 게 4.x 마이그레이션의 가장 흔한 함정).

**(4) `flyway-database-postgresql`** — PostgreSQL 지원이 별도 의존성으로 분리되어 있습니다. MySQL은 `flyway-mysql`, MS SQL Server는 `flyway-sqlserver`. H2와 같은 임베디드 DB는 별도 의존성 없이도 `flyway-core`가 직접 지원합니다.

**(5) `runtimeOnly("com.h2database:h2")`** — H2 인메모리 DB. 개발·테스트용. `runtimeOnly`이므로 컴파일 타임에는 보이지 않고 실행 시에만 클래스패스에 들어갑니다.

**(6) `runtimeOnly("org.postgresql:postgresql")`** — PostgreSQL JDBC 드라이버. 두 DB 드라이버를 동시에 두어도 Spring Boot가 `application.yml`의 `spring.datasource.url`을 보고 적절한 것을 선택합니다.

---

## 6.3 Kotlin + JPA의 함정 — 반드시 알아야 할 5가지

JPA는 Java 시대에 설계되어, Kotlin과 결합할 때 몇 가지 주의가 필요합니다.

### 6.3.1 함정 ① — `data class`를 `@Entity`로 쓰지 마세요

```kotlin
// ❌ 하지 마세요
@Entity
data class User(
    @Id @GeneratedValue val id: Long? = null,
    val email: String,
)
```

`data class`가 자동 생성하는 `equals`/`hashCode`는 **모든 프로퍼티**를 비교에 사용합니다. JPA의 lazy 프록시는 호출되지 않은 필드는 초기화되지 않은 상태이고, lazy 컬렉션을 비교하면 의도치 않은 SELECT가 폭발합니다. 또 영속화 전(id=null)/영속화 후(id=1) 두 인스턴스가 "다른 객체"로 간주되어 `Set` 등에 들어가면 이상한 동작이 나옵니다.

**올바른 패턴**:

```kotlin
@Entity
@Table(name = "users")
class User(
    @Column(nullable = false, unique = true, length = 320)
    var email: String,

    @Column(nullable = false, length = 100)
    var name: String,
) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
}
```

- `class` (not `data class`)
- 매개변수는 비즈니스 필수 필드만 받기 (id, createdAt 등은 본문에서 기본값으로)
- 모든 프로퍼티는 `var` (Hibernate가 변경 감지로 dirty checking)
- `equals`/`hashCode` 필요하면 id 기반으로 직접 작성하거나 `Persistable` 인터페이스 활용

### 6.3.2 함정 ② — 모든 프로퍼티는 `var`

JPA는 dirty checking을 위해 setter를 호출합니다. `val`이면 setter가 없어서 변경 감지가 동작하지 않거나 일부 ORM 동작이 깨집니다. **모든 비즈니스 필드를 `var`** 로 두세요.

> 이게 불편하다면 **Spring Data JDBC**(JPA가 아닌 별도 모듈) 또는 **jOOQ**·**Exposed** 같은 다른 ORM을 검토해볼 수 있습니다. 본 가이드 범위 밖입니다.

### 6.3.3 함정 ③ — `kotlin("plugin.jpa")` 미설정 시 NoSuchMethodException

```
Caused by: org.hibernate.InstantiationException: No default constructor for entity: User
```

`kotlin("plugin.jpa")`가 자동으로 no-arg 생성자를 합성해주지 않으면 이 에러가 나옵니다. 6.2의 (1)을 잊지 마세요.

### 6.3.4 함정 ④ — Lazy 프록시와 `final`

to-one 지연 로딩(`@ManyToOne`/`@OneToOne`의 `fetch = FetchType.LAZY`)은 Hibernate가 엔티티의 **서브클래스 프록시**(Hibernate 5.3부터 CGLIB이 아닌 **ByteBuddy**로 생성)를 만들어 끼워둡니다. 이때 엔티티 클래스가 `final`이면 서브클래스를 못 만들어 프록시가 실패합니다. 반면 `@OneToMany`/`@ManyToMany` 같은 컬렉션은 서브클래스 프록시가 아니라 `PersistentBag`/`PersistentSet` 등 **지연 컬렉션 래퍼**로 처리되므로 `open`과 무관합니다.

Kotlin 클래스는 기본 `final`이고, `kotlin("plugin.jpa")`(no-arg 생성자만 추가)도 `kotlin("plugin.spring")`(Spring 스테레오타입만 open)도 `@Entity`를 열어주지 않습니다. 따라서 6.2의 build 스크립트처럼 `allOpen { annotation("jakarta.persistence.Entity") ... }`를 직접 등록해야 엔티티가 `open`이 되어 to-one lazy 프록시가 정상 동작합니다.

### 6.3.5 함정 ⑤ — `nullable` 처리

Kotlin의 `String?`은 DB의 `NULL` 가능 컬럼과 매핑됩니다. `String`(non-null)은 자동으로 `NOT NULL`이 되지 않으므로, `@Column(nullable = false)`을 명시하세요. (DB 스키마 → 컴파일 타입 변환은 Kotlin null-safety의 핵심이므로 두 번 적는 비용이 작습니다.)

---

## 6.4 H2로 시작하기 — 별도 설치 없이 첫 DB 연결

학습 단계에서는 H2 인메모리 모드가 가장 편합니다. 의존성에 `runtimeOnly("com.h2database:h2")`만 있고 별도 설정이 없으면, Spring Boot가 자동으로 메모리 H2를 띄우고 연결합니다.

`src/main/resources/application.yml`:

```yaml
spring:
  application:
    name: hello-spring

  datasource:
    url: jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1
    driver-class-name: org.h2.Driver
    username: sa
    password:

  h2:
    console:
      enabled: true              # http://localhost:8080/h2-console
      path: /h2-console

  jpa:
    hibernate:
      ddl-auto: update           # 학습용: 엔티티에 맞춰 스키마 자동 생성/추가
    show-sql: true               # 콘솔에 SQL 출력
    open-in-view: false          # Lazy 누수 방지(권장 기본)
    properties:
      hibernate:
        format_sql: true         # SQL을 보기 좋게 들여쓰기
    database-platform: org.hibernate.dialect.H2Dialect    # Hibernate 7부터는 자동 감지되어 생략 가능

server:
  port: 8080
```

### 6.4.1 H2 Console 접속

서버를 띄운 뒤 브라우저로 `http://localhost:8080/h2-console`. JDBC URL을 `jdbc:h2:mem:testdb`로 입력하고 `Connect`. 자동 생성된 테이블을 SQL 콘솔에서 직접 들여다볼 수 있어 학습에 매우 유용합니다.

### 6.4.2 ddl-auto 옵션 한 번에 정리

| 값 | 동작 | 언제 |
|----|------|------|
| `none` | 스키마 변경 없음 | **운영 기본**. Flyway가 책임짐 |
| `validate` | 엔티티와 스키마 일치 검증, 어긋나면 시작 실패 | 운영 + Flyway 조합에서 안전 차원 |
| `update` | 누락 컬럼/테이블만 추가 | 학습/개발 — 운영에선 절대 사용 금지 |
| `create` | 시작 시 모든 테이블 drop 후 재생성 | 통합 테스트 용도 |
| `create-drop` | `create` + 종료 시 drop | 단일 테스트용 |

**운영에서는 반드시 `none` 또는 `validate`** 입니다. `update`는 컬럼을 절대 삭제하지 않고, 타입 변경도 처리하지 않아 위험합니다(또는 오히려 데이터 손실).

---

## 6.5 Entity 정의 완전판

### 6.5.1 가장 단순한 엔티티

```kotlin
package com.example.hellospring.user

import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(name = "users")
class User(
    @Column(nullable = false, unique = true, length = 320)
    var email: String,

    @Column(nullable = false, length = 100)
    var name: String,
) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()

    @Column(nullable = false)
    var updatedAt: Instant = Instant.now()
}
```

### 6.5.2 ID 생성 전략

| 전략 | 동작 | DB 지원 |
|------|------|---------|
| `IDENTITY` | DB의 auto-increment 사용. INSERT 시 결정 | MySQL, PostgreSQL(serial), H2 |
| `SEQUENCE` | DB 시퀀스에서 미리 받아옴 | PostgreSQL, Oracle, H2 (MySQL X) |
| `TABLE` | 별도 키 관리 테이블 사용 | 모든 DB. 성능 나쁨 |
| `AUTO` | Hibernate가 알아서 결정 | 권장 안 함 (예측 어려움) |
| (없음 + `@Id`만) | 직접 ID 부여 (UUID 등) | 모든 DB |

학습 단계에서 가장 안전한 기본값은 `IDENTITY`입니다. UUID를 쓰려면:

```kotlin
@Id
var id: UUID = UUID.randomUUID()
```

### 6.5.3 자주 쓰는 컬럼 어노테이션

| 어노테이션 | 의미 | 예 |
|------------|------|-----|
| `@Column(nullable = false)` | NOT NULL | 거의 모든 필드 |
| `@Column(unique = true)` | UNIQUE 제약 | 이메일, slug 등 |
| `@Column(length = 320)` | VARCHAR 길이 | 문자열 컬럼 |
| `@Column(updatable = false)` | INSERT 후 변경 불가 | createdAt |
| `@Column(insertable = false)` | INSERT 시 무시 | DB가 채우는 값 |
| `@Column(name = "email_addr")` | DB 컬럼명 매핑 | snake_case 강제 시 |
| `@Enumerated(EnumType.STRING)` | enum을 문자열로 저장 | 추천 (ORDINAL은 위험) |
| `@Lob` | TEXT/BLOB 큰 데이터 | 긴 문자열·바이너리 |
| `@Transient` | DB에 저장 안 함 | 계산된 필드 |

### 6.5.4 enum 매핑

```kotlin
enum class UserStatus { ACTIVE, INACTIVE, BANNED }

@Entity
@Table(name = "users")
class User(
    @Column(nullable = false, unique = true)
    var email: String,
) {
    @Id @GeneratedValue
    var id: Long? = null

    @Enumerated(EnumType.STRING)               // 반드시 STRING 사용 (ORDINAL은 enum 순서 바뀌면 데이터 깨짐)
    @Column(nullable = false, length = 20)
    var status: UserStatus = UserStatus.ACTIVE
}
```

### 6.5.5 `@Embedded` — 값 객체

여러 필드를 묶어 한 값처럼 다룰 때.

```kotlin
@Embeddable
class Address(
    @Column(name = "address_zipcode") var zipcode: String,
    @Column(name = "address_street") var street: String,
    @Column(name = "address_city") var city: String,
)

@Entity
class User(
    var email: String,
    @Embedded var address: Address,
)
```

DB에는 한 테이블의 컬럼들로 평탄화되어 저장됩니다.

### 6.5.6 createdAt/updatedAt 자동 관리

매번 손으로 `Instant.now()`를 쓰는 대신 **Spring Data JPA Auditing**으로 자동화할 수 있습니다.

```kotlin
@SpringBootApplication
@EnableJpaAuditing
class HelloSpringApplication

@Entity
@EntityListeners(AuditingEntityListener::class)
class User(
    var email: String,
    var name: String,
) {
    @Id @GeneratedValue
    var id: Long? = null

    @CreatedDate
    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.EPOCH

    @LastModifiedDate
    @Column(nullable = false)
    var updatedAt: Instant = Instant.EPOCH
}
```

`@EnableJpaAuditing`만 메인 클래스에 추가하면 모든 엔티티에서 `@CreatedDate`/`@LastModifiedDate`가 자동 채워집니다.

---

## 6.6 관계 매핑

### 6.6.1 1:N (`@OneToMany` / `@ManyToOne`)

```kotlin
@Entity
@Table(name = "users")
class User(
    var email: String,
) {
    @Id @GeneratedValue
    var id: Long? = null

    @OneToMany(mappedBy = "author", cascade = [CascadeType.ALL], orphanRemoval = true)
    var posts: MutableList<Post> = mutableListOf()
}

@Entity
@Table(name = "posts")
class Post(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    var author: User,

    var title: String,
    var content: String,
) {
    @Id @GeneratedValue
    var id: Long? = null
}
```

핵심 옵션:
- **`mappedBy = "author"`**: 1:N의 1쪽 (`User.posts`)에 둠. 외래 키는 `Post`의 `author` 필드가 관리한다는 선언 — **관계의 주인을 N쪽으로** 명시.
  - **"주인(owner)"이란?**: DB의 외래 키 컬럼(`posts.user_id`)은 `Post` 테이블에만 존재합니다. JPA에서 그 외래 키를 INSERT/UPDATE 시 책임지고 채우는 쪽이 **관계의 주인**이고, 본 가이드는 항상 N쪽(여기서는 `Post.author`)을 주인으로 둡니다. `User.posts`는 "DB를 들여다보는 읽기 전용 뷰"에 가깝습니다.
  - `mappedBy`가 없는 쪽이 주인. 있는 쪽은 "나는 주인 아니고, 주인은 저쪽이야"라고 선언.
- **`fetch = FetchType.LAZY`**: 기본값이 `@ManyToOne`은 EAGER, `@OneToMany`는 LAZY. **`@ManyToOne`도 명시적으로 LAZY로 설정**하는 것이 권장 패턴 (의도치 않은 N+1 방지).
- **`cascade = [CascadeType.ALL]`**: 부모 영속화/삭제 시 자식도 함께. 주의해서 사용.
- **`orphanRemoval = true`**: 자식 컬렉션에서 제거되면 DB에서도 삭제.

### 6.6.2 N:M (`@ManyToMany` 또는 명시적 중간 엔티티)

`@ManyToMany`는 단순할 때만 쓰세요. 추가 컬럼(가입 시각, 역할 등)이 생기는 순간 명시적 중간 엔티티가 더 좋습니다.

```kotlin
@Entity
class Post(
    var title: String,
) {
    @Id @GeneratedValue
    var id: Long? = null

    @OneToMany(mappedBy = "post", cascade = [CascadeType.ALL], orphanRemoval = true)
    var tags: MutableList<PostTag> = mutableListOf()
}

@Entity
class Tag(
    var name: String,
) {
    @Id @GeneratedValue
    var id: Long? = null
}

@Entity
@Table(name = "post_tags",
    uniqueConstraints = [UniqueConstraint(columnNames = ["post_id", "tag_id"])])
class PostTag(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id")
    var post: Post,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tag_id")
    var tag: Tag,
) {
    @Id @GeneratedValue
    var id: Long? = null

    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
}
```

### 6.6.3 1:1

```kotlin
@Entity
class User(
    var email: String,
) {
    @Id @GeneratedValue
    var id: Long? = null

    @OneToOne(mappedBy = "user", cascade = [CascadeType.ALL])
    var profile: Profile? = null
}

@Entity
class Profile(
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    var user: User,

    var bio: String,
) {
    @Id @GeneratedValue
    var id: Long? = null
}
```

> **주의**: `@OneToOne(mappedBy)`의 LAZY는 사실상 동작하지 않는 함정이 있습니다(Hibernate가 null 여부를 알기 위해 즉시 SELECT). 한 쪽만 외래 키를 갖는 단방향 1:1을 권장.

---

## 6.7 마이그레이션 — Flyway

### 6.7.1 왜 Flyway인가

`spring.jpa.hibernate.ddl-auto=update`는 학습용으로 편리하지만 **운영에선 절대 안전하지 않습니다**. 컬럼 이름 변경, 인덱스 추가, 데이터 변경 등을 처리할 수 없고 팀원·배포 환경 간 스키마 일관성을 보장하지 못합니다.

**Flyway**는 **버전이 매겨진 SQL 파일**을 순서대로 적용하고, 적용 이력을 `flyway_schema_history` 테이블에 기록합니다.

### 6.7.2 디렉토리 구조

```
src/main/resources/db/migration/
├── V1__init_schema.sql
├── V2__add_user_status.sql
├── V3__create_posts.sql
└── V4__seed_default_tags.sql
```

파일명 규칙:
- `V<버전>__<설명>.sql` — 정방향 마이그레이션 (밑줄 두 개)
- `R__<설명>.sql` — 반복 가능한 마이그레이션 (예: 뷰 재정의)
- `U<버전>__<설명>.sql` — 되돌리기 (Flyway Pro 기능 — OSS는 미지원)

### 6.7.3 첫 마이그레이션 작성

`V1__init_schema.sql`:

```sql
CREATE TABLE users (
    id          BIGSERIAL    PRIMARY KEY,
    email       VARCHAR(320) NOT NULL UNIQUE,
    name        VARCHAR(100) NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_status ON users(status);
```

> H2 / MySQL / PostgreSQL의 SQL 문법이 미묘하게 다릅니다. Flyway는 dialect별 SQL을 지원하지만, 본 가이드는 학습용으로 **PostgreSQL 문법**을 기준으로 작성하고 H2는 MySQL/PostgreSQL 호환 모드(`MODE=PostgreSQL`)로 운용합니다.
>
> **`TIMESTAMPTZ`를 쓰는 이유**: 엔티티의 `createdAt`/`updatedAt`을 `java.time.Instant`로 매핑하면 Hibernate ORM 6.2+/7.x는 이를 `SqlTypes.TIMESTAMP_UTC`로 처리하고, `PostgreSQLDialect`가 이를 `timestamp with time zone`(=`timestamptz`)으로 렌더링합니다. 마이그레이션에서 시간대 없는 `TIMESTAMP`를 쓰면 `ddl-auto: validate`가 "found [timestamp], but expecting [timestamptz]"로 시작에 실패합니다.

### 6.7.4 application.yml에서 Flyway 활성화

```yaml
spring:
  flyway:
    enabled: true
    baseline-on-migrate: true   # 기존 DB가 있고 처음 Flyway 도입 시
    locations: classpath:db/migration
  jpa:
    hibernate:
      ddl-auto: validate        # Flyway가 만든 스키마와 엔티티가 일치하는지만 검증
```

이 설정이면 부팅 시:
1. Flyway가 `db/migration` 디렉토리의 파일을 정렬해서 미적용 항목만 실행
2. JPA가 `validate`로 엔티티 ↔ 테이블 일치 확인
3. 일치하지 않으면 시작 실패 (안전망)

### 6.7.5 마이그레이션 추가하기

운영 중인 앱의 스키마를 바꾸려면 **항상 새 파일을 추가**합니다 — 기존 V1 파일을 수정하지 않습니다(이미 적용된 마이그레이션을 수정하면 Flyway가 시작을 거부).

`V2__add_user_avatar.sql`:

```sql
ALTER TABLE users ADD COLUMN avatar_url VARCHAR(500);
CREATE INDEX idx_users_email ON users(email);
```

엔티티에도 동일한 필드 추가:

```kotlin
@Column(length = 500)
var avatarUrl: String? = null
```

배포 후 Flyway가 새 V2를 자동 적용합니다.

---

## 6.8 Repository

### 6.8.1 가장 단순한 형태

```kotlin
interface UserRepository : JpaRepository<User, Long>
```

이 한 줄로 다음 메서드들이 자동 제공됩니다.

```kotlin
fun save(entity: User): User
fun saveAll(entities: Iterable<User>): List<User>
fun findById(id: Long): Optional<User>
fun findAll(): List<User>
fun findAll(pageable: Pageable): Page<User>
fun findAll(sort: Sort): List<User>
fun findAllById(ids: Iterable<Long>): List<User>
fun delete(entity: User)
fun deleteById(id: Long)
fun deleteAll()
fun count(): Long
fun existsById(id: Long): Boolean
fun flush()
fun deleteAllInBatch()
// ...
```

### 6.8.2 메서드 이름으로 쿼리 생성

```kotlin
interface UserRepository : JpaRepository<User, Long> {
    fun findByEmail(email: String): User?
    fun findByEmailIgnoreCase(email: String): User?
    fun existsByEmail(email: String): Boolean
    fun findByStatus(status: UserStatus): List<User>
    fun findByStatusAndCreatedAtAfter(status: UserStatus, after: Instant): List<User>
    fun findByNameContaining(keyword: String, pageable: Pageable): Page<User>
    fun findFirstByOrderByCreatedAtDesc(): User?
    fun countByStatus(status: UserStatus): Long
    fun deleteByEmail(email: String): Long
}
```

Spring Data가 메서드 이름을 파싱해서 SQL을 자동 생성합니다. 키워드 일부:

| 키워드 | 의미 |
|--------|------|
| `findBy<Field>` | WHERE field = ? |
| `findBy<Field>And<Field2>` | WHERE field = ? AND field2 = ? |
| `findBy<Field>Or<Field2>` | OR |
| `<Field>Containing` | LIKE %?% |
| `<Field>StartingWith` | LIKE ?% |
| `<Field>IgnoreCase` | UPPER 비교 |
| `<Field>GreaterThan` | > |
| `<Field>GreaterThanEqual` | >= |
| `<Field>Between` | BETWEEN ? AND ? |
| `<Field>In` | IN (?, ?, ...) |
| `<Field>IsNull` | IS NULL |
| `<Field>IsNotNull` | IS NOT NULL |
| `OrderBy<Field>Asc` | ORDER BY field ASC |
| `findFirst` / `findTop` | LIMIT 1 |

### 6.8.3 `@Query` — JPQL과 Native SQL

메서드 이름이 너무 길어지거나 join이 필요하면 `@Query`:

```kotlin
interface UserRepository : JpaRepository<User, Long> {

    @Query("SELECT u FROM User u WHERE u.status = :status AND u.createdAt > :after")
    fun activeAfter(@Param("status") status: UserStatus, @Param("after") after: Instant): List<User>

    @Query("SELECT u FROM User u JOIN u.posts p WHERE p.title LIKE %:keyword%")
    fun usersWithPostMatching(@Param("keyword") keyword: String): List<User>

    @Query(
        value = "SELECT * FROM users WHERE created_at > NOW() - INTERVAL '7 days'",
        nativeQuery = true
    )
    fun recentlyCreated(): List<User>
}
```

JPQL은 엔티티·필드 이름으로 작성 (테이블·컬럼 아님). Native는 진짜 SQL.

### 6.8.4 페이지네이션과 정렬

```kotlin
@GetMapping("/users")
fun list(pageable: Pageable): Page<UserResponse> =
    userRepository.findAll(pageable).map(UserResponse::from)
```

```bash
curl "http://localhost:8080/users?page=1&size=20&sort=createdAt,desc"
```

응답:

기본 응답(평탄한 `PageImpl` 형식):

```json
{
    "content": [{...}, {...}],
    "pageable": { "pageNumber": 1, "pageSize": 20, ... },
    "totalElements": 142,
    "totalPages": 8,
    "number": 1,
    "size": 20
}
```

> **주의**: Spring Data Commons 4.0.x에서도 페이지 직렬화 기본값은 여전히 `DIRECT`입니다(`spring.data.web.pageable.serialization-mode` 기본값 `direct`). 즉 `Page`를 그대로 반환하면 위처럼 3.x와 동일한 **평탄한 `PageImpl` JSON**이 나가고, 부팅 시 안정성 경고(WARN) 로그가 함께 찍힙니다. 안정적인 형식을 원하면 아래처럼 명시적으로 활성화하세요.

```yaml
spring:
  data:
    web:
      pageable:
        serialization-mode: via-dto   # 또는 @EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
```

이렇게 하면 `totalElements`/`totalPages` 등이 `page` 객체로 묶인 안정 형식(`PagedModel`)이 나갑니다.

```json
{
    "content": [{...}, {...}],
    "page": {
        "size": 20,
        "number": 1,
        "totalElements": 142,
        "totalPages": 8
    }
}
```

> 클라이언트와 형식 약속이 필요하면 응답 DTO로 한 번 더 감싸는 것도 방법입니다.

---

## 6.9 N+1 문제와 해결

### 6.9.1 문제

```kotlin
val users = userRepository.findAll()       // SELECT * FROM users  → 100명
users.forEach { user ->
    println(user.posts.size)                // 100번 SELECT * FROM posts WHERE author_id = ?
}
// 총 1 + 100 = 101 쿼리 발사 (N+1)
```

### 6.9.2 해결 — `@EntityGraph`

```kotlin
interface UserRepository : JpaRepository<User, Long> {
    @EntityGraph(attributePaths = ["posts"])
    override fun findAll(): List<User>
}
```

`findAll()`을 부를 때 `users` JOIN `posts`로 한 방에 가져옵니다.

### 6.9.3 해결 — JPQL fetch join

```kotlin
@Query("SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.posts")
fun findAllWithPosts(): List<User>
```

### 6.9.4 어떤 방법을 언제

- **메서드 단위로 그래프가 결정될 때**: `@EntityGraph`
- **복잡 조건의 join에서**: `@Query` + `JOIN FETCH`
- **쿼리 동적 생성**: Querydsl(별도 모듈, 본 가이드 범위 밖)

> **`fetch = FetchType.EAGER`로 해결하지 마세요.** 모든 쿼리에 항상 join이 끼어들어 다른 곳에 부담을 줍니다. 필요한 메서드에만 한정해 fetch 설정을 켜는 것이 원칙입니다.

---

## 6.10 트랜잭션 — `@Transactional`

### 6.10.1 기본

```kotlin
@Service
@Transactional(readOnly = true)              // 클래스 단위 default = read-only
class UserService(private val repository: UserRepository) {

    fun get(id: Long): User =
        repository.findById(id).orElseThrow { UserNotFoundException(id) }

    @Transactional                           // 쓰기 메서드만 명시적으로 read-only 해제
    fun create(req: CreateUserRequest): User {
        if (repository.existsByEmail(req.email)) throw DuplicateEmailException(req.email)
        return repository.save(User(email = req.email, name = req.name))
    }

    @Transactional
    fun delete(id: Long) {
        repository.deleteById(id)
    }
}
```

핵심 포인트:
- 클래스에 `@Transactional(readOnly = true)`을 두면 모든 public 메서드가 read-only 트랜잭션
- 쓰기 메서드만 메서드 단위로 `@Transactional`을 다시 붙여 read-only를 해제 (Hibernate가 dirty checking을 더 가볍게 처리)
- `RuntimeException`(및 `Error`) 발생 시에만 자동 롤백. 체크 예외는 기본적으로 롤백하지 않음 — `@Transactional(rollbackFor = [Exception::class])`로 강제 가능. **주의**: Kotlin은 checked exception을 컴파일 타임에 강제하지 않을 뿐, 예외 클래스의 Java 계층은 그대로입니다. `IOException`·`SQLException` 등은 여전히 `RuntimeException`이 아니므로 기본 설정에서는 **롤백되지 않고 트랜잭션이 커밋**됩니다. 이런 예외를 던질 수 있는 메서드라면 반드시 `rollbackFor`를 명시하세요.

### 6.10.2 전파(Propagation)

```kotlin
@Transactional(propagation = Propagation.REQUIRES_NEW)
```

| 옵션 | 의미 |
|------|------|
| `REQUIRED` (기본) | 기존 트랜잭션이 있으면 참여, 없으면 시작 |
| `REQUIRES_NEW` | 항상 새 트랜잭션 시작(기존은 일시 중단) |
| `SUPPORTS` | 있으면 참여, 없으면 비-트랜잭션 |
| `NESTED` | 중첩 savepoint |
| `MANDATORY` | 반드시 기존 트랜잭션 있어야 함 |
| `NEVER` | 트랜잭션 있으면 예외 |
| `NOT_SUPPORTED` | 기존 트랜잭션 일시 중단 |

학습 단계에서는 기본(`REQUIRED`)만 알아도 충분합니다.

### 6.10.3 함정 — `private`/`final` 메서드

`@Transactional`은 Spring AOP 프록시로 동작하므로 다음에는 적용되지 않습니다.

- `private` 메서드 (프록시가 가로챌 수 없음)
- `final` 메서드 (CGLIB 서브클래스가 만들어지지 않음 — 그래서 `kotlin("plugin.spring")`이 필요)
- **같은 클래스 내부 메서드 호출** (프록시를 거치지 않음)

```kotlin
@Service
class UserService {
    fun process(id: Long) {
        save(id)          // @Transactional 적용 안 됨!
    }

    @Transactional
    fun save(id: Long) {
        // ...
    }
}
```

해결: 두 메서드를 다른 빈으로 분리하거나, `applicationContext.getBean(UserService::class)`로 자기 자신을 주입받기. 가장 깔끔한 패턴은 **트랜잭션 경계를 facade(컨트롤러 ↔ 서비스)에 둔다는 합의**.

---

## 6.11 다른 DB로 전환

### 6.11.1 PostgreSQL로 전환

`build.gradle.kts`는 이미 `runtimeOnly("org.postgresql:postgresql")`이 있다고 가정.

`application.yml` (또는 프로필별 분리):

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/myapp
    username: myuser
    password: ${DB_PASSWORD}     # 환경 변수에서
    driver-class-name: org.postgresql.Driver
    hikari:
      maximum-pool-size: 10
      minimum-idle: 5
  jpa:
    hibernate:
      ddl-auto: validate
    database-platform: org.hibernate.dialect.PostgreSQLDialect
```

### 6.11.2 MySQL로 전환

`build.gradle.kts`에 추가:

```kotlin
runtimeOnly("com.mysql:mysql-connector-j")
implementation("org.flywaydb:flyway-mysql")
```

`application.yml`:

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/myapp?useSSL=false&serverTimezone=UTC
    username: myuser
    password: ${DB_PASSWORD}
  jpa:
    database-platform: org.hibernate.dialect.MySQLDialect
```

### 6.11.3 Docker로 PostgreSQL 띄우기

```bash
docker run -d --name myapp-pg \
  -e POSTGRES_USER=myuser \
  -e POSTGRES_PASSWORD=mypass \
  -e POSTGRES_DB=myapp \
  -p 5432:5432 \
  postgres:17

# 컨테이너 상태 확인
docker ps | grep myapp-pg

# psql로 접속 (확인용)
docker exec -it myapp-pg psql -U myuser -d myapp
```

10·11장 종합 예제에서 Docker Compose로 더 깔끔한 형태를 보여줍니다.

### 6.11.4 프로필별 설정 분리

`application-dev.yml` (H2 + show-sql)과 `application-prod.yml` (PostgreSQL + validate)을 분리해 환경 변수 `SPRING_PROFILES_ACTIVE=dev|prod`로 전환합니다. 04장 4.7.1 참고.

---

## 6.12 이 챕터 요약

- Spring Data JPA = JPA 표준 + Hibernate 구현 + 자동 리포지토리. Spring Boot 4.0과 동봉되는 버전은 Spring Data JPA 4.0.x / Hibernate 7.2.x.
- Kotlin 엔티티는 **`data class` 금지**, 모든 프로퍼티 `var`, `kotlin("plugin.jpa")` 필수.
- 관계 매핑은 LAZY 기본을 명시적으로 정해두고, N+1은 `@EntityGraph` 또는 `@Query JOIN FETCH`로 해결.
- 마이그레이션은 **Flyway**가 표준. Spring Boot 4.x는 `spring-boot-starter-flyway`가 필수이고 PostgreSQL은 `flyway-database-postgresql`을 추가로 의존.
- 학습은 H2 인메모리로 시작하고, 운영은 PostgreSQL/MySQL로 전환. 코드는 거의 동일하고 `application.yml`만 바뀐다.
- 트랜잭션은 클래스 레벨 `readOnly = true` + 쓰기 메서드 단위 해제 패턴이 가장 깔끔.

---

← [05. 라우팅과 JSON](05-routing-content.md) | 다음 문서로 이동: **[07. CRUD 예제 — Todo API →](07-crud-example.md)**
