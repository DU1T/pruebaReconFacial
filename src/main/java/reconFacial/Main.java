package reconFacial;

import reconFacial.camera.CameraSource;
import reconFacial.camera.CameraWorker;
import reconFacial.config.OpenCVConfig;
import reconFacial.detection.YuNetDetector;
import reconFacial.recognition.FaceEmbedder;
import reconFacial.recognition.FaceRecognizer;
import reconFacial.registro.EventLogger;
import reconFacial.registro.PersonRegistry;
import reconFacial.ui.CameraManagerUI;
import reconFacial.ui.RegistrationUI;

import org.opencv.core.*;
import org.opencv.highgui.HighGui;
import org.opencv.imgproc.Imgproc;

import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * TECLAS:
 *   T / TAB  → cambiar cámara visible
 *   C        → abrir gestor de cámaras (añadir / eliminar)
 *   R        → registrar persona
 *   H        → historial de eventos
 *   Q / ESC  → salir
 */
public class Main {

    private static final int    LOCAL_CAM_INDEX = 0;
    private static final String CAMERA_IP_HOST  = "192.168.1.4";
    private static final int    CAMERA_IP_PORT  = 8080;
    private static final String WINDOW_NAME     = "Reconocimiento Facial";

    // Acceso global al yunetPath para nuevos workers en caliente
    static String yunetPath;

    public static void main(String[] args) throws Exception {

        OpenCVConfig.init();

        // ── imshow PRIMERO (requisito Windows OpenCV) ─────────────────────────
        Mat splash = makeSplash("Iniciando sistema...");
        HighGui.imshow(WINDOW_NAME, splash);
        HighGui.waitKey(1);

        // ── Modelos ───────────────────────────────────────────────────────────
        String basePath = Paths.get(
                Main.class.getClassLoader().getResource("models").toURI()
        ).toString();

        yunetPath              = basePath + "/face_detection_yunet.onnx";
        String facenetPath     = basePath + "/facenet.onnx";

        FaceEmbedder   embedder   = new FaceEmbedder(facenetPath);
        PersonRegistry registry   = new PersonRegistry();
        FaceRecognizer recognizer = new FaceRecognizer(registry.getDatabase());
        EventLogger    logger     = new EventLogger();

        // ── Abrir cámaras iniciales ───────────────────────────────────────────
        updateSplash(splash, "Abriendo cámaras...");
        HighGui.imshow(WINDOW_NAME, splash); HighGui.waitKey(1);

        List<CameraSource> cameras = Collections.synchronizedList(new ArrayList<>());
        cameras.add(new CameraSource(LOCAL_CAM_INDEX, "Entrada"));
        if (!CAMERA_IP_HOST.isEmpty())
            cameras.add(new CameraSource(CAMERA_IP_HOST, CAMERA_IP_PORT, "Parqueo"));
        cameras.removeIf(c -> !c.isOpened());

        if (cameras.isEmpty()) {
            System.err.println("❌ Sin cámaras disponibles.");
            HighGui.destroyAllWindows(); return;
        }

        // ── Estructuras compartidas ───────────────────────────────────────────
        // Usamos listas sincronizadas para poder añadir/eliminar cámaras en vivo
        List<AtomicReference<Mat>> frames = Collections.synchronizedList(new ArrayList<>());
        for (int i = 0; i < cameras.size(); i++)
            frames.add(new AtomicReference<>(null));

        AtomicReference<Mat> captureReq  = new AtomicReference<>(null);
        AtomicBoolean        reqPending  = new AtomicBoolean(false);
        AtomicInteger        reqCamIdx   = new AtomicInteger(0);
        AtomicInteger        activeCam   = new AtomicInteger(0);
        AtomicBoolean        running     = new AtomicBoolean(true);

        // Pool de workers (permite añadir más)
        ExecutorService pool = Executors.newCachedThreadPool();

        // Lanzar workers iniciales
        for (int i = 0; i < cameras.size(); i++)
            launchWorker(pool, cameras, i, frames, embedder, recognizer, logger,
                    captureReq, reqPending, reqCamIdx, running);

        // ── Gestor de cámaras UI ──────────────────────────────────────────────
        CameraManagerUI camManager = new CameraManagerUI(
                new ArrayList<>(cameras),
                updatedList -> {
                    // Sincronizar lista principal con la del gestor
                    synchronized (cameras) {
                        // Añadir las nuevas
                        for (CameraSource c : updatedList) {
                            if (!cameras.contains(c)) {
                                int idx = cameras.size();
                                cameras.add(c);
                                frames.add(new AtomicReference<>(null));
                                launchWorker(pool, cameras, idx, frames,
                                        embedder, recognizer, logger,
                                        captureReq, reqPending, reqCamIdx, running);
                                System.out.println("➕ Cámara añadida: " + c.getName());
                            }
                        }
                        // Eliminar las que ya no están
                        List<CameraSource> toRemove = new ArrayList<>(cameras);
                        toRemove.removeAll(updatedList);
                        for (CameraSource c : toRemove) {
                            int idx = cameras.indexOf(c);
                            if (idx >= 0) {
                                cameras.remove(idx);
                                frames.remove(idx);
                                if (activeCam.get() >= cameras.size())
                                    activeCam.set(Math.max(0, cameras.size() - 1));
                                System.out.println("➖ Cámara eliminada: " + c.getName());
                            }
                        }
                    }
                }
        );

        System.out.println("\n🚀 Sistema activo | Cámaras: " + cameras.size());
        System.out.println("   T / TAB  → cambiar cámara");
        System.out.println("   C        → gestionar cámaras");
        System.out.println("   R        → registrar persona");
        System.out.println("   H        → historial");
        System.out.println("   Q / ESC  → salir\n");

        // ── Esperar primer frame ──────────────────────────────────────────────
        long dl = System.currentTimeMillis() + 8_000;
        while (System.currentTimeMillis() < dl) {
            AtomicReference<Mat> ref = frames.isEmpty() ? null : frames.get(activeCam.get());
            if (ref != null && ref.get() != null) break;
            updateSplash(splash, "Esperando cámara...");
            HighGui.imshow(WINDOW_NAME, splash);
            HighGui.waitKey(100);
        }

        // ── Loop principal ────────────────────────────────────────────────────
        while (running.get()) {

            int ai = Math.min(activeCam.get(), frames.size() - 1);
            Mat raw = (ai >= 0 && ai < frames.size()) ? frames.get(ai).get() : null;

            if (raw != null && !raw.empty()) {
                Mat display = raw.clone();

                String banner = String.format(
                        "Cam %d/%d: %-10s | Registrados: %d  [C=gestionar | T=cambiar]",
                        ai + 1, cameras.size(),
                        cameras.isEmpty() ? "?" : cameras.get(ai).getName(),
                        registry.size());

                Imgproc.rectangle(display, new Point(0,0),
                        new Point(display.cols(), 38), new Scalar(20,20,20), -1);
                Imgproc.putText(display, banner, new Point(8, 27),
                        Imgproc.FONT_HERSHEY_SIMPLEX, 0.57,
                        new Scalar(0, 220, 255), 2);

                RegistrationUI.drawInstructions(display);
                HighGui.imshow(WINDOW_NAME, display);
            } else {
                updateSplash(splash, cameras.isEmpty() ? "Sin cámaras" :
                        "Sin señal: " + cameras.get(Math.max(0,ai)).getName());
                HighGui.imshow(WINDOW_NAME, splash);
            }

            int key = HighGui.waitKey(30);

            if (key == 27 || key == 'q' || key == 'Q') {
                running.set(false);

            } else if (key == 't' || key == 'T' || key == 9) {
                if (!cameras.isEmpty()) {
                    int next = (activeCam.get() + 1) % cameras.size();
                    activeCam.set(next);
                    System.out.println("🎥 Mostrando: " + cameras.get(next).getName());
                }

            } else if (key == 'c' || key == 'C') {
                camManager.refreshTable();
                camManager.setVisible(true);

            } else if (key == 'r' || key == 'R') {
                reqCamIdx.set(activeCam.get());
                reqPending.set(true);

            } else if (key == 'h' || key == 'H') {
                RegistrationUI.showHistory(logger.getHistory());
            }

            Mat captured = captureReq.getAndSet(null);
            if (captured != null && !captured.empty())
                processRegistration(captured, registry,
                        new YuNetDetector(yunetPath), embedder);
        }

        // ── Cleanup ───────────────────────────────────────────────────────────
        System.out.println("\n🛑 Cerrando...");
        pool.shutdownNow();
        pool.awaitTermination(3, TimeUnit.SECONDS);
        logger.printHistory();
        cameras.forEach(CameraSource::release);
        HighGui.destroyAllWindows();
        System.out.println("✅ Listo.");
    }

    // ── Lanzar worker para una cámara en el índice dado ───────────────────────

    private static void launchWorker(
            ExecutorService pool,
            List<CameraSource> cameras, int idx,
            List<AtomicReference<Mat>> frames,
            FaceEmbedder embedder, FaceRecognizer recognizer,
            EventLogger logger,
            AtomicReference<Mat> captureReq,
            AtomicBoolean reqPending, AtomicInteger reqCamIdx,
            AtomicBoolean running) {

        YuNetDetector det = new YuNetDetector(yunetPath);
        pool.submit(new CameraWorker(
                cameras.get(idx), det, embedder, recognizer, logger,
                frames.get(idx), captureReq, reqPending, reqCamIdx, idx, running
        ));
    }

    // ── Registro ─────────────────────────────────────────────────────────────

    private static void processRegistration(
            Mat frame, PersonRegistry registry,
            YuNetDetector detector, FaceEmbedder embedder) {

        List<Rect> faces = detector.detect(frame);
        if (faces.isEmpty()) {
            System.out.println("⚠️  Sin rostro. Acércate y presiona R de nuevo.");
            return;
        }
        Rect best = faces.stream()
                .max(Comparator.comparingInt(r -> r.width * r.height))
                .orElse(faces.get(0));
        Rect safe = clipToFrame(best, frame.size());
        try {
            float[] emb  = embedder.getEmbedding(new Mat(frame, safe));
            String  name = RegistrationUI.askName();
            if (name != null) {
                registry.register(name, emb);
                System.out.printf("✅ '%s' registrado. Total: %d%n", name, registry.size());
            }
        } catch (Exception e) {
            System.err.println("❌ Error al registrar: " + e.getMessage());
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    static Mat makeSplash(String msg) {
        Mat m = new Mat(480, 700, CvType.CV_8UC3, new Scalar(20, 20, 20));
        Imgproc.putText(m, msg, new Point(80, 250),
                Imgproc.FONT_HERSHEY_SIMPLEX, 1.0, new Scalar(0, 220, 255), 2);
        Imgproc.putText(m, "Sistema de Reconocimiento Facial",
                new Point(80, 200), Imgproc.FONT_HERSHEY_SIMPLEX,
                0.75, new Scalar(160, 160, 160), 1);
        return m;
    }

    static void updateSplash(Mat splash, String msg) {
        splash.setTo(new Scalar(20, 20, 20));
        Imgproc.putText(splash, "Sistema de Reconocimiento Facial",
                new Point(80, 200), Imgproc.FONT_HERSHEY_SIMPLEX,
                0.75, new Scalar(160, 160, 160), 1);
        Imgproc.putText(splash, msg, new Point(80, 250),
                Imgproc.FONT_HERSHEY_SIMPLEX, 0.9, new Scalar(0, 220, 255), 2);
    }

    public static Rect clipToFrame(Rect r, Size s) {
        int x = Math.max(0, r.x);
        int y = Math.max(0, r.y);
        int w = Math.min(r.width,  (int) s.width  - x);
        int h = Math.min(r.height, (int) s.height - y);
        return new Rect(x, y, Math.max(0, w), Math.max(0, h));
    }
}