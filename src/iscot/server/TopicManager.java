package iscot.server;

import java.util.HashMap;
import java.util.Map;

import iscot.common.Event;
import iscot.enums.Areas;
import iscot.enums.Type;

/** Os tópicos do servidor, um por par (canal, área). Cada tópico tem o seu TopicDispatcher. */
public class TopicManager {

    private final Map<String, Topic> topics = new HashMap<>();

    /** Devolve o tópico, criando-o se ainda não existir (check-then-act, por isso synchronized). */
    public synchronized Topic getTopic(Type channel, Areas area) {
        String key = channel + "-" + area;
        Topic topic = topics.get(key);
        if (topic == null) {
            topic = new Topic(channel, area);
            topics.put(key, topic);
            new TopicDispatcher(topic).start();
        }
        return topic;
    }

    /** O tópico onde um evento é publicado: (tipo de quem o publica, área). */
    public Topic topicFor(Event event) {
        return getTopic(event.getType(), event.getArea());
    }

    public synchronized int count() {
        return topics.size();
    }
}
