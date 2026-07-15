# 11 — Blog API (종합 예제 2)

본문 [11장 종합 예제 2](../../docs/11-project-blog-api.md)의 골격입니다. MySQL 8.4 + User-Post-Comment-Tag 도메인 + 페이지네이션·검색·정렬.

## 본 디렉토리에 포함된 것

- `build.gradle.kts` (Spring Security + JJWT + JPA + Flyway + MySQL)
- `settings.gradle.kts`
- `BlogApiApplication.kt`
- `application.yml` / `application-dev.yml`
- `db/migration/V1` ~ `V5` (users / posts / comments / tags / post_tags)
- `compose.yaml` (MySQL 8.4)
- `.env.example`

## 추가로 작성할 코드

본문 11장의 다음 파일을 `src/main/kotlin/com/example/blogapi/` 아래 패키지별로 복사하세요.

- `auth/User.kt`, `UserRepository.kt`, `AuthDtos.kt`, `AuthController.kt` (10장과 동일)
- `post/Post.kt`, `PostRepository.kt`, `PostService.kt`, `PostController.kt`, `PostDtos.kt`
- `comment/Comment.kt`, `CommentRepository.kt`, `CommentService.kt`, `CommentController.kt`, `CommentDtos.kt`
- `tag/Tag.kt`, `PostTag.kt`, `TagRepository.kt`, `PostTagRepository.kt`, `TagController.kt`, `TagDtos.kt`
- `security/...` (10장과 동일, 패키지만 변경)
- `common/...` (10장과 동일 + Post/Comment/Forbidden 예외 추가)

## 실행

```bash
# 1) 환경 변수 설정
cp .env.example .env

# 2) JWT_SECRET 실제 값으로 교체 (필수 — 누락 시 부팅 실패)
JWT_SECRET=$(openssl rand -base64 32)

# macOS (BSD sed) — 빈 문자열 인자 ''가 필수
sed -i '' "s|^JWT_SECRET=.*|JWT_SECRET=$JWT_SECRET|" .env

# Linux (GNU sed) — 빈 문자열 인자 없음
# sed -i "s|^JWT_SECRET=.*|JWT_SECRET=$JWT_SECRET|" .env

# 3) MySQL 8.4 컨테이너 시작
docker compose up -d

# 4) DB healthy까지 대기 (60초 타임아웃)
WAIT=0
until docker compose ps db | grep -q "(healthy)"; do
    if [ $WAIT -ge 60 ]; then
        echo "MySQL이 60초 안에 healthy 되지 않음. 진단:"
        docker compose logs db
        exit 1
    fi
    echo "waiting for mysql..."
    sleep 2
    WAIT=$((WAIT + 2))
done

# 5) 환경 변수 셸에 export
set -a && source .env && set +a

# 6) Gradle Wrapper 생성 (한 번만)
gradle wrapper --gradle-version=8.14.5

# 7) 부팅
./gradlew bootRun --args='--spring.profiles.active=dev'
```

> **JWT_SECRET 누락**: `application.yml`의 `auth.jwt.secret`이 `${JWT_SECRET}`만 참조하고 기본값이 없어 부팅 실패. 10-NoteAPI README와 동일.

## 동작 검증

본문 [11.18 절](../../docs/11-project-blog-api.md#1118-수동-테스트-요약)을 그대로 따라가면 됩니다.
