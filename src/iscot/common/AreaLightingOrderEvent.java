package iscot.common;

import iscot.enums.Areas;

/** Ordem para ligar (true) ou desligar (false) a iluminação de uma área. */
public class AreaLightingOrderEvent extends HighLevelOrderEvent {

    private final boolean state;

    public AreaLightingOrderEvent(Areas area, boolean state) {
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
