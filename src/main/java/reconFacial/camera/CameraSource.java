package reconFacial.camera;

import org.opencv.core.Mat;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;

public class CameraSource
{
    private final VideoCapture capture;
    private final String name;
    private boolean opened;

    // ─── Constructor para camara local (indice) ───────────────────────────────

    /**
     * @param index índice de cámara (0 = webcam principal, 1 = segunda, etc.)
     * @param name  Nombre descriptivo del punto (ej: "Entrada")
     */
    public CameraSource(int index, String name) {
        this.name = name;
        this.capture = new VideoCapture(index);
        this.opened = capture.isOpened();

        if (opened) {
            // Resolución estándar para equilibrar rendimiento y calidad
            capture.set(Videoio.CAP_PROP_FRAME_WIDTH,  640);
            capture.set(Videoio.CAP_PROP_FRAME_HEIGHT, 480);
            System.out.println("Cámara '" + name + "' abierta (índice " + index + ")");
        } else {
            System.err.println("No se pudo abrir cámara '" + name + "' (índice " + index + ")");
        }
    }

    // ─── Constructor para cámara IP / celular ─────────────────────────────────

    /**
     * @param url  URL del stream (ej: "http://192.168.1.50:8080/video")
     * @param name Nombre descriptivo del punto (ej: "Parqueo")
     */
    public CameraSource(String url, String name) {
        this.name = name;
        this.capture = new VideoCapture(url);
        this.opened = capture.isOpened();

        if (opened) {
            System.out.println("Cámara IP '" + name + "' conectada: " + url);
        } else {
            System.err.println("No se pudo conectar a cámara IP '" + name + "': " + url);
        }
    }

    // ─── API pública ──────────────────────────────────────────────────────────

    /**
     * Lee el siguiente frame de la cámara.
     *
     * @param frame Mat donde se almacenará el frame leído
     * @return true si se leyó correctamente, false si la cámara no está disponible
     */
    public boolean read(Mat frame) {
        if (!opened) return false;
        boolean ok = capture.read(frame);
        if (!ok || frame.empty()) {
            System.err.println("Cámara '" + name + "': frame vacío o error de lectura.");
            return false;
        }
        return true;
    }

    public boolean isOpened()  { return opened; }
    public String  getName()   { return name;   }

    /** Libera los recursos de la cámara. Llamar al cerrar la aplicación. */
    public void release() {
        capture.release();
        System.out.println("Cámara '" + name + "' liberada.");
    }
}
