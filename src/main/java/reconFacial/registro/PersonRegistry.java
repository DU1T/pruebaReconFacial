package reconFacial.registro;

import org.opencv.core.Mat;

import java.util.HashMap;
import java.util.Map;

/**
 * Registro central de personas.
 *
 * Almacena embeddings normalizados (float[]) indexados por nombre.
 * Este mapa es compartido con FaceRecognizer para que el reconocimiento
 * refleje automáticamente cualquier registro nuevo sin reiniciar.
 *
 * CORRECCIÓN PRINCIPAL:
 *   Antes guardaba Mat (imagen), ahora guarda float[] (embedding numérico),
 *   que es lo que FaceRecognizer y FaceEmbedder realmente necesitan.
 */

public class PersonRegistry
{

    // Mapa compartido: nombre → embedding float[] normalizado
    private final Map<String, float[]> database = new HashMap<>();

    /**
     * Registra o actualiza a una persona con su embedding facial.
     *
     * @param name      Nombre de la persona
     * @param embedding Vector de características (512 dimensiones FaceNet)
     */
    public void register(String name, float[] embedding) {
        database.put(name, normalize(embedding));
        System.out.println("Persona registrada: " + name +
                " | Dimensiones embedding: " + embedding.length);
    }

    /**
     * Verifica si una persona ya está registrada.
     */
    public boolean isRegistered(String name) {
        return database.containsKey(name);
    }

    /**
     * Retorna el mapa completo. FaceRecognizer recibe este mismo objeto
     * (referencia), por lo que ver nuevos registros automáticamente.
     */
    public Map<String, float[]> getDatabase() {
        return database;
    }

    /**
     * Total de personas registradas.
     */
    public int size() {
        return database.size();
    }

    // ─────────────────────────────────────────────
    // NORMALIZACIÓN INTERNA
    // ─────────────────────────────────────────────

    private float[] normalize(float[] vector) {
        float norm = 0f;
        for (float v : vector) norm += v * v;
        norm = (float) Math.sqrt(norm);
        if (norm == 0f) return vector;

        float[] result = new float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            result[i] = vector[i] / norm;
        }
        return result;
    }
}