package ui;

import org.opencv.core.*;
import org.opencv.core.Point;
import org.opencv.highgui.HighGui;
import org.opencv.imgproc.Imgproc;

import javax.swing.*;
import java.awt.*;
import java.util.function.BiConsumer;

/**
 * Ventana auxiliar para registrar nuevas personas.
 *
 * Uso:
 *   1. Se muestra el preview de la cámara en una ventana OpenCV.
 *   2. El usuario escribe el nombre en un diálogo Swing.
 *   3. Al confirmar, se captura el frame actual y se genera el embedding.
 *
 * El callback onRegister recibe (nombre, frame) para que Main
 * procese el embedding y lo guarde en PersonRegistry.
 */
public class RegistrationUI {

    /**
     * Muestra un diálogo y solicita el nombre de la persona a registrar.
     *
     * @return Nombre ingresado, o null si canceló
     */
    public static String askName() {
        JFrame parent = new JFrame();
        parent.setAlwaysOnTop(true);

        String name = JOptionPane.showInputDialog(
                parent,
                "Ingrese el nombre de la persona a registrar:",
                "Registro de Persona",
                JOptionPane.PLAIN_MESSAGE
        );

        parent.dispose();

        if (name != null) {
            name = name.trim();
            return name.isEmpty() ? null : name;
        }
        return null;
    }

    /**
     * Dibuja en el frame un banner indicando que se presione 'R' para registrar
     * y 'Q'/ESC para salir.
     */
    public static void drawInstructions(Mat frame) {
        String[] lines = {
                "R = Registrar nueva persona",
                "H = Ver historial de eventos",
                "Q / ESC = Salir"
        };

        int y = frame.rows() - 10 - (lines.length * 22);

        // Fondo semi-transparente (rectángulo oscuro)
        Imgproc.rectangle(frame,
                new Point(5, y - 20),
                new Point(340, y + lines.length * 22),
                new Scalar(0, 0, 0), -1);

        for (String line : lines) {
            Imgproc.putText(frame, line,
                    new Point(10, y),
                    Imgproc.FONT_HERSHEY_SIMPLEX,
                    0.55,
                    new Scalar(200, 200, 200), 1);
            y += 22;
        }
    }

    /**
     * Muestra en consola el historial de eventos.
     * (Se podría extender para mostrarlo en ventana Swing.)
     *
     * @param history Lista de strings de evento
     */
    public static void showHistory(java.util.List<String> history) {
        SwingUtilities.invokeLater(() -> {
            StringBuilder sb = new StringBuilder();
            if (history.isEmpty()) {
                sb.append("No hay eventos registrados aún.");
            } else {
                for (String e : history) sb.append(e).append("\n");
            }

            JTextArea area = new JTextArea(sb.toString());
            area.setEditable(false);
            area.setFont(new Font("Monospaced", Font.PLAIN, 12));

            JScrollPane scroll = new JScrollPane(area);
            scroll.setPreferredSize(new Dimension(600, 300));

            JFrame frame = new JFrame("Historial de Eventos");
            frame.setAlwaysOnTop(true);
            frame.add(scroll);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}