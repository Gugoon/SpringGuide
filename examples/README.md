# 실습 예제 모음

각 디렉토리는 본문 챕터의 코드를 한 곳에 모아둔 **실행 가능한 Spring Boot 프로젝트**입니다.

| 디렉토리 | 본문 챕터 | 주제 |
|---------|-----------|------|
| `04-HelloSpring/` | [04장](../docs/04-first-project.md) | 첫 프로젝트, `@RestController` 기본 |
| `05-QuoteAPI/` | [05장](../docs/05-routing-content.md) | 라우팅·DTO·검증·ProblemDetail (본문 외 추가 예제) |
| `06-JpaTodo/` | [06장](../docs/06-jpa-database.md) | JPA·Entity·Repository (06장 압축 예제) |
| `07-TodoAPI/` | [07장](../docs/07-crud-example.md) | Todo CRUD 종합 (Entity~Controller 5계층) |
| `08-AuthExample/` | [08장](../docs/08-authentication.md) | JWT 인증·Spring Security 7 |
| `10-NoteAPI/` | [10장](../docs/10-project-note-api.md) | 종합 예제 1 — Note API (PostgreSQL) |
| `11-BlogAPI/` | [11장](../docs/11-project-blog-api.md) | 종합 예제 2 — Blog API (MySQL) |

## 공통 실행 절차

각 프로젝트는 **Gradle Wrapper(`gradlew`, `gradle/wrapper/`)가 포함되어 있지 않습니다**. 다음 명령으로 한 번 생성하세요.

```bash
cd <프로젝트>

# 1) (없다면) Gradle 설치 — SDKMAN! 권장
sdk install gradle 8.14.5
# 또는 Homebrew: brew install gradle

# 2) JDK 21 활성화 — 03장 참고
sdk use java 21-tem      # SDKMAN을 쓴 경우
java -version             # openjdk 21.x.x 확인

# 3) Gradle Wrapper 생성 + 실행 권한
gradle wrapper --gradle-version=8.14.5
chmod +x gradlew

# 4) 빌드 + 실행
./gradlew bootRun
```

> **`gradle: command not found`** 가 뜨면 1단계의 SDKMAN/Homebrew 설치가 필요합니다. 한 번 wrapper를 생성하면 그 이후로는 `./gradlew`만 쓰면 되고 시스템 Gradle은 더 필요 없습니다.

> 머신에 SDKMAN이 없다면 [03장 3.3.1](../docs/03-installation.md#331-방법-a--sdkman-권장)에서 한 줄로 설치할 수 있습니다.

> 또는 더 단순하게: 각 프로젝트의 `build.gradle.kts`·`settings.gradle.kts`·`src/`만 가져다 빈 디렉토리에 두고, 본문 [04.1](../docs/04-first-project.md)처럼 Spring Initializr로 새로 받은 프로젝트의 `gradle/wrapper`와 `gradlew`/`gradlew.bat`를 복사해 합치는 방법도 있습니다.

## DB가 필요한 예제 (10, 11)

10·11번 예제는 PostgreSQL/MySQL을 Docker로 띄워야 합니다. 각 프로젝트의 `compose.yaml`을 참고하세요.

```bash
docker compose up -d
```
