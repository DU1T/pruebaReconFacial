package reconFacial.recognition;

import java.util.HashMap;
import java.util.Map;

public class FaceRecognizer
{

    private final Map<String, float[]> database = new HashMap<>();

    // Umbral recomendado para FaceNet
    private static final float THRESHOLD = 0.55f;

    public void register(String name, float[] embedding) {
        database.put(name, normalize(embedding));
    }

    public String recognize(float[] embedding) {

        if (database.isEmpty()) {
            return "Sin registros";
        }

        float[] normalized = normalize(embedding);

        String bestMatch = "Desconocido";
        float bestScore = -1f;

        for (Map.Entry<String, float[]> entry : database.entrySet()) {

            float similarity = cosineSimilarity(normalized, entry.getValue());

            if (similarity > bestScore) {
                bestScore = similarity;
                bestMatch = entry.getKey();
            }
        }

        if (bestScore > THRESHOLD) {
            return bestMatch;
        }

        return "Desconocido";
    }

    // =============================
    // MÉTODOS INTERNOS OPTIMIZADOS
    // =============================

    private float cosineSimilarity(float[] a, float[] b) {

        float dot = 0f;

        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
        }

        return dot;
    }

    private float[] normalize(float[] vector) {

        float norm = 0f;

        for (float v : vector) {
            norm += v * v;
        }

        norm = (float) Math.sqrt(norm);

        float[] normalized = new float[vector.length];

        for (int i = 0; i < vector.length; i++) {
            normalized[i] = vector[i] / norm;
        }

        return normalized;
    }
}