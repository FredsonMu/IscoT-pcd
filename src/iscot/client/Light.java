package iscot.client;

import java.awt.BorderLayout;

import javax.swing.JFrame;
import javax.swing.JPanel;

import iscot.client.gui.LightIcon;
import iscot.common.AreaLightingOrderEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

/** Atuador: lâmpada de uma área. */
public class Light {

    private final LightIcon icon = new LightIcon();
    private final ActionHistory history = new ActionHistory();
    private boolean ligada = false;

    public Light(Areas area) {
        JFrame janela = new JFrame("Lâmpada em " + area);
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
    public void aplicarOrdem(AreaLightingOrderEvent ordem) {
        if (ordem.getState() == ligada) {
            return;
        }
        ligada = ordem.getState();
        icon.setLigada(ligada);
        history.addAction(ligada ? "Lâmpada ligada" : "Lâmpada desligada");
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
            Light lampada = new Light(area);
            connection.startReceiving(event -> {
                if (event instanceof AreaLightingOrderEvent) {
                    lampada.aplicarOrdem((AreaLightingOrderEvent) event);
                }
            });
        }
    }
}
