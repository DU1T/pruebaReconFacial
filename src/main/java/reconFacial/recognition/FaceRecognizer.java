package reconFacial.recognition;

import java.util.Map;

/**
 * Reconoce rostros comparando embeddings con una base de datos registrada.
 * Usa similitud de coseno con embeddings normalizados (FaceNet).
 */


public class FaceRecognizer
{
    // Base de datos compartida: nombre → embedding normalizado
    private final Map<String, float[]> database;

    // Umbral recomendado para FaceNet (similitud coseno)
    // Valores > 0.55 se consideran la misma persona
    private static final float THRESHOLD = 0.55f;

    /**
     * Constructor que recibe la base de datos externa compartida.
     * Así PersonRegistry y FaceRecognizer operan sobre el mismo mapa.
     *
     * @param database Mapa nombre → embedding float[] desde PersonRegistry
     */
    public FaceRecognizer(Map<String, float[]> database) {
        this.database = database;
    }

    /**
     * Reconoce a quién pertenece el embedding dado.
     *
     * @param embedding Vector de características del rostro detectado
     * @return Nombre de la persona si supera el umbral, "Desconocido" si no
     */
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

        System.out.printf("  Mejor coincidencia: %s (score=%.3f, umbral=%.2f)%n",
                bestMatch, bestScore, THRESHOLD);

        return (bestScore >= THRESHOLD) ? bestMatch : "Desconocido";
    }

    // =========================================================
    // MÉTODOS INTERNOS
    // =========================================================

    /**
     * Similitud de coseno entre dos vectores ya normalizados.
     * Resultado en [-1, 1], más alto = más similar.
     */
    private float cosineSimilarity(float[] a, float[] b) {
        float dot = 0f;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
        }
        return dot;
    }

    /**
     * Normaliza un vector a longitud unitaria (norma L2).
     * Necesario para que la similitud coseno funcione correctamente.
     */
    private float[] normalize(float[] vector) {
        float norm = 0f;
        for (float v : vector) norm += v * v;
        norm = (float) Math.sqrt(norm);

        if (norm == 0f) return vector;

        float[] normalized = new float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            normalized[i] = vector[i] / norm;
        }
        return normalized;
    }
}