package pl.com.possystem.config;

import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CorsConfigurationTest {

    private final SecurityConfig securityConfig = new SecurityConfig();

    @Test
    void parsesCommaSeparatedOriginsAndTrimsWhitespace() {
        CorsConfigurationSource source = securityConfig.corsConfigurationSource(
                "https://pos.example.test, https://admin.example.test");

        CorsConfiguration configuration = source.getCorsConfiguration(null);

        assertEquals(
                java.util.List.of("https://pos.example.test", "https://admin.example.test"),
                configuration.getAllowedOrigins());
    }

    @Test
    void rejectsConfigurationWithoutAnyOrigin() {
        assertThrows(IllegalArgumentException.class,
                () -> securityConfig.corsConfigurationSource(" , "));
    }
}
