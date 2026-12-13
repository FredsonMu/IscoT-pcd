package iscot.server;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import iscot.common.Event;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Um tópico: a fila FIFO dos seus eventos e os seus subscritores. É um monitor partilhado pelos
 * ClientHandler de quem publica (produtores) e de quem subscreve (consumidores).
 *
 * O evento à cabeça é entregue aos subscritores que existiam quando lá chegou. Para ele há um só
 * latch e um só prazo, partilhados por todos esses consumidores; o primeiro a sair do await remove-o.
 */
public class Topic {

    public static final int CONFIRMATION_TIMEOUT_MS = 5000;

    /** O que um consumidor recebe do tópico: o evento, o latch desse evento e o prazo comum. */
    public static final class Delivery {
        public final Event event;
        public final ModifiedCountdownLatch latch;
        public final long deadline;

        private Delivery(Event event, ModifiedCountdownLatch latch, long deadline) {
            this.event = event;
            this.latch = latch;
            this.deadline = deadline;
        }

        /** Tempo que falta até ao prazo comum (0 se já passou). */
        public int remainingMs() {
            return (int) Math.max(0, deadline - System.currentTimeMillis());
        }
    }

    private final Type channel;
    private final Areas area;
    private final int confirmationTimeoutMs;
    private final LinkedList<Event> events = new LinkedList<>();
    private final List<ClientHandler> subscribers = new ArrayList<>();

    // Estado do evento à cabeça, criado pelo primeiro consumidor que o vê.
    private Event headEvent;
    private ModifiedCountdownLatch headLatch;
    private long headDeadline;
    private final List<ClientHandler> notYetTaken = new ArrayList<>();

    public Topic(Type channel, Areas area) {
        this(channel, area, CONFIRMATION_TIMEOUT_MS);
    }

    public Topic(Type channel, Areas area, int confirmationTimeoutMs) {
        if (channel != Type.SENSOR && channel != Type.DECIDER) {
            throw new IllegalArgumentException("O canal tem de ser SENSOR ou DECIDER: " + channel);
        }
        if (area == null) {
            throw new IllegalArgumentException("A área não pode ser null.");
        }
        this.channel = channel;
        this.area = area;
        this.confirmationTimeoutMs = confirmationTimeoutMs;
    }

    /**
     * Põe o evento no fim da fila. Quem publica nunca espera pelo consumo. Sem subscritores, o
     * evento é descartado: não há ninguém de quem esperar confirmação.
     */
    public synchronized boolean publish(Event event) {
        if (subscribers.isEmpty()) {
            return false;
        }
        events.add(event);
        notifyAll();
        return true;
    }

    /**
     * Espera que à cabeça esteja um evento para este consumidor, diferente do último que consumiu,
     * e devolve-o com o latch e o prazo desse evento.
     */
    public synchronized Delivery waitForNext(ClientHandler consumer, Event lastConsumed)
            throws InterruptedException {
        while (events.isEmpty() || events.getFirst() == lastConsumed || !isFor(consumer)) {
            wait();
        }
        notYetTaken.remove(consumer);
        return new Delivery(headEvent, headLatch, headDeadline);
    }

    /** Diz se o consumidor faz parte dos destinatários do evento à cabeça. */
    private boolean isFor(ClientHandler consumer) {
        prepareHead();
        return notYetTaken.contains(consumer);
    }

    /** Cria o latch e o prazo do evento à cabeça, se ainda não existirem. */
    private void prepareHead() {
        Event first = events.getFirst();
        if (headEvent != first) {
            headEvent = first;
            notYetTaken.clear();
            notYetTaken.addAll(subscribers);
            headLatch = new ModifiedCountdownLatch(notYetTaken.size());
            headDeadline = System.currentTimeMillis() + confirmationTimeoutMs;
        }
    }

    /**
     * Remove o evento da cabeça se o seu prazo já passou e devolve-o (ou null). Chamado por um
     * handler que ainda espera uma confirmação: o prazo cumpre-se mesmo que ninguém confirme.
     */
    public synchronized Event expireHead() {
        if (events.isEmpty()) {
            return null;
        }
        prepareHead();
        if (System.currentTimeMillis() < headDeadline) {
            return null;
        }
        Event expired = events.removeFirst();
        notifyAll();
        return expired;
    }

    /**
     * Remove o evento da cabeça, se ainda lá estiver. Chamado por cada consumidor depois do await:
     * só o primeiro remove e acorda os outros para o evento seguinte.
     */
    public synchronized boolean finish(Event event) {
        if (events.isEmpty() || events.getFirst() != event) {
            return false;
        }
        events.removeFirst();
        notifyAll();
        return true;
    }

    public synchronized void subscribe(ClientHandler client) {
        if (!subscribers.contains(client)) {
            subscribers.add(client);
        }
    }

    /**
     * Retira o subscritor. Se ele ainda devia receber o evento à cabeça, já não vai receber: o latch
     * desse evento desce por ele. Sem subscritores, os eventos em fila são descartados.
     */
    public synchronized void unsubscribe(ClientHandler client) {
        subscribers.remove(client);
        if (notYetTaken.remove(client)) {
            headLatch.countdown();
        }
        if (subscribers.isEmpty()) {
            events.clear();
        }
        notifyAll();
    }

    public synchronized int size() {
        return events.size();
    }

    public synchronized int subscriberCount() {
        return subscribers.size();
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
