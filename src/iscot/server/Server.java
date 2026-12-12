package iscot.server;

import java.io.IOException;
import java.net.BindException;
import java.net.ServerSocket;
import java.net.Socket;

import iscot.enums.Areas;
import iscot.enums.Type;

/** Servidor IscoT: aceita ligações e cria uma thread (ClientHandler) por cliente. */
public class Server {

    private final int port;
    private int nextNumber = 1;
    private final TopicManager topics = new TopicManager();

    public Server(int port) {
        this.port = port;
    }

    public void serve() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("[servidor] à escuta no porto " + port);
            while (true) {
                Socket socket = serverSocket.accept();
                System.out.println("[servidor] nova ligação de " + socket.getRemoteSocketAddress());
                new ClientHandler(socket, this).start();
            }
        }
    }

    /** Id único no sistema, por exemplo "LivingRoom-ACTUATOR-3". Chamado por vários handlers. */
    public synchronized String nextDeviceId(Areas area, Type type) {
        return area + "-" + type + "-" + nextNumber++;
    }

    public TopicManager getTopicManager() {
        return topics;
    }

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Uso: Server <porto>   (por exemplo: Server 8080)");
            return;
        }
        int port;
        try {
            port = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) {
            System.err.println("O porto tem de ser um número: \"" + args[0] + "\"");
            return;
        }
        if (port < 1 || port > 65535) {
            System.err.println("O porto tem de estar entre 1 e 65535: " + port);
            return;
        }
        try {
            new Server(port).serve();
        } catch (BindException e) {
            System.err.println("O porto " + port + " já está ocupado. Há outro servidor ligado?");
        } catch (IOException e) {
            System.err.println("O servidor parou: " + e.getMessage());
        }
    }
}
