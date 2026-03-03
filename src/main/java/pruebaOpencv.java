import nu.pattern.OpenCV;
import org.opencv.core.Core;

public class pruebaOpencv {

    static { OpenCV.loadLocally(); }

    public static void main(String[] args) {
        System.out.println("OpenCV version: " + Core.VERSION);
    }
}