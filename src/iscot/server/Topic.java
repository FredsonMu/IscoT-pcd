package iscot.server;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import iscot.common.Event;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Topic — um tópico do IscoT: a fila FIFO dos eventos de um tema e a lista de quem os recebe.
 *
 * Tarefa F13 (fase 6), Fredson. Um tópico é o par (canal, área). O canal é o tipo dos eventos que lá
 * são publicados, o mesmo que Event.getType() devolve: SENSOR para as leituras, DECIDER para as
 * ordens. Ex.: (SENSOR, LivingRoom) = as leituras da sala; (DECIDER, LivingRoom) = as ordens da sala.
 *
 * Enunciado, secção 1: "o evento é publicado numa fila para ser consumido pelos clientes interessados
 * no seu tópico correspondente [...], e só é consumido quando chega à cabeça desta fila."
 *
 * É o RECURSO PARTILHADO do produtor-consumidor (aula 04): os ClientHandler produzem (publish), o
 * TopicDispatcher do F14 consome (waitForHead e removeHead). Por isso é um monitor: todos os métodos
 * que mexem no estado são synchronized, o wait fica dentro de um while e usa-se sempre notifyAll.
 * Não se usa a BlockingQueue do Java: o enunciado obriga a fazer nós a coordenação.
 */
public class Topic {

    /** O canal: SENSOR (leituras) ou DECIDER (ordens). Nunca muda, por isso não precisa de cadeado. */
    private final Type channel;

    /** A área do tópico. Nunca muda. */
    private final Areas area;

    /** A fila FIFO: entra-se no fim (add), sai-se do princípio (removeFirst), como na "mesa" da aula 04. */
    private final LinkedList<Event> events = new LinkedList<>();

    /** Quem recebe os eventos deste tópico (os ClientHandler dos clientes interessados). */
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

    // ------------------------------------------------------------------ a fila (produtor-consumidor)

    /**
     * Produtor: põe o evento no FIM da fila e acorda quem está à espera de um evento (o dispatcher).
     * Corre na thread do ClientHandler de quem publicou.
     */
    public synchronized void publish(Event event) {
        events.add(event);
        notifyAll();                          // a fila deixou de estar vazia: acorda quem espera
    }

    /**
     * Consumidor: devolve a CABEÇA da fila SEM a tirar. Se a fila estiver vazia, espera (wait) até
     * alguém publicar. O wait larga o cadeado enquanto espera, para os produtores poderem publicar.
     * Fica num while, e não num if: ao acordar, a fila pode continuar vazia (spurious wakeup).
     *
     * A cabeça não sai aqui porque o enunciado diz que o evento só é removido depois de consumido
     * (na fase 7, depois das confirmações). Quem a tira é o removeHead.
     */
    public synchronized Event waitForHead() throws InterruptedException {
        while (events.isEmpty()) {
            wait();
        }
        return events.getFirst();
    }

    /**
     * Tira a cabeça da fila, depois de entregue (fase 6) ou de confirmada pelo latch (fase 7).
     * Não precisa de notifyAll: a fila não tem limite, por isso nenhum produtor fica à espera de espaço.
     */
    public synchronized Event removeHead() {
        return events.removeFirst();
    }

    /** Quantos eventos estão na fila (para os testes e para os logs). */
    public synchronized int size() {
        return events.size();
    }

    // ------------------------------------------------------------------ os subscritores

    /** Um cliente passa a receber os eventos deste tópico (no registo, no F14). */
    public synchronized void subscribe(ClientHandler client) {
        if (!subscribers.contains(client)) {
            subscribers.add(client);
        }
    }

    /** Um cliente deixa de receber (quando sai, no finally do ClientHandler, no F14). */
    public synchronized void unsubscribe(ClientHandler client) {
        subscribers.remove(client);
    }

    /**
     * Devolve uma CÓPIA da lista de subscritores, feita com o cadeado. Quem envia (o dispatcher)
     * percorre a cópia sem o cadeado: nunca se envia pela rede com o cadeado na mão (F11).
     */
    public synchronized List<ClientHandler> subscribersSnapshot() {
        return new ArrayList<>(subscribers);
    }

    // ------------------------------------------------------------------ identificação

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
