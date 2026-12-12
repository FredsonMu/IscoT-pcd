package iscot.server;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import iscot.common.ConsumptionConfirmation;
import iscot.common.Event;
import iscot.common.HighLevelOrderEvent;
import iscot.common.RegistrationEvent;
import iscot.common.SensorEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Thread dedicada a um cliente: recebe o registo, subscreve o tópico que o cliente consome,
 * publica os eventos que ele envia e conta as suas confirmações de consumo.
 */
public class ClientHandler extends Thread {

    private final Socket socket;
    private final Server server;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    private String deviceId;
    private Type type;
    private Areas area;
    private Topic subscribedTopic;

    /** Latch do evento que este cliente ainda tem de confirmar (null se nenhum). */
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
            handleEvents();
        } catch (EOFException e) {
            System.out.println("[" + getName() + "] o cliente desligou-se");
        } catch (IOException e) {
            System.out.println("[" + getName() + "] a ligação caiu: " + e.getMessage());
        } catch (ClassNotFoundException e) {
            System.out.println("[" + getName() + "] recebeu uma classe que o servidor não conhece: " + e.getMessage());
        } finally {
            if (subscribedTopic != null) {
                subscribedTopic.unsubscribe(this);
            }
            confirmConsumption();   // se devia uma confirmação, o dispatcher não espera por ela
            close();
        }
    }

    /** O output primeiro, com flush, para o cliente poder ler o cabeçalho do stream. */
    private void openStreams() throws IOException {
        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();
        in = new ObjectInputStream(socket.getInputStream());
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

    private void handleEvents() throws IOException, ClassNotFoundException {
        while (true) {
            Object received = in.readObject();
            if (received instanceof ConsumptionConfirmation) {
                if (confirmConsumption()) {
                    System.out.println("[" + deviceId + "] confirmou o consumo");
                } else {
                    warn("confirmação sem evento por confirmar (fora de tempo ou repetida)");
                }
                continue;
            }
            if (!(received instanceof Event)) {
                warn("recebeu algo que não é um evento: " + received);
                continue;
            }
            Event event = (Event) received;
            // Sensores só publicam leituras e decisores só publicam ordens; atuadores não publicam.
            boolean allowed = (type == Type.SENSOR && event instanceof SensorEvent)
                    || (type == Type.DECIDER && event instanceof HighLevelOrderEvent);
            if (allowed) {
                Topic topic = server.getTopicManager().topicFor(event);
                topic.publish(event);
                System.out.println("[" + deviceId + "] publicou em " + topic + ": " + event);
            } else {
                warn("um " + type + " não pode publicar " + event.getClass().getSimpleName());
            }
        }
    }

    private void warn(String message) {
        System.out.println("[" + deviceId + "] aviso: " + message + " (ignorado)");
    }

    /** Envia um evento a este cliente. Synchronized: uma thread de cada vez no stream. */
    public synchronized boolean send(Event event) {
        try {
            out.writeObject(event);
            out.reset();
            out.flush();
            return true;
        } catch (IOException e) {
            System.out.println("[" + getName() + "] não foi possível enviar " + event + ": " + e.getMessage());
            return false;
        }
    }

    public synchronized void expectConfirmation(ModifiedCountdownLatch latch) {
        pendingConfirmation = latch;
    }

    /** Desce o latch pendente, se houver. O countdown é feito fora do cadeado deste handler. */
    public boolean confirmConsumption() {
        ModifiedCountdownLatch latch;
        synchronized (this) {
            latch = pendingConfirmation;
            pendingConfirmation = null;
        }
        if (latch == null) {
            return false;
        }
        latch.countdown();
        return true;
    }

    public synchronized void cancelConfirmation(ModifiedCountdownLatch latch) {
        if (pendingConfirmation == latch) {
            pendingConfirmation = null;
        }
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
