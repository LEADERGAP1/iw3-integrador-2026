package ar.edu.iua.iw3;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.security.SecureRandom;
import java.util.Base64;

abstract class SecurityTestSupport {
    @DynamicPropertySource
    static void testProperties(DynamicPropertyRegistry registry) {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String key = Base64.getEncoder().encodeToString(bytes);
        registry.add("app.jwt.secret", () -> key);
        registry.add("app.bootstrap.enabled", () -> "false");
        registry.add("logging.level.root", () -> "WARN");
        registry.add("debug", () -> "false");
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:security-tests;DB_CLOSE_DELAY=-1");
        registry.add("spring.datasource.driver-class-name", () -> "org.h2.Driver");
        registry.add("spring.datasource.username", () -> "sa");
        registry.add("spring.datasource.password", () -> "");
        registry.add("spring.jpa.database-platform", () -> "org.hibernate.dialect.H2Dialect");
    }
}
