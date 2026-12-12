package iscot.client;

import iscot.common.AreaIrrigationOrderEvent;
import iscot.common.Event;
import iscot.common.GroundMoistureSensorEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Decisor da rega: transforma leituras da humidade do solo em ordens de irrigação.
 *
 * O enunciado pede rega quando a terra está seca, mas não define o limiar. Para a demonstração,
 * humidade abaixo de 30% liga a rega; humidade igual ou acima de 30% desliga-a.
 */
public class IrrigationDecider {

    private static final double DRY_SOIL_THRESHOLD_PERCENT = 30.0;

    private final BrokerConnection connection;
    private final Areas area;
    private Boolean irrigationOn;

    private IrrigationDecider(BrokerConnection connection, Areas area) {
        this.connection = connection;
        this.area = area;
    }

    private void start() {
        connection.receiveUntilClosed(this::handleEvent);   // a main fica aqui até a ligação acabar
    }

    private void handleEvent(Event event) {
        if (!(event instanceof GroundMoistureSensorEvent) || event.getArea() != area) {
            return;
        }

        boolean nextIrrigationOn = ((GroundMoistureSensorEvent) event).getMoisture()
                < DRY_SOIL_THRESHOLD_PERCENT;
        if (irrigationOn != null && irrigationOn.booleanValue() == nextIrrigationOn) {
            return;
        }

        irrigationOn = nextIrrigationOn;
        connection.send(new AreaIrrigationOrderEvent(area, nextIrrigationOn));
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
            new IrrigationDecider(connection, area).start();
        }
    }
}
