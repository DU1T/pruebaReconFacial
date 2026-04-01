package reconFacial.camera;

import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Abstracción de fuente de video.
 *
 * MODO 1 - Local:   new CameraSource(0, "Entrada")
 * MODO 2 - IP:      new CameraSource("192.168.1.7", 8080, "Parqueo")
 *
 * Para cámaras IP usa directamente el lector MJPEG manual (el más rápido
 * y confiable con IP Webcam en Android). OpenCV/FFMPEG se intenta solo
 * si el MJPEG manual falla.
 *
 * RENDIMIENTO MJPEG:
 *  - Buffer dedicado en hilo propio → el hilo que llama read() recibe
 *    el frame más reciente disponible sin bloquear.
 *  - Se descarta frames intermedios si el consumidor es más lento que
 *    la cámara (evita acumulación de latencia).
 */
public class CameraSource {

    private enum SourceType { LOCAL, IP_OPENCV, IP_MJPEG_MANUAL }

    private final String    name;
    private SourceType      sourceType;
    private VideoCapture    capture;
    private MjpegReader     mjpegReader;
    private boolean         opened = false;

    private static final int HTTP_TIMEOUT_MS = 4_000;
    private static final int CV_TIMEOUT_MS   = 2_000;

    // ── Constructor local ────────────────────────────────────────────────────

    public CameraSource(int index, String name) {
        this.name       = name;
        this.sourceType = SourceType.LOCAL;
        this.capture    = new VideoCapture(index);
        this.opened     = capture.isOpened();

        if (opened) {
            capture.set(Videoio.CAP_PROP_FRAME_WIDTH,  640);
            capture.set(Videoio.CAP_PROP_FRAME_HEIGHT, 480);
            System.out.println("✅ Cámara local '" + name + "' abierta (índice " + index + ")");
        } else {
            System.err.println("❌ No se pudo abrir cámara local '" + name + "' (índice " + index + ")");
        }
    }

    // ── Constructor IP ───────────────────────────────────────────────────────

    public CameraSource(String host, int port, String name) {
        this.name = name;
        String base = "http://" + host + ":" + port;
        System.out.println("🔍 Conectando '" + name + "' → " + base);

        // ── Intento primario: MJPEG manual (más rápido, sin FFMPEG) ──────────
        MjpegReader reader = new MjpegReader(base + "/video", HTTP_TIMEOUT_MS);
        if (reader.connect()) {
            this.mjpegReader = reader;
            this.sourceType  = SourceType.IP_MJPEG_MANUAL;
            this.opened      = true;
            System.out.println("✅ '" + name + "' conectada vía MJPEG manual.");
            return;
        }

        // ── Fallback: OpenCV/FFMPEG con timeout por intento ───────────────────
        System.out.println("   MJPEG manual falló, probando OpenCV...");
        String[] urls = { base + "/video?x.mjpg", base + "/video?dummy=x.mjpeg", base + "/video" };
        ExecutorService ex = Executors.newSingleThreadExecutor();

        for (String url : urls) {
            Future<VideoCapture> f = ex.submit(() -> {
                VideoCapture vc = new VideoCapture(url);
                if (!vc.isOpened()) { vc.release(); return null; }
                Mat t = new Mat();
                if (!vc.read(t) || t.empty()) { vc.release(); return null; }
                return vc;
            });
            try {
                VideoCapture vc = f.get(CV_TIMEOUT_MS, TimeUnit.MILLISECONDS);
                if (vc != null) {
                    this.capture    = vc;
                    this.sourceType = SourceType.IP_OPENCV;
                    this.opened     = true;
                    ex.shutdownNow();
                    System.out.println("✅ '" + name + "' conectada vía OpenCV: " + url);
                    return;
                }
            } catch (TimeoutException e) {
                f.cancel(true);
            } catch (Exception ignored) {}
        }
        ex.shutdownNow();
        System.err.println("❌ No se pudo conectar a '" + name + "' (" + base + ")");
    }

    // ── API pública ──────────────────────────────────────────────────────────

    public boolean read(Mat frame) {
        if (!opened) return false;
        switch (sourceType) {
            case LOCAL: case IP_OPENCV:
                return capture.read(frame) && !frame.empty();
            case IP_MJPEG_MANUAL:
                return mjpegReader.read(frame);
            default: return false;
        }
    }

    public boolean isOpened() { return opened; }
    public String  getName()  { return name;   }

    public void release() {
        if (capture     != null) capture.release();
        if (mjpegReader != null) mjpegReader.close();
        System.out.println("📷 '" + name + "' liberada.");
    }

    // =========================================================================
    // LECTOR MJPEG — con buffer en hilo propio para baja latencia
    // =========================================================================

    /**
     * Lee el stream MJPEG en un hilo dedicado y expone siempre el frame
     * más reciente. El hilo consumidor (CameraWorker) nunca espera al
     * decodificador; si no hay frame nuevo simplemente recibe el último.
     *
     * Esto elimina la latencia acumulada cuando el modelo ONNX tarda
     * más que el intervalo entre frames de la cámara.
     */
    private static class MjpegReader {

        private final String url;
        private final int    timeoutMs;

        // Frame más reciente listo para consumir
        private final AtomicReference<Mat> latest = new AtomicReference<>(null);

        private volatile boolean running   = false;
        private volatile boolean connected = false;
        private Thread           readerThread;

        private static final int MAX_FRAME = 4 * 1024 * 1024;

        MjpegReader(String url, int timeoutMs) {
            this.url       = url;
            this.timeoutMs = timeoutMs;
        }

        /** Intenta conectar y, si tiene éxito, arranca el hilo lector. */
        boolean connect() {
            try {
                // Test rápido de conexión
                HttpURLConnection test = open();
                if (test == null) return false;
                test.disconnect();
                connected = true;
            } catch (Exception e) {
                System.err.println("   MJPEG connect error: " + e.getMessage());
                return false;
            }

            running = true;
            readerThread = new Thread(this::readLoop, "mjpeg-" + url);
            readerThread.setDaemon(true);
            readerThread.start();

            // Esperar hasta 3 s al primer frame para confirmar que funciona
            long dl = System.currentTimeMillis() + 3_000;
            while (System.currentTimeMillis() < dl) {
                if (latest.get() != null) return true;
                try { Thread.sleep(50); } catch (InterruptedException e) { break; }
            }
            // Si no llegó ningún frame, aun así retornar true si el hilo sigue vivo
            return readerThread.isAlive();
        }

        /** Loop interno: lee bytes del stream y deposita frames en `latest`. */
        private void readLoop() {
            while (running) {
                HttpURLConnection conn = null;
                InputStream       in   = null;
                try {
                    conn = open();
                    if (conn == null) { sleep(1000); continue; }
                    in = conn.getInputStream();

                    ByteArrayOutputStream buf = new ByteArrayOutputStream(65_536);
                    boolean inFrame = false;
                    int     prev    = -1;
                    int     size    = 0;
                    int     b;

                    while (running && (b = in.read()) != -1) {
                        if (!inFrame) {
                            if (prev == 0xFF && b == 0xD8) {
                                inFrame = true;
                                buf.reset();
                                buf.write(0xFF); buf.write(0xD8);
                                size = 2;
                            }
                            prev = b;
                            continue;
                        }
                        buf.write(b);
                        if (++size > MAX_FRAME) { inFrame = false; prev = -1; continue; }

                        if (prev == 0xFF && b == 0xD9) {
                            Mat decoded = Imgcodecs.imdecode(
                                    new MatOfByte(buf.toByteArray()),
                                    Imgcodecs.IMREAD_COLOR);
                            if (decoded != null && !decoded.empty()) {
                                latest.set(decoded); // ← publica frame
                            }
                            inFrame = false; prev = -1;
                            continue;
                        }
                        prev = b;
                    }

                } catch (Exception e) {
                    if (running) {
                        System.err.println("⚠️  MJPEG reconectando '" + url + "': " + e.getMessage());
                        sleep(1000);
                    }
                } finally {
                    try { if (in   != null) in.close();        } catch (Exception ignored) {}
                    try { if (conn != null) conn.disconnect(); } catch (Exception ignored) {}
                }
            }
        }

        /** Retorna el frame más reciente (no bloqueante). */
        boolean read(Mat frame) {
            Mat f = latest.get();
            if (f == null || f.empty()) return false;
            f.copyTo(frame);
            return true;
        }

        void close() {
            running = false;
            if (readerThread != null) readerThread.interrupt();
        }

        private HttpURLConnection open() throws Exception {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeoutMs);
            c.setReadTimeout(timeoutMs * 3); // lectura más generosa
            c.setRequestProperty("User-Agent", "OpenCV-Java");
            c.connect();
            if (c.getResponseCode() != 200) { c.disconnect(); return null; }
            return c;
        }

        private void sleep(long ms) {
            try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
        }
    }

    // ── Metadata para CameraManagerUI ────────────────────────────────────────

    /** Texto descriptivo del tipo de conexión. */
    public String getSourceTypeName() {
        if (sourceType == null) return "Desconocido";
        switch (sourceType) {
            case LOCAL:           return "Webcam local";
            case IP_OPENCV:       return "IP (OpenCV)";
            case IP_MJPEG_MANUAL: return "IP (MJPEG)";
            default:              return "Desconocido";
        }
    }

    /** Dirección legible (índice o URL). */
    public String getAddress() {
        if (sourceType == SourceType.LOCAL) {
            return "índice local";
        }
        if (mjpegReader != null) return mjpegReader.url;
        return "N/A";
    }

}