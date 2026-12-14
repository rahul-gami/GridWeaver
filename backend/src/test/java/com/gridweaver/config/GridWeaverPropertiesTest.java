package com.gridweaver.config;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GridWeaverPropertiesTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @Test
    void acceptsValidPropertiesAndAppliesDefaults() {
        GridWeaverProperties props = new GridWeaverProperties("SIMULATED", null, null);

        Set<ConstraintViolation<GridWeaverProperties>> violations = validator.validate(props);
        assertThat(violations).isEmpty();
        assertThat(props.cors().allowedOrigins()).containsExactly("http://localhost:5173");
        assertThat(props.simulator().defaultDeviceCount()).isEqualTo(25);
        assertThat(props.simulator().maxDeviceCount()).isEqualTo(60_000);
    }

    @Test
    void rejectsBlankEnvironmentModeAndEmptyCorsOrigins() {
        GridWeaverProperties props = new GridWeaverProperties(
                " ",
                new GridWeaverProperties.CorsProperties(List.of()),
                new GridWeaverProperties.SimulatorProperties(10, 100, 10)
        );

        Set<ConstraintViolation<GridWeaverProperties>> violations = validator.validate(props);
        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("environmentMode", "cors.allowedOrigins");
    }

    @Test
    void rejectsMaxDeviceCountSmallerThanDefaultDeviceCount() {
        GridWeaverProperties props = new GridWeaverProperties(
                "SIMULATED",
                new GridWeaverProperties.CorsProperties(List.of("http://localhost:5173")),
                new GridWeaverProperties.SimulatorProperties(500, 100, 10)
        );

        Set<ConstraintViolation<GridWeaverProperties>> violations = validator.validate(props);
        assertThat(violations)
                .extracting(ConstraintViolation::getMessage)
                .contains("maxDeviceCount must be greater than or equal to defaultDeviceCount");
    }
}
