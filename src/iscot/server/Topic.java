package iscot.server;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import iscot.common.Event;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Um tópico: a fila FIFO dos seus eventos e os seus subscritores. É um monitor partilhado pelos
 * ClientHandler (produtores) e pelo TopicDispatcher do tópico (consumidor).
 */
public class Topic {

    private final Type channel;
    private final Areas area;
    private final LinkedList<Event> events = new LinkedList<>();
    private final List<ClientHandler> subscribers = new ArrayList<>();

    public Topic(Type channel, Areas area) {
        if (channel != Type.SENSOR && channel != Type.DECIDER) {
            throw new IllegalArgumentException("O canal tem de ser SENSOR ou DECIDER: " + channel);
        }
        if (area == null) {
            throw new IllegalArgumentException("A área não pode ser null.");
        }
        this.channel = channel;
        this.area = area;
    }

    public synchronized void publish(Event event) {
        events.add(event);
        notifyAll();
    }

    /** Espera que haja um evento e devolve a cabeça da fila, sem a remover. */
    public synchronized Event waitForHead() throws InterruptedException {
        while (events.isEmpty()) {
            wait();
        }
        return events.getFirst();
    }

    /** Remove a cabeça, depois de consumida. A fila não tem limite, por isso não há quem acordar. */
    public synchronized Event removeHead() {
        return events.removeFirst();
    }

    public synchronized int size() {
        return events.size();
    }

    public synchronized void subscribe(ClientHandler client) {
        if (!subscribers.contains(client)) {
            subscribers.add(client);
        }
    }

    public synchronized void unsubscribe(ClientHandler client) {
        subscribers.remove(client);
    }

    /** Cópia da lista, para o dispatcher enviar sem ter o cadeado do tópico. */
    public synchronized List<ClientHandler> subscribersSnapshot() {
        return new ArrayList<>(subscribers);
    }

    public Type getChannel() {
        return channel;
    }

    public Areas getArea() {
        return area;
    }

    @Override
    public String toString() {
        return "Topic(" + channel + ", " + area + ")";
    }
}
