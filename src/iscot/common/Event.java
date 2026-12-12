package iscot.common;

import java.io.Serializable;

import iscot.enums.Areas;
import iscot.enums.Type;

/** Superclasse de todos os eventos do IscoT. Os eventos são imutáveis e viajam pela rede. */
public abstract class Event implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Areas area;

    protected Event(Areas area) {
        if (area == null) {
            throw new IllegalArgumentException("A área não pode ser null.");
        }
        this.area = area;
    }

    public Areas getArea() {
        return area;
    }

    /** Tipo de cliente que publica este evento. */
    public abstract Type getType();

    /** Campos próprios de cada subclasse, para o toString. */
    protected String getEventFields() {
        return "";
    }

    @Override
    public final String toString() {
        String eventFields = getEventFields();
        String prefix = eventFields.isEmpty() ? "" : eventFields + ", ";
        return getClass().getSimpleName() + " [" + prefix + "area=" + area
                + ", getType()=" + getType() + "]";
    }
}
