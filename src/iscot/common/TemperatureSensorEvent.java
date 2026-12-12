package iscot.common;

import iscot.enums.Areas;

/** Leitura de temperatura, em graus Celsius. */
public class TemperatureSensorEvent extends SensorEvent {

    private final double temperature;

    public TemperatureSensorEvent(Areas area, double temperature) {
        super(area);
        this.temperature = temperature;
    }

    public double getTemperature() {
        return temperature;
    }

    @Override
    protected String getEventFields() {
        return "temperature=" + temperature;
    }
}
