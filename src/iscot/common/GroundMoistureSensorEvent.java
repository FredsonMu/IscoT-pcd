package iscot.common;

import iscot.enums.Areas;

/** Leitura da humidade do solo, em percentagem. */
public class GroundMoistureSensorEvent extends SensorEvent {

    private final double moisture;

    public GroundMoistureSensorEvent(Areas area, double moisture) {
        super(area);
        this.moisture = moisture;
    }

    public double getMoisture() {
        return moisture;
    }

    @Override
    protected String getEventFields() {
        return "moisture=" + moisture;
    }
}
