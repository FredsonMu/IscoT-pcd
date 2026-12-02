package iscot.server;

import java.io.IOException;
import java.net.BindException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

import iscot.common.HighLevelOrderEvent;

import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Server — o programa do servidor IscoT: aceita as ligações e dá a cada cliente a sua thread.
 *
 * ==================================================================================
 * PLANO
 *   Tarefa:        F9 · feature/server · FREDSON, 1.ª CLASSE DAS FASES 4 E 5
 *   Revisor:       Celso
 *   Fase:          4 (servidor e ligação inicial)
 *   Etapa:         1
 *   Precisa de:    ClientHandler (F10), que se faz em paralelo.
 *   Quem espera:   Celso, para testar a BrokerConnection contra um servidor a sério.
 * ==================================================================================
 *
 * O QUE O ENUNCIADO PEDE
 *   1.1: "Cada cliente deve ter uma thread dedicada no servidor, que gere as interações com ele."
 *   2.1: o identificador de dispositivo "deve ser único em todo o sistema".
 *   Slides: "o servidor pode funcionar sem GUI".
 *
 * PASSOS (por esta ordem)
 *
 *   Passo 1 · O main e o argumento
 *     Lógica sugerida: um argumento, o porto (8080). Se faltar ou não for um número, mensagem clara.
 *     Porquê: os clientes já recebem "localhost 8080 <área>"; o porto tem de ser o mesmo.
 *     Liga-se a: os argumentos dos 8 aparelhos.
 *
 *   Passo 2 · Ficar à escuta
 *     Lógica sugerida: abrir um ServerSocket nesse porto e escrever na consola que está à escuta.
 *     Porquê: só um programa pode escutar num porto. Um segundo servidor dá BindException.
 *     Pesquisar: ServerSocket, BindException.
 *
 *   Passo 3 · O ciclo de ligações
 *     Lógica sugerida: um ciclo infinito: accept() → criar um ClientHandler para esse socket →
 *       arrancá-lo com start() → voltar ao accept().
 *     Porquê: o accept() BLOQUEIA até alguém ligar. Se o servidor tratasse o cliente nesta mesma thread,
 *       ficava preso nele e mais ninguém se conseguia ligar. É a razão da "thread dedicada".
 *     Atenção: start(), e não run(). O run() corria o handler nesta thread e o servidor parava.
 *     Liga-se a: ClientHandler.
 *
 *   Passo 4 · Dar ids únicos
 *     Lógica sugerida: um contador e um método que devolve o id seguinte (por exemplo,
 *       "LivingRoom-ACTUATOR-3"), chamado pelos ClientHandler.
 *     Porquê: dois clientes a registar-se ao mesmo tempo correm em DUAS threads. "contador++" não é
 *       atómico (ler, somar, escrever): sem proteção, os dois podiam receber o mesmo número.
 *       É a race condition da aula 03.
 *     Solução: método synchronized.
 *
 *   Passo 5 · A lista de clientes ligados (para a fase 5)
 *     Lógica sugerida: guardar os ClientHandler registados (com o tipo e a área de cada um); entrar
 *       quando o registo é aceite e sair quando o cliente se desliga.
 *     Porquê: na fase 5, o servidor reencaminha as ordens aos atuadores da mesma área.
 *     Atenção: vários handlers entram e saem ao mesmo tempo → acessos synchronized; para percorrer
 *       a lista (e enviar), percorrer uma CÓPIA, feita dentro do cadeado.
 *
 * CONCEITOS DA CADEIRA
 *   Sockets (ServerSocket, accept); thread por cliente; start() vs run(); race condition; synchronized;
 *   check-then-act (entrar e sair da lista).
 *
 * OPÇÕES
 *   A) Os ids e a lista ficam no Server. [sugestão] Simples; o handler recebe o Server no construtor.
 *   B) Uma classe à parte (ClientRegistry). Mais organizado, mas mais uma classe para as fases 4 e 5.
 *
 * ARMADILHAS
 *   - Esquecer o start() e chamar o run(): o servidor só atende um cliente.
 *   - Lançar o servidor duas vezes: BindException. Fechar o anterior antes.
 *   - Um erro num cliente não pode deitar abaixo o servidor: os erros tratam-se no ClientHandler.
 *
 * PRONTA QUANDO
 *   Arranca, diz que está à escuta, aceita vários clientes ao mesmo tempo e dá ids diferentes
 *   a cada um (mesmo lançando vários quase ao mesmo tempo).
 *
 * NAS FASES SEGUINTES
 *   Fase 6: ganha o TopicManager (os tópicos), e o reencaminhamento direto da fase 5 sai.
 */
public class Server {

    /** O porto onde o servidor escuta (o mesmo que os clientes recebem em args[1]). */
    private final int port;

    /** O número do próximo id. Partilhado por todos os ClientHandler: só se mexe com o cadeado do Server. */
    private int nextNumber = 1;

    /**
     * Passo 5: os clientes registados e ainda ligados. Também é partilhado: os ClientHandler entram e
     * saem ao mesmo tempo, cada um na sua thread. Só se mexe com o cadeado do Server (synchronized).
     */
    private final List<ClientHandler> clients = new ArrayList<>();

    public Server(int port) {
        this.port = port;
    }

    /** Passos 2 e 3: fica à escuta e, por cada ligação, cria e arranca uma thread nova. Nunca termina. */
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

    /**
     * Passo 4: devolve um id único em todo o sistema, por exemplo "LivingRoom-ACTUATOR-3".
     * synchronized porque vários ClientHandler (várias threads) podem pedir um id ao mesmo tempo.
     */
    public synchronized String nextDeviceId(Areas area, Type type) {
        return area + "-" + type + "-" + nextNumber++;
    }

    /** Passo 5: um cliente entra na lista quando o seu registo é aceite. */
    public synchronized void addClient(ClientHandler client) {
        clients.add(client);
    }

    /** Passo 5: e sai quando a ligação acaba (no finally do ClientHandler). */
    public synchronized void removeClient(ClientHandler client) {
        clients.remove(client);
    }

    /**
     * Passo 5: devolve uma CÓPIA da lista, feita com o cadeado. Quem a percorre já não precisa do
     * cadeado: pode demorar (enviar pela rede) sem impedir os outros de entrar e sair da lista.
     */
    private synchronized List<ClientHandler> clientsSnapshot() {
        return new ArrayList<>(clients);
    }

    /**
     * Fase 5 (TEMPORÁRIO, até aos tópicos da fase 6): entrega uma ordem a todos os atuadores ligados
     * da mesma área. Devolve a quantos a entregou. Corre na thread de quem envia a ordem (o decisor).
     */
    public int forwardToActuators(HighLevelOrderEvent order) {
        int delivered = 0;
        for (ClientHandler client : clientsSnapshot()) {          // percorre a cópia, sem cadeado
            if (client.getClientType() == Type.ACTUATOR && client.getArea() == order.getArea()) {
                if (client.send(order)) {
                    delivered++;
                }
            }
        }
        return delivered;
    }

    /** Passo 1: lê o porto dos argumentos e arranca o servidor. */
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
