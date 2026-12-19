package com.gridweaver.battery;

import com.gridweaver.device.DeviceState;
import org.springframework.context.annotation.Configuration;
import org.springframework.statemachine.config.EnableStateMachineFactory;
import org.springframework.statemachine.config.EnumStateMachineConfigurerAdapter;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;

import java.util.EnumSet;

/**
 * Spring State Machine definition for a battery device.
 *
 * <p>This registers a {@code StateMachineFactory}, not one shared machine: every battery is evaluated on its own
 * machine instance restored to that battery's current state (see {@link BatteryStateMachineService}). The states
 * are the shared {@link DeviceState} values and the transitions are generated from
 * {@link BatteryTransitionTable}, so there is exactly one place where the rules are written down.</p>
 */
@Configuration
@EnableStateMachineFactory
public class BatteryStateMachineConfig extends EnumStateMachineConfigurerAdapter<DeviceState, BatteryEvent> {

    @Override
    public void configure(StateMachineStateConfigurer<DeviceState, BatteryEvent> states) throws Exception {
        states.withStates()
                .initial(DeviceState.IDLE)
                .states(EnumSet.allOf(DeviceState.class));
    }

    @Override
    public void configure(StateMachineTransitionConfigurer<DeviceState, BatteryEvent> transitions) throws Exception {
        for (BatteryTransition transition : BatteryTransitionTable.all()) {
            transitions.withExternal()
                    .source(transition.source())
                    .target(transition.target())
                    .event(transition.event());
        }
    }
}
