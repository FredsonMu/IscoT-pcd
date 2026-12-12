package iscot.server;

/**
 * ModifiedCountdownLatch — o nosso CountDownLatch, com tempo limite na espera.
 *
 * Tarefa F15 (fase 7), Fredson. Enunciado, secção 2.2: "O consumo do evento por cada cliente deve ser
 * registado pelo servidor, com o auxílio de um CountDownLatch. Só após todos os clientes terem
 * consultado o evento é que o servidor disponibilizará o próximo evento do tópico." A API é imposta
 * pelo enunciado: o construtor (int count), countdown() e await(int waitPeriod), todos como abaixo.
 *
 * Parte do CountDownLatch da aula 05 (uso único) e acrescenta o tempo limite que o enunciado pede na
 * secção 1: o evento sai da fila quando todos confirmarem "ou após um tempo de espera pré-definido".
 *
 * Dois papéis (aula 05): quem DESCE o contador (countdown, não bloqueia) e quem ESPERA (await, bloqueia
 * até o contador chegar a 0). No IscoT (F16): os ClientHandler descem, um por confirmação de consumo;
 * o TopicDispatcher espera antes de tirar a cabeça da fila.
 *
 * É um monitor: o contador só se lê e escreve com o cadeado do latch (synchronized), o wait fica
 * dentro de um while e usa-se notifyAll. Não se usa o CountDownLatch do Java (enunciado, secção 2).
 */
public class ModifiedCountdownLatch {

    /** Quantas descidas faltam para o latch abrir. Só se mexe com o cadeado na mão. */
    private int count;

    /** Cria o latch fechado, à espera de count descidas (no IscoT: count = nº de subscritores). */
    public ModifiedCountdownLatch(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("O contador não pode ser negativo: " + count);
        }
        this.count = count;
    }

    /**
     * Desce o contador uma vez. Não bloqueia. Quando chega a 0, acorda quem está no await.
     * Se já está a 0 (uma confirmação que chegou depois do tempo limite), não faz nada: o contador
     * nunca fica negativo.
     */
    public synchronized void countdown() {
        if (count > 0) {
            count--;
            if (count == 0) {
                notifyAll();                   // o latch abriu: acorda quem espera
            }
        }
    }

    /**
     * Espera até o contador chegar a 0, mas no máximo waitPeriod milissegundos.
     * Volta logo se o contador já é 0, e também se waitPeriod <= 0.
     *
     * O wait está num while (aula 04): ao acordar, volta a verificar o contador. Pode ter acordado
     * por um notifyAll, por ter acabado o tempo, ou sem razão (spurious wakeup). Por isso, a cada
     * volta, recalcula o tempo que FALTA até ao prazo, em vez de voltar a esperar o período todo.
     */
    public synchronized void await(int waitPeriod) throws InterruptedException {
        long deadline = System.currentTimeMillis() + waitPeriod;   // o prazo, fixado uma vez
        while (count > 0) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) {
                return;                        // acabou o tempo: desiste de esperar
            }
            wait(remaining);                   // larga o cadeado e dorme, no máximo remaining ms
        }
    }
}
