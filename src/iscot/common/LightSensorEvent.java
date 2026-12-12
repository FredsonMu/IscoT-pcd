package iscot.common;

import iscot.enums.Areas;

/** Leitura de luminosidade, em lux. */
public class LightSensorEvent extends SensorEvent {

    private final double light;

    public LightSensorEvent(Areas area, double light) {
        super(area);
        this.light = light;
    }

    public double getLight() {
        return light;
    }

    @Override
    protected String getEventFields() {
        return "light=" + light;
    }
}
