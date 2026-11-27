package iscot.test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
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
import iscot.server.Server;

/**
 * IscotTests — verificação da hierarquia de eventos, sem janelas nem rede.
 *
 * ==================================================================================
 * PLANO
 *   Tarefa:        F7 · feature/testes-eventos · FREDSON, 7.ª CLASSE A FAZER
 *   Revisor:       Celso
 *   Fase:          2 (criação da hierarquia de eventos)
 *   Etapa:         3 (seg 9 nov). Corrida em conjunto no Ponto 2.
 *   Precisa de:    ENTREGAS A e B do Celso (C1 a C4). Os passos 1 e 2 podem começar logo com os
 *                  eventos-modelo.
 * ==================================================================================
 *
 * PARA QUE SERVE
 *   Mostra numa só execução toda a hierarquia a funcionar, ao contrário das janelas. Regra do grupo:
 *   quem escreve o teste não escreveu a classe.
 *
 * PASSOS (por esta ordem)
 *
 *   Passo 1 · Criar a ferramenta de verificação
 *     Lógica sugerida: um método auxiliar que compara o esperado com o obtido, escreve OK ou FALHOU e
 *       conta falhas.
 *     Porquê: todos os passos seguintes o usam, e a saída fica boa para mostrar na apresentação.
 *
 *   Passo 2 · Verificar o formato do texto
 *     Lógica sugerida: criar cada um dos 9 eventos e comparar com o texto das notas da sua classe.
 *     Porquê: os dois formatos dos slides são os mais importantes. Se falhar, avisar o Celso.
 *     Liga-se a: todos os eventos; Event, Passo 4.
 *
 *   Passo 3 · Verificar o tipo
 *     Lógica sugerida: 4 leituras dizem SENSOR, 4 ordens dizem DECIDER; o RegistrationEvent diz o tipo
 *       que recebeu.
 *     Liga-se a: SensorEvent, HighLevelOrderEvent, RegistrationEvent.
 *
 *   Passo 4 · Verificar a hierarquia e a área
 *     Lógica sugerida: guardar os eventos numa coleção de Event, percorrê-la e testar com instanceof.
 *     Porquê: percorrer sem saber a classe concreta é polimorfismo; é uma boa resposta na apresentação.
 *     Liga-se a: Event, SensorEvent, HighLevelOrderEvent.
 *
 *   Passo 5 · Verificar a serialização
 *     Lógica sugerida: escrever cada evento num stream de objetos em memória, voltar a lê-lo e comparar
 *       o texto.
 *     Porquê: prepara a fase 5 sem precisar de rede.
 *     Liga-se a: Event, Passo 1.
 *
 *   Passo 6 · Resumo
 *     Escrever quantas verificações passaram e falharam. "09 Testes" fica todo OK.
 *
 * CONCEITOS DA UC A USAR
 *   Polimorfismo; instanceof; streams de objetos.
 *
 * OPÇÕES PARA COMEÇAR (escolher e saber dizer porquê)
 *   Como organizar os testes:
 *     A) Um main que escreve OK ou FALHOU. Corre sem configurar nada. [sugestão]
 *     B) JUnit, que já vem no Eclipse. Melhores relatórios, mas exige alterar o Build Path.
 *   Como comparar os textos:
 *     A) O método auxiliar do Passo 1. [sugestão]
 *     B) A palavra-chave assert. Atenção: vem desligada por defeito e exige a opção -ea.
 *
 * NA APRESENTAÇÃO
 *   É a prova da fase 2: lançar "09 Testes" e mostrar a consola.
 */
public class IscotTests {

    /** Quantas verificações passaram e quantas falharam (o programa só tem uma thread). */
    private static int passaram = 0;
    private static int falharam = 0;

    /**
     * Passo 1: compara o valor esperado com o obtido, escreve OK ou FALHOU e conta o resultado.
     * Em caso de falha, mostra os dois valores, para se ver logo a diferença.
     */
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

    /**
     * Passo 5: escreve o objeto num stream de objetos, em memória, e volta a lê-lo.
     * É o que vai acontecer na fase 5, mas com um socket no lugar dos bytes em memória.
     */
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
        System.out.println("=== 5. Ids únicos com várias threads ao mesmo tempo (Server, fase 4) ===");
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
        System.out.println("Resultado: " + passaram + " passaram, " + falharam + " falharam.");
    }
}
