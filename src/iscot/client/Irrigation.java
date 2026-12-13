package iscot.client;

import java.awt.BorderLayout;

import javax.swing.JFrame;
import javax.swing.JPanel;

import iscot.client.gui.IrrigationIcon;
import iscot.common.AreaIrrigationOrderEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

/** Atuador: rega de uma área. */
public class Irrigation {

    private final IrrigationIcon icon = new IrrigationIcon();
    private final ActionHistory history = new ActionHistory();
    private boolean ativa = false;

    public Irrigation(Areas area) {
        JFrame janela = new JFrame("Rega em " + area);
        janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        JPanel painel = new JPanel(new BorderLayout());
        painel.add(icon, BorderLayout.CENTER);
        painel.add(history, BorderLayout.SOUTH);
        janela.setContentPane(painel);
        janela.setLocation(600, 400);
        janela.setMinimumSize(janela.getSize());
        janela.pack();
        janela.setVisible(true);
    }

    /** Cumpre a ordem; sem efeito se já estiver no estado pedido. */
    public void aplicarOrdem(AreaIrrigationOrderEvent ordem) {
        if (ordem.getState() == ativa) {
            return;
        }
        ativa = ordem.getState();
        icon.setAtiva(ativa);
        history.addAction(ativa ? "Rega ligada" : "Rega desligada");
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
            Irrigation irrigation = new Irrigation(area);
            connection.startReceiving(event -> {
                if (event instanceof AreaIrrigationOrderEvent) {
                    irrigation.aplicarOrdem((AreaIrrigationOrderEvent) event);
                }
            });
        }
    }
}
