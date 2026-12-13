package iscot.client;

import java.awt.BorderLayout;

import javax.swing.JFrame;
import javax.swing.JPanel;

import iscot.client.gui.ACIcon;
import iscot.common.AreaTemperatureOrderEvent;
import iscot.common.AreaVentilationOrderEvent;
import iscot.enums.AirConditioningMode;
import iscot.enums.Areas;
import iscot.enums.Type;

/** Atuador: ar condicionado de uma área. Cumpre ordens de temperatura e de ventilação. */
public class AirConditioner {

    private final ACIcon ac = new ACIcon();
    private final ActionHistory history = new ActionHistory();
    private AirConditioningMode modo = AirConditioningMode.Desligado;

    public AirConditioner(Areas area) {
        JFrame janela = new JFrame("Ar condicionado em " + area);
        janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        JPanel painel = new JPanel(new BorderLayout());
        painel.add(ac, BorderLayout.CENTER);
        painel.add(history, BorderLayout.SOUTH);
        janela.setContentPane(painel);
        janela.setLocation(600, 400);
        janela.setMinimumSize(janela.getSize());
        janela.pack();
        janela.setSize(420, janela.getHeight());
        janela.setVisible(true);
    }

    public void aplicarOrdem(AreaTemperatureOrderEvent ordem) {
        mudarModo(ordem.getMode());
    }

    /** Só ventila se não estiver já em modo Frio ou Aquecimento (enunciado, 1.2). */
    public void aplicarOrdem(AreaVentilationOrderEvent ordem) {
        if (modo == AirConditioningMode.Frio || modo == AirConditioningMode.Aquecimento) {
            return;
        }
        mudarModo(ordem.getState() ? AirConditioningMode.Ventilação : AirConditioningMode.Desligado);
    }

    private void mudarModo(AirConditioningMode novoModo) {
        if (novoModo == modo) {
            return;
        }
        modo = novoModo;
        ac.setModo(modo);
        history.addAction(modo == AirConditioningMode.Desligado
                ? "Ar condicionado desligado"
                : "Ar condicionado em modo " + modo);
    }

    public static void main(String[] args) {
        if (args.length != 4) {
            System.err.println("Invalid arguments!");
        } else {
            Areas area = Areas.valueOf(args[2]);
            BrokerConnection connection = BrokerConnection.connect(args[0], args[1], area, args[3], Type.ACTUATOR);
            if (connection == null) {
                return;
            }
            AirConditioner arCondicionado = new AirConditioner(area);
            connection.startReceiving(event -> {
                if (event instanceof AreaTemperatureOrderEvent) {
                    arCondicionado.aplicarOrdem((AreaTemperatureOrderEvent) event);
                } else if (event instanceof AreaVentilationOrderEvent) {
                    arCondicionado.aplicarOrdem((AreaVentilationOrderEvent) event);
                }
            });
        }
    }
}
