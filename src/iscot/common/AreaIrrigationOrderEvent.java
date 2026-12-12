package iscot.common;

import iscot.enums.Areas;

/** Ordem para ligar (true) ou desligar (false) a rega de uma área. */
public class AreaIrrigationOrderEvent extends HighLevelOrderEvent {

    private final boolean state;

    public AreaIrrigationOrderEvent(Areas area, boolean state) {
        super(area);
        this.state = state;
    }

    public boolean getState() {
        return state;
    }

    @Override
    protected String getEventFields() {
        return "state=" + state;
    }
}
