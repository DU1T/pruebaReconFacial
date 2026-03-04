package reconFacial.recognition;

import ai.onnxruntime.*;
import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

import java.nio.FloatBuffer;
import java.util.Collections;

/**
 * Genera embeddings faciales usando el modelo FaceNet (ONNX).
 *
 * Proceso:
 *  1. Redimensiona el rostro a 160×160 px.
 *  2. Convierte BGR → RGB.
 *  3. Normaliza píxeles: (valor - 127.5) / 128.0  →  rango [-1, 1].
 *  4. Infiere con ONNX Runtime → vector float[512].
 *
 * El embedding resultante es independiente de iluminación y escala,
 * lo que lo hace robusto para comparación con similitud coseno.
 */

public class FaceEmbedder {

    private final OrtEnvironment env;
    private final OrtSession    session;
    private final String        inputName;

    /**
     * @param modelPath Ruta al archivo facenet.onnx
     */
    public FaceEmbedder(String modelPath) throws OrtException {
        env = OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions opts = new OrtSession.SessionOptions();
        session   = env.createSession(modelPath, opts);
        inputName = session.getInputNames().iterator().next();
        System.out.println("FaceNet cargado: " + modelPath +
                " | Input: '" + inputName + "'");
    }

    /**
     * Genera el embedding de un recorte de rostro.
     *
     * @param face Imagen BGR recortada del rostro (cualquier tamaño)
     * @return Vector float[512] normalizado
     * @throws Exception Si el modelo falla o el recorte está vacío
     */
    public float[] getEmbedding(Mat face) throws Exception {

        if (face == null || face.empty()) {
            throw new IllegalArgumentException("El recorte de rostro está vacío.");
        }

        // 1. Redimensionar a 160×160
        Mat resized = new Mat();
        Imgproc.resize(face, resized, new Size(160, 160));

        // 2. BGR → RGB
        Imgproc.cvtColor(resized, resized, Imgproc.COLOR_BGR2RGB);

        // 3. Convertir a float y normalizar
        resized.convertTo(resized, CvType.CV_32F);

        final int H = 160, W = 160, C = 3;
        float[] inputData = new float[H * W * C];
        int idx = 0;

        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                double[] pixel = resized.get(y, x);
                // Normalización FaceNet estándar
                inputData[idx++] = (float) ((pixel[0] - 127.5) / 128.0);
                inputData[idx++] = (float) ((pixel[1] - 127.5) / 128.0);
                inputData[idx++] = (float) ((pixel[2] - 127.5) / 128.0);
            }
        }

        // 4. Crear tensor NHWC [1, 160, 160, 3]
        OnnxTensor tensor = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(inputData),
                new long[]{1, H, W, C}
        );

        // 5. Inferencia
        OrtSession.Result result = session.run(
                Collections.singletonMap(inputName, tensor));

        float[][] embedding = (float[][]) result.get(0).getValue();
        return embedding[0];
    }
}