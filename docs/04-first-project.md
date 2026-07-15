# 04. 첫 프로젝트 — Hello Spring

> **이 챕터의 목표**
> - Spring Initializr로 첫 Spring Boot + Kotlin 프로젝트를 만든다.
> - 생성된 모든 파일이 무슨 역할을 하는지 한 줄씩 이해한다.
> - 첫 `@RestController` 엔드포인트를 추가하고 호출까지 성공시킨다.

---

## 4.1 프로젝트 생성

Spring Boot 프로젝트는 **Spring Initializr**(https://start.spring.io)가 자동 생성합니다. 직접 디렉토리와 `build.gradle.kts`를 만드는 사람은 거의 없습니다 — 시작은 항상 Initializr를 거칩니다.

세 가지 방법이 있고, 결과물은 동일합니다.

### 4.1.1 방법 A — 브라우저(가장 직관적)

1. https://start.spring.io 접속
2. 좌측에서 다음을 선택:
   - **Project**: Gradle - Kotlin
   - **Language**: Kotlin
   - **Spring Boot**: 4.0.7 (드롭다운에서 선택 — start.spring.io 기본값은 최신 라인인 4.1.0이지만, 본 가이드는 4.0.x 라인의 최신 패치인 4.0.7을 사용합니다. 4.0.x는 2026년 말까지 OSS 지원)
   - **Project Metadata**:
     - Group: `com.example`
     - Artifact: `hello-spring`
     - Name: `hello-spring`
     - Description: `Hello Spring with Kotlin`
     - Package name: `com.example.hellospring`
     - Packaging: **Jar**
     - Java: **21**
3. 우측 **Dependencies** → "ADD DEPENDENCIES" 버튼 → **Spring Web** 추가
4. 하단 **GENERATE** 버튼 → `hello-spring.zip` 다운로드
5. 압축 풀기, 그 디렉토리로 이동

```bash
unzip ~/Downloads/hello-spring.zip -d ~/work/
cd ~/work/hello-spring
ls
# 예상 출력:
# HELP.md  build.gradle.kts  gradle/  gradlew  gradlew.bat  settings.gradle.kts  src/
```

### 4.1.2 방법 B — 터미널 + curl (CI에서도 동일하게 재현)

```bash
curl https://start.spring.io/starter.tgz \
    -d type=gradle-project-kotlin \
    -d language=kotlin \
    -d bootVersion=4.0.7 \
    -d javaVersion=21 \
    -d groupId=com.example \
    -d artifactId=hello-spring \
    -d name=hello-spring \
    -d packageName=com.example.hellospring \
    -d packaging=jar \
    -d dependencies=web \
    | tar -xzf - -C hello-spring && cd hello-spring
```

> 첫 줄의 `starter.tgz`(또는 `.zip`)가 다운로드 형식입니다. `tgz`는 Mac/Linux에서 압축 해제가 한 줄로 끝나서 편합니다.

### 4.1.3 방법 C — Spring Boot CLI (`spring init`)

03장에서 SDKMAN으로 `sdk install springboot` 했다면 다음이 가능합니다.

```bash
spring init \
    --type=gradle-project-kotlin --language=kotlin \
    --boot-version=4.0.7 --java-version=21 \
    --group-id=com.example --artifact-id=hello-spring \
    --name=hello-spring \
    --package-name=com.example.hellospring \
    --dependencies=web \
    hello-spring

cd hello-spring
```

### 4.1.4 한 가지 주의 — `web` 의존성의 실제 이름

위에서 `dependencies=web`이라고 적었지만, **Spring Boot 4.0이 실제로 추가하는 의존성은 `spring-boot-starter-webmvc`** 입니다(`spring-boot-starter-web`이 아닙니다). 이는 Spring Boot 4.0의 모듈화 변경 때문입니다(자세히는 [4.14 절](#414-spring-boot-4의-starter-이름-변경) 참조). Spring Initializr 카탈로그의 식별자는 `web`으로 동일하게 유지되어, 4.0 프로젝트에서는 자동으로 새 이름의 starter를 가져옵니다.

---

## 4.2 프로젝트 구조 전체 조감

생성된 디렉토리는 다음과 같습니다.

```
hello-spring/
├── HELP.md                              ← 자동 생성된 도움말 (지워도 됨)
├── .gitignore                           ← Gradle/IntelliJ/OS 파일 제외 규칙
├── .gitattributes                       ← 줄 끝 문자/Eol 정책
├── settings.gradle.kts                  ← 멀티프로젝트 루트 설정 (이름 등)
├── build.gradle.kts                     ← 빌드 스크립트 (의존성·플러그인)
├── gradlew                              ← Gradle Wrapper 실행 스크립트 (Unix)
├── gradlew.bat                          ← Gradle Wrapper 실행 스크립트 (Windows)
├── gradle/
│   └── wrapper/
│       ├── gradle-wrapper.jar           ← Wrapper 본체
│       └── gradle-wrapper.properties    ← Wrapper가 받아올 Gradle 버전
└── src/
    ├── main/
    │   ├── kotlin/
    │   │   └── com/example/hellospring/
    │   │       └── HelloSpringApplication.kt    ← @SpringBootApplication, main()
    │   └── resources/
    │       ├── application.properties           ← 빈 파일 (설정 들어갈 자리)
    │       ├── static/                          ← 정적 파일 (없으면 비어 있음)
    │       └── templates/                       ← 템플릿 (Thymeleaf 등)
    └── test/
        └── kotlin/
            └── com/example/hellospring/
                └── HelloSpringApplicationTests.kt    ← 컨텍스트 로드 테스트
```

각 부분을 차례로 살펴봅니다.

---

## 4.3 `build.gradle.kts` — Gradle 빌드 스크립트

Gradle Kotlin DSL로 작성된 빌드 스크립트입니다. Spring Initializr가 만들어준 내용(주석 추가)을 한 줄씩 해설합니다.

```kotlin
plugins {
    kotlin("jvm") version "2.2.21"                      // (1)
    kotlin("plugin.spring") version "2.2.21"            // (2)
    id("org.springframework.boot") version "4.0.7"      // (3)
    id("io.spring.dependency-management") version "1.1.7"   // (4)
}

group = "com.example"                                    // (5)
version = "0.0.1-SNAPSHOT"

java {                                                   // (6)
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

kotlin {                                                 // (7)
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}

repositories {
    mavenCentral()                                       // (8)
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")    // (9)
    implementation("tools.jackson.module:jackson-module-kotlin")             // (10)
    implementation("org.jetbrains.kotlin:kotlin-reflect")                    // (11)
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test") // (12)
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")            // (13)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")           // (14)
}

tasks.withType<Test> {                                   // (15)
    useJUnitPlatform()
}
```

### 4.3.1 한 줄씩 해설

**(1) `kotlin("jvm") version "2.2.21"`** — Kotlin/JVM 컴파일러 플러그인. Kotlin 소스를 JVM 바이트코드로 컴파일합니다. 버전 `2.2.21`은 Spring Boot 4.0의 Kotlin baseline.

**(2) `kotlin("plugin.spring") version "2.2.21"`** — `kotlin-allopen` 플러그인의 Spring 프리셋. Kotlin 클래스는 기본적으로 `final`이라 Spring AOP의 CGLIB 프록시가 만들어지지 않는데, 이 플러그인이 `@Component`, `@Configuration`, `@Service`, `@Repository`, `@Controller`, `@RestController`, `@Async` 등이 붙은 클래스를 자동으로 `open`으로 만들어줍니다. **Spring + Kotlin 조합에서 사실상 필수**입니다.

> **Kotlin이 기본 final인 이유**: 라이브러리 설계자가 의도하지 않은 상속을 막아 안전성을 높이려는 결정. Java에서 종종 `final` 키워드를 빼먹어 의도치 않은 상속이 생기는 문제를 뒤집은 것입니다. 단, Spring처럼 프록시·바이트코드 위빙을 쓰는 프레임워크는 클래스가 `open`이어야 동작합니다 → `kotlin-spring` 플러그인이 그 간극을 메워줍니다.

**(3) `id("org.springframework.boot") version "4.0.7"`** — Spring Boot Gradle 플러그인. 다음 작업을 추가합니다.
  - `bootJar` / `bootRun` 태스크 (실행 가능한 fat jar 빌드, 실행)
  - `bootBuildImage` 태스크 (Buildpacks로 컨테이너 이미지 빌드)
  - `bootBuildInfo` (BuildProperties 메타데이터)

**(4) `id("io.spring.dependency-management") version "1.1.7"`** — Spring Boot의 BOM(`spring-boot-dependencies`)을 자동으로 import. 덕분에 `dependencies` 블록에서 **개별 의존성에 버전을 적지 않아도** 호환되는 버전이 자동 결정됩니다.

**(5) `group`, `version`** — Maven 좌표(`group:artifact:version`). 인하우스 라이브러리로 배포한다면 의미가 있고, 단일 앱이면 그대로 둡니다.

**(6) `java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }`** — JVM Toolchain. **빌드와 테스트가 모두 Java 21로 실행되도록** Gradle이 머신에 이미 설치된 JDK 21을 자동으로 **탐지**합니다. 단, 21이 없을 때 **자동으로 다운로드**하려면 `settings.gradle.kts`에 toolchain 다운로드 저장소를 등록해야 합니다(보통 `org.gradle.toolchains.foojay-resolver-convention` 플러그인 적용). Initializr가 만든 `settings.gradle.kts`에는 이 플러그인이 없으므로, JDK 21이 설치돼 있지 않으면 빌드가 실패합니다 — 03장에서 한 것처럼 JDK 21을 미리 설치해 두세요.

**(7) `kotlin { compilerOptions { freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property") } }`** — Kotlin 컴파일러 옵션. `-Xjsr305=strict`는 Java 측 `@Nullable`/`@NonNull` 어노테이션을 엄격하게 해석해 Kotlin null-safety로 변환합니다(Spring API의 nullability를 IDE가 정확히 인지). `-Xannotation-default-target=param-property`는 Kotlin 2.x에서 프로퍼티에 붙인 어노테이션의 기본 적용 대상 변경에 대응하는 옵션으로, Spring Initializr가 Boot 4.0 프로젝트에 함께 넣어줍니다.

**(8) `mavenCentral()`** — Maven Central을 의존성 저장소로 사용. Spring Boot 의존성은 모두 여기에 있습니다.

**(9) `implementation("org.springframework.boot:spring-boot-starter-webmvc")`** — Spring MVC 기반 웹 애플리케이션 starter. **Spring Boot 4.0의 새 이름**이며, 내장 Tomcat + Spring Web MVC + JSON 변환기를 끌어옵니다.
  - 구버전·다른 자료에서는 `spring-boot-starter-web`을 자주 봅니다. 4.0에서는 deprecated이고 `webmvc + jackson` 조합으로 분리되었습니다.

**(10) `implementation("tools.jackson.module:jackson-module-kotlin")`** — Jackson이 Kotlin `data class`를 올바르게 직렬화/역직렬화하도록 모듈 추가. Initializr가 자동으로 추가합니다. 이게 없으면 `data class`의 기본값이 무시되고 모든 필드가 nullable로 처리됩니다.
  - **Spring Boot 4.0 / Framework 7은 Jackson 3을 기본으로 씁니다.** Jackson 3은 그룹 ID가 `com.fasterxml.jackson`에서 **`tools.jackson`으로 변경**되었습니다(어노테이션 모듈 `jackson-annotations`만 예외적으로 옛 그룹 유지). 그래서 좌표가 `tools.jackson.module:jackson-module-kotlin`입니다. 옛 `com.fasterxml.jackson.module:jackson-module-kotlin`(Jackson 2)을 쓰면 의존성은 받아지지만 Boot 4가 자동 구성한 Jackson 3 매퍼에 등록되지 않아 Kotlin 지원이 실제로는 동작하지 않습니다.

**(11) `implementation("org.jetbrains.kotlin:kotlin-reflect")`** — Kotlin 리플렉션. Spring이 빈을 생성·주입할 때 Kotlin 메타데이터를 읽기 위해 필요합니다. Initializr 기본 포함.

**(12) `testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")`** — 웹(MVC) 테스트 통합 starter. AssertJ, Mockito, JsonPath와 함께 **MockMvc / `@AutoConfigureMockMvc` / `@WebMvcTest`** 슬라이스를 제공합니다. 범용 `spring-boot-starter-test`를 **전이(transitive)로 포함**하므로 JUnit 5 등 기본 테스트 도구도 함께 딸려옵니다. Boot 4.0에서 웹 프로젝트를 만들면 Initializr가 이 짝 starter를 넣어줍니다.

> Spring Boot 4.0의 모듈화로, MockMvc 슬라이스는 더 이상 `spring-boot-starter-test`에 포함되지 않고 **`spring-boot-starter-webmvc-test`** 로 분리되었습니다. 웹 컨트롤러 테스트(4.13 절)를 하려면 이 starter가 반드시 필요합니다. (웹이 아닌 순수 라이브러리 프로젝트라면 `spring-boot-starter-test`만으로 충분합니다.)

**(13) `testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")`** — Kotlin `kotlin.test` API를 JUnit 5에 연결하는 어댑터. Initializr가 Kotlin 프로젝트에 기본 포함합니다.

**(14) `testRuntimeOnly("org.junit.platform:junit-platform-launcher")`** — JUnit Platform 5.10 이후로 명시적으로 추가해야 합니다. Initializr가 알아서 넣어줍니다.

**(15) `tasks.withType<Test> { useJUnitPlatform() }`** — JUnit 5(=JUnit Platform)로 테스트 실행. Spring Boot 2.4 이후 표준입니다.

### 4.3.2 의존성 버전을 안 적어도 되는 이유

`spring-boot-starter-webmvc`에 버전이 없는 것을 보셨을 겁니다. 이건 **dependency-management 플러그인이 BOM(`spring-boot-dependencies:4.0.7`)에서 자동으로 결정**하기 때문입니다. BOM은 200개 이상의 라이브러리에 대해 Spring Boot 4.0과 호환되는 버전을 지정해두고 있습니다.

만약 어떤 의존성의 버전을 강제로 바꿔야 한다면 다음과 같이 합니다.

```kotlin
extra["jjwt.version"] = "0.13.0"   // Spring Boot가 모르는 의존성은 직접 명시 가능

// 또는
configurations.all {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.example" && requested.name == "lib") {
            useVersion("1.2.3")
        }
    }
}
```

---

## 4.4 `settings.gradle.kts`

```kotlin
rootProject.name = "hello-spring"
```

루트 프로젝트 이름만 정의된 한 줄짜리 파일입니다. 멀티프로젝트(`include(":api", ":domain")` 등)로 확장할 때 이 파일이 자라납니다. 단일 모듈 학습 단계에서는 그대로 둡니다.

---

## 4.5 Gradle Wrapper — `./gradlew`

`gradle/wrapper/gradle-wrapper.properties`를 열어보면 다음과 같습니다.

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-9.5.1-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

**Gradle Wrapper의 핵심 사상**: 머신에 Gradle이 설치되어 있지 않아도 `./gradlew` 명령이 자동으로 정확한 Gradle 버전을 다운로드해서 사용합니다. 팀원·CI 모두 동일한 Gradle 버전을 보장합니다.

> **버전 요구사항**: Spring Boot 4.0 Gradle 플러그인은 **Gradle 8.14 이상(8.x) 또는 9.x**를 요구합니다. start.spring.io가 생성하는 프로젝트는 위처럼 wrapper를 **9.5.1**로 고정합니다. 8.14 미만 버전으로 wrapper를 만들면 `./gradlew bootRun`이 실패합니다.

> **`gradle`을 직접 호출하지 말고 항상 `./gradlew`를 쓰세요.** 호스트의 다른 Gradle 버전을 우연히 끌어오는 사고를 막을 수 있습니다.

---

## 4.6 `HelloSpringApplication.kt` — 앱 진입점

`src/main/kotlin/com/example/hellospring/HelloSpringApplication.kt`:

```kotlin
package com.example.hellospring

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class HelloSpringApplication

fun main(args: Array<String>) {
    runApplication<HelloSpringApplication>(*args)
}
```

### 4.6.1 한 줄씩 해설

**`@SpringBootApplication`** — 메타 어노테이션으로 다음 셋을 합친 것입니다.
  - `@Configuration`: 이 클래스 자체가 빈 정의를 가질 수 있음을 선언
  - `@EnableAutoConfiguration`: 클래스패스에 있는 라이브러리 기반으로 자동 설정 적용 (Spring MVC, Jackson, Tomcat 등)
  - `@ComponentScan`: **이 클래스가 위치한 패키지 이하**에서 `@Component`/`@Service`/`@Controller`/`@RestController` 등을 자동 검색
  - 자동 스캔 범위 때문에 **`HelloSpringApplication.kt`는 가장 상위 패키지에 두는 것이 관례**입니다.

**`class HelloSpringApplication`** — 빈 클래스. `@SpringBootApplication`을 붙이기 위한 호스트일 뿐, 멤버를 갖지 않습니다. 더 큰 앱에서는 여기에 `@Bean` 메서드를 둘 수도 있습니다.

**`fun main(args: Array<String>) { runApplication<HelloSpringApplication>(*args) }`** — JVM 진입점. `runApplication`은 Spring Boot의 Kotlin DSL 헬퍼로, 내부적으로 `SpringApplication.run(HelloSpringApplication::class.java, *args)`를 호출합니다. 다음을 합니다.
  1. Spring `ApplicationContext` 생성
  2. 자동 설정 적용 (내장 Tomcat 시작, MVC 설정, Jackson 등록 등)
  3. 모든 빈 인스턴스화 + 의존성 주입
  4. `CommandLineRunner` / `ApplicationRunner` 빈이 있으면 실행
  5. 8080 포트에서 listen 시작

`*args`는 Kotlin의 **스프레드 연산자**로, 명령줄 인자(`--server.port=9090` 같은 것)를 그대로 전달합니다.

---

## 4.7 `application.properties` (또는 `application.yml`)

`src/main/resources/application.properties`는 Initializr가 비어있는 채로 만들어 줍니다. 여기에 다음과 같은 설정을 추가합니다.

```properties
spring.application.name=hello-spring
server.port=8080
```

### 4.7.1 YAML로 바꾸기 (권장)

가독성이 좋아서 본 가이드는 `application.yml`을 씁니다. 빈 `application.properties`를 지우고 같은 위치에 `application.yml`을 만듭니다.

```yaml
spring:
  application:
    name: hello-spring

server:
  port: 8080

logging:
  level:
    root: INFO
    org.springframework.web: INFO
```

> **둘 다 두지 마세요.** 둘 다 있으면 Spring Boot가 둘 다 로드해서 키 중복으로 혼란이 생깁니다(우선순위는 properties → yml 순). 한 형식만 유지합니다.

### 4.7.2 자주 쓰는 설정 키 미리보기

본격적인 사용은 이후 챕터에서 다룹니다. 여기서는 카탈로그만 한번 봐둡니다.

| 키 | 의미 |
|----|------|
| `server.port` | HTTP 포트 (기본 8080) |
| `server.address` | bind 주소 (기본 모든 인터페이스 = 0.0.0.0) |
| `spring.application.name` | 앱 이름 (로그·Actuator·트레이스에 표시) |
| `logging.level.root` | 전체 로그 레벨 (기본 INFO) |
| `logging.level.<package>` | 특정 패키지/클래스의 로그 레벨 |
| `spring.profiles.active` | 활성 프로필 (`dev`, `prod` 등) |
| `spring.datasource.*` | DB 연결 설정 (06장에서 사용) |
| `spring.jpa.*` | JPA/Hibernate 설정 |

---

## 4.8 첫 `@RestController` 추가

지금 상태로 실행하면 서버는 뜨지만 어떤 경로도 매칭되지 않아 404가 나옵니다. 컨트롤러를 하나 만들어 봅시다.

`src/main/kotlin/com/example/hellospring/HelloController.kt`:

```kotlin
package com.example.hellospring

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
class HelloController {

    @GetMapping("/")
    fun root(): String = "It works!"

    @GetMapping("/hello")
    fun hello(@RequestParam(defaultValue = "world") name: String): String =
        "Hello, $name!"

    @GetMapping("/api/echo")
    fun echo(@RequestParam message: String): EchoResponse =
        EchoResponse(message = message, length = message.length)
}

data class EchoResponse(val message: String, val length: Int)
```

이 한 파일로 세 개의 엔드포인트가 추가됩니다.

| 메서드 | 경로 | 응답 |
|--------|------|------|
| GET | `/` | 평문 `"It works!"` |
| GET | `/hello?name=Alice` | 평문 `"Hello, Alice!"` |
| GET | `/api/echo?message=hi` | JSON `{"message":"hi","length":2}` |

### 4.8.1 어노테이션 해설

- `@RestController` = `@Controller` + `@ResponseBody`. 메서드 반환값이 자동으로 응답 바디로 직렬화됩니다(문자열은 그대로, 객체는 Jackson으로 JSON).
- `@GetMapping("/path")` = HTTP GET + URL 패턴. POST는 `@PostMapping`, 패치는 `@PatchMapping` ...
- `@RequestParam`: 쿼리 파라미터 바인딩. `defaultValue`로 누락 시 기본값을 줄 수 있습니다.
- `data class EchoResponse`: 응답 DTO. Jackson이 Kotlin 모듈 덕분에 자동으로 JSON으로 변환합니다.

### 4.8.2 컨트롤러가 자동 등록되는 이유

`HelloController`는 `HelloSpringApplication`과 같은 패키지(`com.example.hellospring`) 또는 그 하위에 있어야 합니다. `@SpringBootApplication`의 `@ComponentScan`이 자기 패키지 이하만 스캔하기 때문입니다. 다른 패키지로 옮기면 컨트롤러가 등록되지 않아 라우트가 동작하지 않습니다.

---

## 4.9 `HelloSpringApplicationTests.kt` — 컨텍스트 로드 테스트

`src/test/kotlin/com/example/hellospring/HelloSpringApplicationTests.kt`:

```kotlin
package com.example.hellospring

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest
class HelloSpringApplicationTests {

    @Test
    fun contextLoads() {
    }
}
```

### 4.9.1 해설

**`@SpringBootTest`** — 통합 테스트용 어노테이션. 실제 ApplicationContext를 띄워, 빈이 모두 정상적으로 생성되는지 확인합니다.

**`@Test fun contextLoads()`** — 빈 본문이지만 의미 있는 테스트입니다. 컨텍스트 부팅 자체가 실패하면 테스트가 깨지므로, "빈 등록·자동 설정·DB 연결 등이 깨져있지 않다"를 확인하는 가드 역할입니다.

> **JUnit 5 사용 주의**: 이 클래스나 메서드에 `open` 키워드가 필요 없습니다. Kotlin의 `final` 기본을 쓰지만, JUnit 5는 클래스를 인스턴스화하지 않고도 메서드를 호출할 수 있어 문제가 안 됩니다. (JUnit 4 + Mockito 시대에는 `open` 또는 allopen 플러그인의 JUnit 4 프리셋이 필요했지만 지금은 불필요)

테스트를 실행해 봅시다.

```bash
./gradlew test
```

처음엔 의존성 다운로드로 길어지지만, 두 번째부터는 빠릅니다. `BUILD SUCCESSFUL`이 보이면 OK.

---

## 4.10 `.gitignore`

Initializr가 만든 `.gitignore`는 다음을 제외합니다(요점만).

```
HELP.md                  # 자동 생성된 도움말
target/                  # Maven 사용 시 산출물
!.mvn/wrapper/maven-wrapper.jar
!**/src/main/**/target/
!**/src/test/**/target/

### STS / Eclipse / NetBeans / IntelliJ ###
.idea/, *.iml, *.iws, ...

### Gradle ###
.gradle
build/
!gradle/wrapper/gradle-wrapper.jar
!**/src/main/**/build/
!**/src/test/**/build/

### VS Code ###
.vscode/
```

핵심: **빌드 산출물(`build/`), IDE 메타데이터(`.idea/`), Gradle 캐시(`.gradle`)** 는 커밋하지 않고, **`gradle/wrapper/gradle-wrapper.jar`** 는 반드시 커밋합니다(없으면 팀원이 빌드 못 함).

---

## 4.11 빌드 및 실행

### 4.11.1 터미널에서 실행

```bash
./gradlew bootRun
```

Gradle이 컴파일 → Spring Boot 시작 → Tomcat 8080 listen 까지 한 번에 처리합니다. 첫 실행은 의존성 다운로드 때문에 1~2분 걸리고, 이후는 5~10초입니다.

성공 로그:

```
> Task :bootRun

  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/
 :: Spring Boot ::                (v4.0.7)

... INFO ... HelloSpringApplication        : Starting HelloSpringApplication using Java 21.0.x with PID 12345
... INFO ... HelloSpringApplication        : No active profile set, falling back to 1 default profile: "default"
... INFO ... o.s.b.web.embedded.tomcat.TomcatWebServer : Tomcat initialized with port 8080 (http)
... INFO ... o.apache.catalina.core.StandardService    : Starting service [Tomcat]
... INFO ... o.s.b.web.embedded.tomcat.TomcatWebServer : Tomcat started on port 8080 (http) with context path '/'
... INFO ... HelloSpringApplication        : Started HelloSpringApplication in 1.234 seconds (process running for 1.567)
```

### 4.11.2 요청 보내보기

다른 터미널에서:

```bash
curl http://localhost:8080/
# 예상 응답: It works!

curl "http://localhost:8080/hello?name=Spring"
# 예상 응답: Hello, Spring!

curl "http://localhost:8080/api/echo?message=ping"
# 예상 응답: {"message":"ping","length":4}

# 응답 헤더까지 보고 싶으면 -i 추가
curl -i "http://localhost:8080/api/echo?message=ping"
# HTTP/1.1 200
# Content-Type: application/json
# ...
# {"message":"ping","length":4}
```

종료는 `Ctrl-C`.

### 4.11.3 패키지로 실행 (운영용 fat jar)

운영 배포에서는 `bootRun`이 아니라 단일 jar를 만들어 실행합니다.

```bash
./gradlew bootJar
ls build/libs/
# 예상: hello-spring-0.0.1-SNAPSHOT.jar

java -jar build/libs/hello-spring-0.0.1-SNAPSHOT.jar
```

이 jar 하나만 있으면 어디서든(JDK 21 이상이 있는 서버라면) 실행됩니다. 09장 배포 챕터에서 자세히 다룹니다.

### 4.11.4 IntelliJ에서 열기

```bash
# 디렉토리 단위로 IntelliJ 열기
idea .
```

또는 IntelliJ → File → Open → `hello-spring` 폴더 선택 → "Open as Project". Gradle 프로젝트로 인식되면 우측 상단에 "Load Gradle Project" 알림이 뜹니다.

첫 import 후:
1. 우측 코끼리(🐘) 아이콘으로 Gradle 탭 열기 → 의존성 동기화 확인
2. `HelloSpringApplication.kt` 파일을 열고, 클래스 옆 ▶ 아이콘 또는 `main` 함수 옆 ▶ 클릭 → "Run 'HelloSpringApplicationKt'"
3. 하단 Run 패널에 동일한 Spring 배너가 뜨면 성공

> **Gradle "Build and run using"**: Settings → Build, Execution, Deployment → Build Tools → Gradle → Build and run using를 **IntelliJ IDEA**로 두면 빌드가 살짝 더 빠릅니다(개발 시). 단, Gradle과 출력이 다를 수 있어 본 가이드는 **Gradle**을 권장합니다(터미널과 동일).

---

## 4.12 포트와 호스트 설정

기본 포트(8080)가 다른 프로세스와 겹치거나 호스트를 변경하고 싶을 때 세 가지 방법이 있습니다.

### 4.12.1 명령줄 인자

```bash
./gradlew bootRun --args='--server.port=9090'
# 또는 jar로 실행할 때
java -jar build/libs/hello-spring-0.0.1-SNAPSHOT.jar --server.port=9090
```

### 4.12.2 환경 변수 (배포에서 흔함)

```bash
SERVER_PORT=9090 ./gradlew bootRun
```

Spring Boot의 **relaxed binding**이 `SERVER_PORT` 환경 변수를 자동으로 `server.port` 키와 매칭합니다.

### 4.12.3 application.yml에 고정

```yaml
server:
  port: 9090
  address: 127.0.0.1   # 외부에서 접근 못 하게 하려면
```

우선순위: **명령줄 > 환경 변수 > yml > 기본값**. 같은 키를 여러 곳에 적으면 더 우선순위 높은 게 이깁니다.

---

## 4.13 첫 통합 테스트 추가

`@SpringBootTest`로 컨텍스트만 띄우는 테스트는 했고, 이번엔 실제 HTTP 호출을 흉내내는 통합 테스트입니다. **MockMvc**가 가장 일반적입니다.

`src/test/kotlin/com/example/hellospring/HelloControllerTests.kt`:

```kotlin
package com.example.hellospring

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*

@SpringBootTest
@AutoConfigureMockMvc
class HelloControllerTests(@Autowired val mockMvc: MockMvc) {

    @Test
    fun `GET root returns It works!`() {
        mockMvc.get("/").andExpect {
            status { isOk() }
            content { string("It works!") }
        }
    }

    @Test
    fun `GET hello echoes name`() {
        mockMvc.get("/hello") {
            param("name", "Spring")
        }.andExpect {
            status { isOk() }
            content { string("Hello, Spring!") }
        }
    }

    @Test
    fun `GET api echo returns json`() {
        mockMvc.get("/api/echo") {
            param("message", "hi")
        }.andExpect {
            status { isOk() }
            jsonPath("$.message") { value("hi") }
            jsonPath("$.length") { value(2) }
        }
    }
}
```

```bash
./gradlew test
```

`HelloControllerTests > GET root returns It works!() PASSED` 같은 출력이 보이면 성공입니다.

> **참고**: 위에서 사용한 `mockMvc.get("/") { ... }.andExpect { ... }` 형태는 Spring의 **Kotlin MockMvc DSL**로, Java의 builder 패턴보다 훨씬 자연스럽게 읽힙니다. `import org.springframework.test.web.servlet.get`처럼 함수를 명시적으로 import해야 합니다.

> **Spring Boot 4.0 주의**: `@AutoConfigureMockMvc`는 4.0의 모듈화로 패키지가 `org.springframework.boot.webmvc.test.autoconfigure`로 바뀌었고, `spring-boot-starter-test`가 아니라 **`spring-boot-starter-webmvc-test`** 에 들어 있습니다. 4.3 절의 `build.gradle.kts`처럼 `testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")`가 있어야 이 테스트가 컴파일됩니다.

---

## 4.14 Spring Boot 4의 starter 이름 변경

이 챕터에서 한 가지 짚고 넘어갈 점이 있습니다. **Spring Boot 4.0이 발표되면서 starter 이름이 일부 변경**되었습니다. 학습 자료를 검색하다 보면 두 이름이 섞여 있어 헷갈릴 수 있습니다.

| 4.x 이전 (deprecated) | 4.x 새 이름 | 비고 |
|-----------------------|-------------|------|
| `spring-boot-starter-web` | **`spring-boot-starter-webmvc`** + `spring-boot-starter-jackson` | MVC와 Jackson을 분리. 본 가이드 기준 |
| `spring-boot-starter-actuator` | `spring-boot-starter-actuator` (이름 유지) | — |
| `spring-boot-starter-data-jpa` | `spring-boot-starter-data-jpa` (이름 유지) | — |
| `spring-boot-starter-security` | `spring-boot-starter-security` (이름 유지) | — |
| `spring-boot-starter-test` | `spring-boot-starter-test` (이름 유지) — 단 starter별 테스트 짝도 추가됨 (예: `spring-boot-starter-webmvc-test`) | — |
| (없음) | **`spring-boot-starter-classic`** | 4.0 이전과 동일하게 모든 인프라를 한 번에 가져오는 마이그레이션용 starter |
| (없음) | **`spring-boot-starter-opentelemetry`** | 메트릭/트레이스 OTLP 자동 구성, 신규 추가 |

### 4.14.1 왜 이렇게 바뀌었나

- Spring Boot 4.0은 **codebase modularization** 이 핵심 변경점 중 하나입니다. 70여 개의 작은 모듈로 쪼개졌고, 각 모듈은 `org.springframework.boot.<module>` 패키지로 구분됩니다.
- 결과적으로 starter도 모듈에 1:1로 정렬됩니다. `spring-boot-starter-web`처럼 여러 책임이 섞인 이름은 없어집니다.
- 구 이름(`-web`)은 **하위 호환을 위해 남아 있지만 deprecated**이며, 향후 제거 예정입니다.

### 4.14.2 그래서 어떻게 해야 하나

- **새 코드는 새 이름**(`spring-boot-starter-webmvc`)을 쓰세요.
- 인터넷의 90% 이상의 자료(특히 2025년 이전)는 구 이름을 씁니다. **둘 다 동작**하므로(deprecated일 뿐) 자료 그대로 따라해도 빌드가 깨지진 않습니다. 다만 IDE에 "deprecated" 경고가 표시됩니다.
- 마이그레이션 다리: 기존 큰 프로젝트라면 `spring-boot-starter-classic`으로 한 번에 모든 인프라를 그대로 가져온 뒤, 천천히 작은 모듈로 쪼개세요. OpenRewrite 마이그레이션 레시피도 제공됩니다.

> **본 가이드**는 처음부터 새 이름(`spring-boot-starter-webmvc` 등)을 사용합니다. 검색해서 만난 다른 코드가 `-web`이라면 그것도 동작하니 일단 따라하고, 본인 프로젝트로 옮길 때 `-webmvc`로 바꾸세요.

---

## 4.15 트러블슈팅

### 4.15.1 Port 8080 already in use

다른 프로세스가 8080을 잡고 있습니다.

```bash
lsof -iTCP:8080 -sTCP:LISTEN
# PID 확인 후
kill <PID>

# 또는 다른 포트로 실행
./gradlew bootRun --args='--server.port=9090'
```

### 4.15.2 `JAVA_HOME` 또는 toolchain 충돌

빌드가 Java 17 같은 다른 버전을 잡으면, JVM Toolchain 설정이 우선합니다(별도 작업 불필요). 그래도 명시적으로 강제하려면:

```bash
./gradlew bootRun -Dorg.gradle.java.home=$(/usr/libexec/java_home -v 21)
```

### 4.15.3 Kotlin reflect 누락 에러

```
java.lang.NoClassDefFoundError: kotlin/reflect/jvm/internal/...
```

`build.gradle.kts`에 `implementation("org.jetbrains.kotlin:kotlin-reflect")`가 있는지 확인. Initializr가 자동으로 넣어주지만, 직접 작성한 build 파일이라면 빠질 수 있습니다.

### 4.15.4 컨트롤러가 매핑되지 않음 (404)

원인 99%: **컨트롤러가 `@SpringBootApplication` 클래스의 패키지 이하에 있지 않다.** `com.example.hellospring`의 자식 패키지인지 확인하세요.

### 4.15.5 jackson-module-kotlin 누락 → 응답 JSON에 모든 필드가 null

`data class` 응답이 ` {"name":null,"age":null}` 처럼 나오면 `jackson-module-kotlin`이 없는 것입니다. Initializr는 자동으로 넣지만, 직접 작성한 build 파일이라면:

```kotlin
implementation("tools.jackson.module:jackson-module-kotlin")
```

### 4.15.6 IntelliJ가 코드 변경을 인식 못함 (빌드 후 반영 안됨)

`File → Invalidate Caches and Restart` → "Invalidate and Restart" 또는 Gradle 패널에서 🔄 새로고침.

---

## 4.16 이 챕터 요약

- Spring Initializr(브라우저, curl, `spring init` 셋 중 하나)로 프로젝트를 만들면 `build.gradle.kts`, `Application.kt`, 테스트, Wrapper가 모두 준비된다.
- `kotlin("plugin.spring")`은 Spring + Kotlin 조합에서 사실상 필수(allopen).
- `@SpringBootApplication`은 `@Configuration + @EnableAutoConfiguration + @ComponentScan`의 합성. 컨트롤러는 이 클래스의 패키지 이하에 둬야 자동 등록된다.
- Spring Boot 4.0은 starter가 모듈 단위로 재편되어 `spring-boot-starter-web` → **`spring-boot-starter-webmvc`** 가 되었다. 둘 다 동작하지만 구 이름은 deprecated.
- `./gradlew bootRun`으로 띄우고, `curl http://localhost:8080/`로 검증한다.
- `application.yml`에서 `server.port` 등을 설정하고, 명령줄 인자·환경 변수가 더 우선한다.

---

← [03. 설치 가이드](03-installation.md) | 다음 문서로 이동: **[05. 라우팅과 JSON 요청/응답 →](05-routing-content.md)**
