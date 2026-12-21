package com.gridweaver.battery;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.AssertTrue;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Configurable guard thresholds for battery state decisions ({@code gridweaver.battery.*}).
 *
 * <p>Day 8 defines and validates the thresholds; Day 9 applies them to telemetry-driven decisions. All values are
 * for the simulated environment.</p>
 *
 * @param lowBatteryPercent     at or below this charge, discharging must stop (percent)
 * @param fullBatteryPercent    at or above this charge, charging must stop (percent)
 * @param overTemperatureC      above this temperature a fault is raised (degrees Celsius)
 * @param chargeSurplusKw       minimum generation surplus before charging may start (kW)
 * @param dischargeDeficitKw    minimum demand deficit before discharging may start (kW)
 */
@Validated
@ConfigurationProperties(prefix = "gridweaver.battery")
public record BatteryProperties(
        @DefaultValue("10.0") @DecimalMin("0.0") @DecimalMax("100.0") double lowBatteryPercent,
        @DefaultValue("95.0") @DecimalMin("0.0") @DecimalMax("100.0") double fullBatteryPercent,
        @DefaultValue("60.0") @DecimalMin("-50.0") @DecimalMax("150.0") double overTemperatureC,
        @DefaultValue("0.5") @DecimalMin("0.0") double chargeSurplusKw,
        @DefaultValue("0.5") @DecimalMin("0.0") double dischargeDeficitKw
) {

    /** The documented defaults, for code and tests that are not built by Spring. */
    public static BatteryProperties defaults() {
        return new BatteryProperties(10.0, 95.0, 60.0, 0.5, 0.5);
    }

    @AssertTrue(message = "lowBatteryPercent must be lower than fullBatteryPercent")
    public boolean isChargeBandValid() {
        return lowBatteryPercent < fullBatteryPercent;
    }
}
