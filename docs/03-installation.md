# 03. 설치 가이드 (macOS 중심)

> **이 챕터의 목표**
> - macOS에서 Spring Boot 개발에 필요한 도구를 모두 설치한다.
> - "왜 이 버전인가"를 Spring Boot 릴리즈 정책과 함께 이해한다.
> - 설치 후 빈 프로젝트로 동작 검증까지 마친다.

> **이 챕터는 macOS를 기준**으로 합니다. Linux/Windows 안내는 3.10에 짧은 포인터만 두고 본문은 macOS에 집중합니다.

---

## 3.1 시스템 요구사항 (2026-05 기준)

이 가이드는 다음 환경을 전제합니다.

| 구성요소 | 요구 버전 | 본 가이드 권장 |
|----------|-----------|----------------|
| **macOS** | 12 Monterey 이상 (IntelliJ 2026.1 기준) | macOS 14 Sonoma / 15 Sequoia / **26 Tahoe(현행 최신 안정, 2025-09 출시)** 모두 OK (다음 메이저 macOS 27은 2026 후반 예정) |
| **JDK** | 17 이상 (Spring Boot 4.0 최소). Spring Boot 4.0은 Java 26까지 호환 | **JDK 21 LTS** (Eclipse Temurin) |
| **Kotlin** | 2.2 이상 (Spring Boot 4.0 baseline) | IntelliJ가 자동 관리 — 별도 설치 불필요 |
| **Gradle** | 8.14 이상(8.x) 또는 9.x | **Gradle Wrapper 사용 → 별도 설치 불필요** (start.spring.io는 Wrapper 9.5.x 생성) |
| **IntelliJ IDEA** | 2025.3 이상 (Unified Release) | **2026.1** (현행 최신) |
| **Docker** | 최신 | **OrbStack** 또는 Docker Desktop |
| **Git** | 2.x | macOS 기본 + Homebrew |
| **하드웨어** | Apple Silicon(M1~) 또는 Intel x86_64. RAM 16 GB 권장(Spring + IntelliJ가 함께 뜨면 8 GB는 빠듯) | M 시리즈 권장 |

**공식 출처:** [Spring Boot 4.0 System Requirements](https://docs.spring.io/spring-boot/system-requirements.html), [IntelliJ IDEA 2026.1 What's New](https://www.jetbrains.com/idea/whatsnew/).

## 3.2 Spring Boot 버전·릴리즈 정책 — 자세히 보기

학습용 자료를 검색하다 보면 Spring Boot 2.7, 3.0, 3.2, 3.4, 4.0 등 여러 버전의 글이 섞여 있습니다. 어느 버전을 따라가야 할지 헷갈리지 않도록, **2026년 5월 시점의 공식 지원 정책**을 한 번 정리해두고 갑시다.

### 3.2.1 LTS는 없다

Spring Boot에는 **공식 LTS(Long-Term Support) 버전이 없습니다.** Java(JDK)나 Spring Cloud와 달리, Spring Boot는 모든 마이너 버전이 동일한 OSS 지원 기간을 갖습니다. "Spring Boot LTS는 무엇인가요?"라는 질문은 그래서 잘못된 전제를 갖습니다.

### 3.2.2 릴리즈 케이던스

- **새 마이너 버전이 6개월마다** 출시됩니다 (매년 5월·11월).
- **새 메이저 버전(예: 4.0)** 은 약 3년 주기로 출시됩니다(2.0=2018, 3.0=2022, 4.0=2025).
- 패치(`x.y.z`의 `z`)는 보통 매월 또는 보안 이슈 발생 시 부정기 출시됩니다.

### 3.2.3 지원 기간

- **OSS 지원**: 각 마이너 출시 후 **12개월간** 무료로 패치·CVE 수정 제공.
- **상용 확장 지원** (VMware Tanzu Spring Runtime 구독): 추가 13~25개월 + 메이저의 마지막 마이너에 한해 5년 추가 — 본 가이드 학습자는 신경 쓸 필요 없음.
- **메이저 단위로는 출시 후 최소 3년**의 지원 보장 (단, 그 안에서 "지원 중인 마이너"를 사용해야 함).

### 3.2.4 마이너별 OSS 지원 종료 일정 (2026-05 시점 검증)

| 마이너 | GA 시점 | OSS 지원 종료 | 상태 (2026-05 기준) |
|--------|---------|---------------|----------------------|
| 3.0 | 2022-11 | 2023-11 | 종료 |
| 3.1 | 2023-05 | 2024-05 | 종료 |
| 3.2 | 2023-11 | 2024-12 | 종료 |
| 3.3 | 2024-05 | 2025-06-30 | 종료 |
| 3.4 | 2024-11 | 2025-12-31 | 종료 |
| **3.5** | 2025-05 | **2026-06-30 종료 예정** | OSS 지원 중이지만 종료 임박 — 신규 학습 대상 X |
| **4.0** | **2025-11-20** | **2026-12-31** | **OSS 지원 중 — 본 가이드의 기준** |
| 4.1 | 2026-06-10 GA | 2027-07-31 | 최신 안정판 · 현재 start.spring.io 기본값 (본 가이드는 자료가 검증된 4.0.x 사용) |

**참고:** [endoflife.date/spring-boot](https://endoflife.date/spring-boot), [HeroDevs 2026-04 정리](https://www.herodevs.com/blog-posts/spring-boot-versions-eol-dates-and-latest-releases-april-2026).

### 3.2.5 왜 이 가이드는 4.0인가

1. **출시 기간이 충분하다**. 4.0.0 GA는 2025-11-20이고, 2026-07 기준으로 4.0.7까지 패치되어 안정도가 검증되었습니다.
2. **3.5는 곧 EOL**. 학습 시점부터 6주 뒤에 OSS 지원이 끝나는 버전을 골라봤자 곧 4.0으로 다시 옮겨야 합니다.
3. **4.0의 변경점이 학습자에게 부담이 적다**. 패키지 이동(`jakarta.*`)은 이미 3.0에서 끝났고, 4.0은 Servlet 6.1 / Jackson 3 / Spring Security 7 / JSpecify 같은 내부 업그레이드 위주라 학습 코드는 거의 동일합니다.
4. **Spring Boot 4.0은 Java 17 최소 + 26 호환**. 다양한 환경에서 동작합니다.

### 3.2.6 Java 버전 선택

Spring Boot 4.0은 **Java 17 이상**이면 동작합니다(상한선은 Java 26). 다만 운영·튜토리얼 자료들은 대부분 **Java 21 LTS**를 기준으로 잡고 있고, 다음 이유로 본 가이드도 Java 21을 권장합니다.

- **가상 스레드(Virtual Threads, Project Loom)** 가 Java 21에서 정식. Spring Boot 3.2부터 통합되어 4.0에서도 적극 활용 가능.
- **Pattern Matching**, **Record Patterns**, **Sequenced Collections** 등 Java 17~21 사이의 언어 진화가 Kotlin과 시너지가 좋음.
- **Java 21 LTS**는 장기 지원 로드맵이 확립되어 있음. Oracle JDK의 무료(NFTC) 업데이트는 2026-09에 종료되고 2031년 9월까지는 Oracle **유상** Extended Support 구간이지만, 본 가이드가 표준으로 삼는 **Eclipse Temurin(Adoptium)** 배포판은 커뮤니티 차원에서 장기 무상 패치를 별도 일정으로 제공하므로 학습·운영 모두 무료로 안전하게 쓸 수 있음.
- **Java 25**도 LTS이지만 2025-09 출시로 너무 신선해서 호환성 위험이 있어 본 가이드는 21을 권장.

> **요약**: 17이 최소, 21을 권장, 25/26도 호환됩니다. **JDK 21 Eclipse Temurin**을 본 가이드의 기준으로 사용합니다.

---

## 3.3 macOS — JDK 21 설치

JDK는 두 가지 방법 중 하나를 고르면 됩니다. **SDKMAN!** 을 권장하고, 단순함을 원하면 Homebrew를 씁니다. 두 방법을 동시에 쓰지 마세요(JAVA_HOME 충돌).

### 3.3.1 방법 A — SDKMAN! (권장)

SDKMAN!은 Java/Kotlin/Gradle 같은 JVM 도구의 **다중 버전을 관리**하는 도구입니다. 프로젝트마다 다른 JDK를 쓰는 경우(예: 회사 레거시는 Java 17, 새 프로젝트는 21) 압도적으로 편리합니다.

**설치:**

```bash
curl -s "https://get.sdkman.io" | bash
source "$HOME/.sdkman/bin/sdkman-init.sh"

# 동작 확인
sdk version
# 예상 출력: SDKMAN 5.x.x
```

> 처음 설치 후 새 터미널을 열면 `~/.zshrc` 또는 `~/.bashrc`에 SDKMAN init 라인이 자동 추가되어 있어 바로 `sdk` 명령을 쓸 수 있습니다.

**JDK 21 Temurin 설치:**

```bash
# 사용 가능한 자바 배포판 확인
sdk list java | head -50

# Eclipse Temurin 21 LTS의 가장 최근 패치 설치
# (SDKMAN에는 "21-tem" 같은 메이저 버전 별칭이 없습니다.
#  반드시 위 `sdk list java` 출력에 표시된 정확한 식별자를 쓰세요 — 패치 번호는 수시로 바뀝니다.)
sdk install java 21.0.11-tem

# 기본 JDK로 지정
sdk default java 21.0.11-tem

# 동작 확인
java -version
# 예상 출력 예: openjdk version "21.0.11" 2026-04-15 LTS  Temurin-21.0.11+10
```

**프로젝트별 JDK 고정 (선택):**

프로젝트 루트에 `.sdkmanrc` 파일을 두면 그 디렉토리에 들어갈 때 자동으로 그 JDK가 활성화됩니다.

```bash
echo "java=21.0.11-tem" > .sdkmanrc
sdk env install   # 누락된 SDK 자동 설치
```

`~/.sdkman/etc/config`에서 `sdkman_auto_env=true`로 설정해두면 자동 전환됩니다.

### 3.3.2 방법 B — Homebrew

Homebrew도 좋은 선택지입니다. 단순하지만 한 번에 한 버전의 JDK만 쓰는 데 적합합니다.

**Homebrew 설치 (없다면):**

```bash
/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"

# Apple Silicon이면 다음 줄을 ~/.zshrc에 추가하라는 안내가 나옴
echo 'eval "$(/opt/homebrew/bin/brew shellenv)"' >> ~/.zshrc
source ~/.zshrc
```

**JDK 21 Temurin 설치:**

```bash
brew install --cask temurin@21

# 동작 확인
java -version
# 예상 출력: openjdk version "21.0.11" 2026-04-15 LTS
which java
# 예상 출력: /Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home/bin/java
```

`temurin@21` cask는 `/Library/Java/JavaVirtualMachines/temurin-21.jdk`에 직접 설치되어 macOS의 표준 위치를 사용합니다(`/usr/libexec/java_home -V`로 확인 가능). 별도 심볼릭 링크 작업이 필요하지 않습니다.

### 3.3.3 JAVA_HOME 설정 (필요 시)

대부분의 도구는 JDK를 자동으로 찾지만, 일부 스크립트가 `JAVA_HOME`을 요구합니다.

```bash
# ~/.zshrc 에 추가
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export PATH="$JAVA_HOME/bin:$PATH"
```

> **SDKMAN!을 쓰면 위 작업이 필요 없습니다.** `sdk default java 21.0.11-tem` 한 번이면 SDKMAN이 자동으로 `JAVA_HOME`과 `PATH`를 관리합니다.

---

## 3.4 macOS — IntelliJ IDEA 설치

### 3.4.1 IntelliJ IDEA Unified Release (중요한 변경점)

2025년 12월 출시된 **IntelliJ IDEA 2025.3**부터 **Community Edition과 Ultimate가 단일 제품으로 통합**되었습니다. 2026년 3월에 정식 후속 버전 **IntelliJ IDEA 2026.1**이 출시되었습니다.

| 항목 | 통합 IntelliJ IDEA 2026 |
|------|---------------------------|
| Java/Kotlin 개발 | **무료** (인증·로그인 없이 사용) |
| Spring Boot 프로젝트 마법사 | **무료** (이전엔 Ultimate 전용) |
| Spring/Jakarta EE/Thymeleaf 기본 신택스 하이라이팅 | **무료** |
| DB 연결·스키마 뷰어·SQL 언어 지원 | **무료** |
| 통합 데이터 도구(Database Tools), Profiler, HTTP Client | Ultimate 구독 필요 |
| JS/TS, Python 등 추가 언어 지원 | Ultimate 구독 필요 |
| AI 기능, 클라우드 통합 | Ultimate 구독 필요 |

**이 가이드를 진행하는 데 필요한 모든 기능은 무료**입니다. 별도의 Ultimate 구독은 필요 없습니다.

**참고:** [IntelliJ IDEA Unified Release 발표](https://blog.jetbrains.com/idea/2025/12/intellij-idea-unified-release/), [What's New in 2026.1](https://www.jetbrains.com/idea/whatsnew/).

### 3.4.2 설치

**방법 A — Homebrew (권장):**

```bash
# 통합 IntelliJ IDEA 설치 (구 Ultimate cask가 통합 버전을 가져옵니다)
brew install --cask intellij-idea
```

**방법 B — JetBrains Toolbox App (다중 IDE를 함께 쓴다면):**

[JetBrains Toolbox](https://www.jetbrains.com/toolbox-app/)를 설치하면 IntelliJ IDEA, DataGrip, RustRover 등 여러 IDE를 한 곳에서 관리할 수 있습니다. 업데이트도 자동.

**방법 C — 공식 다운로드 사이트:**

브라우저에서 https://www.jetbrains.com/idea/download/ → "Apple Silicon" 또는 "Intel" 다운로드 → `.dmg` 마운트 후 Applications 폴더로 드래그.

### 3.4.3 첫 실행 후 설정

처음 열면 다음을 확인하세요.

1. **Plugins → Installed**에 다음이 활성화되어 있는지 확인 (통합 IntelliJ IDEA 2026.1에 모두 기본 포함):
   - Spring Boot
   - Kotlin
   - Gradle
   - Database (커넥션·스키마 뷰어·SQL 언어 지원이 무료 제공. 단, 통합 데이터 도구·SQL Console 일부는 Ultimate 구독 필요)
2. **Settings → Build, Execution, Deployment → Build Tools → Gradle**:
   - Gradle JVM이 `Project SDK` 또는 `21.0.11-tem`(SDKMAN 설치본)인지 확인
3. **Settings → Editor → File Encodings**: 모든 항목이 `UTF-8`인지 확인 (한글 주석·문자열이 깨지지 않도록)

### 3.4.4 라이선스(선택)

학습 목적으로는 무료 IntelliJ IDEA로 충분합니다. 더 나아가 데이터 도구나 HTTP Client가 필요하면 30일 Ultimate 트라이얼이 포함되어 있고, 학생/오픈소스 메인테이너는 무료 Ultimate 라이선스가 별도로 제공됩니다(JetBrains Education / Open Source Programs 페이지에서 신청).

---

## 3.5 macOS — Spring Boot CLI 설치 (선택)

웹 브라우저로 [Spring Initializr](https://start.spring.io/)를 쓰는 것이 가장 일반적입니다. 터미널에서 빠르게 프로젝트를 만들고 싶다면 **Spring Boot CLI**를 설치합니다.

```bash
# SDKMAN! 사용
sdk install springboot

# 동작 확인
spring --version
# 예상 출력: Spring CLI v3.5.x 또는 4.0.x

# Homebrew도 가능
brew tap spring-io/tap
brew install spring-boot
```

> Spring Boot CLI 자체의 버전은 Spring Boot 본체 버전과 살짝 다를 수 있습니다(릴리즈 주기가 별도). `spring init`은 결국 `start.spring.io` API를 호출하므로, 생성되는 프로젝트의 Spring Boot 버전은 매번 그 순간의 최신을 따라옵니다.

---

## 3.6 macOS — Docker (선택, 09장 배포 챕터에서 사용)

배포 챕터(09)에서 Docker로 컨테이너 이미지를 빌드합니다. 종합 예제(10·11)에서는 PostgreSQL/MySQL을 Docker로 띄웁니다. 따라서 둘 중 하나를 설치해두세요.

### 3.6.1 OrbStack (권장)

macOS에서는 **OrbStack**이 압도적으로 가볍고 빠릅니다(2초 시작, 유휴 시 CPU ~0.1%). Apple Silicon에서 Rosetta·VirtioFS를 활용해 Docker Desktop보다 우월한 성능을 보입니다.

- **개인 사용은 무료**, 상업 사용은 $8/월/유저
- 동일한 `docker` CLI와 100% 호환

```bash
brew install --cask orbstack
```

### 3.6.2 Docker Desktop (대안)

조직 정책상 Docker Desktop이 필요하거나 Compose UI가 친숙하면 이쪽을 씁니다.

```bash
brew install --cask docker
```

> Docker Desktop은 직원 250명 미만 + 매출 $10M 미만 회사에서는 무료, 그 이상은 유료(Pro $9/월부터). 학습용은 무료 라이선스로 충분합니다.

### 3.6.3 동작 검증

설치 후 첫 실행 시 macOS가 권한을 요구합니다(System Settings → Privacy & Security에서 허용). 그 다음:

```bash
docker run --rm hello-world
# 예상 출력 끝: Hello from Docker! ...
```

---

## 3.7 macOS — Git 및 보조 도구

### 3.7.1 Git

macOS는 Xcode Command Line Tools에 Git을 포함합니다. 없다면 다음으로 설치되도록 트리거됩니다.

```bash
xcode-select --install
git --version
# 예상 출력: git version 2.39.x (Apple Git) 또는 그 이상
```

최신 Git을 원한다면 Homebrew로:

```bash
brew install git
```

### 3.7.2 API 테스트 도구

| 도구 | 설치 | 특징 |
|------|------|------|
| **HTTPie** | `brew install httpie` | 가독성 좋은 CLI. 본 가이드의 예제는 HTTPie 또는 curl 기준 |
| **Bruno** | `brew install --cask bruno` | 오픈소스 GUI, Postman 대안. 마크다운 + 폴더 기반 |
| **Postman** | `brew install --cask postman` | 표준 GUI, 협업 기능 풍부 |
| **curl** | macOS 기본 제공 | 모든 환경에서 동일하게 동작 |

```bash
# HTTPie 빠른 테스트
http GET https://httpbin.org/get
```

### 3.7.3 DB 관리 GUI

| 도구 | 설치 | 특징 |
|------|------|------|
| **DBeaver Community** | `brew install --cask dbeaver-community` | 무료, 거의 모든 DB 지원 |
| **TablePlus** | `brew install --cask tableplus` | 깔끔한 macOS 네이티브 UI, 부분 무료 |
| **DataGrip** | (JetBrains 구독) | IntelliJ와 통합 데이터 도구 |

### 3.7.4 로컬 DB (선택)

종합 예제(10·11장)에서는 PostgreSQL/MySQL을 Docker 컨테이너로 띄우므로, 호스트에 직접 설치할 필요가 없습니다. 그래도 호스트에 설치하고 싶다면:

```bash
# PostgreSQL 17
brew install postgresql@17
brew services start postgresql@17
psql --version

# MySQL — Homebrew의 기본 'mysql'은 8.x Innovation 또는 9.x를 받아옴.
# LTS 8.4를 명시적으로 원하면 mysql@8.4 사용.
brew install mysql@8.4
brew services start mysql@8.4
mysql --version
```

> 학습 단계에서 가장 편한 DB는 **H2 (인메모리)** 입니다. 의존성만 추가하면 별도 설치 없이 바로 동작합니다(05·06장에서 사용).

---

## 3.8 첫 동작 검증 — 빈 Spring Boot 프로젝트 생성

도구가 모두 설치되었는지 확인하기 위해 빈 프로젝트로 빌드까지 돌려봅니다. 04장에서 자세히 다루므로 여기서는 가장 짧은 절차만:

### 3.8.1 Spring Initializr로 프로젝트 다운로드

방법 A (curl로 한 줄):

```bash
curl https://start.spring.io/starter.zip \
  -d type=gradle-project-kotlin \
  -d language=kotlin \
  -d bootVersion=4.0.7 \
  -d javaVersion=21 \
  -d groupId=com.example \
  -d artifactId=hello-spring \
  -d packageName=com.example.hellospring \
  -d dependencies=web \
  -o hello-spring.zip

unzip hello-spring.zip -d hello-spring
cd hello-spring
```

방법 B (Spring Boot CLI):

```bash
spring init --type=gradle-project-kotlin --language=kotlin \
  --boot-version=4.0.7 --java-version=21 \
  --group-id=com.example --artifact-id=hello-spring \
  --package-name=com.example.hellospring \
  --dependencies=web hello-spring

cd hello-spring
```

방법 C (브라우저): https://start.spring.io 에서 같은 옵션 선택 → "GENERATE" → 다운로드 → 압축 풀기.

### 3.8.2 빌드 및 실행

```bash
./gradlew bootRun
```

처음 실행 시 Gradle Wrapper가 자기 자신과 의존성을 다운로드하므로 1~2분 소요됩니다.

성공하면 다음과 비슷한 로그가 나옵니다.

```
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/
 :: Spring Boot ::               (v4.0.7)
...
... Tomcat started on port 8080 (http)
... Started HelloSpringApplication in 1.234 seconds
```

다른 터미널에서:

```bash
curl -i http://localhost:8080/
# 예상 응답: HTTP/1.1 404 ...   (라우트가 없으니 404가 정상)
curl -i http://localhost:8080/actuator/health 2>/dev/null
# (Actuator 의존성을 안 넣었으니 404가 정상)
```

종료는 터미널에서 `Ctrl-C`.

🎉 여기까지 동작하면 모든 설치가 완료된 것입니다. 04장에서 이 프로젝트의 구조를 한 줄씩 해설하고 실제 엔드포인트를 추가합니다.

---

## 3.9 zsh / 프롬프트 설정 (선택)

iTerm2 + Oh My Zsh + Powerlevel10k 등 터미널을 꾸며두면 작업이 즐겁습니다. 본 가이드의 명령어는 모두 macOS 기본 zsh에서 동작합니다.

```bash
# iTerm2
brew install --cask iterm2
```

---

## 3.10 Linux / Windows 사용자

이 가이드는 macOS 중심이지만 Linux/Windows에서도 모두 동작합니다.

### Linux (Ubuntu 22.04+ / Fedora 등)

- JDK: SDKMAN으로 동일하게 설치 (`curl -s "https://get.sdkman.io" | bash`)
- IntelliJ IDEA: [Snap](https://snapcraft.io/intellij-idea-community) 또는 [JetBrains Toolbox](https://www.jetbrains.com/toolbox-app/) 사용
- Docker: 네이티브 Linux Docker Engine — Docker Desktop이 필요 없음
- 본문의 macOS 전용 명령(`brew`, `xcode-select`)을 각 배포판 패키지 매니저(`apt`, `dnf`)로 치환

### Windows

- **WSL2(Ubuntu)** 환경을 강력 권장. WSL2 안에서 Linux 절차를 그대로 따르면 됩니다.
- 호스트 Windows에서 직접 한다면: [Adoptium](https://adoptium.net/temurin/releases/?version=21)에서 JDK 21 MSI 설치, IntelliJ IDEA Windows 빌드 설치, [Docker Desktop for Windows](https://docs.docker.com/desktop/install/windows-install/) 설치.

이후 챕터의 모든 코드와 명령은 OS 무관입니다 — 단지 셸이 `bash`/`zsh`인지 `PowerShell`인지 차이만 있습니다.

---

## 3.11 트러블슈팅

### 3.11.1 `java: command not found`

JDK는 설치됐는데 `PATH`에 없는 경우. SDKMAN을 썼다면 새 셸을 열거나 `source ~/.sdkman/bin/sdkman-init.sh`. Homebrew를 썼다면 `JAVA_HOME` 설정(3.3.3 참고).

### 3.11.2 `./gradlew: Permission denied`

```bash
chmod +x ./gradlew
./gradlew bootRun
```

### 3.11.3 `Could not resolve all dependencies` (Gradle)

네트워크/프록시 문제이거나 회사 사내망. 프록시 설정 또는 `~/.gradle/init.gradle.kts`에 사내 미러 설정. VPN 사용 환경이면 VPN을 켜고 다시 시도.

### 3.11.4 IntelliJ가 Project SDK를 찾지 못함

`File → Project Structure → Project → SDK`에서 `21.0.11-tem`(SDKMAN 설치본) 또는 `temurin-21`을 선택. 목록에 없으면 `Add SDK → JDK → /Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home` 또는 `~/.sdkman/candidates/java/current`를 추가.

### 3.11.5 Spring Boot 4.0 프로젝트가 Java 17에서만 빌드되고 21로 안 바뀜

`build.gradle.kts`에 `kotlin { jvmToolchain(21) }`이 있어야 합니다. 다음으로 강제할 수도 있습니다.

```bash
./gradlew bootRun -Dorg.gradle.java.home=$(/usr/libexec/java_home -v 21)
```

### 3.11.6 Apple Silicon에서 Docker 이미지가 amd64 의존

`docker buildx build --platform linux/amd64 ...`로 명시 빌드. 09장 배포 챕터에서 자세히 다룸.

### 3.11.7 Gradle 다운로드가 너무 느림

Gradle 첫 실행은 ~150 MB의 분배 파일을 받아오므로 회선 상태에 따라 느릴 수 있습니다. 인내심을 갖거나, `~/.gradle/init.gradle.kts`에 미러를 설정.

---

## 3.12 이 챕터 요약

- **JDK 21 LTS Eclipse Temurin**을 SDKMAN!(권장) 또는 Homebrew로 설치한다.
- **IntelliJ IDEA 2026.1**은 Community/Ultimate 통합 후 Spring Boot 마법사·DB 도구가 무료 제공된다. 학습용은 무료 사용분으로 충분.
- **Docker는 OrbStack** 권장. 표준 docker CLI와 100% 호환.
- **Spring Boot는 LTS가 없고**, 6개월 마이너 + 12개월 OSS 지원. 본 가이드는 **4.0.7**(2026-06 출시) 기준.
- 빈 프로젝트가 `./gradlew bootRun`으로 8080 포트에서 뜨면 설치 검증 완료.

---

← [02. 백엔드 기본 용어 정리](02-backend-basics.md) | 다음 문서로 이동: **[04. 첫 프로젝트 — Hello Spring →](04-first-project.md)**
