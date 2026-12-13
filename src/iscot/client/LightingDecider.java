package iscot.client;

import iscot.common.AreaLightingOrderEvent;
import iscot.common.Event;
import iscot.common.LightSensorEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Decisor da iluminação: transforma leituras de luz em ordens para as lâmpadas da mesma área.
 *
 * Os slides definem 500 lux como limiar: abaixo desse valor liga a iluminação; a partir dele desliga-a.
 */
public class LightingDecider {

    private static final double LIGHT_THRESHOLD_LUX = 500.0;

    private final BrokerConnection connection;
    private final Areas area;
    private Boolean lightOn;

    private LightingDecider(BrokerConnection connection, Areas area) {
        this.connection = connection;
        this.area = area;
    }

    /** Recebe na main até a ligação acabar: o decisor não tem janela que mantenha o programa vivo. */
    private void start() {
        connection.receiveUntilClosed(this::handleEvent);
    }

    /** Envia uma ordem apenas quando a decisão de iluminação muda. */
    private void handleEvent(Event event) {
        if (!(event instanceof LightSensorEvent) || event.getArea() != area) {
            return;
        }

        boolean nextLightOn = ((LightSensorEvent) event).getLight() < LIGHT_THRESHOLD_LUX;
        if (lightOn != null && lightOn.booleanValue() == nextLightOn) {
            return;
        }

        lightOn = nextLightOn;
        connection.send(new AreaLightingOrderEvent(area, nextLightOn));
    }

    /** Liga-se ao servidor como decisor da área indicada. */
    public static void main(String[] args) {
        if (args.length != 4) {
            System.err.println("Invalid arguments!");
            return;
        }

        Areas area = Areas.valueOf(args[2]);
        BrokerConnection connection = BrokerConnection.connect(args[0], args[1], area, args[3], Type.DECIDER);
        if (connection != null) {
            new LightingDecider(connection, area).start();
        }
    }
}
