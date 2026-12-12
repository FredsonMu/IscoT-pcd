package iscot.common;

import iscot.enums.Areas;
import iscot.enums.Type;

/** Primeiro objeto enviado por cada cliente: a sua área e o seu tipo. */
public class RegistrationEvent extends Event {

    private final Type type;

    public RegistrationEvent(Areas area, Type type) {
        super(area);
        if (type == null) {
            throw new IllegalArgumentException("O tipo não pode ser null.");
        }
        this.type = type;
    }

    /** Tipo do cliente que se regista. */
    @Override
    public Type getType() {
        return type;
    }
}
