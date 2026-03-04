package reconFacial;

import reconFacial.config.OpenCVConfig;
import reconFacial.detection.*;
import reconFacial.recognition.*;
import reconFacial.registro.*;

import org.opencv.core.*;
import org.opencv.highgui.HighGui;
import org.opencv.imgproc.Imgproc;
import org.opencv.videoio.VideoCapture;

import java.nio.file.Paths;
import java.util.List;

public class Main
{
    public static void main(String[] args) throws Exception {

    OpenCVConfig.init();

    String basePath = Paths.get(
            Main.class.getClassLoader()
                    .getResource("models")
                    .toURI()
    ).toString();

    YuNetDetector detector =
            new YuNetDetector(basePath + "/face_detection_yunet.onnx");

    FaceEmbedder embedder =
            new FaceEmbedder(basePath + "/facenet.onnx");

    PersonRegistry registry = new PersonRegistry();
    FaceRecognizer recognizer =
            new FaceRecognizer(registry.getDatabase());

    EventLogger logger = new EventLogger();

    VideoCapture camera = new VideoCapture(0);

    if (!camera.isOpened()) {
        System.out.println("No se pudo abrir la cámara.");
        return;
    }

    Mat frame = new Mat();

    while (camera.read(frame)) {

        List<Rect> faces = detector.detect(frame);

        Imgproc.putText(frame,
                "Rostros: " + faces.size(),
                new Point(20, 40),
                Imgproc.FONT_HERSHEY_SIMPLEX,
                1,
                new Scalar(0,0,255),
                2);

        for (Rect rect : faces) {

            Mat face = new Mat(frame, rect);

            float[] embedding = embedder.getEmbedding(face);

            String name = recognizer.recognize(embedding);

            Imgproc.rectangle(frame, rect,
                    new Scalar(0,255,0), 2);

            Imgproc.putText(frame, name,
                    new Point(rect.x, rect.y - 10),
                    Imgproc.FONT_HERSHEY_SIMPLEX,
                    0.8,
                    new Scalar(0,255,0), 2);

            logger.log(name, "Entrada");
        }

        HighGui.imshow("Reconocimiento Facial", frame);

        if (HighGui.waitKey(1) == 27) break;
    }

    camera.release();
    HighGui.destroyAllWindows();
}
}
