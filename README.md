# Spring Boot 백엔드 가이드

**Android 개발자를 위한 Kotlin 서버사이드 프레임워크 Spring Boot 완벽 가이드**

---

## 이 가이드에 대하여

이 문서는 Kotlin/Android 개발 경험은 있지만 백엔드 개발은 처음인 독자를 대상으로, Kotlin과 **Spring Boot**로 실전 REST API 백엔드를 구축하는 방법을 단계별로 설명합니다. Java만 다뤄본 독자, 다른 언어로 백엔드를 해본 독자도 큰 무리 없이 따라올 수 있도록 구성했습니다.

- **대상 독자**: Kotlin에 익숙한 Android 개발자, 백엔드 개발은 처음인 분
- **학습 방식**: 이론 → 개별 요소 실습 → 종합 프로젝트 2개
- **집필 기준**: 2026년 6월 시점의 최신 공식 문서 (Spring Boot 4.0.7, Kotlin 2.2 baseline, Java 17 최소 / 21 LTS 권장)

## 사용 기술 스택 (2026-06 기준)

| 구성요소 | 버전 |
|----------|------|
| Java (JVM) | **17 LTS 이상** (Java 21·25 권장. Spring Boot 4.0은 26까지 호환) |
| Kotlin | 2.2.x (Spring Boot 4.0 baseline). 2.3.x 호환 |
| Spring Boot | **4.0.7** (2026-06-10 출시. OSS 지원 ~2026-12-31) |
| Spring Framework | 7.0.7 이상 (Spring Boot 4.0 동봉) |
| Spring Data JPA | Spring Boot 4.0 BOM이 관리 (Hibernate **7.2.x**) |
| Spring Security | **7.0.x** (Spring Boot 4.0 BOM이 관리) |
| Jackson | 3.x (Spring Boot 4.0 기본) |
| Servlet API | 6.1 (Jakarta EE 11) |
| Flyway | Flyway 11 (11.14.1, Spring Boot 4.0 BOM이 관리) |
| JJWT (jjwt-api / -impl / -jackson) | 0.13.0 |
| 빌드 도구 | Gradle 8.14 이상 또는 9.x (Kotlin DSL) |
| 동시성 모델 | 동기 + `@Transactional` 기본, 필요 시 Kotlin Coroutines |

> 위 표는 2026-06 시점 최신 안정 버전을 정리한 것입니다. 실제 프로젝트에서는 **Spring Initializr**(`https://start.spring.io`)가 생성해주는 `build.gradle.kts`의 버전 표기를 그대로 신뢰하시면 됩니다. Spring Boot의 BOM이 관리해주므로 개별 의존성에 버전을 직접 박지 않습니다.

## 학습 목표

이 가이드를 완주하면 다음을 할 수 있습니다.

1. 백엔드 개발의 핵심 개념(HTTP, REST, DB, 인증, 배포)을 이해하고 설명할 수 있다.
2. Spring Initializr로 프로젝트를 생성하고 컨트롤러·서비스·리포지토리 계층을 구성할 수 있다.
3. Spring Data JPA로 H2, MySQL, PostgreSQL 중 어떤 DB와도 연동할 수 있다.
4. Spring Security와 JJWT로 회원가입·로그인·인증 필터를 직접 구현할 수 있다.
5. Docker로 컨테이너화하고 Railway·AWS·Ubuntu 서버에 배포할 수 있다.
6. 실전 규모의 Note API, Blog API를 백지 상태에서 완성할 수 있다.

## 전체 목차

### 1부: 개념 이해

- [01. Spring Boot 소개 — Android 개발자를 위한 안내](docs/01-introduction.md)
- [02. 백엔드 기본 용어 정리](docs/02-backend-basics.md)

### 2부: 환경 구축과 기초

- [03. 설치 가이드 (macOS 중심)](docs/03-installation.md)
- [04. 첫 프로젝트 — Hello Spring](docs/04-first-project.md)

### 3부: Spring 핵심 기능

- [05. 라우팅과 JSON 요청/응답](docs/05-routing-content.md)
- [06. Spring Data JPA와 데이터베이스 연동 (H2 / MySQL / PostgreSQL)](docs/06-jpa-database.md)
- [07. CRUD 예제 — Todo API](docs/07-crud-example.md)
- [08. 사용자 인증 — JWT와 BCrypt](docs/08-authentication.md)

### 4부: 운영

- [09. 배포 가이드 — Docker, Railway, AWS, Ubuntu](docs/09-deployment.md)

### 5부: 종합 예제 (처음부터 따라하기)

- [10. 종합 예제 1 — Note API](docs/10-project-note-api.md)
- [11. 종합 예제 2 — Blog API](docs/11-project-blog-api.md)

### 6부: 레퍼런스

- [12. 유틸리티 및 라이브러리 — 최신 버전과 사용 예제](docs/12-utilities.md)

## 권장 학습 순서

### 순차 학습 (처음 배우는 경우)

01 → 02 → 03 → 04 → 05 → 06 → 07 → 08 → 09 → 10 → 11 순서로 진행합니다. 한 챕터당 2~4시간, 종합 예제는 각 1일 정도 소요됩니다. 12장은 언제든 필요할 때 꺼내보는 레퍼런스입니다.

### 빠른 실습 (개념은 아는 경우)

03 → 04 → 10 (Note API) 순서로 바로 만들어보고, 막히는 부분이 생기면 해당 챕터를 펼쳐서 확인합니다.

### 레퍼런스 사용 (특정 주제만)

목차에서 필요한 챕터로 직접 이동합니다. 각 챕터는 가능한 자기완결적으로 작성되어 있습니다. 특히 10, 11번 종합 예제는 설치부터 배포까지 다시 처음부터 안내하므로, 한 챕터만 봐도 실행 가능한 프로젝트가 완성됩니다. 12장은 외부 라이브러리와 유틸을 한 페이지에 모아둔 사전 역할을 합니다.

## 종합 예제 개요

### 프로젝트 1 — Note API (`docs/10-project-note-api.md`)

- 개인 메모 서비스 REST API
- 회원가입 / 로그인 / JWT 발급
- 인증된 사용자의 메모 CRUD
- PostgreSQL + Docker Compose로 개발
- Docker 이미지 빌드 후 Railway에 배포

### 프로젝트 2 — Blog API (`docs/11-project-blog-api.md`)

- 다중 사용자 블로그 REST API
- User / Post / Comment / Tag 엔티티와 관계 매핑(1:N, N:M)
- 페이지네이션, 검색, 정렬 (Spring Data `Pageable`)
- MySQL 연동
- AWS 또는 Ubuntu 서버 배포

두 프로젝트는 **완전히 독립적**입니다. 앞 챕터를 읽지 않아도 각 종합 예제 문서만 따라하면 프로젝트 하나가 완성되도록 작성되어 있습니다. 중복되는 설명은 반복 학습을 위해 의도적으로 포함했습니다.

## 이 가이드에서 다루지 않는 것

- Thymeleaf, JSP 등 서버사이드 템플릿 — REST API에 집중합니다.
- WebFlux(반응형 스택) 고급 사용 — 개요만 언급하고, 본문은 동기(Servlet) 스택을 기준으로 합니다.
- GraphQL — 범위 밖입니다.
- Kubernetes — Docker 배포까지만 다룹니다.
- 고급 보안 주제(OAuth 2.0 Authorization Server 구현, SAML 등) — JWT 기반 자체 인증에 집중합니다.
- Spring Cloud(MSA 인프라) — 단일 서비스 구축까지만 다룹니다.

## 참고 공식 자료

- [Spring Boot 공식 문서](https://docs.spring.io/spring-boot/)
- [Spring Boot GitHub](https://github.com/spring-projects/spring-boot)
- [Spring Initializr](https://start.spring.io/)
- [Kotlin 공식 사이트](https://kotlinlang.org/)
- [Building web applications with Spring Boot and Kotlin (공식 튜토리얼)](https://spring.io/guides/tutorials/spring-boot-kotlin/)

## 문서 형식에 대하여

- 모든 문서는 GitHub Flavored Markdown으로 작성되었습니다.
- 최종 검토 후 `pandoc` 등으로 단일 PDF로 변환할 수 있습니다.
- 코드 블록은 언어 지정이 되어 있어 신택스 하이라이팅이 적용됩니다(`kotlin`, `bash`, `yaml`, `sql`, `groovy`, `xml`).

---

다음 문서로 이동: **[01. Spring Boot 소개 →](docs/01-introduction.md)**
