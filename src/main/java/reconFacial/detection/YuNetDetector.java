package reconFacial.detection;

import org.opencv.core.*;
import org.opencv.objdetect.FaceDetectorYN;

import java.util.ArrayList;
import java.util.List;

/**
 * Detector de rostros usando el modelo YuNet de OpenCV.
 *
 * MEJORAS respecto a la versión original:
 *  - Comprobación de detecciones vacías (mat nulo o sin filas) antes de iterar.
 *  - Log sólo cuando hay cambios en el número de rostros (reduce spam).
 *  - Comentarios explicativos sobre los parámetros del detector.
 */

public class YuNetDetector {

    private final FaceDetectorYN detector;
    private int lastCount = -1; // Para log inteligente

    /**
     * @param modelPath Ruta absoluta al archivo face_detection_yunet.onnx
     */
    public YuNetDetector(String modelPath) {
        detector = FaceDetectorYN.create(
                modelPath,
                "",
                new Size(320, 320), // Tamaño de entrada (se ajusta dinámicamente)
                0.6f,               // Score threshold: confianza mínima para detectar
                0.3f,               // NMS threshold: solapamiento máximo entre boxes
                5000                // Top K: máximo de candidatos antes de NMS
        );
        System.out.println(" YuNet cargado: " + modelPath);
    }

    /**
     * Detecta rostros en el frame dado.
     *
     * @param frame Imagen BGR (tal como la entrega VideoCapture)
     * @return Lista de Rect delimitadores de cada rostro detectado
     */
    public List<Rect> detect(Mat frame) {

        List<Rect> faces = new ArrayList<>();

        if (frame == null || frame.empty()) return faces;

        // Ajustar dinámicamente el tamaño de entrada al frame real
        detector.setInputSize(frame.size());

        Mat detections = new Mat();
        detector.detect(frame, detections);

        // YuNet devuelve mat vacío (0 filas) cuando no detecta nada
        if (detections.empty() || detections.rows() == 0) {
            logCount(0);
            return faces;
        }

        for (int i = 0; i < detections.rows(); i++) {
            // Columnas YuNet: [x, y, w, h, x_re, y_re, x_le, y_le,
            //                  x_nt, y_nt, x_rcm, y_rcm, x_lcm, y_lcm, score]
            double x = detections.get(i, 0)[0];
            double y = detections.get(i, 1)[0];
            double w = detections.get(i, 2)[0];
            double h = detections.get(i, 3)[0];

            // Coordenadas negativas pueden ocurrir en bordes → sanitizar
            if (x < 0) x = 0;
            if (y < 0) y = 0;

            faces.add(new Rect((int) x, (int) y, (int) w, (int) h));
        }

        logCount(faces.size());
        return faces;
    }

    /** Imprime el número de rostros solo cuando cambia. */
    private void logCount(int count) {
        if (count != lastCount) {
            System.out.println(" Rostros detectados: " + count);
            lastCount = count;
        }
    }
}