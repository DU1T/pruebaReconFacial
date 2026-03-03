package reconFacial.detection;

import org.opencv.core.*;
import org.opencv.dnn.Dnn;
import org.opencv.dnn.Net;

import java.util.ArrayList;
import java.util.List;

public class YuNetDetector
{
    private final Net net;
    private final double confThreshold = 0.6;

    public YuNetDetector(String modelPath) {

        this.net = Dnn.readNetFromONNX(modelPath);
        net.setPreferableBackend(Dnn.DNN_BACKEND_OPENCV);
        net.setPreferableTarget(Dnn.DNN_TARGET_CPU);

        if (net.empty()) {
            throw new RuntimeException("No se pudo cargar face_detection_yunet.onnx");
        }
    }

    public List<Rect> detect(Mat frame) {

        List<Rect> faces = new ArrayList<>();

        int width = frame.cols();
        int height = frame.rows();

        Mat blob = Dnn.blobFromImage(
                frame,
                1.0,
                new Size(320, 320), // tamaño recomendado
                new Scalar(0, 0, 0),
                true,
                false
        );

        net.setInput(blob);

        Mat output = net.forward();

        // YuNet salida: Nx15
        // Cada fila representa un rostro

        for (int i = 0; i < output.rows(); i++) {

            double confidence = output.get(i, 14)[0];

            if (confidence > confThreshold) {

                double x = output.get(i, 0)[0] * width;
                double y = output.get(i, 1)[0] * height;
                double w = output.get(i, 2)[0] * width;
                double h = output.get(i, 3)[0] * height;

                Rect rect = new Rect(
                        (int)x,
                        (int)y,
                        (int)w,
                        (int)h
                );

                faces.add(rect);
            }
        }

        return faces;
    }
}
