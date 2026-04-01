package reconFacial.camera;

import reconFacial.camera.CameraSource;
import reconFacial.detection.YuNetDetector;
import reconFacial.recognition.FaceEmbedder;
import reconFacial.recognition.FaceRecognizer;
import reconFacial.registro.EventLogger;
import reconFacial.Main;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Worker que corre en su propio hilo por cada cámara.
 *
 * Responsabilidades:
 *  1. Leer frames de su cámara.
 *  2. Detectar rostros → generar embeddings → reconocer → loguear.
 *  3. Depositar el frame anotado en annotatedFrame (para que el
 *     hilo principal lo muestre si esta es la cámara activa).
 *  4. Si requestPending==true y requestCamIdx==mi índice,
 *     deposita una COPIA del frame en captureRequest para registro.
 *
 * Cada cámara tiene su propio YuNetDetector porque FaceDetectorYN
 * NO es thread-safe (guarda estado interno del tamaño de entrada).
 */
public class CameraWorker implements Runnable {

    private final CameraSource             camera;
    private final YuNetDetector            detector;
    private final FaceEmbedder             embedder;
    private final FaceRecognizer           recognizer;
    private final EventLogger              logger;

    private final AtomicReference<Mat>     annotatedFrame;  // frame para display

    private final AtomicReference<Mat>     captureRequest;  // frame para registro
    private final AtomicBoolean            requestPending;
    private final AtomicInteger            requestCamIdx;
    private final int                      myIndex;

    private final AtomicBoolean            running;

    // Paleta de colores
    private static final Scalar GREEN  = new Scalar(0, 255, 0);
    private static final Scalar RED    = new Scalar(0, 0, 255);
    private static final Scalar YELLOW = new Scalar(0, 220, 255);

    public CameraWorker(
            CameraSource camera,
            YuNetDetector detector,
            FaceEmbedder embedder,
            FaceRecognizer recognizer,
            EventLogger logger,
            AtomicReference<Mat> annotatedFrame,
            AtomicReference<Mat> captureRequest,
            AtomicBoolean requestPending,
            AtomicInteger requestCamIdx,
            int myIndex,
            AtomicBoolean running) {

        this.camera         = camera;
        this.detector       = detector;
        this.embedder       = embedder;
        this.recognizer     = recognizer;
        this.logger         = logger;
        this.annotatedFrame = annotatedFrame;
        this.captureRequest = captureRequest;
        this.requestPending = requestPending;
        this.requestCamIdx  = requestCamIdx;
        this.myIndex        = myIndex;
        this.running        = running;
    }

    @Override
    public void run() {
        System.out.println("▶ Worker iniciado: " + camera.getName());
        Mat frame = new Mat();

        while (running.get()) {

            // ── Leer frame ───────────────────────────────────────────────────
            if (!camera.read(frame) || frame.empty()) {
                sleepMs(50);
                continue;
            }

            // ── Detectar rostros ─────────────────────────────────────────────
            List<Rect> faces;
            try {
                faces = detector.detect(frame);
            } catch (Exception e) {
                System.err.println("⚠️  [" + camera.getName() + "] Error detección: " + e.getMessage());
                continue;
            }

            // ── Procesar cada rostro ─────────────────────────────────────────
            for (Rect rect : faces) {

                Rect safe = Main.clipToFrame(rect, frame.size());
                if (safe.width <= 0 || safe.height <= 0) continue;

                Mat roi = new Mat(frame, safe);
                String name;

                try {
                    float[] embedding = embedder.getEmbedding(roi);
                    name = recognizer.recognize(embedding);
                } catch (Exception e) {
                    name = "Error";
                }

                // Color: verde=conocido, rojo=desconocido
                Scalar color = ("Desconocido".equals(name) || "Sin registros".equals(name) || "Error".equals(name))
                        ? RED : GREEN;

                Imgproc.rectangle(frame, safe, color, 2);
                Imgproc.putText(frame, name,
                        new Point(safe.x, Math.max(safe.y - 8, 20)),
                        Imgproc.FONT_HERSHEY_SIMPLEX, 0.75, color, 2);

                logger.log(name, camera.getName());
            }

            // ── Depósito para captura de registro ───────────────────────────
            if (requestPending.get() && requestCamIdx.get() == myIndex) {
                requestPending.set(false);
                captureRequest.set(frame.clone()); // clone: frame propio sin anotaciones
            }

            // ── Actualizar frame anotado para display ────────────────────────
            annotatedFrame.set(frame.clone());
        }

        System.out.println("⏹ Worker detenido: " + camera.getName());
    }

    private void sleepMs(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }
}