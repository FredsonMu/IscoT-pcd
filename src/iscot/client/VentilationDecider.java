package iscot.client;

import iscot.common.AreaVentilationOrderEvent;
import iscot.common.Event;
import iscot.common.HumiditySensorEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Decisor da ventilação: transforma leituras da humidade do ar em ordens de ventilação.
 *
 * O enunciado pede ventilação quando o ar está húmido, mas não define o limiar. Para a demonstração,
 * humidade acima de 60% liga a ventilação; humidade igual ou abaixo de 60% desliga-a.
 */
public class VentilationDecider {

    private static final double HUMIDITY_THRESHOLD_PERCENT = 60.0;

    private final BrokerConnection connection;
    private final Areas area;
    private Boolean ventilationOn;

    private VentilationDecider(BrokerConnection connection, Areas area) {
        this.connection = connection;
        this.area = area;
    }

    private void start() {
        connection.receiveUntilClosed(this::handleEvent);   // a main fica aqui até a ligação acabar
    }

    private void handleEvent(Event event) {
        if (!(event instanceof HumiditySensorEvent) || event.getArea() != area) {
            return;
        }

        boolean nextVentilationOn = ((HumiditySensorEvent) event).getHumidity()
                > HUMIDITY_THRESHOLD_PERCENT;
        if (ventilationOn != null && ventilationOn.booleanValue() == nextVentilationOn) {
            return;
        }

        ventilationOn = nextVentilationOn;
        connection.send(new AreaVentilationOrderEvent(area, nextVentilationOn));
    }

    /** Liga-se ao servidor como decisor da área indicada. */
    public static void main(String[] args) {
        if (args.length != 3) {
            System.err.println("Invalid arguments!");
            return;
        }

        Areas area = Areas.valueOf(args[2]);
        BrokerConnection connection = BrokerConnection.connect(args[0], args[1], area, Type.DECIDER);
        if (connection != null) {
            new VentilationDecider(connection, area).start();
        }
    }
}
