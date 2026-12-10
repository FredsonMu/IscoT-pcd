package iscot.server;

import java.util.List;

import iscot.common.Event;

/**
 * TopicDispatcher — a thread que entrega os eventos de UM tópico aos seus subscritores, pela ordem.
 *
 * Tarefa F14 (fase 6), Fredson. É o "encaminhamento" da fase 6 ("funcionalidades de manutenção e
 * encaminhamento de eventos"): o Topic (F13) guarda os eventos, o TopicDispatcher leva-os.
 *
 * É o CONSUMIDOR do produtor-consumidor (aula 04): os ClientHandler produzem (publish no Topic), este
 * consome. A coordenação (wait / notifyAll) está no Topic, no recurso partilhado, e não aqui: "A
 * coordenação é sempre feita no recurso partilhado!" (aula 04). Esta thread só chama os métodos dele.
 *
 * Há UMA thread por tópico: cada tópico avança ao seu ritmo. Uma lâmpada lenta da sala não atrasa as
 * ordens do jardim (enunciado: "O servidor avança para o próximo evento disponível em cada tópico").
 */
public class TopicDispatcher extends Thread {

    private final Topic topic;

    public TopicDispatcher(Topic topic) {
        super("dispatcher-" + topic.getChannel() + "-" + topic.getArea());
        this.topic = topic;
        setDaemon(true);        // não impede o servidor de terminar
    }

    /**
     * O ciclo: esperar pela cabeça, entregá-la a todos os subscritores, tirá-la, e repetir.
     * Fase 6: a cabeça sai logo a seguir a ser entregue. Fase 7: só sai depois das confirmações (latch).
     */
    @Override
    public void run() {
        try {
            while (true) {
                Event head = topic.waitForHead();                          // dorme se a fila está vazia
                List<ClientHandler> subscribers = topic.subscribersSnapshot();  // fotografia, sem cadeado
                int delivered = 0;
                for (ClientHandler subscriber : subscribers) {
                    if (subscriber.send(head)) {                           // o send synchronized do F12
                        delivered++;
                    }
                }
                topic.removeHead();                                        // fase 6: sai logo
                System.out.println("[" + getName() + "] " + head + "; entregue a "
                        + delivered + " subscritor(es)");
            }
        } catch (InterruptedException e) {
            // pediram a esta thread para parar: sai do ciclo e termina
        }
    }
}
