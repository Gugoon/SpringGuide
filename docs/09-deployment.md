# 09. 배포 가이드 — Docker, Railway, AWS, Ubuntu

> **이 챕터의 목표**
> - Spring Boot 앱을 컨테이너로 패키징하는 두 가지 표준 방법(Buildpacks / Multi-stage Dockerfile)을 익힌다.
> - **Railway**(가장 간단), **AWS ECS Fargate**(가장 흔한 운영), **Ubuntu + systemd**(VM 직접 운용) 세 가지 배포 시나리오를 실습한다.
> - GitHub Actions로 빌드·배포를 자동화한다.

---

## 9.1 배포 대상 선택 가이드

| 배포 대상 | 난이도 | 비용 | 추천 시나리오 |
|-----------|--------|------|---------------|
| **Railway** | ⭐ 매우 쉬움 | $5/월 hobby | 1인 개발, 학습, MVP |
| **Render** | ⭐ 쉬움 | 무료 tier 있음 | 스테이징, 사이드 프로젝트 |
| **Fly.io** | ⭐⭐ 중간 | $5~ | 글로벌 배포, 30+ 리전 필요 |
| **AWS ECS Fargate** | ⭐⭐⭐ 어려움 | 변동, 사용량 기반 | 운영, 자동 스케일링, AWS 생태계 통합 |
| **AWS App Runner** | ⭐⭐ 중간 | ECS보다 높지만 단순 | AWS에서 빠른 시작 |
| **AWS Elastic Beanstalk** | ⭐⭐ 중간 | 비교적 합리적 | 레거시, 많이 쓰지만 신규에서는 ECS 권장 |
| **Ubuntu + systemd** | ⭐⭐⭐ 어려움 | VPS 비용 ($5~) | 직접 운용, 학습용 |
| **Kubernetes** | ⭐⭐⭐⭐⭐ | 운영 복잡 | 대규모 — 본 가이드 범위 밖 |
| ~~Heroku~~ | — | 무료 tier 종료(2022) | 본 가이드는 권장하지 않음 |

본 가이드는 **Railway**(가장 친절) → **AWS ECS Fargate**(현업 표준) → **Ubuntu + systemd**(직접 운용 학습) 순서로 다룹니다.

---

## 9.2 배포 전 공통 체크리스트

배포 시작 전 반드시 확인:

- [ ] **시크릿이 코드/Git에 없는가?** `.gitignore`에 `.env`, `application-local.yml` 등이 있어야 함
- [ ] **`spring.jpa.hibernate.ddl-auto`가 운영 프로필에서 `validate` 또는 `none`인가?**
- [ ] **로깅 레벨이 운영에서 적절한가?** (`INFO` 또는 `WARN`. SQL 로그는 끔)
- [ ] **메트릭/헬스 엔드포인트가 노출되는가?** (`spring-boot-starter-actuator` 추가)
- [ ] **JVM 힙 메모리가 컨테이너 메모리보다 충분히 작은가?** (오버 헤드 ~25% 고려)
- [ ] **CORS 허용 출처가 운영 도메인을 포함하는가?**
- [ ] **JWT 시크릿이 256비트 이상이고 환경 변수로 주입되는가?**
- [ ] **DB 연결 정보가 환경 변수로 주입되는가?**
- [ ] **`build/` 산출물이 깨끗한가?** (`./gradlew clean build`)

`build.gradle.kts`에 Actuator 추가:

```kotlin
implementation("org.springframework.boot:spring-boot-starter-actuator")
```

`application.yml`:

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics    # 운영용으로 노출할 엔드포인트만 화이트리스트
  endpoint:
    health:
      show-details: when-authorized     # 인증된 요청에만 상세 표시
```

---

## 9.3 컨테이너 패키징 두 가지 방법

Spring Boot 앱을 OCI 이미지로 만드는 표준 방법 두 가지가 있습니다. **하나만 골라서 쓰면 됩니다.**

| 방법 | 장점 | 단점 |
|------|------|------|
| **A. Buildpacks (`bootBuildImage`)** | Dockerfile 불필요, 자동 최적화, 보안 패치 자동 | 커스터마이징 제한, 빌더 이미지 무거움 |
| **B. Multi-stage Dockerfile** | 완전한 제어, 가벼운 최종 이미지 | 직접 관리 부담, 가끔 깨짐 |

학습·1인 개발은 **Buildpacks**, 팀·운영·보안 정책 강한 곳은 **Dockerfile**이 일반적입니다.

---

## 9.4 방법 A — Spring Boot Buildpacks (`bootBuildImage`)

Spring Boot Gradle 플러그인이 **Cloud Native Buildpacks**(기본 [Paketo](https://paketo.io)) 를 호출해 자동으로 OCI 이미지를 빌드합니다. **Dockerfile 작성이 필요 없습니다.**

### 9.4.1 가장 단순한 사용

> **전제**: Docker(또는 OrbStack)가 실행 중이어야 합니다. `bootBuildImage`는 내부적으로 Docker 데몬에 OCI 이미지를 빌드·저장합니다. Docker가 꺼져 있으면 `Connection refused` 에러로 실패합니다.

```bash
./gradlew bootBuildImage
```

처음 실행은 빌더 이미지 다운로드로 5~10분 소요됩니다. 두 번째부터는 빠름.

빌드 결과:

```
[creator]     Successfully built image 'docker.io/library/hello-spring:0.0.1-SNAPSHOT'
```

```bash
docker images | grep hello-spring
# hello-spring   0.0.1-SNAPSHOT   ...   200MB
```

### 9.4.2 이미지 이름·태그 커스터마이징

`build.gradle.kts`:

```kotlin
import org.springframework.boot.gradle.tasks.bundling.BootBuildImage

tasks.named<BootBuildImage>("bootBuildImage") {
    imageName.set("ghcr.io/myorg/hello-spring:${project.version}")
    builder.set("paketobuildpacks/builder-jammy-base:latest")     // Ubuntu 22.04 Jammy(셸 포함) — 기본값 대신 명시적으로 선택

    environment.set(
        mapOf(
            "BP_JVM_VERSION" to "21",                 // JDK 21 사용
            "BP_NATIVE_IMAGE" to "false",             // GraalVM Native Image 사용 안 함 (true로 켜면 매우 가벼움 but 빌드 느림)
        )
    )
}
```

> Spring Boot 3.4부터 기본 빌더가 `paketobuildpacks/builder-noble-java-tiny:latest`(Ubuntu 24.04 Noble, 셸 없는 경량 이미지)로 바뀌었습니다. 위 예시처럼 `builder-jammy-base`를 명시하는 것은 셸과 더 완전한 rootfs가 필요할 때(디버깅 등)의 유효한 opt-in입니다. 아무것도 지정하지 않으면 noble-java-tiny 기본값이 쓰입니다.

### 9.4.3 레지스트리에 푸시

```kotlin
tasks.named<BootBuildImage>("bootBuildImage") {
    imageName.set("ghcr.io/myorg/hello-spring:${project.version}")
    publish.set(true)

    docker {
        publishRegistry {
            url.set("https://ghcr.io")
            username.set(System.getenv("REGISTRY_USERNAME"))
            password.set(System.getenv("REGISTRY_PASSWORD"))     // GitHub PAT 등
        }
    }
}
```

```bash
REGISTRY_USERNAME=myuser REGISTRY_PASSWORD=ghp_xxx ./gradlew bootBuildImage
```

### 9.4.4 실행

```bash
docker run -d --name hello-spring \
    -p 8080:8080 \
    -e SPRING_PROFILES_ACTIVE=prod \
    -e DB_USERNAME=... \
    -e DB_PASSWORD=... \
    -e JWT_SECRET=... \
    ghcr.io/myorg/hello-spring:0.0.1-SNAPSHOT

curl http://localhost:8080/health
```

### 9.4.5 GraalVM Native Image (선택)

`BP_NATIVE_IMAGE=true`로 두면 Buildpack이 GraalVM Native Image를 빌드합니다. 결과 이미지의 시작 시간이 **수십 ms**로 줄지만:

- 빌드가 매우 느림 (10~30분)
- 리플렉션·동적 프록시 호환에 추가 작업 필요
- 일부 라이브러리는 미지원

학습 단계에서는 끄세요. AWS Lambda 등 콜드 스타트가 중요한 환경에서만 검토.

---

## 9.5 방법 B — Multi-stage Dockerfile

직접 Dockerfile을 작성하는 방법. 더 가볍고 빠른 빌드가 가능합니다.

### 9.5.1 Layered Jar의 사상

Spring Boot 2.3부터 **layered jar**가 기본입니다. fat jar 안의 내용을 변경 빈도에 따라 4개 레이어로 분리:

```
1. dependencies/           ← 거의 변경 없음 (외부 라이브러리)
2. spring-boot-loader/     ← 거의 변경 없음 (Spring Boot 부트스트랩)
3. snapshot-dependencies/  ← 가끔 변경 (SNAPSHOT)
4. application/            ← 매번 변경 (내 코드)
```

각 레이어가 별도 Docker 레이어가 되면 코드만 바꿨을 때 1·2·3 레이어는 캐시 hit. 의존성 다운로드(보통 80MB+)를 매번 안 해도 됨.

### 9.5.2 Dockerfile 작성

프로젝트 루트의 `Dockerfile`:

```dockerfile
# ============================
# Stage 1 — Build
# ============================
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Gradle Wrapper와 빌드 스크립트만 먼저 복사 → 의존성 다운로드 캐시
COPY gradlew .
COPY gradle gradle
COPY build.gradle.kts settings.gradle.kts ./

RUN chmod +x gradlew && ./gradlew dependencies --no-daemon || true

# 소스 복사 후 빌드
COPY src src
RUN ./gradlew bootJar --no-daemon

# ============================
# Stage 2 — Layer extraction
# ============================
FROM eclipse-temurin:21-jdk AS layers
WORKDIR /app

COPY --from=build /workspace/build/libs/*.jar app.jar

# Spring Boot 3.2+의 새 jarmode (이전 layertools 대체)
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher

# ============================
# Stage 3 — Run
# ============================
FROM eclipse-temurin:21-jre AS runtime

# 비root 사용자
RUN groupadd -r spring && useradd -r -g spring spring

WORKDIR /app

# 변경 빈도가 낮은 레이어부터 복사 (Docker 캐시 효율 ↑)
COPY --from=layers /app/app/dependencies/         ./
COPY --from=layers /app/app/spring-boot-loader/   ./
COPY --from=layers /app/app/snapshot-dependencies/ ./
COPY --from=layers /app/app/application/          ./

USER spring

EXPOSE 8080

# JVM 옵션은 환경 변수로
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -Djava.security.egd=file:/dev/./urandom"

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
```

### 9.5.3 한 줄씩 해설

- **3단계 빌드**: build (JDK) → layers (추출) → runtime (JRE-only)
- **`eclipse-temurin:21-jdk`** vs **`eclipse-temurin:21-jre`**: 빌드는 JDK 필요, 실행은 JRE만으로 충분 → **이미지 크기 ~50% 절감**
- **`./gradlew dependencies --no-daemon || true`**: 의존성 다운로드만 먼저 → 다음 빌드부터 이 레이어 캐시
- **`java -Djarmode=tools -jar app.jar extract --layers --launcher`**: Spring Boot 3.2+의 새 jarmode. 이전의 `Djarmode=layertools`도 동작하지만 deprecated되어 더 이상 권장되지 않음
- **`ENTRYPOINT`에 `-jar`가 없는 이유**: 레이어를 추출해 `/app` 아래에 펼쳐 넣었으므로 `app.jar` 파일 자체는 런타임 스테이지에 존재하지 않습니다. 펼쳐진 레이아웃은 `JarLauncher` 클래스를 직접 실행해 구동합니다(`-jar app.jar` 사용 시 `Unable to access jarfile` 에러).
- **비root 사용자(`spring`)**: 보안 best practice
- **`MaxRAMPercentage=75.0`**: 컨테이너 메모리의 75%를 힙으로 사용 (오버헤드 25% 여유)
- **`G1GC`**: Java 9+ 기본 GC, 대부분의 워크로드에 적절

### 9.5.4 `.dockerignore`

프로젝트 루트의 `.dockerignore`:

```
# 빌드 산출물 (Dockerfile이 직접 빌드)
build/
out/
.gradle/

# IDE
.idea/
.vscode/
*.iml

# OS / VCS
.git/
.gitignore
.DS_Store

# 비밀
.env
.env.*
application-local.yml
**/secrets/

# 기타
*.log
README.md
docs/
```

> **`.env`나 시크릿 파일을 `.dockerignore`에 반드시 넣으세요.** 안 그러면 빌드 컨텍스트에 포함되어 이미지에 박힐 수 있습니다.

### 9.5.5 빌드와 실행

```bash
docker build -t hello-spring:latest .
docker run -d --name hello-spring \
    -p 8080:8080 \
    -e SPRING_PROFILES_ACTIVE=prod \
    -e DB_PASSWORD=... \
    -e JWT_SECRET=... \
    hello-spring:latest

docker logs -f hello-spring
```

---

## 9.6 docker-compose.yml — 앱 + DB 한 번에

개발 시 또는 단순 단일 서버 배포에서 유용합니다.

`compose.yaml` (Docker Compose v2 표준 파일명):

```yaml
services:
  db:
    image: postgres:17
    restart: unless-stopped
    environment:
      POSTGRES_USER: ${DB_USERNAME}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
      POSTGRES_DB: ${DB_NAME}
    volumes:
      - pgdata:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U $${POSTGRES_USER}"]
      interval: 5s
      timeout: 5s
      retries: 5

  app:
    build: .
    restart: unless-stopped
    depends_on:
      db:
        condition: service_healthy
    environment:
      SPRING_PROFILES_ACTIVE: prod
      SPRING_DATASOURCE_URL: jdbc:postgresql://db:5432/${DB_NAME}
      SPRING_DATASOURCE_USERNAME: ${DB_USERNAME}
      SPRING_DATASOURCE_PASSWORD: ${DB_PASSWORD}
      JWT_SECRET: ${JWT_SECRET}
    ports:
      - "8080:8080"

volumes:
  pgdata:
```

`.env` (Git 제외):

```
DB_USERNAME=myapp
DB_PASSWORD=very-secret-pass
DB_NAME=myapp
JWT_SECRET=x9PqL5cZ8vH3kT4mN7bV2wQ1Y6sR9oUi8aF0gE3jD5p=
```

```bash
docker compose up -d
docker compose logs -f app
docker compose down                 # 컨테이너 제거 (볼륨 유지)
docker compose down -v              # 볼륨까지 제거 (DB 초기화)
```

> **`depends_on: condition: service_healthy`** 가 매우 중요합니다. DB가 healthy해질 때까지 앱이 기다리도록 합니다. 단순 `depends_on`만 쓰면 컨테이너가 떴다는 사실만 보장 — DB가 준비되기 전에 앱이 연결을 시도해 실패할 수 있습니다.

---

## 9.7 Railway 배포

[Railway](https://railway.app)는 **Heroku 무료 종료 후 가장 흔한 대체 PaaS**입니다. GitHub 푸시만으로 자동 배포되며, Spring Boot를 자동 인식합니다.

### 9.7.1 Railway CLI 설치 (선택)

```bash
brew install railway
railway login
```

### 9.7.2 GitHub 기반 자동 배포 (권장)

1. https://railway.app → New Project → "Deploy from GitHub Repo" → 저장소 선택
2. Railway가 `Dockerfile`을 발견하면 그걸로 빌드, 없으면 Java buildpack 자동 선택
3. **Variables** 탭에서 환경 변수 추가:
   - `JWT_SECRET=...`
   - `SPRING_PROFILES_ACTIVE=prod`
   - `JAVA_OPTS=-XX:MaxRAMPercentage=75.0`
4. **Add Service → Database → PostgreSQL** 클릭. PostgreSQL 서비스에 `DATABASE_URL`, `PGHOST`, `PGUSER` 등이 정의됩니다.
   - **주의**: Railway는 더 이상 DB 자격 증명을 다른 서비스에 자동 주입하지 않습니다(플러그인 변수 자동 주입은 deprecated). 앱 서비스의 **Variables** 탭에서 참조 변수(reference variables)를 명시적으로 추가해야 합니다:
     ```
     PGHOST=${{Postgres.PGHOST}}
     PGPORT=${{Postgres.PGPORT}}
     PGUSER=${{Postgres.PGUSER}}
     PGPASSWORD=${{Postgres.PGPASSWORD}}
     PGDATABASE=${{Postgres.PGDATABASE}}
     ```
     (`Postgres`는 실제 PostgreSQL 서비스 이름으로 대체.) 이 참조를 추가하지 않으면 `${PGHOST}` 등이 해석되지 않아 앱이 기동에 실패합니다.
5. Settings → Networking에서 **Generate Domain** 클릭 → `xxx.up.railway.app` 도메인 발급
6. 다음 push가 일어나면 자동 빌드·배포

### 9.7.3 Railway가 주입하는 환경 변수 활용

PostgreSQL 서비스에는 다음 변수들이 정의됩니다(단, 앞서 설명했듯 앱 서비스에서 `${{Postgres.*}}` 참조 변수로 명시적으로 끌어와야 합니다).

```
DATABASE_URL=postgres://user:pass@host:5432/dbname
PGHOST=host
PGPORT=5432
PGUSER=user
PGPASSWORD=pass
PGDATABASE=dbname
```

`application-prod.yml`:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://${PGHOST}:${PGPORT}/${PGDATABASE}
    username: ${PGUSER}
    password: ${PGPASSWORD}
  jpa:
    hibernate:
      ddl-auto: validate
    database-platform: org.hibernate.dialect.PostgreSQLDialect
```

> **주의**: Railway의 `DATABASE_URL`은 `postgres://...` 형식이지만 Java JDBC는 `jdbc:postgresql://...` 형식이 필요합니다. 위처럼 분리된 변수(`PGHOST` 등)를 조합하는 게 안전합니다.

### 9.7.4 Railway가 주입하는 PORT

Railway는 `PORT` 환경 변수를 내려보냅니다. 하지만 Spring Boot의 relaxed binding은 정규 형태인 `SERVER_PORT`만 `server.port`에 바인딩하며, 맨 `PORT` 변수는 `server.port`로 매핑되지 **않습니다**. 따라서 명시적으로 설정해야 합니다. `application-prod.yml`에 다음을 추가하세요.

```yaml
server:
  port: ${PORT:8080}   # Railway가 내려보내는 PORT 사용, 없으면 8080
  address: 0.0.0.0     # 모든 인터페이스에 바인딩
```

(또는 Railway Variables에 `SERVER_PORT`를 직접 지정.) 이 설정이 없으면 앱은 기본 8080에서 리스닝하는데 Railway는 `$PORT`로 헬스체크·라우팅하므로 `Application failed to respond` 오류가 납니다.

### 9.7.5 비용

- **Hobby Plan**: $5/월 (사용량 기반 $5 크레딧 포함)
- 작은 Spring Boot 앱 + 작은 PostgreSQL은 보통 $5~10/월 범위

---

## 9.8 AWS ECS Fargate 배포 (개요)

운영 환경의 표준. 인프라 관리 없이 컨테이너만 실행됩니다.

### 9.8.1 큰 그림

```
GitHub Actions
    ↓ (build & push image)
Amazon ECR (Container Registry)
    ↓
ECS Fargate Service ← Application Load Balancer ← Route53 도메인
    ↓
RDS PostgreSQL
    ↓
AWS Secrets Manager (DB·JWT 시크릿)
```

### 9.8.2 핵심 단계

1. **ECR 리포지토리 생성**:
   ```bash
   aws ecr create-repository --repository-name myapp --region ap-northeast-2
   ```

2. **이미지 빌드·푸시** (GitHub Actions에서 자동화 권장):
   ```bash
   aws ecr get-login-password --region ap-northeast-2 | \
       docker login --username AWS --password-stdin 123456789012.dkr.ecr.ap-northeast-2.amazonaws.com

   docker build -t myapp:v1 .
   docker tag myapp:v1 123456789012.dkr.ecr.ap-northeast-2.amazonaws.com/myapp:v1
   docker push 123456789012.dkr.ecr.ap-northeast-2.amazonaws.com/myapp:v1
   ```

3. **Task Definition 작성** (CPU·메모리·환경 변수·시크릿):
   - CPU: 0.5 vCPU
   - 메모리: 1024 MB
   - 컨테이너: ECR 이미지 URI
   - 환경 변수에 `SPRING_PROFILES_ACTIVE=prod`
   - 시크릿은 **AWS Secrets Manager**에서 주입 (`secretsmanager:secret-name`)

4. **ECS Service 생성**: Fargate 시작 유형, 원하는 작업 수 2개, ALB 연결

5. **ALB 생성**: HTTPS(443) 리스너 + ACM 인증서, Target Group이 ECS Service를 가리킴

6. **RDS PostgreSQL 생성**: t4g.micro부터, VPC는 ECS와 동일

7. **Route53**: `api.myapp.com` → ALB

상세 단계는 분량 문제로 본 가이드 범위를 넘어섭니다. AWS의 [ECS 시작하기 — Spring Boot](https://docs.aws.amazon.com/prescriptive-guidance/latest/patterns/deploy-java-microservices-on-amazon-ecs-using-aws-fargate.html) 가이드를 참고하세요.

### 9.8.3 더 단순한 옵션 — AWS App Runner

App Runner는 ECS Fargate의 단순 버전으로, 단계가 줄어들지만 비용이 약간 비쌉니다(인스턴스 + 요청 비용). 사이드 프로젝트는 App Runner, 본격 운영은 ECS Fargate가 권장 패턴.

---

## 9.9 Ubuntu + systemd 배포 (직접 운용)

VPS(예: AWS EC2, DigitalOcean Droplet, Linode)에 직접 배포합니다.

### 9.9.1 서버 준비 (Ubuntu 22.04+)

```bash
# JDK 21 설치
sudo apt update
sudo apt install -y openjdk-21-jre-headless

# 전용 사용자
sudo useradd -r -m -U -d /opt/myapp -s /bin/false myapp
```

### 9.9.2 jar 배포

로컬에서:

```bash
./gradlew bootJar
scp build/libs/myapp-0.0.1-SNAPSHOT.jar user@server:/tmp/myapp.jar
```

서버에서:

```bash
sudo mkdir -p /opt/myapp
sudo mv /tmp/myapp.jar /opt/myapp/myapp.jar
sudo chown -R myapp:myapp /opt/myapp
```

### 9.9.3 systemd 서비스

`/etc/systemd/system/myapp.service`:

```ini
[Unit]
Description=MyApp Spring Boot Service
After=network.target

[Service]
Type=simple
User=myapp
WorkingDirectory=/opt/myapp
EnvironmentFile=/opt/myapp/myapp.env
ExecStart=/usr/bin/java -XX:MaxRAMPercentage=75.0 -jar /opt/myapp/myapp.jar
Restart=on-failure
RestartSec=10
SuccessExitStatus=143

[Install]
WantedBy=multi-user.target
```

`/opt/myapp/myapp.env` (시크릿, 660 권한):

```
SPRING_PROFILES_ACTIVE=prod
JWT_SECRET=...
DB_USERNAME=...
DB_PASSWORD=...
```

```bash
sudo chmod 660 /opt/myapp/myapp.env
sudo chown myapp:myapp /opt/myapp/myapp.env

sudo systemctl daemon-reload
sudo systemctl enable myapp
sudo systemctl start myapp

# 로그
sudo journalctl -u myapp -f
```

### 9.9.4 Nginx 리버스 프록시 + Let's Encrypt

```bash
sudo apt install -y nginx certbot python3-certbot-nginx

# 첫 HTTP-only 설정
sudo tee /etc/nginx/sites-available/myapp <<'EOF'
server {
    listen 80;
    server_name api.myapp.com;

    location / {
        proxy_pass http://localhost:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
EOF
sudo ln -s /etc/nginx/sites-available/myapp /etc/nginx/sites-enabled/
sudo nginx -t && sudo systemctl reload nginx

# Let's Encrypt 인증서 자동 발급 + Nginx 설정 자동 수정
sudo certbot --nginx -d api.myapp.com
```

### 9.9.5 X-Forwarded-Proto 인식

리버스 프록시 뒤에 있을 때 Spring이 원래 프로토콜·호스트를 인식하도록:

`application-prod.yml`:

```yaml
server:
  forward-headers-strategy: framework      # X-Forwarded-* 헤더를 자동 적용
```

이 한 줄이 없으면 `ResponseEntity.created(URI.create(...))` 같은 응답이 `http://internal:8080/...`처럼 내부 주소를 노출할 수 있습니다.

---

## 9.10 GitHub Actions CI/CD

저장소의 `.github/workflows/deploy.yml`:

```yaml
name: build and deploy

on:
  push:
    branches: [ main ]

jobs:
  build:
    runs-on: ubuntu-latest
    permissions:
      contents: read
      packages: write        # GITHUB_TOKEN이 GHCR에 push하려면 필요 (기본은 read-only)

    steps:
      - uses: actions/checkout@v4

      - name: Set up JDK 21
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 21

      - name: Cache Gradle
        uses: gradle/actions/setup-gradle@v3

      - name: Run tests
        run: ./gradlew test

      - name: Build jar
        run: ./gradlew bootJar

      - name: Log in to GHCR
        uses: docker/login-action@v4
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}

      - name: Build and push Docker image (GHCR)
        uses: docker/build-push-action@v7
        with:
          context: .
          push: true
          tags: |
            ghcr.io/${{ github.repository_owner }}/myapp:latest
            ghcr.io/${{ github.repository_owner }}/myapp:${{ github.sha }}
```

이 워크플로는 push마다:
1. JDK 21 설치
2. Gradle 캐시
3. 테스트 실행 (실패 시 워크플로 중단)
4. fat jar 빌드
5. Docker 이미지 빌드 + GitHub Container Registry 푸시

이미지가 ghcr.io/<owner>/myapp:latest로 올라간 뒤, Railway/AWS/Ubuntu의 자체 메커니즘이 새 이미지를 가져갑니다.

---

## 9.11 환경별 설정과 시크릿 관리

### 9.11.1 프로필 분리

```
src/main/resources/
├── application.yml              # 공통 기본값
├── application-dev.yml          # 개발 (H2, show-sql, INFO)
├── application-prod.yml         # 운영 (PostgreSQL, validate, WARN)
└── application-local.yml        # 로컬 .gitignore에 추가 — 개인 비밀
```

### 9.11.2 시크릿 주입 우선순위

Spring Boot의 실제 외부화 설정(externalized config) 우선순위는 **높은 것부터 낮은 것** 순으로 다음과 같습니다.

```
1. 명령줄 인자              ← --jwt.secret=...        (가장 높음)
2. 시스템 프로퍼티(-D)       ← -Djwt.secret=...
3. OS 환경 변수             ← Railway Variables, ECS Task Definition
4. 외부 application.yml     ← jar 밖, 같은 디렉토리 (프로필별 포함)
5. 임베디드 application.yml  ← jar 안 (코드 내, 가장 낮음)
```

즉 **명령줄 인자가 환경 변수보다 우선순위가 높습니다**(그 반대가 아님).

> **CI/CD 시크릿은 별도**: GitHub Actions Secrets, AWS Secrets Manager는 그 자체로 Spring의 프로퍼티 소스가 아닙니다. 빌드/배포 파이프라인이 이 값들을 런타임 **환경 변수**(위 3번)로 전달해 주는 것이며, 위 우선순위 목록에 직접 들어가지 않습니다.

### 9.11.3 운영 권장

- **로컬**: `application-local.yml` + IntelliJ Run Configuration 환경 변수
- **CI**: GitHub Actions Secrets (`secrets.JWT_SECRET`)
- **운영**: 클라우드 시크릿 매니저 (AWS Secrets Manager, GCP Secret Manager, HashiCorp Vault)

코드/Git에 시크릿을 절대 두지 마세요. 한번이라도 들어가면 즉시 회전(rotate)해야 합니다.

---

## 9.12 모니터링과 로깅

### 9.12.1 Actuator

`spring-boot-starter-actuator`만 추가하면 다음 엔드포인트가 활성화됩니다(노출 화이트리스트는 `application.yml` 설정).

| 엔드포인트 | 용도 |
|------------|------|
| `/actuator/health` | 헬스 체크. `UP`/`DOWN`/`OUT_OF_SERVICE` |
| `/actuator/info` | 빌드 정보, Git 커밋 (info contributor 추가 시) |
| `/actuator/metrics` | JVM 메모리, GC, HTTP 요청 메트릭 |
| `/actuator/prometheus` | Prometheus 형식 노출 (별도 의존성 `micrometer-registry-prometheus`) |
| `/actuator/loggers` | 런타임 로그 레벨 조회·변경 |

### 9.12.2 로그를 stdout으로

컨테이너 환경에서는 **로그를 파일이 아닌 stdout/stderr**로 보내는 것이 표준(12-Factor App). Spring Boot의 기본 Logback은 이미 콘솔 출력. 컨테이너 런타임이 stdout을 잡아서 외부 로그 시스템(CloudWatch, Datadog, Grafana Loki)으로 전달.

```yaml
logging:
  level:
    root: INFO
    com.example: INFO
  pattern:
    console: '{"time":"%d{yyyy-MM-dd HH:mm:ss.SSS}","level":"%-5level","thread":"%thread","logger":"%logger{36}","message":"%msg","traceId":"%X{traceId:-}","spanId":"%X{spanId:-}"}%n'
```

> 위 JSON 패턴은 운영용 구조화 로깅 예. 개발에서는 사람이 읽기 쉬운 기본 패턴이 더 편합니다.

### 9.12.3 OpenTelemetry (선택)

Spring Boot 4.0의 새 starter:

```kotlin
implementation("org.springframework.boot:spring-boot-starter-opentelemetry")
```

이 한 줄로 트레이스·메트릭이 OTLP 형식으로 자동 export 됩니다. 수신 백엔드만 설정하면 분산 추적 가능.

---

## 9.13 트러블슈팅

### 9.13.1 컨테이너가 OOMKilled

JVM 힙이 컨테이너 메모리를 넘은 것. `-XX:MaxRAMPercentage=75.0`(기본 25%)로 명시. 또는 컨테이너 메모리를 늘림.

### 9.13.2 첫 요청이 매우 느림

JVM warm-up 때문. **Class Data Sharing (CDS)** 또는 **AOT**로 개선 가능합니다. 단, 이 둘은 서로 다른 최적화입니다.

- **CDS (Spring Boot 3.3+)**: 클래스 로딩을 미리 저장한 아카이브를 사용합니다. `-Dspring.aot.enabled=true`는 CDS 아카이브를 만들지 **않습니다**(그건 AOT 컨텍스트 초기화 코드 생성 플래그). CDS는 다음 3단계로 준비합니다.
  ```bash
  # 1) jar 펼치기
  java -Djarmode=tools -jar app.jar extract --destination application
  # 2) 훈련 실행 → 아카이브 생성
  java -XX:ArchiveClassesAtExit=application.jsa -Dspring.context.exit=onRefresh \
      -jar application/app.jar
  # 3) 아카이브를 사용해 기동
  java -XX:SharedArchiveFile=application.jsa -jar application/app.jar
  ```
  Buildpacks를 쓴다면 `BP_JVM_CDS_ENABLED=true` 하나로 위 과정을 대신할 수 있습니다. (Spring Boot 4는 추가로 JVM AOT 캐시도 지원.)
- **AOT (`-Dspring.aot.enabled=true`)**: 애플리케이션 컨텍스트 초기화 코드를 빌드 시점에 생성해 기동을 앞당기는 별개의 최적화입니다.

### 9.13.3 Railway 빌드가 timeout

Gradle 의존성 다운로드가 느릴 때. `Dockerfile`에 의존성 캐시 단계를 추가하거나, GitHub Actions에서 빌드한 이미지를 푸시·Railway는 거기서 pull만 하도록 분리.

### 9.13.4 ALB Health check 실패

ALB는 기본 `/`에 GET을 보내는데 200이 안 나오면 unhealthy로 판정. ALB Target Group의 Health Check Path를 `/actuator/health`로 변경.

### 9.13.5 RDS 연결 timeout

VPC/Security Group 설정. ECS Service의 SG가 RDS의 SG로 인바운드 5432 허용해야 함.

### 9.13.6 시간대 차이

서버 컨테이너의 timezone이 UTC인데 DB는 KST면 `LocalDateTime`이 어긋남. JVM에서:

```dockerfile
ENV TZ=Asia/Seoul
```

또는 코드 단에서 `Instant`/`OffsetDateTime`으로 통일(권장). DB와 앱 모두 UTC 저장 + 클라이언트가 표시 시점에 변환이 가장 안전한 패턴.

---

## 9.14 이 챕터 요약

- 컨테이너 패키징은 **`bootBuildImage`**(Buildpacks, 단순) 또는 **multi-stage Dockerfile**(제어 강력) 둘 중 하나.
- 학습·MVP는 **Railway**가 가장 친절. GitHub push만으로 자동 배포.
- 운영은 **AWS ECS Fargate**가 표준. ECR + Task Definition + ALB + RDS 조합.
- VPS 직접 운용은 **systemd + Nginx + Let's Encrypt**. `EnvironmentFile=`로 시크릿 주입.
- 시크릿은 절대 코드/Git에 두지 말고, 환경 변수 또는 클라우드 시크릿 매니저 사용.
- Actuator + 구조화 로깅 + OpenTelemetry로 운영 가시성 확보.
- 컨테이너 환경에선 `-XX:MaxRAMPercentage=75.0`, 리버스 프록시 뒤에선 `forward-headers-strategy: framework` 필수.

---

← [08. 인증](08-authentication.md) | 다음 문서로 이동: **[10. 종합 예제 1 — Note API →](10-project-note-api.md)**
