package reconFacial.recognition;

import org.opencv.core.*;
import org.opencv.dnn.Dnn;
import org.opencv.dnn.Net;
import org.opencv.imgproc.Imgproc;

public class FaceEmbedder {

    private final Net net;

    public FaceEmbedder(String modelPath) {

        this.net = Dnn.readNetFromONNX(modelPath);

        if (net.empty()) {
            throw new RuntimeException("No se pudo cargar facenet.onnx");
        }
    }

    public Mat getEmbedding(Mat face) {

        Mat resized = new Mat();
        Imgproc.resize(face, resized, new Size(160, 160));

        Mat blob = Dnn.blobFromImage(
                resized,
                1.0 / 255,
                new Size(160, 160),
                new Scalar(0, 0, 0),
                true,
                false
        );

        net.setInput(blob);

        return net.forward();
    }
}