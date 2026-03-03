package reconFacial.recognition;

import org.opencv.core.Mat;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.dnn.Dnn;
import org.opencv.dnn.Net;
import org.opencv.imgproc.Imgproc;

public class FaceEmbedder {

    private Net net;

    public FaceEmbedder(String modelPath) {
        net = Dnn.readNetFromONNX(modelPath);
    }

    public Mat getEmbedding(Mat face) {

        Mat resized = new Mat();
        Imgproc.resize(face, resized, new Size(160, 160));

        Mat blob = Dnn.blobFromImage(
                resized,
                1.0 / 255,
                new Size(160,160),
                new Scalar(0,0,0),
                true,
                false
        );

        net.setInput(blob);
        return net.forward();
    }
}