package iscot.common;

import iscot.enums.Areas;
import iscot.enums.Type;

/** Leitura publicada por um sensor. */
public abstract class SensorEvent extends Event {

    protected SensorEvent(Areas area) {
        super(area);
    }

    @Override
    public final Type getType() {
        return Type.SENSOR;
    }
}
