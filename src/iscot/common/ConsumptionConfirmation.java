package iscot.common;

import java.io.Serializable;

/**
 * ConsumptionConfirmation — a mensagem com que um cliente diz ao servidor "consumi o evento que me
 * enviaste".
 *
 * Tarefa F16 (fase 7), Fredson; o Celso envia-a no BrokerConnection (C14). Enunciado, secção 1: "O
 * evento só deve ser removido da fila quando todos os clientes subscritos no tópico correspondente
 * confirmarem o seu consumo". O enunciado não diz como é a confirmação; esta é a nossa escolha.
 *
 * Não é um Event: não é publicada em nenhum tópico nem entregue a ninguém. Só viaja do cliente para o
 * servidor, que a usa para fazer countdown() no latch do evento que entregou a esse cliente.
 *
 * Não tem campos: cada cliente subscreve um só tópico e esse tópico só entrega um evento de cada vez
 * (o próximo só sai depois do latch). Por isso o servidor já sabe a que evento ela se refere.
 *
 * Também não é a ReceptionConfirmationMessage do enunciado (secção 2.3): essa é a confirmação de
 * EXECUÇÃO, da fase 8, que é extra.
 */
public class ConsumptionConfirmation implements Serializable {

    private static final long serialVersionUID = 1L;

    @Override
    public String toString() {
        return "ConsumptionConfirmation";
    }
}
