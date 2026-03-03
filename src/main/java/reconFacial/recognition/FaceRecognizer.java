package reconFacial.recognition;

import org.opencv.core.Core;
import org.opencv.core.Mat;

import java.util.Map;

public class FaceRecognizer
{
    private final Map<String, Mat> database;
    private final double threshold = 0.6;

    public FaceRecognizer(Map<String, Mat> database) {
        this.database = database;
    }

    public String recognize(Mat embedding) {

        String bestMatch = "Desconocido";
        double bestScore = 0.0;

        for (Map.Entry<String, Mat> entry : database.entrySet()) {

            double score = cosineSimilarity(embedding, entry.getValue());

            if (score > threshold && score > bestScore) {
                bestScore = score;
                bestMatch = entry.getKey();
            }
        }

        return bestMatch;
    }

    private double cosineSimilarity(Mat a, Mat b) {
        return a.dot(b) / (Core.norm(a) * Core.norm(b));
    }
}
