package reconFacial.registro;

import org.opencv.core.Mat;

import java.util.HashMap;
import java.util.Map;

public class PersonRegistry
{

    private Map<String, Mat> database = new HashMap<>();

    public void register(String name, Mat embedding) {
        database.put(name, embedding);
    }

    public Map<String, Mat> getDatabase() {
        return database;
    }
}