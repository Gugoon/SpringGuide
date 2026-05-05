package com.example.noteapi

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ActiveProfiles

/**
 * 컨텍스트 로드 테스트.
 *
 * 실행 전 준비:
 *   1. PostgreSQL 컨테이너 실행: `docker compose up -d db`
 *   2. JWT_SECRET 환경 변수 설정: `export JWT_SECRET=$(openssl rand -base64 32)`
 *   3. .env에 DB_USERNAME/PASSWORD/NAME 셸에 export 또는 IntelliJ env에 추가
 *
 * 운영 코드에서는 Testcontainers(`org.testcontainers:postgresql`)로 DB를 자동 띄우는 것이 표준입니다(12장 12.12.1 참고).
 */
@SpringBootTest
@ActiveProfiles("dev")
class NoteApiApplicationTests {

    @Test
    fun contextLoads() {
    }
}
