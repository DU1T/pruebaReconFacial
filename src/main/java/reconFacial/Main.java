/*package reconFacial;

import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.highgui.HighGui;
import org.opencv.imgproc.Imgproc;
import org.opencv.videoio.VideoCapture;

public class Main
{
    VideoCapture camera = new VideoCapture(0);

while (camera.read(frame)) {

    Rect[] faces = detector.detect(frame);

    for (Rect rect : faces) {

        Mat face = new Mat(frame, rect);
        Mat embedding = embedder.getEmbedding(face);

        String name = recognizer.recognize(embedding);

        Imgproc.rectangle(frame, rect, new Scalar(0,255,0));
        Imgproc.putText(frame, name,
                new Point(rect.x, rect.y - 10),
                Imgproc.FONT_HERSHEY_SIMPLEX,
                0.8,
                new Scalar(0,255,0));
    }

    HighGui.imshow("Reconocimiento", frame);

    if (HighGui.waitKey(1) == 27) break;
}
}*/
