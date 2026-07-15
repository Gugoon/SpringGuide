# 06 — JPA Todo

본문 [06장 JPA와 데이터베이스](../../docs/06-jpa-database.md)의 핵심 패턴을 H2 인메모리 + JPA 한 가지 엔티티로 보여주는 압축 예제.

본격적인 CRUD + Flyway 마이그레이션 + 통합 테스트는 다음 예제(`07-TodoAPI`)에서 다룹니다.

## 추가로 작성할 코드

본 디렉토리에는 골격(`build.gradle.kts`, `Application.kt`, `application.yml`)만 있습니다. 본문 06장 또는 07장의 다음 코드를 `src/main/kotlin/com/example/jpatodo/`에 추가하세요.

- `Todo.kt` (엔티티) — 본문 [07.4](../../docs/07-crud-example.md#74-엔티티--todokt) 참고
- `TodoRepository.kt` — 본문 [07.7](../../docs/07-crud-example.md#77-repository--todorepositorykt)
- `TodoController.kt` (간이) — 본문 [07.9](../../docs/07-crud-example.md#79-controller--todocontrollerkt)

## 실행

```bash
gradle wrapper --gradle-version=9.5.1   # Spring Boot 4.0.x는 Gradle 8.14 이상(8.x) 또는 9.x 필요
./gradlew bootRun
```

서버 띄운 뒤 http://localhost:8080/h2-console 에 들어가 `jdbc:h2:mem:tododb`로 연결하면 자동 생성된 `todos` 테이블을 SQL로 직접 들여다볼 수 있습니다.
