package iscot.client;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ConnectException;
import java.net.Socket;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.function.Consumer;

import iscot.common.ConsumptionConfirmation;
import iscot.common.Event;
import iscot.common.RegistrationEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Ligação de um cliente ao servidor: regista o cliente, envia eventos e recebe os eventos
 * do tópico que ele consome, confirmando o consumo de cada um.
 */
public class BrokerConnection {

    private final Socket socket;
    private final ObjectOutputStream out;
    private final ObjectInputStream in;
    private boolean receiving;

    private BrokerConnection(String address, int port, Areas area, Type type) throws IOException {
        socket = new Socket(address, port);
        try {
            // O output primeiro, com flush, para o servidor poder ler o cabeçalho do stream.
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());
            out.writeObject(new RegistrationEvent(area, type));
            out.flush();
        } catch (IOException e) {
            socket.close();
            throw e;
        }
    }

    /**
     * Liga-se com o tipo lido dos argumentos do main (IP PORTO ÁREA TIPO). Um tipo que não existe ou
     * que não é o desta aplicação não chega a ligar; DWC segue para o servidor, que o recusa.
     */
    public static BrokerConnection connect(String address, String portText, Areas area, String typeText,
            Type deviceType) {
        final Type type;
        try {
            type = Type.valueOf(typeText);
        } catch (IllegalArgumentException e) {
            System.err.println("O tipo \"" + typeText + "\" não existe. Tipos: SENSOR, DECIDER, ACTUATOR.");
            return null;
        }
        if (type != deviceType && type != Type.DWC) {
            System.err.println("Esta aplicação é um " + deviceType + ": não se pode registar como " + type + ".");
            return null;
        }
        return connect(address, portText, area, type);
    }

    /** Liga-se e regista o cliente. Devolve null, com uma mensagem de erro, se não conseguir. */
    public static BrokerConnection connect(String address, String portText, Areas area, Type type) {
        final int port;
        try {
            port = Integer.parseInt(portText);
        } catch (NumberFormatException e) {
            System.err.println("O porto tem de ser um número: \"" + portText + "\"");
            return null;
        }
        if (port < 1 || port > 65535) {
            System.err.println("O porto tem de estar entre 1 e 65535: " + port);
            return null;
        }
        try {
            BrokerConnection connection = new BrokerConnection(address, port, area, type);
            connection.closeWhenApplicationEnds();
            System.out.println("[cliente] pedido de registo enviado como " + type + " em " + area);
            return connection;
        } catch (UnknownHostException e) {
            System.err.println("Não foi possível encontrar o servidor \"" + address + "\".");
        } catch (ConnectException e) {
            System.err.println("Não foi possível ligar ao servidor em " + address + ":" + port
                    + ". O servidor está ligado?");
        } catch (IOException e) {
            System.err.println("Não foi possível ligar ao servidor: " + e.getMessage());
        }
        return null;
    }

    private void closeWhenApplicationEnds() {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            close();
        }, "fechar-ligacao-iscot"));
    }

    public void send(Event event) {
        try {
            out.writeObject(event);
            out.flush();
            out.reset();
        } catch (IOException e) {
            System.err.println("A ligação ao servidor caiu ao enviar o evento: " + e.getMessage());
            close();
        }
    }

    /** Recebe numa thread própria (daemon), para clientes com janela: os atuadores. */
    public void startReceiving(Consumer<Event> receiver) {
        if (receiving) {
            throw new IllegalStateException("A receção de eventos já foi iniciada.");
        }
        receiving = true;
        Thread receiverThread = new Thread(() -> receiveEvents(receiver), "recetor-iscot");
        receiverThread.setDaemon(true);
        receiverThread.start();
    }

    /** Recebe na thread que chama, até a ligação acabar, para clientes sem janela: os decisores. */
    public void receiveUntilClosed(Consumer<Event> receiver) {
        if (receiving) {
            throw new IllegalStateException("A receção de eventos já foi iniciada.");
        }
        receiving = true;
        receiveEvents(receiver);
    }

    private void receiveEvents(Consumer<Event> receiver) {
        try {
            while (!socket.isClosed()) {
                Object received = in.readObject();
                if (received instanceof Event) {
                    receiver.accept((Event) received);
                    confirmConsumption();
                } else {
                    System.err.println("O servidor enviou um objeto que não é um Event: " + received);
                }
            }
        } catch (EOFException | SocketException e) {
            System.out.println("[cliente] ligação ao servidor terminada.");
        } catch (IOException e) {
            System.err.println("[cliente] ligação ao servidor caiu: " + e.getMessage());
        } catch (ClassNotFoundException e) {
            System.err.println("[cliente] recebeu uma classe desconhecida: " + e.getMessage());
        } finally {
            close();
        }
    }

    /**
     * Confirma ao servidor o consumo do evento acabado de tratar. Escrito pela mesma thread que
     * recebe, que é a única a escrever nesta ligação.
     */
    private void confirmConsumption() {
        try {
            out.writeObject(new ConsumptionConfirmation());
            out.flush();
            out.reset();
        } catch (IOException e) {
            System.err.println("A ligação ao servidor caiu ao confirmar o consumo: " + e.getMessage());
            close();
        }
    }

    /** Fecha o socket (e os streams). Pode ser chamado mais de uma vez, de qualquer thread. */
    public void close() {
        try {
            socket.close();
        } catch (IOException e) {
            // já estava fechado
        }
    }
}
