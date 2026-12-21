package com.gridweaver.device;

import com.gridweaver.common.ApiErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class DeviceIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void seededDevicesAreQueryableEndToEnd() {
        ResponseEntity<DeviceListResponse> allResponse =
                restTemplate.getForEntity("/api/devices", DeviceListResponse.class);
        assertThat(allResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(allResponse.getBody()).isNotNull();
        assertThat(allResponse.getBody().dataMode()).isEqualTo("SIMULATED");
        assertThat(allResponse.getBody().total()).isEqualTo(24);
        assertThat(allResponse.getBody().devices()).hasSize(24);

        ResponseEntity<DeviceDetailResponse> detailResponse =
                restTemplate.getForEntity("/api/devices/battery-zone-a-001", DeviceDetailResponse.class);
        assertThat(detailResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(detailResponse.getBody()).isNotNull();
        assertThat(detailResponse.getBody().device().zoneId()).isEqualTo("zone-a");
        assertThat(detailResponse.getBody().status().currentState()).isEqualTo(DeviceState.DISCHARGING);

        ResponseEntity<ApiErrorResponse> notFoundResponse =
                restTemplate.getForEntity("/api/devices/missing-device", ApiErrorResponse.class);
        assertThat(notFoundResponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(notFoundResponse.getBody()).isNotNull();
        assertThat(notFoundResponse.getBody().status()).isEqualTo(404);
    }
}
