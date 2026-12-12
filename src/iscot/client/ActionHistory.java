package iscot.client;

import java.awt.BorderLayout;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

import javax.swing.DefaultListModel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

/** Histórico das ações de um atuador, por exemplo "Lâmpada desligada - HH:MM:SS". */
public final class ActionHistory extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final DefaultListModel<String> actions = new DefaultListModel<>();
    private final JList<String> list = new JList<>(actions);

    public ActionHistory() {
        super(new BorderLayout());
        add(new JScrollPane(list), BorderLayout.CENTER);
    }

    /** Pode ser chamado de qualquer thread: a lista só é alterada na thread do Swing. */
    public void addAction(String description) {
        String line = description + " - " + LocalTime.now().format(TIME_FORMAT);
        SwingUtilities.invokeLater(() -> {
            actions.addElement(line);
            list.ensureIndexIsVisible(actions.getSize() - 1);
        });
    }
}
