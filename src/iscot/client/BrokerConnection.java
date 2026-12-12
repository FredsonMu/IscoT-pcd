package iscot.client;

import java.io.IOException;
import java.io.EOFException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ConnectException;
import java.net.Socket;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.function.Consumer;

import iscot.common.Event;
import iscot.common.ConsumptionConfirmation;
import iscot.common.RegistrationEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * BrokerConnection — a ligação de um aparelho ao servidor: ligar, registar, enviar e receber.
 *
 * ==================================================================================
 * PLANO
 *   Tarefas:       C7 (ligar e registar, fase 4) · C8 (os 8 aparelhos registam-se) ·
 *                  C9 (enviar e receber, fase 5) · C10 (sensores enviam, atuadores recebem)
 *                  branches feature/broker-registo e feature/broker-eventos
 *                  CELSO, 1.ª CLASSE DAS FASES 4 E 5
 *   Revisor:       Fredson
 *   Fase:          4 (Passos 1 a 4) e 5 (Passos 5 a 8)
 *   Precisa de:    o contrato do Ponto 0 (ordem dos streams; o RegistrationEvent é o primeiro objeto).
 *                  Pode começar antes de o servidor estar pronto, a contar com o contrato.
 *   Quem espera:   os 8 aparelhos.
 * ==================================================================================
 *
 * O QUE O ENUNCIADO PEDE
 *   1.2: "No arranque do cliente, este liga-se automaticamente ao servidor, indicando o seu tipo e a
 *   área da casa onde opera."
 *   Slides: "Cada cliente apenas conhece o servidor a que se liga."
 *   Código do professor: os TODO "connect to the server" e "register with the server".
 *
 * PORQUÊ UMA CLASSE PRÓPRIA
 *   O código de ligação é igual nos 8 aparelhos. Numa só classe, escreve-se uma vez (como o
 *   ActionHistory). Os aparelhos só dizem "liga-me a este servidor, sou um ACTUATOR da LivingRoom".
 *
 * ---------------------------------------------------------------------------------- FASE 4
 *
 *   Passo 1 · Ligar
 *     Lógica sugerida: recebe o endereço e o porto (args[0] e args[1] dos aparelhos) e abre o Socket.
 *     Porquê: é a primeira vez que estes argumentos servem para alguma coisa.
 *     Armadilha: com o servidor desligado dá ConnectException: mensagem clara, sem stack trace.
 *
 *   Passo 2 · Criar os streams pela ordem certa
 *     Lógica sugerida: PRIMEIRO o ObjectOutputStream, com flush(); SÓ DEPOIS o ObjectInputStream.
 *     Porquê: se os dois lados criassem primeiro o input, ficavam os dois à espera do cabeçalho um do
 *       outro: DEADLOCK. É o contrato do Ponto 0; o ClientHandler (Fredson) faz o mesmo.
 *
 *   Passo 3 · Registar
 *     Lógica sugerida: logo a seguir a criar os streams, enviar o RegistrationEvent (tipo do aparelho
 *       + área). O servidor NÃO responde: o enunciado (2.1) só prevê o pedido. O id é criado e guardado
 *       pelo servidor. Se o tipo for recusado, o servidor fecha a ligação, e o aparelho dá por isso na
 *       leitura ou escrita seguinte (ver o Passo 8).
 *     Porquê: sem registo o servidor não sabe quem é o aparelho.
 *     Liga-se a: RegistrationEvent (C4, Celso); ClientHandler (Fredson).
 *
 *   Passo 4 · Os 8 aparelhos registam-se (C8)
 *     Lógica sugerida: em cada main, logo a seguir a ler a área, criar a BrokerConnection e registar.
 *       Nos ficheiros do professor (HumiditySensor, Ventilator), é exatamente onde estão os TODO.
 *     Tipos: sensores → SENSOR; Light, Ventilator, AirConditioner, Irrigation → ACTUATOR;
 *       cliente de teste (C11) → DECIDER.
 *     Porquê: o tipo é fixo em cada programa (um por aparelho, como no código base).
 *
 * ---------------------------------------------------------------------------------- FASE 5
 *
 *   Passo 5 · Enviar
 *     Decisão: o send NÃO é synchronized. Em cada aparelho, só UMA thread escreve no out: a do Swing
 *       nos sensores, a recetora nos atuadores e decisores, a main no cliente de teste. O out está
 *       confinado a essa thread, por isso não é um recurso partilhado (aula 04: a exclusão mútua faz-se
 *       no recurso partilhado). No servidor é diferente: lá várias threads escrevem no mesmo out.
 *     Pesquisar: ObjectOutputStream.reset() (a cache de objetos já enviados).
 *
 *   Passo 6 · Receber: a thread recetora
 *     Lógica sugerida: nos decisores e atuadores, arrancar uma thread que fica num ciclo a ler o que o
 *       servidor envia, e que entrega cada evento ao aparelho através de um callback ("quando chegar um
 *       evento, chama isto"), como o SensorControl do professor faz com o valor do slider.
 *     Porquê: o readObject() BLOQUEIA. A main não pode ficar presa nele, e a thread do Swing NUNCA pode
 *       bloquear (a janela congelava). Por isso é precisa uma thread própria.
 *     Pesquisar: interfaces funcionais (Consumer), lambdas, threads daemon.
 *
 *   Passo 7 · Sensores enviam; atuadores recebem (C10)
 *     Lógica sugerida: nos 4 sensores, o System.out.println(evento) do callback passa a send(evento).
 *       Nos 4 atuadores, as ordens simuladas do main SAEM, e o callback da thread recetora chama o
 *       MESMO aplicarOrdem que já existe (no AirConditioner, o aplicarOrdem certo para cada classe de
 *       ordem, com instanceof).
 *     Porquê: foi para isto que separámos o aplicarOrdem na fase 3. O ActionHistory e os ícones já usam
 *       invokeLater, por isso são seguros quando chamados pela thread recetora.
 *
 *   Passo 8 · Quando o servidor desaparece
 *     Lógica sugerida: se a ligação cair, a thread recetora termina e escreve uma mensagem clara.
 *     Porquê: o readObject() lança uma exceção; o aparelho não deve rebentar com um stack trace.
 *
 * CONCEITOS DA CADEIRA
 *   Sockets; streams de objetos e serialização; deadlock (ordem dos streams); thread recetora;
 *   race condition no stream e synchronized; callbacks; confinamento ao Swing (invokeLater).
 *
 * OPÇÕES
 *   Como entregar os eventos recebidos ao aparelho:
 *     A) Um callback passado à BrokerConnection. [sugestão] Igual à ideia do SensorControl.
 *     B) Cada aparelho cria a sua própria thread e chama um "receber()" bloqueante. Mais código
 *        repetido nos aparelhos.
 *
 * PRONTA QUANDO
 *   Fase 4: o servidor regista os 8 aparelhos com ids diferentes (na consola do servidor); sem
 *   servidor dá uma mensagem clara.
 *   Fase 5: o sensor envia (aparece na consola do servidor) e as lâmpadas aplicam as ordens do cliente
 *   de teste, sem ordens simuladas.
 */
public class BrokerConnection {

    private final Socket socket;
    private final ObjectOutputStream out;
    private final ObjectInputStream in;
    private boolean receiving;

    /**
     * Liga ao servidor e envia o pedido de registo. O construtor é privado para que os aparelhos
     * usem {@link #connect(String, String, Areas, Type)} e recebam erros claros, sem stack trace.
     */
    private BrokerConnection(String address, int port, Areas area, Type type) throws IOException {
        socket = new Socket(address, port);
        try {
            // Os dois lados criam o output primeiro. O flush liberta o cabeçalho que o input do
            // outro lado está à espera de ler.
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
     * Abre a ligação inicial de um aparelho. Devolve {@code null} quando não é possível ligar,
     * depois de escrever uma mensagem adequada para a consola.
     */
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

    /** Mantém a ligação aberta enquanto o aparelho está em execução e fecha-a ao terminar. */
    private void closeWhenApplicationEnds() {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            close();
        }, "fechar-ligacao-iscot"));
    }

    /**
     * Envia um evento para o servidor. Não é synchronized: em cada aparelho só UMA thread envia (a do
     * Swing nos sensores, a recetora nos atuadores e decisores, a main no cliente de teste). O out está
     * confinado a essa thread, por isso não é um recurso partilhado e não precisa de cadeado.
     */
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

    /**
     * Arranca a thread que recebe ordens do servidor e entrega cada Event ao aparelho pelo callback.
     * Só os atuadores a usam nesta fase; sensores apenas enviam. É chamado uma vez, pela main.
     */
    public void startReceiving(Consumer<Event> receiver) {
        if (receiving) {
            throw new IllegalStateException("A receção de eventos já foi iniciada.");
        }
        receiving = true;

        Thread receiverThread = new Thread(() -> receiveEvents(receiver), "recetor-iscot");
        receiverThread.setDaemon(true);
        receiverThread.start();
    }

    /**
     * Para os decisores, que não têm janela: recebe na thread de quem chama (a main) até a ligação
     * acabar. Com o startReceiving, a recetora é daemon e nada segura o programa vivo, por isso um
     * decisor terminava logo depois de se registar. Aqui a main fica bloqueada no mesmo ciclo de
     * receção (e, portanto, também confirma o consumo de cada evento).
     */
    public void receiveUntilClosed(Consumer<Event> receiver) {
        if (receiving) {
            throw new IllegalStateException("A receção de eventos já foi iniciada.");
        }
        receiving = true;
        receiveEvents(receiver);
    }

    /** Ciclo bloqueante de receção: corre na recetora (atuadores) ou na main (decisores). */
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
     * Phase 7: confirm consumption only after the callback has processed the received event.
     * This message is not an Event and does not enter a topic: ClientHandler uses it to count down
     * the latch for the event it just delivered. The receiver and callback use the same thread, so
     * this client has no concurrent writer here.
     */
    private void confirmConsumption() {
        try {
            out.writeObject(new ConsumptionConfirmation());
            out.flush();
            out.reset();
        } catch (IOException e) {
            System.err.println("Connection to the server failed while confirming consumption: " + e.getMessage());
            close();
        }
    }
    /**
     * Fecha o socket e, consequentemente, os dois streams. Pode ser chamado mais de uma vez e de qualquer
     * thread (o shutdown hook, a recetora, o send): o socket.close() do Java já é seguro para isso.
     * NÃO pode ser synchronized: se um send ficasse preso a escrever com o cadeado na mão, o close
     * ficava à espera dele, e só o close o desbloquearia. Ficavam à espera um do outro (bloqueio).
     */
    public void close() {
        try {
            socket.close();
        } catch (IOException e) {
            // A ligação já pode ter sido fechada pelo servidor ou pelo shutdown hook.
        }
    }
}
