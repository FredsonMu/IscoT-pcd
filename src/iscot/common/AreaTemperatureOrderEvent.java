package iscot.common;

import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;

/** Ordem de temperatura para uma área: Frio, Aquecimento ou Desligado. */
public class AreaTemperatureOrderEvent extends HighLevelOrderEvent {

    private final AirConditioningMode mode;

    public AreaTemperatureOrderEvent(Areas area, AirConditioningMode mode) {
        super(area);
        // A ventilação tem a sua própria ordem (AreaVentilationOrderEvent).
        if (mode == null || mode == AirConditioningMode.Ventilação) {
            throw new IllegalArgumentException("O modo deve ser Frio, Aquecimento ou Desligado.");
        }
        this.mode = mode;
    }

    public AirConditioningMode getMode() {
        return mode;
    }

    @Override
    protected String getEventFields() {
        return "mode=" + mode;
    }
}
