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
 * ClientHandler — a thread do servidor dedicada a um cliente: regista-o, lê os seus eventos e envia-lhe
 * o que for preciso.
 *
 * ==================================================================================
 * PLANO
 *   Tarefas:       F10 (registo, fase 4) · F11 (ciclo de eventos, fase 5) · F12 (envio seguro e saída)
 *                  branches feature/client-handler-registo e feature/client-handler-eventos
 *                  FREDSON, 2.ª CLASSE DAS FASES 4 E 5
 *   Revisor:       Celso
 *   Fase:          4 (Passos 1 a 4) e 5 (Passos 5 a 8)
 *   Precisa de:    F9 (Server: ids e lista de clientes); RegistrationEvent (já na main).
 *   Quem espera:   Celso, para o Ponto 1 (registo) e o Ponto 2 (troca de eventos).
 * ==================================================================================
 *
 * O QUE O ENUNCIADO PEDE
 *   1.1: "Cada cliente deve ter uma thread dedicada no servidor, que gere as interações com ele,
 *   incluindo (mas não limitado a) envio e receção de eventos."
 *   2.1: "Se o tipo não existir a ligação é recusada."
 *   Fase 5: "envio de eventos, através de canais de objetos".
 *
 * ---------------------------------------------------------------------------------- FASE 4
 *
 *   Passo 1 · Ser uma thread
 *     Lógica sugerida: estender Thread (ou implementar Runnable); recebe no construtor o socket e o Server.
 *     Porquê: cada cliente precisa de alguém só para ele, à espera do que ele envia.
 *     Pesquisar: extends Thread vs implements Runnable (aula 02).
 *
 *   Passo 2 · Criar os streams pela ordem certa
 *     Lógica sugerida: PRIMEIRO o ObjectOutputStream, com flush(); SÓ DEPOIS o ObjectInputStream.
 *     Porquê: o construtor do ObjectInputStream fica à espera do "cabeçalho" que o outro lado envia ao
 *       criar o seu ObjectOutputStream. Se os dois lados criassem primeiro o input, ficavam os dois à
 *       espera um do outro, para sempre: um DEADLOCK entre dois processos.
 *     Liga-se a: BrokerConnection (Celso), que faz o mesmo do lado do cliente (contrato do Ponto 0).
 *
 *   Passo 3 · Ler e validar o registo
 *     Lógica sugerida: a primeira coisa a ler tem de ser um RegistrationEvent. Validar o tipo:
 *       SENSOR, DECIDER ou ACTUATOR são aceites; DWC (ou outra coisa) é recusado.
 *     Porquê: é a regra "se o tipo não existir a ligação é recusada". O professor diz que o DWC
 *       "pode ser ignorado": tratamo-lo como tipo que não existe.
 *     Liga-se a: RegistrationEvent (Celso, C4); Server (ids).
 *
 *   Passo 4 · Registar ou recusar
 *     Lógica sugerida: se for válido, pedir o id ao Server, entrar na lista de clientes e escrever na
 *       consola do servidor. Se não, escrever o motivo na consola e fechar o socket.
 *     Porquê: o enunciado (2.1) diz que o servidor cria o id, não que o envia ao cliente; e que a
 *       ligação é recusada, por isso recusar é fechar a ligação. Um cliente recusado não fica a ocupar
 *       uma thread.
 *     Log sugerido: "[LivingRoom-ACTUATOR-3] registado" / "registo recusado: tipo DWC".
 *
 * ---------------------------------------------------------------------------------- FASE 5
 *
 *   Passo 5 · O ciclo de leitura
 *     Lógica sugerida: enquanto a ligação estiver aberta, ler um evento e tratá-lo.
 *     Porquê: o readObject() BLOQUEIA até chegar algo. Como cada cliente tem a sua thread, esperar por
 *       um cliente não impede os outros de serem atendidos.
 *
 *   Passo 6 · Validar quem envia o quê
 *     Lógica sugerida: o servidor recebe um Event e pergunta-lhe o que é (instanceof). Um SENSOR só
 *       pode enviar SensorEvent; um DECIDER só HighLevelOrderEvent; um ACTUATOR não publica nada.
 *       O que não cumprir: escrever um aviso e ignorar (a ligação continua).
 *       A área do evento NÃO é verificada: o enunciado não o pede (ver a dúvida sobre os decisores).
 *     Porquê: enunciado, secção 1: "os clientes sensores apenas publicam eventos do tipo Sensor, os
 *       decisores [...] publicam do tipo Highlevel". O servidor é quem garante as regras.
 *     Conceito: polimorfismo; o servidor não sabe a classe concreta do que recebe.
 *
 *   Passo 7 · Reencaminhar (TEMPORÁRIO, só na fase 5)
 *     Lógica sugerida: uma ordem recebida é enviada a todos os atuadores da mesma área (pela lista do
 *       Server). Uma leitura só é escrita na consola, porque ainda não há decisores.
 *     Porquê: prova que o canal funciona nos dois sentidos (servidor → atuador).
 *     Na fase 6: isto é substituído pelos tópicos e pelo TopicDispatcher.
 *
 *   Passo 8 · Enviar com segurança e sair de forma limpa (F12, feito: send synchronized com reset)
 *     Lógica sugerida: um método send synchronized, usado sempre que alguém envia a este cliente; e um
 *       finally que, quando a ligação acaba, tira o cliente da lista e fecha o socket.
 *     Porquê: com o reencaminhamento, a thread de OUTRO cliente (o decisor) pode estar a enviar para
 *       este no mesmo instante em que este responde a algo: os bytes misturavam-se no socket
 *       (StreamCorruptedException). E quando o cliente fecha a janela, o readObject() lança uma exceção
 *       (EOFException, SocketException): o servidor não pode rebentar.
 *     Conceitos: race condition no stream; synchronized; try/finally.
 *     Pesquisar: ObjectOutputStream.reset() (a cache de objetos já enviados).
 *
 * CONCEITOS DA CADEIRA
 *   Threads (aula 02); streams de objetos e serialização; race condition e synchronized (aula 03);
 *   deadlock (ordem dos streams); polimorfismo e instanceof.
 *
 * OPÇÕES
 *   Quem envia ao cliente:
 *     A) Qualquer thread chama o send synchronized deste handler. [sugestão] Simples.
 *     B) Este handler tem uma fila de saída e só a sua thread envia. Cumpre à letra "a thread
 *        dedicada gere o envio", mas precisa de mais uma thread e de uma fila feita por nós.
 *        Perguntar ao professor.
 *
 * PRONTA QUANDO
 *   Fase 4: aceita e recusa registos corretamente, com o log certo. Fase 5: recebe os eventos de cada
 *   cliente, reencaminha as ordens e sobrevive a um cliente que fecha a janela.
 */
public class ClientHandler extends Thread {

    private final Socket socket;
    private final Server server;

    /** Passo 2: os streams de objetos deste cliente. Por agora, só esta thread os usa. */
    private ObjectOutputStream out;
    private ObjectInputStream in;

    /** Passo 4: quem é o cliente. Ficam preenchidos quando o registo é aceite. */
    private String deviceId;
    private Type type;
    private Areas area;

    /** F14: o tópico que este cliente recebe (null para os sensores, que só publicam). */
    private Topic subscribedTopic;

    /**
     * F16: o latch do evento que este cliente ainda tem de confirmar (null se não deve nada).
     * Escrito pelo TopicDispatcher (expectConfirmation) e lido por esta thread quando chega a
     * confirmação: duas threads, por isso só se mexe com o cadeado deste handler.
     */
    private ModifiedCountdownLatch pendingConfirmation;

    /** Passo 1: corre na thread main do servidor, por isso só guarda o que recebe e não espera por nada. */
    public ClientHandler(Socket socket, Server server) {
        super("handler-" + socket.getPort());
        this.socket = socket;
        this.server = server;
    }

    /** O trabalho desta thread, do princípio ao fim da ligação com o seu cliente. */
    @Override
    public void run() {
        try {
            openStreams();
            if (!register()) {
                return;                                   // recusado: o finally fecha a ligação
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
                subscribedTopic.unsubscribe(this);        // F14: deixa de receber os eventos do tópico
            }
            confirmConsumption();                         // F16: se devia uma confirmação, desconta-a já
            close();
        }
    }

    /**
     * Passo 2: PRIMEIRO o ObjectOutputStream, com flush(); SÓ DEPOIS o ObjectInputStream.
     * O construtor do ObjectInputStream espera o cabeçalho do outro lado. Se os dois lados criassem
     * primeiro o input, ficavam à espera um do outro para sempre (deadlock).
     */
    private void openStreams() throws IOException {
        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();
        in = new ObjectInputStream(socket.getInputStream());
    }

    /**
     * Passos 3 e 4: lê o primeiro objeto, que tem de ser um RegistrationEvent com um tipo que existe.
     * Se for válido, pede um id ao Server e guarda quem é o cliente. Devolve true se ficou registado.
     * Se não for válido, escreve o motivo e devolve false: a ligação é recusada (enunciado, 2.1).
     */
    private boolean register() throws IOException, ClassNotFoundException {
        Object first = in.readObject();                   // bloqueia até o cliente enviar algo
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
        deviceId = server.nextDeviceId(area, type);       // synchronized: só uma thread de cada vez
        setName(deviceId);                                // a partir daqui, os logs mostram o id
        subscribe();                                      // DEPOIS de preencher a ficha e os streams
        System.out.println("[" + deviceId + "] registado: " + registration
                + (subscribedTopic != null ? "; recebe " + subscribedTopic : ""));
        return true;
    }

    /**
     * F14: a subscrição é automática, a partir do tipo e da área do registo (enunciado, secção 1: "os
     * decisores consomem do tipo Sensor [...] e os atuadores apenas consomem eventos Highlevel"):
     *   DECIDER  → o tópico das leituras da sua área  (SENSOR, área)
     *   ACTUATOR → o tópico das ordens da sua área    (DECIDER, área)
     *   SENSOR   → nenhum (só publica)
     * O subscribe é synchronized no Topic, e o dispatcher lê os subscritores com o mesmo cadeado: por
     * isso, quando o dispatcher vê este handler, já vê o out criado e a ficha preenchida.
     */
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

    /** Os tipos de cliente do sistema. O DWC "pode ser ignorado" (professor): tratamo-lo como inexistente. */
    private static boolean isKnownType(Type t) {
        return t == Type.SENSOR || t == Type.DECIDER || t == Type.ACTUATOR;
    }

    /** Recusar é não registar e fechar a ligação (o finally do run). O enunciado não prevê resposta. */
    private void refuse(String reason) {
        System.out.println("[" + getName() + "] registo recusado: " + reason);
    }

    /**
     * Passos 5 a 7: lê eventos enquanto a ligação estiver aberta e trata cada um conforme quem o envia
     * (enunciado, secção 1). Quando o cliente fecha, readObject() lança exceção e o run() termina.
     */
    private void handleEvents() throws IOException, ClassNotFoundException {
        while (true) {
            Object received = in.readObject();            // Passo 5: bloqueia só esta thread
            if (received instanceof ConsumptionConfirmation) {
                // F16: o cliente consumiu o evento que o dispatcher lhe entregou: desce o latch desse evento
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

            // Passo 6: quem envia o quê. "os clientes sensores apenas publicam eventos do tipo Sensor,
            // os decisores [...] publicam do tipo Highlevel, e os atuadores apenas consomem".
            boolean allowed = (type == Type.SENSOR && event instanceof SensorEvent)
                    || (type == Type.DECIDER && event instanceof HighLevelOrderEvent);
            if (allowed) {
                // F14: publica no tópico do evento, (tipo do evento, área do evento). Já não entrega
                // diretamente: quem entrega é o TopicDispatcher desse tópico, pela ordem da fila.
                Topic topic = server.getTopicManager().topicFor(event);
                topic.publish(event);
                System.out.println("[" + deviceId + "] publicou em " + topic + ": " + event);
            } else {
                warn("um " + type + " não pode publicar " + event.getClass().getSimpleName());
            }
        }
    }

    /** Um aviso: o evento é ignorado, mas a ligação continua. */
    private void warn(String message) {
        System.out.println("[" + deviceId + "] aviso: " + message + " (ignorado)");
    }

    /**
     * Passo 8 (F12): envia um evento a ESTE cliente. Desde o F14 é chamado pelo TopicDispatcher do tópico
     * que este cliente subscreve: como cada cliente subscreve UM tópico, hoje só UMA thread lhe escreve.
     * O synchronized fica por precaução (se um cliente passar a subscrever mais de um tópico, passam a
     * ser várias threads); não cria bloqueios, porque o close() deste handler não usa este cadeado.
     * synchronized: o cadeado é o DESTE handler, por isso só uma thread de cada vez escreve no seu out.
     * Sem ele, os bytes de dois objetos misturavam-se no fio e o cliente lia lixo.
     * Devolve false se a ligação já não existe: o erro fica neste cliente e não afeta quem envia.
     */
    public synchronized boolean send(Event event) {
        try {
            out.writeObject(event);
            out.reset();        // esquece os objetos já enviados (ver a explicação do F12)
            out.flush();
            return true;
        } catch (IOException e) {
            System.out.println("[" + getName() + "] não foi possível enviar " + event + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * F16: o TopicDispatcher avisa que vai entregar um evento a este cliente e que a confirmação dele
     * deve descer este latch. Chamado ANTES do send, para a confirmação nunca chegar antes do aviso.
     */
    public synchronized void expectConfirmation(ModifiedCountdownLatch latch) {
        pendingConfirmation = latch;
    }

    /**
     * F16: conta a confirmação deste cliente, UMA vez: tira o latch pendente (com o cadeado) e faz
     * countdown() nele (já sem o cadeado). Devolve false se não havia nada por confirmar.
     * Chamado em três casos: chegou a ConsumptionConfirmation (esta thread); o send falhou (o
     * dispatcher); o cliente desligou-se (o finally do run). Como o latch é tirado ao contar, a mesma
     * entrega nunca é contada duas vezes.
     */
    public boolean confirmConsumption() {
        ModifiedCountdownLatch latch;
        synchronized (this) {
            latch = pendingConfirmation;
            pendingConfirmation = null;
        }
        if (latch == null) {
            return false;
        }
        latch.countdown();                                // fora do cadeado do handler: um cadeado de cada vez
        return true;
    }

    /**
     * F16: o tempo limite acabou sem a confirmação deste cliente. Esquece-a, para uma confirmação
     * atrasada não descer o latch do evento seguinte. Só apaga se ainda for o latch desse evento.
     */
    public synchronized void cancelConfirmation(ModifiedCountdownLatch latch) {
        if (pendingConfirmation == latch) {
            pendingConfirmation = null;
        }
    }

    /** Fecha a ligação. Fechar o socket fecha também os streams. */
    private void close() {
        try {
            socket.close();
        } catch (IOException e) {
            // já estava fechado
        }
        System.out.println("[" + getName() + "] ligação fechada");
    }
}
