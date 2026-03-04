package reconFacial.recognition;

import ai.onnxruntime.*;
import org.opencv.core.*;
import org.opencv.imgproc.Imgproc;

import java.nio.FloatBuffer;
import java.util.Collections;

public class FaceEmbedder {

    private final OrtEnvironment env;
    private final OrtSession session;

    public FaceEmbedder(String modelPath) throws Exception {

        env = OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions opts = new OrtSession.SessionOptions();

        session = env.createSession(modelPath, opts);
    }

    public float[] getEmbedding(Mat face) throws Exception {

        // 1️⃣ Resize a 160x160
        Mat resized = new Mat();
        Imgproc.resize(face, resized, new Size(160, 160));

        // 2️⃣ Convertir BGR → RGB
        Imgproc.cvtColor(resized, resized, Imgproc.COLOR_BGR2RGB);

        // 3️⃣ Convertir a float
        resized.convertTo(resized, CvType.CV_32F);

        int channels = 3;
        int width = 160;
        int height = 160;

        float[] inputData = new float[1 * height * width * channels];

        int index = 0;

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {

                double[] pixel = resized.get(y, x);

                // Normalización FaceNet: (x - 127.5) / 128
                inputData[index++] = (float)((pixel[0] - 127.5) / 128.0);
                inputData[index++] = (float)((pixel[1] - 127.5) / 128.0);
                inputData[index++] = (float)((pixel[2] - 127.5) / 128.0);
            }
        }

        // 4️⃣ Crear tensor NHWC
        OnnxTensor tensor = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(inputData),
                new long[]{1, 160, 160, 3}
        );

        OrtSession.Result result =
                session.run(Collections.singletonMap(
                        session.getInputNames().iterator().next(),
                        tensor
                ));

        float[][] embedding = (float[][]) result.get(0).getValue();

        return embedding[0];
    }
}