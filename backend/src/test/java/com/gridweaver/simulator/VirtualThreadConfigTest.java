
package com.gridweaver.simulator;

import com.gridweaver.config.VirtualThreadConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VirtualThreadConfigTest {

    @Test
    void createsVirtualThreadPerTaskExecutor() throws Exception {
        try (var executor = new VirtualThreadConfig().deviceVirtualThreadExecutor()) {
            boolean virtual = executor.submit(
                    () -> Thread.currentThread().isVirtual()
            ).get();

            assertThat(virtual).isTrue();
        }
    }
}
