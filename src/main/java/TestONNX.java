import nu.pattern.OpenCV;
import org.opencv.dnn.Dnn;
import org.opencv.dnn.Net;

import java.nio.file.Paths;

public class TestONNX {

    static { OpenCV.loadLocally(); }

    public static void main(String[] args) throws Exception {

        String modelPath = Paths.get(
                TestONNX.class.getClassLoader()
                        .getResource("models/facenet.onnx")
                        .toURI()
        ).toString();

        Net net = Dnn.readNetFromONNX(modelPath);

        if (net.empty()) {
            System.out.println("Error cargando ONNX");
        } else {
            System.out.println("FaceNet cargado correctamente");
        }
    }
}