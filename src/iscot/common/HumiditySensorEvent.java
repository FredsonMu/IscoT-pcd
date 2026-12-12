package iscot.common;

import iscot.enums.Areas;

/** Leitura da humidade do ar, em percentagem. */
public class HumiditySensorEvent extends SensorEvent {

    private final double humidity;

    public HumiditySensorEvent(Areas area, double humidity) {
        super(area);
        this.humidity = humidity;
    }

    public double getHumidity() {
        return humidity;
    }

    @Override
    protected String getEventFields() {
        return "humidity=" + humidity;
    }
}
