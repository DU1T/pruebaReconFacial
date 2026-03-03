package reconFacial.registro;

import java.time.LocalTime;

public class EventLogger {

    public void log(String person, String camera) {
        System.out.println(
                person + " detectado en " +
                        camera + " a las " + LocalTime.now()
        );
    }
}
