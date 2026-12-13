package iscot.client;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.UnknownHostException;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JPanel;

import iscot.client.gui.LightIcon;
import iscot.client.gui.VentilatorIcon;
import iscot.common.AreaVentilationOrderEvent;
import iscot.enums.Areas;
import iscot.enums.Type;

public class Ventilator {

	private final VentilatorIcon ventilator = new VentilatorIcon();

	private final ActionHistory history = new ActionHistory();

	private boolean ligado = false;

	public Ventilator(Areas area) {
		JFrame janela = new JFrame("Ventilador em "+area);
		janela.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

		// Criar os componentes gráficos
		JPanel painel=new JPanel();
		painel.setLayout(new BorderLayout());
		painel.add(ventilator,BorderLayout.CENTER);
		painel.add(history, BorderLayout.SOUTH);
		janela.setContentPane(painel);
		janela.setLocation(600, 400);
		janela.setMinimumSize(janela.getSize());
		janela.pack();
		janela.setVisible(true);
	}

	/** Liga ou desliga o ventilador; sem efeito se já estiver no estado pedido. */
	public void aplicarOrdem(AreaVentilationOrderEvent ordem) {
		if (ordem.getState() == ligado) {
			return;
		}
		ligado = ordem.getState();
		ventilator.setLigado(ligado);
		history.addAction(ligado ? "Ventilador ligado" : "Ventilador desligado");
	}

	/**
	 *
	 * @param server address and port
	 * @param roomName: string
	 * @throws IOException
	 * @throws UnknownHostException
	 * @throws NumberFormatException
	 * @throws InterruptedException
	 * @throws ClassNotFoundException
	 */
	public static void main(String[] args) throws NumberFormatException, UnknownHostException, IOException, InterruptedException, ClassNotFoundException {
		if(args.length!=4) {
			System.err.println("Invalid arguments!");
		}
		else {
			Areas area=Areas.valueOf(args[2]);
			BrokerConnection connection = BrokerConnection.connect(args[0], args[1], area, args[3], Type.ACTUATOR);
			if (connection == null) {
				return;
			}

			Ventilator ventilador = new Ventilator(area);

			connection.startReceiving(event -> {
				if (event instanceof AreaVentilationOrderEvent) {
					ventilador.aplicarOrdem((AreaVentilationOrderEvent) event);
				}
			});
		}
	}
}
