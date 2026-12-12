package iscot.server;

import java.util.List;

import iscot.common.Event;

/**
 * TopicDispatcher — a thread que entrega os eventos de UM tópico aos seus subscritores, pela ordem.
 *
 * Tarefa F14 (fase 6), Fredson. É o "encaminhamento" da fase 6 ("funcionalidades de manutenção e
 * encaminhamento de eventos"): o Topic (F13) guarda os eventos, o TopicDispatcher leva-os.
 *
 * É o CONSUMIDOR do produtor-consumidor (aula 04): os ClientHandler produzem (publish no Topic), este
 * consome. A coordenação (wait / notifyAll) está no Topic, no recurso partilhado, e não aqui: "A
 * coordenação é sempre feita no recurso partilhado!" (aula 04). Esta thread só chama os métodos dele.
 *
 * Há UMA thread por tópico: cada tópico avança ao seu ritmo. Uma lâmpada lenta da sala não atrasa as
 * ordens do jardim (enunciado: "O servidor avança para o próximo evento disponível em cada tópico").
 */
public class TopicDispatcher extends Thread {

    /**
     * F16: o "tempo de espera pré-definido" do enunciado (secção 1), em milissegundos: quanto tempo,
     * no máximo, se espera pelas confirmações de um evento antes de o tirar da fila.
     */
    public static final int CONFIRMATION_TIMEOUT_MS = 5000;

    private final Topic topic;

    public TopicDispatcher(Topic topic) {
        super("dispatcher-" + topic.getChannel() + "-" + topic.getArea());
        this.topic = topic;
        setDaemon(true);        // não impede o servidor de terminar
    }

    /**
     * O ciclo: esperar pela cabeça, entregá-la a todos os subscritores, esperar as confirmações de
     * consumo (fase 7), tirá-la, e repetir.
     *
     * F16. Enunciado, 2.2: "O consumo do evento por cada cliente deve ser registado pelo servidor, com o
     * auxílio de um CountDownLatch. Só após todos os clientes terem consultado o evento é que o servidor
     * disponibilizará o próximo evento do tópico." E secção 1: "ou após um tempo de espera pré-definido".
     */
    @Override
    public void run() {
        try {
            while (true) {
                Event head = topic.waitForHead();                          // dorme se a fila está vazia
                List<ClientHandler> subscribers = topic.subscribersSnapshot();  // fotografia, sem cadeado

                // F16: um latch novo por evento (uso único), à espera de uma confirmação por subscritor
                ModifiedCountdownLatch latch = new ModifiedCountdownLatch(subscribers.size());
                int delivered = 0;
                for (ClientHandler subscriber : subscribers) {
                    subscriber.expectConfirmation(latch);                  // ANTES do send
                    if (subscriber.send(head)) {                           // o send synchronized do F12
                        delivered++;
                    } else {
                        subscriber.confirmConsumption();                   // não recebeu: não há que esperar por ele
                    }
                }

                long start = System.currentTimeMillis();
                latch.await(CONFIRMATION_TIMEOUT_MS);                      // todos confirmaram, ou acabou o tempo
                long waited = System.currentTimeMillis() - start;
                for (ClientHandler subscriber : subscribers) {
                    subscriber.cancelConfirmation(latch);                  // quem não confirmou já não conta
                }

                topic.removeHead();                                        // fase 7: só agora sai da fila
                System.out.println("[" + getName() + "] " + head + "; entregue a " + delivered
                        + " subscritor(es); " + (waited >= CONFIRMATION_TIMEOUT_MS
                                ? "acabou o tempo limite (" + CONFIRMATION_TIMEOUT_MS + " ms)"
                                : "confirmado em " + waited + " ms"));
            }
        } catch (InterruptedException e) {
            // pediram a esta thread para parar: sai do ciclo e termina
        }
    }
}
