# 04 — Hello Spring

본문 [04장](../../docs/04-first-project.md)의 코드를 한 곳에 모은 실행 프로젝트입니다.

## 실행

```bash
gradle wrapper --gradle-version=8.14.5
./gradlew bootRun
```

## 동작 검증

```bash
curl http://localhost:8080/
# It works!

curl "http://localhost:8080/hello?name=Spring"
# Hello, Spring!

curl "http://localhost:8080/api/echo?message=ping"
# {"message":"ping","length":4}
```
