package com.projects.RideShare.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigTest {

    @Test
    void normalizesTrailingSlashesAndExposesRetryAfter() {
        CorsConfig corsConfig = new CorsConfig();
        ReflectionTestUtils.setField(
                corsConfig,
                "allowedOrigins",
                "https://ride-share-full-stack.vercel.app/, http://localhost:3000/ "
        );

        CorsConfigurationSource source = corsConfig.corsConfigurationSource();
        CorsConfiguration config = source.getCorsConfiguration(new MockHttpServletRequest("OPTIONS", "/auth/login"));

        assertThat(config).isNotNull();
        assertThat(config.getAllowedOrigins())
                .containsExactly("https://ride-share-full-stack.vercel.app", "http://localhost:3000");
        assertThat(config.getExposedHeaders()).contains("Retry-After");
        assertThat(config.getAllowCredentials()).isTrue();
    }
}
