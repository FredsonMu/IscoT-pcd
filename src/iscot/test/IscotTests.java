package iscot.test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

import iscot.common.AreaIrrigationOrderEvent;
import iscot.common.AreaLightingOrderEvent;
import iscot.common.AreaTemperatureOrderEvent;
import iscot.common.AreaVentilationOrderEvent;
import iscot.common.Event;
import iscot.common.GroundMoistureSensorEvent;
import iscot.common.HighLevelOrderEvent;
import iscot.common.HumiditySensorEvent;
import iscot.common.LightSensorEvent;
import iscot.common.RegistrationEvent;
import iscot.common.SensorEvent;
import iscot.common.TemperatureSensorEvent;
import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.enums.Type;
import iscot.server.ClientHandler;
import iscot.server.ModifiedCountdownLatch;
import iscot.server.Server;
import iscot.server.Topic;
import iscot.server.TopicManager;

/**
 * Testes do IscoT, sem janelas nem rede: eventos, ids únicos, tópicos e ModifiedCountdownLatch.
 * Escreve OK ou FALHOU por verificação e um resumo no fim.
 */
public class IscotTests {

    /** Quantas verificações passaram e quantas falharam (o programa só tem uma thread). */
    private static int passaram = 0;
    private static int falharam = 0;

    /** Compara o esperado com o obtido, escreve OK ou FALHOU e conta o resultado. */
    private static void verificar(String descricao, Object esperado, Object obtido) {
        if (Objects.equals(esperado, obtido)) {
            passaram++;
            System.out.println("  OK      " + descricao);
        } else {
            falharam++;
            System.out.println("  FALHOU  " + descricao);
            System.out.println("          esperado: " + esperado);
            System.out.println("          obtido:   " + obtido);
        }
    }

    /** Escreve o objeto num stream de objetos em memória e volta a lê-lo. */
    private static Object idaEVolta(Object objeto) throws IOException, ClassNotFoundException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(objeto);                                  // serializar: objeto -> bytes
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return in.readObject();                                   // desserializar: bytes -> objeto novo
        }
    }

    public static void main(String[] args) {
        System.out.println("=== 1. Formato do texto (toString) ===");
        verificar("LightSensorEvent (formato dos slides)",
                "LightSensorEvent [light=320.0, area=LivingRoom, getType()=SENSOR]",
                new LightSensorEvent(Areas.LivingRoom, 320).toString());
        verificar("TemperatureSensorEvent",
                "TemperatureSensorEvent [temperature=27.0, area=LivingRoom, getType()=SENSOR]",
                new TemperatureSensorEvent(Areas.LivingRoom, 27).toString());
        verificar("HumiditySensorEvent",
                "HumiditySensorEvent [humidity=72.0, area=LivingRoom, getType()=SENSOR]",
                new HumiditySensorEvent(Areas.LivingRoom, 72).toString());
        verificar("GroundMoistureSensorEvent",
                "GroundMoistureSensorEvent [moisture=18.0, area=Garden, getType()=SENSOR]",
                new GroundMoistureSensorEvent(Areas.Garden, 18).toString());
        verificar("AreaLightingOrderEvent (formato dos slides)",
                "AreaLightingOrderEvent [state=true, area=LivingRoom, getType()=DECIDER]",
                new AreaLightingOrderEvent(Areas.LivingRoom, true).toString());
        verificar("AreaVentilationOrderEvent",
                "AreaVentilationOrderEvent [state=true, area=LivingRoom, getType()=DECIDER]",
                new AreaVentilationOrderEvent(Areas.LivingRoom, true).toString());
        verificar("AreaTemperatureOrderEvent",
                "AreaTemperatureOrderEvent [mode=Frio, area=LivingRoom, getType()=DECIDER]",
                new AreaTemperatureOrderEvent(Areas.LivingRoom, AirConditioningMode.Frio).toString());
        verificar("AreaIrrigationOrderEvent",
                "AreaIrrigationOrderEvent [state=true, area=Garden, getType()=DECIDER]",
                new AreaIrrigationOrderEvent(Areas.Garden, true).toString());
        verificar("RegistrationEvent",
                "RegistrationEvent [area=LivingRoom, getType()=ACTUATOR]",
                new RegistrationEvent(Areas.LivingRoom, Type.ACTUATOR).toString());

        // Os 9 eventos numa só lista do tipo Event: daqui para a frente, o código não sabe a classe
        // concreta de cada um (polimorfismo). As áreas variam de propósito, para testar o getArea().
        Event[] eventos = {
            new LightSensorEvent(Areas.Kitchen, 100),
            new TemperatureSensorEvent(Areas.WC, 21),
            new HumiditySensorEvent(Areas.LivingRoom, 50),
            new GroundMoistureSensorEvent(Areas.Garden, 30),
            new AreaLightingOrderEvent(Areas.BedRoom, false),
            new AreaVentilationOrderEvent(Areas.Kitchen, false),
            new AreaTemperatureOrderEvent(Areas.WC, AirConditioningMode.Aquecimento),
            new AreaIrrigationOrderEvent(Areas.Garden, false),
            new RegistrationEvent(Areas.LivingRoom, Type.SENSOR)
        };
        Areas[] areasEsperadas = {
            Areas.Kitchen, Areas.WC, Areas.LivingRoom, Areas.Garden,
            Areas.BedRoom, Areas.Kitchen, Areas.WC, Areas.Garden,
            Areas.LivingRoom
        };
        Type[] tiposEsperados = {
            Type.SENSOR, Type.SENSOR, Type.SENSOR, Type.SENSOR,
            Type.DECIDER, Type.DECIDER, Type.DECIDER, Type.DECIDER,
            Type.SENSOR      // o registo: o tipo do cliente que se regista
        };

        System.out.println();
        System.out.println("=== 2. Tipo (getType) ===");
        for (int i = 0; i < eventos.length; i++) {
            Event e = eventos[i];
            verificar(e.getClass().getSimpleName() + " é " + tiposEsperados[i], tiposEsperados[i], e.getType());
        }
        // O tipo do registo não é fixo: é o que recebeu no construtor.
        verificar("RegistrationEvent criado com DECIDER é DECIDER",
                Type.DECIDER, new RegistrationEvent(Areas.WC, Type.DECIDER).getType());

        System.out.println();
        System.out.println("=== 3. Hierarquia (instanceof) e área (getArea) ===");
        for (int i = 0; i < eventos.length; i++) {
            Event e = eventos[i];
            String nome = e.getClass().getSimpleName();
            boolean eLeitura = i < 4;              // os 4 primeiros são leituras
            boolean eOrdem = i >= 4 && i < 8;      // os 4 seguintes são ordens; o último é o registo
            verificar(nome + (eLeitura ? " é" : " não é") + " SensorEvent", eLeitura, e instanceof SensorEvent);
            verificar(nome + (eOrdem ? " é" : " não é") + " HighLevelOrderEvent", eOrdem, e instanceof HighLevelOrderEvent);
            verificar(nome + " tem a área " + areasEsperadas[i], areasEsperadas[i], e.getArea());
        }

        System.out.println();
        System.out.println("=== 4. Serialização (ida e volta num stream de objetos) ===");
        for (Event e : eventos) {
            String nome = e.getClass().getSimpleName();
            try {
                Object copia = idaEVolta(e);
                verificar(nome + " volta igual", e.toString(), copia.toString());
                verificar(nome + " volta como um objeto novo", true, copia != e);
            } catch (IOException | ClassNotFoundException erro) {
                verificar(nome + " pode ser serializado", "sem erro", erro.toString());
            }
        }

        System.out.println();
        System.out.println("=== 5. Ids únicos com várias threads ao mesmo tempo (Server) ===");
        // 10 threads pedem 1000 ids cada uma, todas ao mesmo tempo, ao mesmo Server.
        // Sem o synchronized em nextDeviceId, o "nextNumber++" de duas threads pode intercalar-se
        // (ler, somar, escrever) e dar o mesmo número duas vezes: é uma race condition.
        final Server servidor = new Server(0);   // só para os ids: não abre nenhum porto
        final String[][] ids = new String[10][1000];
        Thread[] threads = new Thread[10];
        for (int i = 0; i < threads.length; i++) {
            final int n = i;
            threads[i] = new Thread(() -> {
                for (int j = 0; j < 1000; j++) {
                    ids[n][j] = servidor.nextDeviceId(Areas.LivingRoom, Type.SENSOR);
                }
            });
            threads[i].start();
        }
        try {
            for (Thread th : threads) {
                th.join();                              // a main espera que todas acabem
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Set<String> diferentes = new HashSet<>();
        for (String[] linha : ids) {
            for (String id : linha) {
                diferentes.add(id);
            }
        }
        verificar("10 threads × 1000 pedidos dão 10000 ids diferentes", 10000, diferentes.size());
        verificar("o próximo id continua a contagem",
                "LivingRoom-SENSOR-10001", servidor.nextDeviceId(Areas.LivingRoom, Type.SENSOR));

        System.out.println();
        System.out.println("=== 6. Tópicos: fila FIFO, consumidores, latch e prazo comum ===");
        try {
            testarTopicos(servidor);
        } catch (InterruptedException | IOException e) {
            verificar("os testes dos tópicos correm sem erro", "sem erro", e.toString());
        }

        System.out.println();
        System.out.println("=== 7. ModifiedCountdownLatch: contagem e tempo limite ===");
        try {
            testarLatch();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            verificar("os testes do latch não são interrompidos", "sem interrupção", e.toString());
        }

        System.out.println();
        System.out.println("Resultado: " + passaram + " passaram, " + falharam + " falharam.");
    }

    /** Secção 6: Topic e TopicManager, só com as threads dos clientes. */
    private static void testarTopicos(Server servidor) throws InterruptedException, IOException {
        // 6.1 O TopicManager: um tópico por (canal, área), e o tópico certo para cada evento.
        TopicManager manager = new TopicManager();
        int threadsAntes = Thread.activeCount();
        Topic salaLeituras = manager.getTopic(Type.SENSOR, Areas.LivingRoom);
        verificar("o mesmo (canal, área) devolve o mesmo tópico", true,
                salaLeituras == manager.getTopic(Type.SENSOR, Areas.LivingRoom));
        verificar("outra área dá outro tópico", false,
                salaLeituras == manager.getTopic(Type.SENSOR, Areas.Kitchen));
        verificar("outro canal dá outro tópico", false,
                salaLeituras == manager.getTopic(Type.DECIDER, Areas.LivingRoom));
        verificar("uma leitura da sala vai para (SENSOR, LivingRoom)", "Topic(SENSOR, LivingRoom)",
                manager.topicFor(new LightSensorEvent(Areas.LivingRoom, 150)).toString());
        verificar("uma ordem da sala vai para (DECIDER, LivingRoom)", "Topic(DECIDER, LivingRoom)",
                manager.topicFor(new AreaLightingOrderEvent(Areas.LivingRoom, true)).toString());
        verificar("criar tópicos não cria threads (só há as dos clientes)", threadsAntes, Thread.activeCount());
        try {
            new Topic(Type.ACTUATOR, Areas.WC);
            verificar("um tópico com canal ACTUATOR é recusado", "IllegalArgumentException", "criou o tópico");
        } catch (IllegalArgumentException esperado) {
            verificar("um tópico com canal ACTUATOR é recusado", true, true);
        }

        ClientHandler a = new ClientHandler(new Socket(), servidor);
        ClientHandler b = new ClientHandler(new Socket(), servidor);
        ClientHandler c = new ClientHandler(new Socket(), servidor);

        // 6.2 Sem subscritores, publicar descarta o evento: não há de quem esperar confirmação.
        Topic vazio = new Topic(Type.DECIDER, Areas.WC);
        verificar("sem subscritores, o evento é descartado", false,
                vazio.publish(new AreaLightingOrderEvent(Areas.WC, true)));
        verificar("e a fila continua vazia", 0, vazio.size());

        // 6.3 FIFO: o consumidor recebe pela ordem de publicação; ver a cabeça não a tira.
        Topic ordens = new Topic(Type.DECIDER, Areas.LivingRoom);
        ordens.subscribe(a);
        Event acender = new AreaLightingOrderEvent(Areas.LivingRoom, true);
        Event apagar = new AreaLightingOrderEvent(Areas.LivingRoom, false);
        Event acenderOutraVez = new AreaLightingOrderEvent(Areas.LivingRoom, true);
        ordens.publish(acender);
        ordens.publish(apagar);
        ordens.publish(acenderOutraVez);
        Topic.Delivery d1 = ordens.waitForNext(a, null);
        verificar("FIFO: o consumidor recebe a 1.ª ordem publicada", acender, d1.event);
        verificar("receber a cabeça não a tira da fila", 3, ordens.size());
        verificar("o primeiro a terminar remove a cabeça", true, ordens.finish(acender));
        verificar("terminar outra vez o mesmo evento não remove nada", false, ordens.finish(acender));
        verificar("FIFO: a seguir vem a 2.ª", apagar, ordens.waitForNext(a, acender).event);
        ordens.finish(apagar);
        verificar("FIFO: e depois a 3.ª", acenderOutraVez, ordens.waitForNext(a, apagar).event);
        ordens.finish(acenderOutraVez);
        verificar("no fim a fila fica vazia", 0, ordens.size());

        // 6.4 wait/notifyAll: com a fila vazia, o ClientHandler consumidor espera; publicar acorda-o.
        final Topic jardim = new Topic(Type.SENSOR, Areas.Garden);
        jardim.subscribe(a);
        final Event[] recebido = {null};
        Thread consumidor = new Thread(() -> {
            try {
                recebido[0] = jardim.waitForNext(a, null).event;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        consumidor.start();
        Thread.sleep(300);
        verificar("com a fila vazia, o consumidor fica em espera (WAITING)",
                Thread.State.WAITING, consumidor.getState());
        Event leitura = new GroundMoistureSensorEvent(Areas.Garden, 18);
        jardim.publish(leitura);
        consumidor.join(2000);
        verificar("publicar acorda-o (notifyAll) e ele recebe o evento", leitura, recebido[0]);

        // 6.5 Vários produtores ao mesmo tempo: nada se perde e a ordem de cada um mantém-se.
        final Topic carga = new Topic(Type.SENSOR, Areas.LivingRoom);
        carga.subscribe(a);
        Thread[] produtores = new Thread[10];
        for (int i = 0; i < produtores.length; i++) {
            final int n = i;
            produtores[i] = new Thread(() -> {
                for (int j = 0; j < 1000; j++) {
                    carga.publish(new LightSensorEvent(Areas.LivingRoom, n * 1000 + j));
                }
            });
            produtores[i].start();
        }
        for (Thread produtor : produtores) {
            produtor.join();
        }
        verificar("10 threads × 1000 publicações ao mesmo tempo: nenhuma se perde", 10000, carga.size());
        int[] ultimoDeCada = new int[10];
        java.util.Arrays.fill(ultimoDeCada, -1);
        boolean ordemMantida = true;
        Event ultimo = null;
        while (carga.size() > 0) {
            ultimo = carga.waitForNext(a, ultimo).event;
            carga.finish(ultimo);
            int valor = (int) ((LightSensorEvent) ultimo).getLight();
            int produtor = valor / 1000;
            if (valor <= ultimoDeCada[produtor]) {
                ordemMantida = false;
            }
            ultimoDeCada[produtor] = valor;
        }
        verificar("os eventos de cada produtor saem pela ordem em que ele os publicou", true, ordemMantida);

        // 6.6 Subscritores: entrar, sair, e não repetir.
        Topic cozinha = new Topic(Type.DECIDER, Areas.Kitchen);
        cozinha.subscribe(a);
        cozinha.subscribe(b);
        cozinha.subscribe(a);
        verificar("subscrever duas vezes não repete o subscritor", 2, cozinha.subscriberCount());
        cozinha.unsubscribe(a);
        verificar("o tópico fica só com 1 subscritor", 1, cozinha.subscriberCount());

        // 6.7 Check-then-act: 10 threads pedem o MESMO tópico ao mesmo tempo e recebem o mesmo objeto.
        final TopicManager partilhado = new TopicManager();
        final Topic[] vistos = new Topic[10];
        Thread[] pedidos = new Thread[10];
        for (int i = 0; i < pedidos.length; i++) {
            final int n = i;
            pedidos[i] = new Thread(() -> vistos[n] = partilhado.getTopic(Type.SENSOR, Areas.BedRoom));
            pedidos[i].start();
        }
        for (Thread pedido : pedidos) {
            pedido.join();
        }
        boolean todosIguais = true;
        for (Topic t : vistos) {
            todosIguais = todosIguais && t == vistos[0];
        }
        verificar("10 threads pedem o mesmo tópico ao mesmo tempo: todas recebem o mesmo", true, todosIguais);
        verificar("e só foi criado um tópico", 1, partilhado.count());

        // 6.8 Um evento, vários consumidores: o mesmo latch e o mesmo prazo para todos.
        Topic quarto = new Topic(Type.DECIDER, Areas.BedRoom);
        quarto.subscribe(a);
        quarto.subscribe(b);
        Event ordem = new AreaLightingOrderEvent(Areas.BedRoom, true);
        quarto.publish(ordem);
        Topic.Delivery paraA = quarto.waitForNext(a, null);
        Topic.Delivery paraB = quarto.waitForNext(b, null);
        verificar("os dois consumidores recebem o mesmo latch", true, paraA.latch == paraB.latch);
        verificar("e o mesmo prazo (um só timer por evento)", paraA.deadline, paraB.deadline);

        // 6.9 Quem subscreve a meio de um evento não conta para ele: espera pelo seguinte.
        quarto.subscribe(c);
        final Topic quartoFinal = quarto;
        final Event[] paraC = {null};
        Thread tardio = new Thread(() -> {
            try {
                paraC[0] = quartoFinal.waitForNext(c, null).event;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        tardio.start();
        Thread.sleep(300);
        verificar("quem entrou a meio não recebe o evento atual (fica WAITING)",
                Thread.State.WAITING, tardio.getState());
        paraA.latch.countdown();
        paraB.latch.countdown();
        quarto.finish(ordem);
        Event seguinte = new AreaLightingOrderEvent(Areas.BedRoom, false);
        quarto.publish(seguinte);
        tardio.join(2000);
        verificar("e recebe o evento seguinte", seguinte, paraC[0]);

        // 6.10 Um consumidor sai antes de receber o evento: o latch desce por ele.
        Topic wc = new Topic(Type.DECIDER, Areas.WC);
        wc.subscribe(a);
        wc.subscribe(b);
        Event ordemWc = new AreaLightingOrderEvent(Areas.WC, true);
        wc.publish(ordemWc);
        Topic.Delivery paraAnoWc = wc.waitForNext(a, null);
        wc.unsubscribe(b);
        paraAnoWc.latch.countdown();
        long inicio = System.currentTimeMillis();
        paraAnoWc.latch.await(2000);
        verificar("quem saiu sem receber não faz os outros esperarem", true,
                System.currentTimeMillis() - inicio < 500);

        // 6.11 Tempo limite comum: um consumidor não confirma; os outros desistem todos no prazo.
        final Topic sala = new Topic(Type.DECIDER, Areas.LivingRoom, 600);
        sala.subscribe(a);
        sala.subscribe(b);
        sala.subscribe(c);
        final Event ordemSala = new AreaLightingOrderEvent(Areas.LivingRoom, true);
        sala.publish(ordemSala);
        final long[] saida = new long[2];
        final boolean[] removeu = new boolean[2];
        ClientHandler[] quemConfirma = {a, b};
        Thread[] esperam = new Thread[2];
        for (int i = 0; i < 2; i++) {
            final int n = i;
            final ClientHandler eu = quemConfirma[i];
            esperam[i] = new Thread(() -> {
                try {
                    Topic.Delivery d = sala.waitForNext(eu, null);
                    Thread.sleep(n * 200);            // confirmam em alturas diferentes
                    d.latch.countdown();
                    d.latch.await(d.remainingMs());
                    saida[n] = System.currentTimeMillis();
                    removeu[n] = sala.finish(ordemSala);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            esperam[i].start();
        }
        sala.waitForNext(c, null);                    // c recebe, mas nunca confirma
        for (Thread t : esperam) {
            t.join(3000);
        }
        verificar("com um consumidor calado, os outros desistem no mesmo prazo (diferença < 50 ms)", true,
                Math.abs(saida[0] - saida[1]) < 50);
        verificar("e o evento é removido uma só vez", 1, (removeu[0] ? 1 : 0) + (removeu[1] ? 1 : 0));
        verificar("a fila fica vazia depois do tempo limite", 0, sala.size());
    }

    /** Secção 7: o latch abre ao chegar a zero e deixa de esperar no tempo limite. */
    private static void testarLatch() throws InterruptedException {
        ModifiedCountdownLatch latch = new ModifiedCountdownLatch(2);
        boolean[] terminou = {false};
        Thread espera = new Thread(() -> {
            try {
                latch.await(2000);
                terminou[0] = true;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        espera.start();

        Thread.sleep(100);
        verificar("o await espera enquanto faltam confirmações", Thread.State.TIMED_WAITING,
                espera.getState());
        latch.countdown();
        Thread.sleep(100);
        verificar("uma confirmação ainda não abre o latch", true, espera.isAlive());
        latch.countdown();
        espera.join(1000);
        verificar("duas confirmações abrem o latch", false, espera.isAlive());
        verificar("o await volta quando o contador chega a zero", true, terminou[0]);

        ModifiedCountdownLatch comTimeout = new ModifiedCountdownLatch(1);
        long inicio = System.currentTimeMillis();
        comTimeout.await(200);
        long demorou = System.currentTimeMillis() - inicio;
        verificar("o await respeita o tempo limite", true, demorou >= 180 && demorou < 1000);

        ModifiedCountdownLatch jaAberto = new ModifiedCountdownLatch(1);
        jaAberto.countdown();
        jaAberto.countdown();
        long inicioAberto = System.currentTimeMillis();
        jaAberto.await(1000);
        verificar("countdown extra não fecha um latch já aberto", true,
                System.currentTimeMillis() - inicioAberto < 100);
    }
}
