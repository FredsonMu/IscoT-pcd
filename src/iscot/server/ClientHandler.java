package iscot.server;

import java.io.EOFException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;

import iscot.common.ConsumptionConfirmation;
import iscot.common.Event;
import iscot.common.HighLevelOrderEvent;
import iscot.common.RegistrationEvent;
import iscot.common.SensorEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Thread dedicada a um cliente. É a única thread do servidor que fala com ele: recebe o registo e
 * os eventos que ele publica e, se for consumidor, envia-lhe os eventos do seu tópico, lê a
 * confirmação de cada um e espera pelos outros consumidores no latch desse evento.
 */
public class ClientHandler extends Thread {

    /** De quanto em quanto tempo se verifica o prazo enquanto se espera uma confirmação. */
    private static final int DEADLINE_CHECK_MS = 200;

    private final Socket socket;
    private final Server server;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    private String deviceId;
    private Type type;
    private Areas area;
    private Topic subscribedTopic;

    /** Latch do evento enviado a este cliente e ainda não confirmado (null se nenhum). */
    private ModifiedCountdownLatch pendingConfirmation;

    public ClientHandler(Socket socket, Server server) {
        super("handler-" + socket.getPort());
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            openStreams();
            if (!register()) {
                return;
            }
            if (subscribedTopic == null) {
                receivePublications();       // sensor: só publica
            } else {
                consumeEvents();             // atuador e decisor: consomem o seu tópico
            }
        } catch (EOFException e) {
            System.out.println("[" + getName() + "] o cliente desligou-se");
        } catch (IOException e) {
            System.out.println("[" + getName() + "] a ligação caiu: " + e.getMessage());
        } catch (ClassNotFoundException e) {
            System.out.println("[" + getName() + "] recebeu uma classe que o servidor não conhece: " + e.getMessage());
        } catch (InterruptedException e) {
            System.out.println("[" + getName() + "] interrompido");
        } finally {
            if (subscribedTopic != null) {
                subscribedTopic.unsubscribe(this);
            }
            if (pendingConfirmation != null) {
                pendingConfirmation.countdown();   // os outros consumidores não esperam por ele
            }
            close();
        }
    }

    /** O output primeiro, com flush, para o cliente poder ler o cabeçalho do stream. */
    private void openStreams() throws IOException {
        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();
        in = new ObjectInputStream(new DeadlineInput(socket.getInputStream()));
    }

    /**
     * Quando a leitura do socket excede o tempo, remove o evento fora de prazo e volta a ler. O
     * ObjectInputStream não vê a interrupção, por isso o stream não se estraga.
     */
    private final class DeadlineInput extends FilterInputStream {

        DeadlineInput(InputStream source) {
            super(source);
        }

        @Override
        public int read() throws IOException {
            while (true) {
                try {
                    return super.read();
                } catch (SocketTimeoutException e) {
                    expireOverdueEvent();
                }
            }
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            while (true) {
                try {
                    return super.read(buffer, offset, length);
                } catch (SocketTimeoutException e) {
                    expireOverdueEvent();
                }
            }
        }
    }

    private void expireOverdueEvent() {
        Event expired = subscribedTopic.expireHead();
        if (expired != null) {
            System.out.println("[" + subscribedTopic + "] " + expired + " saiu da fila: acabou o tempo limite");
        }
    }

    private boolean register() throws IOException, ClassNotFoundException {
        Object first = in.readObject();
        if (!(first instanceof RegistrationEvent)) {
            refuse("o primeiro objeto não é um RegistrationEvent: " + first);
            return false;
        }
        RegistrationEvent registration = (RegistrationEvent) first;
        if (!isKnownType(registration.getType())) {
            refuse("o tipo " + registration.getType() + " não existe");
            return false;
        }
        area = registration.getArea();
        type = registration.getType();
        deviceId = server.nextDeviceId(area, type);
        setName(deviceId);
        subscribe();
        System.out.println("[" + deviceId + "] registado: " + registration
                + (subscribedTopic != null ? "; recebe " + subscribedTopic : ""));
        return true;
    }

    /** Decisores consomem as leituras da sua área; atuadores, as ordens da sua área. */
    private void subscribe() {
        TopicManager topics = server.getTopicManager();
        if (type == Type.DECIDER) {
            subscribedTopic = topics.getTopic(Type.SENSOR, area);
        } else if (type == Type.ACTUATOR) {
            subscribedTopic = topics.getTopic(Type.DECIDER, area);
        }
        if (subscribedTopic != null) {
            subscribedTopic.subscribe(this);
        }
    }

    /** DWC não é tratado como tipo válido. */
    private static boolean isKnownType(Type t) {
        return t == Type.SENSOR || t == Type.DECIDER || t == Type.ACTUATOR;
    }

    private void refuse(String reason) {
        System.out.println("[" + getName() + "] registo recusado: " + reason);
    }

    /** Sensor: lê e publica, sem nunca esperar pelo consumo do que publicou. */
    private void receivePublications() throws IOException, ClassNotFoundException {
        while (true) {
            handleReceived(in.readObject());
        }
    }

    /**
     * Consumidor: espera pelo próximo evento do seu tópico, envia-o ao cliente, lê a confirmação,
     * desce o latch e espera pelos outros consumidores (até ao prazo comum) antes de passar ao seguinte.
     */
    private void consumeEvents() throws IOException, ClassNotFoundException, InterruptedException {
        Event last = null;
        while (true) {
            Topic.Delivery delivery = subscribedTopic.waitForNext(this, last);
            last = delivery.event;
            pendingConfirmation = delivery.latch;
            send(delivery.event);
            readUntilConfirmation();
            pendingConfirmation = null;
            delivery.latch.countdown();
            System.out.println("[" + deviceId + "] confirmou o consumo de " + delivery.event);
            delivery.latch.await(delivery.remainingMs());
            if (subscribedTopic.finish(delivery.event)) {
                boolean allConfirmed = System.currentTimeMillis() < delivery.deadline;
                System.out.println("[" + subscribedTopic + "] " + delivery.event + " saiu da fila: "
                        + (allConfirmed ? "todos confirmaram" : "acabou o tempo limite"));
            }
        }
    }

    /**
     * Lê o que o cliente envia até chegar a confirmação. Um decisor envia antes dela as ordens que
     * decidiu, que são publicadas logo.
     */
    private void readUntilConfirmation() throws IOException, ClassNotFoundException {
        socket.setSoTimeout(DEADLINE_CHECK_MS);
        while (true) {
            Object received = in.readObject();
            if (received instanceof ConsumptionConfirmation) {
                socket.setSoTimeout(0);
                return;
            }
            handleReceived(received);
        }
    }

    /** Trata um objeto que não é uma confirmação: publica-o, se este cliente o puder publicar. */
    private void handleReceived(Object received) {
        if (received instanceof ConsumptionConfirmation) {
            warn("confirmação sem evento por confirmar");
            return;
        }
        if (!(received instanceof Event)) {
            warn("recebeu algo que não é um evento: " + received);
            return;
        }
        Event event = (Event) received;
        // Sensores só publicam leituras e decisores só publicam ordens; atuadores não publicam.
        boolean allowed = (type == Type.SENSOR && event instanceof SensorEvent)
                || (type == Type.DECIDER && event instanceof HighLevelOrderEvent);
        if (!allowed) {
            warn("um " + type + " não pode publicar " + event.getClass().getSimpleName());
            return;
        }
        Topic topic = server.getTopicManager().topicFor(event);
        if (topic.publish(event)) {
            System.out.println("[" + deviceId + "] publicou em " + topic + ": " + event);
        } else {
            System.out.println("[" + deviceId + "] " + event + " descartado: " + topic + " não tem subscritores");
        }
    }

    private void warn(String message) {
        System.out.println("[" + deviceId + "] aviso: " + message + " (ignorado)");
    }

    /** Só esta thread escreve para o seu cliente. */
    private void send(Event event) throws IOException {
        out.writeObject(event);
        out.reset();
        out.flush();
    }

    private void close() {
        try {
            socket.close();
        } catch (IOException e) {
            // já estava fechado
        }
        System.out.println("[" + getName() + "] ligação fechada");
    }
}
