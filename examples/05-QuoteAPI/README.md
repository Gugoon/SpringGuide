# 05 — Quote API

본문 [05장 라우팅과 JSON](../../docs/05-routing-content.md)의 패턴을 인메모리 저장소로 보여주는 추가 예제입니다.

DB 없이 `@RestController`, `@PathVariable`, `@RequestBody`, `@Valid`, `ProblemDetail`을 한 파일로 다룹니다.

## 실행

```bash
gradle wrapper --gradle-version=8.14.5
./gradlew bootRun
```

## 동작 검증

```bash
# 목록
curl http://localhost:8080/api/v1/quotes | jq

# 생성
curl -X POST http://localhost:8080/api/v1/quotes \
    -H "Content-Type: application/json" \
    -d '{"text":"단순함은 결국 정교함의 끝이다","author":"레오나르도 다 빈치"}'

# 검증 실패 → 400 + ProblemDetail
curl -i -X POST http://localhost:8080/api/v1/quotes \
    -H "Content-Type: application/json" \
    -d '{"text":"","author":""}'

# 단건 조회 (404 케이스)
curl -i http://localhost:8080/api/v1/quotes/00000000-0000-0000-0000-000000000000
```
