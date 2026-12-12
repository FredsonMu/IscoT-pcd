package iscot.client;

import iscot.common.AreaTemperatureOrderEvent;
import iscot.common.Event;
import iscot.common.TemperatureSensorEvent;
import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.enums.Type;

/**
 * Decisor de temperatura: transforma leituras do termómetro em modos para o ar condicionado.
 *
 * O enunciado prevê aquecer ou arrefecer quando uma temperatura é ultrapassada, sem indicar valores.
 * Para a demonstração, abaixo de 18 °C envia Aquecimento, acima de 25 °C envia Frio e entre ambos
 * (inclusive) envia Desligado.
 */
public class TemperatureDecider {

    private static final double HEATING_THRESHOLD_CELSIUS = 18.0;
    private static final double COOLING_THRESHOLD_CELSIUS = 25.0;

    private final BrokerConnection connection;
    private final Areas area;
    private AirConditioningMode mode;

    private TemperatureDecider(BrokerConnection connection, Areas area) {
        this.connection = connection;
        this.area = area;
    }

    private void start() {
        connection.receiveUntilClosed(this::handleEvent);   // a main fica aqui até a ligação acabar
    }

    private void handleEvent(Event event) {
        if (!(event instanceof TemperatureSensorEvent) || event.getArea() != area) {
            return;
        }

        AirConditioningMode nextMode = modeFor(((TemperatureSensorEvent) event).getTemperature());
        if (nextMode == mode) {
            return;
        }

        mode = nextMode;
        connection.send(new AreaTemperatureOrderEvent(area, nextMode));
    }

    /** Escolhe o modo de conforto para os limites de demonstração definidos acima. */
    private static AirConditioningMode modeFor(double temperature) {
        if (temperature < HEATING_THRESHOLD_CELSIUS) {
            return AirConditioningMode.Aquecimento;
        }
        if (temperature > COOLING_THRESHOLD_CELSIUS) {
            return AirConditioningMode.Frio;
        }
        return AirConditioningMode.Desligado;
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
            new TemperatureDecider(connection, area).start();
        }
    }
}
