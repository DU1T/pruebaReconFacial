package reconFacial.detection;

import org.opencv.core.Mat;
import org.opencv.core.MatOfRect;
import org.opencv.core.Rect;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.CascadeClassifier;

public class FaceDetector
{

    private CascadeClassifier cascade;

    public FaceDetector(String path) {
        cascade = new CascadeClassifier(path);
    }

    public Rect[] detect(Mat frame) {
        Mat gray = new Mat();
        Imgproc.cvtColor(frame, gray, Imgproc.COLOR_BGR2GRAY);

        MatOfRect faces = new MatOfRect();
        cascade.detectMultiScale(gray, faces);

        return faces.toArray();
    }
}
