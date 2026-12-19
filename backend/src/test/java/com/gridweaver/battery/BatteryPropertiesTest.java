package com.gridweaver.battery;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class BatteryPropertiesTest {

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
    void documentedDefaultsAreValid() {
        BatteryProperties defaults = BatteryProperties.defaults();

        assertThat(validator.validate(defaults)).isEmpty();
        assertThat(defaults.lowBatteryPercent()).isEqualTo(10.0);
        assertThat(defaults.fullBatteryPercent()).isEqualTo(95.0);
        assertThat(defaults.overTemperatureC()).isEqualTo(60.0);
        assertThat(defaults.chargeSurplusKw()).isEqualTo(0.5);
        assertThat(defaults.dischargeDeficitKw()).isEqualTo(0.5);
    }

    @Test
    void rejectsALowThresholdThatIsNotBelowTheFullThreshold() {
        Set<ConstraintViolation<BatteryProperties>> violations =
                validator.validate(new BatteryProperties(95.0, 95.0, 60.0, 0.5, 0.5));

        assertThat(violations).hasSize(1);
        assertThat(violations.iterator().next().getMessage()).contains("lowBatteryPercent");
    }

    @Test
    void rejectsPercentagesOutsideZeroToOneHundred() {
        assertThat(validator.validate(new BatteryProperties(-1.0, 95.0, 60.0, 0.5, 0.5))).isNotEmpty();
        assertThat(validator.validate(new BatteryProperties(10.0, 101.0, 60.0, 0.5, 0.5))).isNotEmpty();
    }

    @Test
    void rejectsNegativePowerThresholds() {
        assertThat(validator.validate(new BatteryProperties(10.0, 95.0, 60.0, -0.1, 0.5))).isNotEmpty();
        assertThat(validator.validate(new BatteryProperties(10.0, 95.0, 60.0, 0.5, -0.1))).isNotEmpty();
    }

    @Test
    void rejectsAnImplausibleTemperatureLimit() {
        assertThat(validator.validate(new BatteryProperties(10.0, 95.0, 151.0, 0.5, 0.5))).isNotEmpty();
    }
}
