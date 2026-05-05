# 11. 종합 예제 2 — Blog API (처음부터 따라하기)

> **이 챕터의 목표**
> - 더 큰 도메인 모델(User-Post-Comment-Tag, 1:N과 N:M 관계)을 JPA로 다룬다.
> - **페이지네이션·검색·정렬**을 표준 패턴으로 구현한다.
> - **MySQL** 환경에서 운영을 가정하고, 컨테이너로 띄워 검증한다.
> - 10장과 마찬가지로 **이 챕터만** 따라하면 완성됩니다.

---

## 11.1 프로젝트 개요

### 11.1.1 도메인

```
User (1)─────< (N) Post (1)─────< (N) Comment
                  │                     │
                  │                     └─ user (작성자)
                  │
                  └────< (N:M, PostTag pivot) >────(N) Tag
```

| 엔티티 | 의미 | 관계 |
|--------|------|------|
| User | 가입자 | Post(N), Comment(N)의 소유자 |
| Post | 글 | User에 속함, Comment(N)을 가짐, Tag(N:M) |
| Comment | 댓글 | Post에 속함, User에 속함 |
| Tag | 태그 | Post와 N:M |
| PostTag | 중간 엔티티 | Post-Tag 연결 + 추가 컬럼(생성 시각 등) |

### 11.1.2 엔드포인트

| 기능 | 메서드 + 경로 | 인증 |
|------|----------------|------|
| 회원가입 | POST `/api/v1/auth/signup` | 공개 |
| 로그인 | POST `/api/v1/auth/login` | 공개 |
| 글 목록 (검색·페이지·태그 필터) | GET `/api/v1/posts?q=&tag=&page=&size=&sort=` | 공개(읽기) |
| 글 단건 (댓글·태그 포함) | GET `/api/v1/posts/{id}` | 공개 |
| 글 작성 | POST `/api/v1/posts` | 필요 |
| 글 수정 | PATCH `/api/v1/posts/{id}` | 작성자만 |
| 글 삭제 | DELETE `/api/v1/posts/{id}` | 작성자만 |
| 댓글 작성 | POST `/api/v1/posts/{postId}/comments` | 필요 |
| 댓글 삭제 | DELETE `/api/v1/comments/{id}` | 작성자만 |
| 태그 목록 | GET `/api/v1/tags` | 공개 |

### 11.1.3 기술 스택 (2026-05 기준)

10장과 동일하나, DB는 **MySQL 8.4 LTS**.

### 11.1.4 디렉토리 구조 (요약)

```
blog-api/
├── build.gradle.kts
├── compose.yaml
├── .env(.example)
├── Dockerfile
└── src/main/kotlin/com/example/blogapi/
    ├── BlogApiApplication.kt
    ├── auth/                              ← 10장과 동일 (User, Auth)
    ├── post/
    │   ├── Post.kt, PostRepository.kt
    │   ├── PostService.kt, PostController.kt, PostDtos.kt
    ├── comment/
    │   ├── Comment.kt, CommentRepository.kt
    │   ├── CommentService.kt, CommentController.kt, CommentDtos.kt
    ├── tag/
    │   ├── Tag.kt, PostTag.kt, TagRepository.kt, PostTagRepository.kt
    │   ├── TagService.kt, TagController.kt, TagDtos.kt
    ├── security/                          ← 10장과 동일
    └── common/
```

---

## 11.2 사전 준비 — MySQL Docker로 띄우기

```bash
mkdir -p ~/work/blog-api && cd ~/work/blog-api

docker run -d --name blogapi-mysql \
    -e MYSQL_ROOT_PASSWORD=rootpass \
    -e MYSQL_DATABASE=blogapi \
    -e MYSQL_USER=blogapi \
    -e MYSQL_PASSWORD=blogapi \
    -p 3306:3306 \
    mysql:8.4

# 준비 대기
docker exec blogapi-mysql mysqladmin -u root -prootpass ping --silent
# 예상 출력: mysqld is alive
```

이 임시 컨테이너는 11.13의 `compose.yaml`로 대체합니다.

---

## 11.3 프로젝트 생성

```bash
curl https://start.spring.io/starter.tgz \
    -d type=gradle-project-kotlin \
    -d language=kotlin \
    -d bootVersion=4.0.6 \
    -d javaVersion=21 \
    -d groupId=com.example \
    -d artifactId=blog-api \
    -d name=blog-api \
    -d packageName=com.example.blogapi \
    -d packaging=jar \
    -d dependencies=web,data-jpa,validation,security,flyway,actuator,mysql \
    | tar -xzf -
```

---

## 11.4 build.gradle.kts (요점)

10장의 `build.gradle.kts`와 거의 동일하되, MySQL용으로 의존성 변경:

```kotlin
dependencies {
    // ... (10장과 동일)
    implementation("org.flywaydb:flyway-mysql")
    runtimeOnly("com.mysql:mysql-connector-j")
    // 10장의 postgresql 의존성은 제거
}
```

---

## 11.5 환경 설정

### 11.5.1 `.env.example`

```
SPRING_PROFILES_ACTIVE=dev
DB_USERNAME=blogapi
DB_PASSWORD=blogapi
DB_NAME=blogapi
DB_HOST=localhost
DB_PORT=3306
JWT_SECRET=please-change-this-256-bit-secret-please-change
```

### 11.5.2 `application.yml` (공통)

```yaml
spring:
  application:
    name: blog-api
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

auth:
  jwt:
    secret: ${JWT_SECRET}
    expiration-minutes: 60
```

### 11.5.3 `application-dev.yml`

```yaml
spring:
  config:
    activate:
      on-profile: dev
  datasource:
    url: jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3306}/${DB_NAME:blogapi}?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
    username: ${DB_USERNAME:blogapi}
    password: ${DB_PASSWORD:blogapi}
  jpa:
    show-sql: true
    database-platform: org.hibernate.dialect.MySQLDialect
```

> `allowPublicKeyRetrieval=true`는 MySQL 8의 caching_sha2_password 인증 호환을 위한 흔한 옵션입니다(개발용 — 운영에선 SSL을 켜는 것이 안전).

---

## 11.6 엔티티

### 11.6.1 User (10장과 동일)

`auth/User.kt`는 10장의 `user/User.kt`와 동일합니다. 중복 회피를 위해 여기서는 코드를 생략하고, 10.7.1을 참고하세요. 단 패키지 경로만 `com.example.blogapi.auth`로 변경.

### 11.6.2 Post

`post/Post.kt`:

```kotlin
package com.example.blogapi.post

import com.example.blogapi.auth.User
import com.example.blogapi.tag.PostTag
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(
    name = "posts",
    indexes = [
        Index(name = "idx_posts_user_id", columnList = "user_id"),
        Index(name = "idx_posts_created_at", columnList = "created_at"),
    ],
)
@EntityListeners(AuditingEntityListener::class)
class Post(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var author: User,

    @Column(nullable = false, length = 200)
    var title: String,

    @Column(nullable = false, columnDefinition = "TEXT")
    var content: String,
) {
    @Id
    @Column(columnDefinition = "BINARY(16)")        // MySQL은 UUID 기본 지원이 약해 BINARY(16) 사용
    var id: UUID = UUID.randomUUID()

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.EPOCH

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.EPOCH

    @OneToMany(mappedBy = "post", cascade = [CascadeType.ALL], orphanRemoval = true)
    var postTags: MutableList<PostTag> = mutableListOf()
}
```

### 11.6.3 Comment

`comment/Comment.kt`:

```kotlin
package com.example.blogapi.comment

import com.example.blogapi.auth.User
import com.example.blogapi.post.Post
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant
import java.util.UUID

@Entity
@Table(
    name = "comments",
    indexes = [
        Index(name = "idx_comments_post_id", columnList = "post_id"),
        Index(name = "idx_comments_user_id", columnList = "user_id"),
    ],
)
@EntityListeners(AuditingEntityListener::class)
class Comment(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    var post: Post,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    var author: User,

    @Column(nullable = false, columnDefinition = "TEXT")
    var content: String,
) {
    @Id
    @Column(columnDefinition = "BINARY(16)")
    var id: UUID = UUID.randomUUID()

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.EPOCH

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.EPOCH
}
```

### 11.6.4 Tag

`tag/Tag.kt`:

```kotlin
package com.example.blogapi.tag

import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant

@Entity
@Table(
    name = "tags",
    indexes = [Index(name = "idx_tags_name", columnList = "name", unique = true)],
)
@EntityListeners(AuditingEntityListener::class)
class Tag(
    @Column(nullable = false, length = 50)
    var name: String,
) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.EPOCH
}
```

### 11.6.5 PostTag (Pivot)

`tag/PostTag.kt`:

```kotlin
package com.example.blogapi.tag

import com.example.blogapi.post.Post
import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.time.Instant

@Entity
@Table(
    name = "post_tags",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_post_tags_post_tag", columnNames = ["post_id", "tag_id"]),
    ],
    indexes = [
        Index(name = "idx_post_tags_post_id", columnList = "post_id"),
        Index(name = "idx_post_tags_tag_id", columnList = "tag_id"),
    ],
)
@EntityListeners(AuditingEntityListener::class)
class PostTag(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    var post: Post,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tag_id", nullable = false)
    var tag: Tag,
) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = Instant.EPOCH
}
```

> **N:M에서 명시적 중간 엔티티를 쓴 이유**: `@ManyToMany`로도 표현 가능하지만, `createdAt` 같은 추가 컬럼이 생기는 순간 유연성이 사라집니다. 명시적 엔티티가 더 권장되는 패턴입니다.

---

## 11.7 마이그레이션

### 11.7.1 `V1__create_users.sql`

```sql
CREATE TABLE users (
    id            BINARY(16)   PRIMARY KEY,
    email         VARCHAR(320) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    name          VARCHAR(100) NOT NULL,
    created_at    TIMESTAMP    NOT NULL,
    updated_at    TIMESTAMP    NOT NULL
);
```

### 11.7.2 `V2__create_posts.sql`

```sql
CREATE TABLE posts (
    id         BINARY(16)   PRIMARY KEY,
    user_id    BINARY(16)   NOT NULL,
    title      VARCHAR(200) NOT NULL,
    content    TEXT         NOT NULL,
    created_at TIMESTAMP    NOT NULL,
    updated_at TIMESTAMP    NOT NULL,
    CONSTRAINT fk_posts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_posts_user_id    ON posts(user_id);
CREATE INDEX idx_posts_created_at ON posts(created_at);
```

### 11.7.3 `V3__create_comments.sql`

```sql
CREATE TABLE comments (
    id         BINARY(16)   PRIMARY KEY,
    post_id    BINARY(16)   NOT NULL,
    user_id    BINARY(16)   NOT NULL,
    content    TEXT         NOT NULL,
    created_at TIMESTAMP    NOT NULL,
    updated_at TIMESTAMP    NOT NULL,
    CONSTRAINT fk_comments_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
    CONSTRAINT fk_comments_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_comments_post_id ON comments(post_id);
CREATE INDEX idx_comments_user_id ON comments(user_id);
```

### 11.7.4 `V4__create_tags.sql`

```sql
CREATE TABLE tags (
    id         BIGINT       AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(50)  NOT NULL,
    created_at TIMESTAMP    NOT NULL,
    UNIQUE KEY uk_tags_name (name)
);
```

### 11.7.5 `V5__create_post_tags.sql`

```sql
CREATE TABLE post_tags (
    id         BIGINT       AUTO_INCREMENT PRIMARY KEY,
    post_id    BINARY(16)   NOT NULL,
    tag_id     BIGINT       NOT NULL,
    created_at TIMESTAMP    NOT NULL,
    CONSTRAINT fk_post_tags_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
    CONSTRAINT fk_post_tags_tag  FOREIGN KEY (tag_id)  REFERENCES tags(id)  ON DELETE CASCADE,
    UNIQUE KEY uk_post_tags_post_tag (post_id, tag_id)
);

CREATE INDEX idx_post_tags_post_id ON post_tags(post_id);
CREATE INDEX idx_post_tags_tag_id  ON post_tags(tag_id);
```

---

## 11.8 DTOs (요점)

`post/PostDtos.kt`:

```kotlin
package com.example.blogapi.post

import com.example.blogapi.tag.TagResponse
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class CreatePostRequest(
    @field:NotBlank @field:Size(max = 200)
    val title: String,

    @field:NotBlank
    val content: String,

    val tags: List<String> = emptyList(),       // 태그 이름 목록 (없으면 자동 생성)
)

data class UpdatePostRequest(
    @field:Size(min = 1, max = 200)
    val title: String? = null,
    val content: String? = null,
    val tags: List<String>? = null,             // null이면 태그 변경 안 함
)

data class PostSummaryResponse(
    val id: UUID,
    val title: String,
    val authorName: String,
    val tagCount: Int,
    val commentCount: Int,
    val createdAt: Instant,
)

data class PostDetailResponse(
    val id: UUID,
    val title: String,
    val content: String,
    val authorId: UUID,
    val authorName: String,
    val tags: List<TagResponse>,
    val createdAt: Instant,
    val updatedAt: Instant,
)
```

`comment/CommentDtos.kt`:

```kotlin
package com.example.blogapi.comment

import jakarta.validation.constraints.NotBlank
import java.time.Instant
import java.util.UUID

data class CreateCommentRequest(
    @field:NotBlank
    val content: String,
)

data class CommentResponse(
    val id: UUID,
    val authorId: UUID,
    val authorName: String,
    val content: String,
    val createdAt: Instant,
)
```

`tag/TagDtos.kt`:

```kotlin
package com.example.blogapi.tag

data class TagResponse(
    val id: Long,
    val name: String,
)
```

---

## 11.9 Repository (요점)

`post/PostRepository.kt`:

```kotlin
package com.example.blogapi.post

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface PostRepository : JpaRepository<Post, UUID> {

    @EntityGraph(attributePaths = ["author", "postTags", "postTags.tag"])
    @Query(
        """
        SELECT DISTINCT p FROM Post p
        LEFT JOIN p.postTags pt LEFT JOIN pt.tag t
        WHERE (:q IS NULL OR LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR LOWER(p.content) LIKE LOWER(CONCAT('%', :q, '%')))
          AND (:tag IS NULL OR LOWER(t.name) = LOWER(:tag))
        """,
        countQuery = """
        SELECT COUNT(DISTINCT p) FROM Post p
        LEFT JOIN p.postTags pt LEFT JOIN pt.tag t
        WHERE (:q IS NULL OR LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%'))
                          OR LOWER(p.content) LIKE LOWER(CONCAT('%', :q, '%')))
          AND (:tag IS NULL OR LOWER(t.name) = LOWER(:tag))
        """
    )
    fun search(@Param("q") q: String?, @Param("tag") tag: String?, pageable: Pageable): Page<Post>

    @EntityGraph(attributePaths = ["author", "postTags", "postTags.tag"])
    override fun findById(id: UUID): java.util.Optional<Post>
}
```

> **`countQuery` 명시 이유**: Page를 반환할 때는 항목 쿼리와 별도로 총 개수 쿼리가 실행됩니다. JOIN FETCH가 들어간 쿼리는 자동 카운트가 부정확할 수 있어, JOIN FETCH 없는 카운트 쿼리를 별도 작성하는 게 안전합니다.

`comment/CommentRepository.kt`:

```kotlin
package com.example.blogapi.comment

import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface CommentRepository : JpaRepository<Comment, UUID> {

    @EntityGraph(attributePaths = ["author"])
    fun findByPostIdOrderByCreatedAtAsc(postId: UUID): List<Comment>
}
```

`tag/TagRepository.kt`, `tag/PostTagRepository.kt`:

```kotlin
package com.example.blogapi.tag

import org.springframework.data.jpa.repository.JpaRepository

interface TagRepository : JpaRepository<Tag, Long> {
    fun findByNameIn(names: Collection<String>): List<Tag>
}

interface PostTagRepository : JpaRepository<PostTag, Long> {
    fun deleteByPostId(postId: java.util.UUID): Long
}
```

---

## 11.10 보안 (10장 코드 재사용)

다음 다섯 파일을 **10장 10.10 절의 코드를 그대로 가져온 뒤** 두 가지만 손봅니다.

| 파일 | 10장 → 11장 변경 사항 |
|------|------------------------|
| `security/JwtProperties.kt` | `package com.example.noteapi.*` → `com.example.blogapi.*` 만 변경 |
| `security/JwtService.kt` | 동일. (issuer 문자열도 `note-api` → `blog-api`로 바꾸면 깔끔) |
| `security/JwtAuthenticationFilter.kt` | 패키지 변경 + import의 `UserRepository` 패키지(`com.example.blogapi.auth.UserRepository`)로 |
| `security/PasswordEncoderConfig.kt` | 패키지만 변경 |
| `security/SecurityConfig.kt` | 패키지 변경 + **`authorizeHttpRequests` 규칙 수정** (아래) |

추가로 **글·댓글 읽기는 공개**로 변경합니다(11장 도메인 차이).

`SecurityConfig`의 `authorizeHttpRequests`:

```kotlin
authorizeHttpRequests {
    authorize(HttpMethod.POST, "/api/v1/auth/signup", permitAll)
    authorize(HttpMethod.POST, "/api/v1/auth/login",  permitAll)
    authorize(HttpMethod.GET,  "/api/v1/posts/**",    permitAll)        // 글·댓글 읽기 공개
    authorize(HttpMethod.GET,  "/api/v1/tags",        permitAll)
    authorize("/actuator/health",                     permitAll)
    authorize(anyRequest, authenticated)
}
```

---

## 11.11 Service — Post

`post/PostService.kt`:

```kotlin
package com.example.blogapi.post

import com.example.blogapi.auth.User
import com.example.blogapi.comment.CommentRepository
import com.example.blogapi.common.ForbiddenException
import com.example.blogapi.common.PostNotFoundException
import com.example.blogapi.tag.PostTag
import com.example.blogapi.tag.PostTagRepository
import com.example.blogapi.tag.Tag
import com.example.blogapi.tag.TagRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class PostService(
    private val postRepository: PostRepository,
    private val tagRepository: TagRepository,
    private val postTagRepository: PostTagRepository,
    private val commentRepository: CommentRepository,
) {

    fun search(q: String?, tag: String?, pageable: Pageable): Page<Post> =
        postRepository.search(q, tag, pageable)

    fun get(id: UUID): Post =
        postRepository.findById(id).orElseThrow { PostNotFoundException(id) }

    fun commentCount(post: Post): Int = commentRepository.findByPostIdOrderByCreatedAtAsc(post.id).size

    @Transactional
    fun create(author: User, req: CreatePostRequest): Post {
        val post = postRepository.save(
            Post(author = author, title = req.title, content = req.content)
        )
        if (req.tags.isNotEmpty()) attachTags(post, req.tags)
        return post
    }

    @Transactional
    fun update(author: User, id: UUID, req: UpdatePostRequest): Post {
        val post = get(id)
        if (post.author.id != author.id) throw ForbiddenException()

        req.title?.let { post.title = it }
        req.content?.let { post.content = it }
        req.tags?.let { newTagNames ->
            postTagRepository.deleteByPostId(post.id)
            post.postTags.clear()
            attachTags(post, newTagNames)
        }
        return post
    }

    @Transactional
    fun delete(author: User, id: UUID) {
        val post = get(id)
        if (post.author.id != author.id) throw ForbiddenException()
        postRepository.delete(post)
    }

    /** 태그 이름 → 기존 또는 새 Tag 객체 매핑 후 PostTag 연결 */
    private fun attachTags(post: Post, tagNames: List<String>) {
        val normalized = tagNames.map { it.trim().lowercase() }.distinct().filter { it.isNotEmpty() }
        if (normalized.isEmpty()) return

        val existing = tagRepository.findByNameIn(normalized).associateBy { it.name }
        val toCreate = normalized.filter { it !in existing }
        val newTags = tagRepository.saveAll(toCreate.map { Tag(name = it) }).associateBy { it.name }

        normalized.forEach { name ->
            val tag = existing[name] ?: newTags[name]!!
            val link = PostTag(post = post, tag = tag)
            post.postTags.add(link)
            postTagRepository.save(link)
        }
    }
}
```

---

## 11.12 Controller — Post

`post/PostController.kt`:

```kotlin
package com.example.blogapi.post

import com.example.blogapi.auth.User
import com.example.blogapi.tag.TagResponse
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
@RequestMapping("/api/v1/posts")
class PostController(private val service: PostService) {

    @GetMapping
    fun list(
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) tag: String?,
        @PageableDefault(size = 20, sort = ["createdAt"]) pageable: Pageable,
    ): Page<PostSummaryResponse> =
        service.search(q, tag, pageable).map { p ->
            PostSummaryResponse(
                id = p.id,
                title = p.title,
                authorName = p.author.name,
                tagCount = p.postTags.size,
                commentCount = service.commentCount(p),
                createdAt = p.createdAt,
            )
        }

    @GetMapping("/{id}")
    fun get(@PathVariable id: UUID): PostDetailResponse {
        val p = service.get(id)
        return PostDetailResponse(
            id = p.id,
            title = p.title,
            content = p.content,
            authorId = p.author.id,
            authorName = p.author.name,
            tags = p.postTags.map { TagResponse(it.tag.id!!, it.tag.name) },
            createdAt = p.createdAt,
            updatedAt = p.updatedAt,
        )
    }

    @PostMapping
    fun create(
        @AuthenticationPrincipal user: User,
        @Valid @RequestBody body: CreatePostRequest,
    ): ResponseEntity<PostDetailResponse> {
        val saved = service.create(user, body)
        return ResponseEntity
            .created(URI.create("/api/v1/posts/${saved.id}"))
            .body(get(saved.id))
    }

    @PatchMapping("/{id}")
    fun update(
        @AuthenticationPrincipal user: User,
        @PathVariable id: UUID,
        @Valid @RequestBody body: UpdatePostRequest,
    ): PostDetailResponse {
        service.update(user, id, body)
        return get(id)
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@AuthenticationPrincipal user: User, @PathVariable id: UUID) {
        service.delete(user, id)
    }
}
```

---

## 11.13 Comment Service & Controller

`comment/CommentService.kt`:

```kotlin
package com.example.blogapi.comment

import com.example.blogapi.auth.User
import com.example.blogapi.common.CommentNotFoundException
import com.example.blogapi.common.ForbiddenException
import com.example.blogapi.post.PostService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional(readOnly = true)
class CommentService(
    private val repository: CommentRepository,
    private val postService: PostService,
) {

    fun listByPost(postId: UUID): List<Comment> =
        repository.findByPostIdOrderByCreatedAtAsc(postId)

    @Transactional
    fun create(author: User, postId: UUID, req: CreateCommentRequest): Comment {
        val post = postService.get(postId)
        return repository.save(Comment(post = post, author = author, content = req.content))
    }

    @Transactional
    fun delete(author: User, id: UUID) {
        val comment = repository.findById(id).orElseThrow { CommentNotFoundException(id) }
        if (comment.author.id != author.id) throw ForbiddenException()
        repository.delete(comment)
    }
}
```

`comment/CommentController.kt`:

```kotlin
package com.example.blogapi.comment

import com.example.blogapi.auth.User
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
class CommentController(private val service: CommentService) {

    @GetMapping("/posts/{postId}/comments")
    fun list(@PathVariable postId: UUID): List<CommentResponse> =
        service.listByPost(postId).map { it.toResponse() }

    @PostMapping("/posts/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @AuthenticationPrincipal user: User,
        @PathVariable postId: UUID,
        @Valid @RequestBody body: CreateCommentRequest,
    ): CommentResponse = service.create(user, postId, body).toResponse()

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@AuthenticationPrincipal user: User, @PathVariable id: UUID) {
        service.delete(user, id)
    }

    private fun Comment.toResponse() = CommentResponse(
        id = id, authorId = author.id, authorName = author.name,
        content = content, createdAt = createdAt,
    )
}
```

---

## 11.14 Tag Service & Controller

`tag/TagController.kt`:

```kotlin
package com.example.blogapi.tag

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/tags")
class TagController(private val tagRepository: TagRepository) {

    @GetMapping
    fun list(): List<TagResponse> =
        tagRepository.findAll().map { TagResponse(it.id!!, it.name) }
}
```

---

## 11.15 GlobalExceptionHandler

10장의 핸들러에 다음 두 예외 추가:

```kotlin
class PostNotFoundException(val postId: UUID) : RuntimeException("Post not found: $postId")
class CommentNotFoundException(val commentId: UUID) : RuntimeException("Comment not found: $commentId")
class ForbiddenException : RuntimeException("Access denied")

@ExceptionHandler(PostNotFoundException::class)
fun postNotFound(ex: PostNotFoundException): ProblemDetail = ...

@ExceptionHandler(CommentNotFoundException::class)
fun commentNotFound(ex: CommentNotFoundException): ProblemDetail = ...

@ExceptionHandler(ForbiddenException::class)
fun forbidden(ex: ForbiddenException): ProblemDetail =
    ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Access denied")
```

---

## 11.16 Docker Compose

`compose.yaml`:

```yaml
services:
  db:
    image: mysql:8.4
    restart: unless-stopped
    environment:
      MYSQL_ROOT_PASSWORD: rootpass
      MYSQL_DATABASE: ${DB_NAME:-blogapi}
      MYSQL_USER: ${DB_USERNAME:-blogapi}
      MYSQL_PASSWORD: ${DB_PASSWORD:-blogapi}
    ports:
      - "${DB_PORT:-3306}:3306"
    volumes:
      - mysqldata:/var/lib/mysql
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost", "-uroot", "-prootpass"]
      interval: 5s
      timeout: 5s
      retries: 10

volumes:
  mysqldata:
```

---

## 11.17 빌드 및 실행

```bash
docker rm -f blogapi-mysql                    # 11.2의 임시 컨테이너 정리
docker compose up -d
set -a && source .env && set +a
./gradlew bootRun --args='--spring.profiles.active=dev'
```

부팅 로그에서 **5개의 마이그레이션이 적용되었는지** 확인:
```
Successfully applied 5 migrations to schema `blogapi`
```

---

## 11.18 수동 테스트 (요약)

### 11.18.1 회원가입 + 로그인 + 글 작성

```bash
curl -X POST http://localhost:8080/api/v1/auth/signup \
    -H "Content-Type: application/json" \
    -d '{"email":"alice@example.com","password":"correct-horse-battery-staple","name":"Alice"}'

TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
    -H "Content-Type: application/json" \
    -d '{"email":"alice@example.com","password":"correct-horse-battery-staple"}' \
    | jq -r .accessToken)

POST_ID=$(curl -s -X POST http://localhost:8080/api/v1/posts \
    -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
    -d '{"title":"첫 글","content":"안녕하세요","tags":["kotlin","spring"]}' \
    | jq -r .id)
```

### 11.18.2 글 목록 (검색·태그·페이지·정렬)

```bash
# 키워드 + 태그 + 페이지 + 정렬
curl -s "http://localhost:8080/api/v1/posts?q=첫&tag=kotlin&page=0&size=10&sort=createdAt,desc" | jq

# 응답:
# {
#   "content": [
#     {"id":"...","title":"첫 글","authorName":"Alice","tagCount":2,"commentCount":0,...}
#   ],
#   "page": {"size":10,"number":0,"totalElements":1,"totalPages":1}
# }
```

### 11.18.3 글 단건 조회 (태그 포함, 공개)

```bash
curl -s "http://localhost:8080/api/v1/posts/$POST_ID" | jq
```

### 11.18.4 댓글 작성

```bash
curl -X POST "http://localhost:8080/api/v1/posts/$POST_ID/comments" \
    -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
    -d '{"content":"좋은 글이네요!"}'
```

### 11.18.5 다른 사용자 글 수정 시도 (403)

```bash
# Bob 가입 + 로그인
curl -X POST http://localhost:8080/api/v1/auth/signup \
    -H "Content-Type: application/json" \
    -d '{"email":"bob@example.com","password":"another-strong-password","name":"Bob"}'
BOB_TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
    -H "Content-Type: application/json" \
    -d '{"email":"bob@example.com","password":"another-strong-password"}' \
    | jq -r .accessToken)

# Bob이 Alice의 글 수정 시도
curl -i -X PATCH "http://localhost:8080/api/v1/posts/$POST_ID" \
    -H "Authorization: Bearer $BOB_TOKEN" -H "Content-Type: application/json" \
    -d '{"title":"훔친 제목"}'
# HTTP/1.1 403 Forbidden
# {"type":"about:blank","title":"Forbidden","status":403,...}
```

---

## 11.19 페이지네이션·검색·정렬 패턴 정리

| 쿼리 파라미터 | 의미 | Spring 매핑 |
|---------------|------|-------------|
| `page` | 0부터 시작하는 페이지 번호 | `Pageable` |
| `size` | 페이지당 항목 수 | `Pageable` |
| `sort` | `필드,방향` (콤마로 여러 개) | `Pageable` |
| `q` | 자유 키워드 | `@RequestParam` |
| `tag` | 태그 필터 | `@RequestParam` |

응답 구조는 **두 가지 모드** 중 선택할 수 있습니다 (Spring Boot 3.3+ / 4.x 모두 적용).

`application.yml`:

```yaml
spring:
  data:
    web:
      pageable:
        serialization-mode: VIA_DTO    # 또는 DIRECT (기본값)
```

**`VIA_DTO`** — `PagedModel`로 감싸 안정적인 형식 보장 (본 가이드 권장):

```json
{
    "content": [...],
    "page": {
        "size": 20,
        "number": 0,
        "totalElements": 100,
        "totalPages": 5
    }
}
```

**`DIRECT`** (현재 Spring Boot 기본값) — `PageImpl`을 그대로 직렬화. `pageable`·`totalPages`·`totalElements` 등이 평탄하게 노출:

```json
{
    "content": [...],
    "pageable": { "pageNumber": 0, "pageSize": 20, ... },
    "totalElements": 100,
    "totalPages": 5,
    "size": 20,
    "number": 0,
    ...
}
```

> **권장**: `VIA_DTO`로 설정. `DIRECT`는 `PageImpl` 내부 구조 변경에 따라 응답 형태가 흔들릴 수 있어 Spring Data 공식 문서가 새 코드에 권장하지 않습니다. 본 가이드의 응답 예제(`page` 객체로 묶인 형태)는 `VIA_DTO` 기준입니다.

---

## 11.20 N+1 문제 방지

`PostRepository.search`에 `@EntityGraph(attributePaths = ["author", "postTags", "postTags.tag"])`를 붙였습니다. 이 한 줄로 다음을 같이 가져옵니다.

- 각 Post의 author (1:1 join)
- 각 Post의 postTags (1:N)
- 각 PostTag의 tag (N:1)

이 그래프 없이는 `list()` 메서드가 다음 쿼리를 발사합니다.

```
1 SELECT * FROM posts ...                 ← 글 N개 가져옴
N SELECT * FROM users WHERE id = ?         ← 각 글의 작성자
N SELECT * FROM post_tags WHERE post_id=?  ← 각 글의 태그 연결
NM SELECT * FROM tags WHERE id IN (...)    ← 태그 본체
```

= **N + N + N + N = 4N+1 쿼리**. EntityGraph 한 줄로 한두 개 쿼리로 줄어듭니다.

---

## 11.21 배포

09장 절차 그대로:
- Multi-stage Dockerfile
- Railway/AWS/Ubuntu 중 선택
- 환경 변수: `DB_HOST`, `DB_USERNAME`, `DB_PASSWORD`, `DB_NAME`, `JWT_SECRET`, `SPRING_PROFILES_ACTIVE=prod`

Railway에서 PostgreSQL 대신 MySQL을 쓰려면 "Add Database → MySQL" 또는 직접 PlanetScale 같은 외부 MySQL을 연결.

---

## 11.22 이 챕터 요약

- User-Post-Comment-Tag 도메인을 1:N과 N:M(중간 엔티티)로 매핑.
- N:M은 명시적 중간 엔티티(`PostTag`)가 더 유연 — `@ManyToMany`보다 권장.
- `@EntityGraph`와 `countQuery` 명시로 N+1과 잘못된 카운트 동시 방지.
- `Pageable` + `@PageableDefault`로 페이지·정렬 파라미터를 자동 바인딩.
- 인증 작성자만 수정/삭제, 읽기는 공개. `ForbiddenException`을 별도로 만들어 403 명확하게.
- DB는 MySQL 8.4 LTS, UUID는 `BINARY(16)`로 저장(스토리지·인덱스 효율).

---

← [10. Note API](10-project-note-api.md) | 다음 문서로 이동: **[12. 유틸리티 및 라이브러리 →](12-utilities.md)**
