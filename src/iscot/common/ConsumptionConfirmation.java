package iscot.common;

import java.io.Serializable;

/**
 * Enviada pelo cliente depois de consumir um evento. Não é um Event: não é publicada em
 * nenhum tópico, serve apenas para o servidor contar as confirmações.
 */
public class ConsumptionConfirmation implements Serializable {

    private static final long serialVersionUID = 1L;

    @Override
    public String toString() {
        return "ConsumptionConfirmation";
    }
}
