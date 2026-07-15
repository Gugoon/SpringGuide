# 07 — Todo API

본문 [07장 CRUD 예제](../../docs/07-crud-example.md)의 전체 코드를 모은 실행 프로젝트입니다.

## 본 디렉토리에 포함된 것

- `build.gradle.kts`, `settings.gradle.kts`
- `TodoApiApplication.kt`
- `application.yml` (H2 + Flyway)
- `db/migration/V1__create_todos.sql`

## 추가로 작성할 코드

본문 7장의 다음 파일을 `src/main/kotlin/com/example/todoapi/` 아래 패키지별로 복사하세요.

- `todo/Todo.kt`, `TodoRepository.kt`, `TodoService.kt`, `TodoController.kt`, `TodoDtos.kt`, `TodoExceptions.kt`
- `common/GlobalExceptionHandler.kt`
- `HealthController.kt`

각 코드는 본문 [07.4 ~ 07.12](../../docs/07-crud-example.md)에서 그대로 사용 가능합니다.

## 실행

```bash
gradle wrapper --gradle-version=8.14.5
./gradlew bootRun

# 다른 터미널에서
curl http://localhost:8080/health    # ok
```
