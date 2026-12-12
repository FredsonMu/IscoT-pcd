package iscot.server;

import java.util.List;

import iscot.common.Event;

/**
 * Thread de entrega de um tópico: envia a cabeça da fila a todos os subscritores e só a remove
 * depois de todos confirmarem o consumo, ou ao fim do tempo limite.
 */
public class TopicDispatcher extends Thread {

    public static final int CONFIRMATION_TIMEOUT_MS = 5000;

    private final Topic topic;

    public TopicDispatcher(Topic topic) {
        super("dispatcher-" + topic.getChannel() + "-" + topic.getArea());
        this.topic = topic;
        setDaemon(true);
    }

    @Override
    public void run() {
        try {
            while (true) {
                Event head = topic.waitForHead();
                List<ClientHandler> subscribers = topic.subscribersSnapshot();
                ModifiedCountdownLatch latch = new ModifiedCountdownLatch(subscribers.size());
                int delivered = 0;
                for (ClientHandler subscriber : subscribers) {
                    subscriber.expectConfirmation(latch);
                    if (subscriber.send(head)) {
                        delivered++;
                    } else {
                        subscriber.confirmConsumption();   // não recebeu: não se espera por ele
                    }
                }
                long start = System.currentTimeMillis();
                latch.await(CONFIRMATION_TIMEOUT_MS);
                long waited = System.currentTimeMillis() - start;
                for (ClientHandler subscriber : subscribers) {
                    subscriber.cancelConfirmation(latch);
                }
                topic.removeHead();
                System.out.println("[" + getName() + "] " + head + "; entregue a " + delivered
                        + " subscritor(es); " + (waited >= CONFIRMATION_TIMEOUT_MS
                                ? "acabou o tempo limite (" + CONFIRMATION_TIMEOUT_MS + " ms)"
                                : "confirmado em " + waited + " ms"));
            }
        } catch (InterruptedException e) {
            // a thread foi interrompida: termina
        }
    }
}
