package reconFacial.config;

import nu.pattern.OpenCV;

public class OpenCVConfig {

    static {
        OpenCV.loadLocally();
        System.out.println("OpenCV cargado correctamente.");
    }

    public static void init() {
        // Solo para forzar carga estática
    }
}