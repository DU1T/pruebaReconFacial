package reconFacial.detection;

import org.opencv.core.*;
import org.opencv.objdetect.FaceDetectorYN;

import java.util.ArrayList;
import java.util.List;

public class YuNetDetector {

    private final FaceDetectorYN detector;

    public YuNetDetector(String modelPath) {

        detector = FaceDetectorYN.create(
                modelPath,
                "",
                new Size(320, 320),
                0.6f,
                0.3f,
                5000
        );
    }

    public List<Rect> detect(Mat frame) {

        List<Rect> faces = new ArrayList<>();

        detector.setInputSize(frame.size());

        Mat detections = new Mat();
        detector.detect(frame, detections);

        for (int i = 0; i < detections.rows(); i++) {

            double x = detections.get(i, 0)[0];
            double y = detections.get(i, 1)[0];
            double w = detections.get(i, 2)[0];
            double h = detections.get(i, 3)[0];

            faces.add(new Rect(
                    (int) x,
                    (int) y,
                    (int) w,
                    (int) h
            ));
        }

        System.out.println("Rostros detectados: " + faces.size());

        return faces;
    }
}