package iscot.common;

import iscot.enums.Areas;
import iscot.enums.Type;

/** Ordem de alto nível para uma área, publicada por um decisor. */
public abstract class HighLevelOrderEvent extends Event {

    protected HighLevelOrderEvent(Areas area) {
        super(area);
    }

    @Override
    public final Type getType() {
        return Type.DECIDER;
    }
}
