package reconFacial.detection;

import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.CascadeClassifier;

public class FaceDetector {

    private final CascadeClassifier faceCascade;

    public FaceDetector(String cascadePath) {
        this.faceCascade = new CascadeClassifier(cascadePath);

        if (faceCascade.empty()) {
            throw new RuntimeException("No se pudo cargar Haar Cascade.");
        }
    }

    public Rect[] detect(Mat frame) {

        Mat gray = new Mat();
        Imgproc.cvtColor(frame, gray, Imgproc.COLOR_BGR2GRAY);

        MatOfRect faces = new MatOfRect();

        faceCascade.detectMultiScale(
                gray,
                faces,
                1.1,
                5,
                0,
                new Size(30, 30),
                new Size()
        );

        return faces.toArray();
    }
}