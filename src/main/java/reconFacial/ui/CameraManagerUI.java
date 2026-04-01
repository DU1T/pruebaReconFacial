package reconFacial.ui;

import reconFacial.camera.CameraSource;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Ventana para gestionar cámaras en tiempo de ejecución.
 *
 * Permite:
 *  - Ver cámaras activas (nombre, tipo, estado)
 *  - Añadir cámara IP (host:puerto + nombre)
 *  - Añadir cámara local (índice + nombre)
 *  - Eliminar una cámara de la lista
 *
 * Cada vez que se añade o elimina una cámara, se llama al callback
 * onCamerasChanged(List<CameraSource>) para que Main actualice su estado.
 */
public class CameraManagerUI extends JFrame {

    // Callback que Main registra para recibir la lista actualizada
    private final Consumer<List<CameraSource>> onCamerasChanged;

    // Lista mutable de cámaras activas
    private final List<CameraSource>  cameras;

    // Tabla de visualización
    private final DefaultTableModel   tableModel;
    private final JTable              table;

    // ── Colores ───────────────────────────────────────────────────────────────
    private static final Color BG        = new Color(28,  28,  35);
    private static final Color BG2       = new Color(40,  40,  50);
    private static final Color ACCENT    = new Color(0,  180, 220);
    private static final Color FG        = new Color(220, 220, 220);
    private static final Color GREEN     = new Color(80,  200, 120);
    private static final Color RED_COLOR = new Color(220,  80,  80);

    public CameraManagerUI(List<CameraSource> initialCameras,
                           Consumer<List<CameraSource>> onCamerasChanged) {
        this.cameras          = new ArrayList<>(initialCameras);
        this.onCamerasChanged = onCamerasChanged;

        setTitle("Gestión de Cámaras");
        setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        setSize(620, 380);
        setLocationRelativeTo(null);
        setAlwaysOnTop(true);
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(10, 10));

        // ── Tabla ─────────────────────────────────────────────────────────────
        String[] cols = { "#", "Nombre", "Tipo", "Dirección", "Estado" };
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        styleTable();
        refreshTable();

        JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(BG2);
        scroll.setBorder(BorderFactory.createLineBorder(ACCENT, 1));
        add(scroll, BorderLayout.CENTER);

        // ── Panel inferior con botones ────────────────────────────────────────
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        btnPanel.setBackground(BG);

        JButton btnAddIp    = styledButton("+ Cámara IP",    ACCENT);
        JButton btnAddLocal = styledButton("+ Webcam local", new Color(80, 160, 80));
        JButton btnRemove   = styledButton("✕ Eliminar",     RED_COLOR);

        btnAddIp.addActionListener(e -> showAddIpDialog());
        btnAddLocal.addActionListener(e -> showAddLocalDialog());
        btnRemove.addActionListener(e -> removeSelected());

        btnPanel.add(btnAddIp);
        btnPanel.add(btnAddLocal);
        btnPanel.add(btnRemove);
        add(btnPanel, BorderLayout.SOUTH);

        // ── Título ────────────────────────────────────────────────────────────
        JLabel title = new JLabel("  Cámaras activas", SwingConstants.LEFT);
        title.setForeground(ACCENT);
        title.setFont(new Font("SansSerif", Font.BOLD, 14));
        title.setBorder(new EmptyBorder(8, 6, 4, 0));
        title.setBackground(BG);
        title.setOpaque(true);
        add(title, BorderLayout.NORTH);
    }

    // ── Diálogos ──────────────────────────────────────────────────────────────

    private void showAddIpDialog() {
        JTextField fHost = new JTextField("192.168.1.", 18);
        JTextField fPort = new JTextField("8080", 6);
        JTextField fName = new JTextField("Camara " + (cameras.size() + 1), 14);

        JPanel p = buildForm(
                "Host / IP:",  fHost,
                "Puerto:",     fPort,
                "Nombre:",     fName
        );

        int r = JOptionPane.showConfirmDialog(this, p,
                "Añadir cámara IP", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);

        if (r != JOptionPane.OK_OPTION) return;

        String host = fHost.getText().trim();
        String name = fName.getText().trim();
        int    port;
        try { port = Integer.parseInt(fPort.getText().trim()); }
        catch (NumberFormatException ex) { port = 8080; }

        if (host.isEmpty() || name.isEmpty()) return;

        // Conectar en hilo para no congelar la UI
        String finalHost = host; int finalPort = port; String finalName = name;
        new Thread(() -> {
            CameraSource cam = new CameraSource(finalHost, finalPort, finalName);
            SwingUtilities.invokeLater(() -> {
                if (cam.isOpened()) {
                    cameras.add(cam);
                    refreshTable();
                    onCamerasChanged.accept(cameras);
                    JOptionPane.showMessageDialog(this,
                            "✅ " + finalName + " conectada correctamente.",
                            "Éxito", JOptionPane.INFORMATION_MESSAGE);
                } else {
                    JOptionPane.showMessageDialog(this,
                            "❌ No se pudo conectar a " + finalHost + ":" + finalPort,
                            "Error de conexión", JOptionPane.ERROR_MESSAGE);
                }
            });
        }, "cam-connect").start();
    }

    private void showAddLocalDialog() {
        JTextField fIndex = new JTextField("1", 4);
        JTextField fName  = new JTextField("Webcam " + (cameras.size() + 1), 14);

        JPanel p = buildForm("Índice:", fIndex, "Nombre:", fName, null, null);

        int r = JOptionPane.showConfirmDialog(this, p,
                "Añadir webcam local", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE);

        if (r != JOptionPane.OK_OPTION) return;

        int    idx  = 0;
        String name = fName.getText().trim();
        try { idx = Integer.parseInt(fIndex.getText().trim()); }
        catch (NumberFormatException ex) { idx = 0; }

        if (name.isEmpty()) return;

        int finalIdx = idx; String finalName = name;
        CameraSource cam = new CameraSource(finalIdx, finalName);
        if (cam.isOpened()) {
            cameras.add(cam);
            refreshTable();
            onCamerasChanged.accept(cameras);
        } else {
            JOptionPane.showMessageDialog(this,
                    "❌ No se pudo abrir cámara local (índice " + finalIdx + ")",
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void removeSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this,
                    "Selecciona una cámara de la lista.", "Aviso",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        CameraSource cam = cameras.get(row);
        int r = JOptionPane.showConfirmDialog(this,
                "¿Eliminar '" + cam.getName() + "'?",
                "Confirmar", JOptionPane.YES_NO_OPTION);

        if (r == JOptionPane.YES_OPTION) {
            cam.release();
            cameras.remove(row);
            refreshTable();
            onCamerasChanged.accept(cameras);
        }
    }

    // ── Actualizar tabla ──────────────────────────────────────────────────────

    public void refreshTable() {
        tableModel.setRowCount(0);
        for (int i = 0; i < cameras.size(); i++) {
            CameraSource c = cameras.get(i);
            tableModel.addRow(new Object[]{
                    i + 1,
                    c.getName(),
                    c.getSourceTypeName(),
                    c.getAddress(),
                    c.isOpened() ? "✅ Activa" : "❌ Sin señal"
            });
        }
    }

    // ── Utilidades de estilo ──────────────────────────────────────────────────

    private void styleTable() {
        table.setBackground(BG2);
        table.setForeground(FG);
        table.setGridColor(new Color(60, 60, 70));
        table.setRowHeight(26);
        table.setFont(new Font("Monospaced", Font.PLAIN, 12));
        table.getTableHeader().setBackground(BG);
        table.getTableHeader().setForeground(ACCENT);
        table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));
        table.setSelectionBackground(new Color(0, 100, 140));
        table.setSelectionForeground(Color.WHITE);

        // Ancho de columnas
        int[] widths = { 30, 120, 100, 220, 90 };
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    private JButton styledButton(String text, Color bg) {
        JButton b = new JButton(text);
        b.setBackground(bg);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setFont(new Font("SansSerif", Font.BOLD, 12));
        b.setBorder(new EmptyBorder(6, 14, 6, 14));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    /**
     * Construye un panel de formulario con pares (label, field).
     * Acepta hasta 3 pares; los null se ignoran.
     */
    private JPanel buildForm(String l1, JTextField f1,
                             String l2, JTextField f2,
                             String l3, JTextField f3) {
        JPanel p = new JPanel(new GridLayout(0, 2, 8, 6));
        p.setBorder(new EmptyBorder(8, 8, 8, 8));
        addRow(p, l1, f1);
        addRow(p, l2, f2);
        if (l3 != null) addRow(p, l3, f3);
        return p;
    }

    private void addRow(JPanel p, String label, JTextField field) {
        JLabel l = new JLabel(label);
        l.setFont(new Font("SansSerif", Font.PLAIN, 12));
        p.add(l);
        p.add(field);
    }
}