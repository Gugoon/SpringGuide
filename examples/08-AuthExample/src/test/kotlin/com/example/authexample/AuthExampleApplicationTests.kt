package com.example.authexample

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest
class AuthExampleApplicationTests {

    /**
     * 컨텍스트 로드 테스트.
     * 부팅에 JWT_SECRET 환경 변수가 필요하므로, 테스트 실행 전 다음 중 하나를 설정하세요:
     *   - 셸: export JWT_SECRET=$(openssl rand -base64 32)
     *   - IntelliJ Run Configuration → Environment variables
     *   - 또는 application.yml의 기본값(짧은 문자열)이 적용되지만 WeakKeyException 위험.
     */
    @Test
    fun contextLoads() {
    }
}
