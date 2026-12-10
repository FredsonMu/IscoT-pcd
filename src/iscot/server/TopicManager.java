package iscot.server;

import java.util.HashMap;
import java.util.Map;

import iscot.common.Event;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * TopicManager — o "arquivo" dos tópicos: dá o tópico certo a quem o pede, criando-o se ainda não existir.
 *
 * Tarefa F13 (fase 6), Fredson. Enunciado, secção 1: "Os eventos são separados no servidor por
 * tópicos, que são agrupamentos de eventos de um mesmo tema a ser tratado."
 *
 * Usa um HashMap porque a pergunta é sempre "qual é o tópico de (canal, área)?": uma procura por
 * chave, que o mapa resolve indo direto ao tópico, sem percorrer os outros.
 * O HashMap não é seguro com várias threads (tal como o ArrayList), e é partilhado por todos os
 * ClientHandler: por isso o acesso é synchronized. Não se usa o ConcurrentHashMap: é de
 * java.util.concurrent, que o enunciado proíbe.
 */
public class TopicManager {

    /** chave "CANAL-ÁREA" (ex.: "SENSOR-LivingRoom") → o tópico. Só se mexe com o cadeado. */
    private final Map<String, Topic> topics = new HashMap<>();

    /**
     * Devolve o tópico de (canal, área). Se ainda não existir, cria-o.
     *
     * É um CHECK-THEN-ACT ("se não existe, cria"): tem de ser synchronized. Sem cadeado, duas threads
     * podiam ver as duas "não existe" e criar DOIS tópicos para o mesmo tema; os eventos publicados
     * num nunca chegavam aos subscritores do outro.
     *
     * F14: quando cria um tópico, arranca também o seu TopicDispatcher (uma thread por tópico). Fica
     * dentro do mesmo cadeado, por isso cada tópico tem exatamente UM dispatcher. O start() é rápido
     * (não espera por nada), por isso não prende o cadeado.
     */
    public synchronized Topic getTopic(Type channel, Areas area) {
        String key = channel + "-" + area;
        Topic topic = topics.get(key);            // check
        if (topic == null) {
            topic = new Topic(channel, area);     // act
            topics.put(key, topic);
            new TopicDispatcher(topic).start();   // F14: cada tópico tem a sua thread de entrega
        }
        return topic;
    }

    /**
     * O tópico onde um evento é publicado: (o tipo do evento, a área do evento).
     * LightSensorEvent da sala → (SENSOR, LivingRoom); AreaLightingOrderEvent da sala → (DECIDER, LivingRoom).
     * Polimorfismo: não é preciso saber a classe concreta, cada evento já sabe dizer o seu getType().
     */
    public Topic topicFor(Event event) {
        return getTopic(event.getType(), event.getArea());
    }

    /** Quantos tópicos existem (para os testes e para os logs). */
    public synchronized int count() {
        return topics.size();
    }
}
