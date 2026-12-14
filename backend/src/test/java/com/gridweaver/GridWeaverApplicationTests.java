package com.gridweaver;

import com.gridweaver.config.GridWeaverProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class GridWeaverApplicationTests {

    @Autowired
    private Clock clock;

    @Autowired
    private GridWeaverProperties properties;

    @Autowired
    private Environment environment;

    @Test
    void contextLoadsWithUtcClockAndTestProfile() {
        assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
        assertThat(properties.environmentMode()).isEqualTo("SIMULATED");
        assertThat(properties.simulator().defaultDeviceCount()).isEqualTo(5);
        assertThat(properties.simulator().maxDeviceCount()).isEqualTo(1000);
        assertThat(environment.getProperty("spring.threads.virtual.enabled", Boolean.class))
                .isTrue();
    }
}
