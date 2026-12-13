package iscot.client;

import java.awt.BorderLayout;

import javax.swing.JFrame;
import javax.swing.JPanel;

import iscot.client.gui.SensorControl;
import iscot.common.GroundMoistureSensorEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

/** Sensor: publica um GroundMoistureSensorEvent sempre que o valor do slider muda. */
public class GroundMoistureSensor {

    public static void main(String[] args) {
        if (args.length != 4) {
            System.err.println("Invalid arguments!");
        } else {
            Areas area = Areas.valueOf(args[2]);
            BrokerConnection connection = BrokerConnection.connect(args[0], args[1], area, args[3], Type.SENSOR);
            if (connection == null) {
                return;
            }
            JFrame janela = new JFrame("Humidade do solo em " + area);
            janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            SensorControl sensorControl = new SensorControl("🌱", "Humidade do solo - " + area, "%",
                    0, 100, 1, 50,
                    valor -> connection.send(new GroundMoistureSensorEvent(area, valor)));
            JPanel painel = new JPanel(new BorderLayout());
            painel.add(sensorControl, BorderLayout.CENTER);
            janela.setContentPane(painel);
            janela.setLocation(600, 400);
            janela.setMinimumSize(janela.getSize());
            janela.pack();
            janela.setVisible(true);
        }
    }
}
