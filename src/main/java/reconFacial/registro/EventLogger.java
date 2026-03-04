package reconFacial.registro;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Registra eventos de detección de personas en distintas cámaras/puntos.
 *
 * MEJORAS:
 *  - Cooldown por persona+cámara: evita inundar la consola si la
 *    misma persona sigue visible en la misma cámara (por defecto 10 s).
 *  - Historial en memoria consultable (getHistory()).
 *  - Formato de hora legible: "6:02 AM".
 */

public class EventLogger {

    // Segundos mínimos entre dos logs del mismo (persona, cámara)
    private static final int COOLDOWN_SECONDS = 10;

    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("h:mm a");

    private static final DateTimeFormatter FULL_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Clave: "persona@camara" → último momento de log
    private final Map<String, LocalDateTime> lastSeen = new HashMap<>();

    // Historial completo de eventos
    private final List<String> history = new ArrayList<>();

    /**
     * Registra la detección de una persona en un punto/cámara.
     * Solo imprime si ha pasado el cooldown desde el último registro.
     *
     * @param person     Nombre reconocido (puede ser "Desconocido")
     * @param cameraName Nombre descriptivo del punto (ej: "Entrada", "Parqueo")
     */
    public void log(String person, String cameraName) {

        String key = person + "@" + cameraName;
        LocalDateTime now = LocalDateTime.now();

        LocalDateTime last = lastSeen.get(key);

        if (last != null) {
            long elapsed = java.time.Duration.between(last, now).getSeconds();
            if (elapsed < COOLDOWN_SECONDS) {
                return; // Silenciar: demasiado pronto
            }
        }

        lastSeen.put(key, now);

        String entry = String.format(
                "[%s] %s detectado en %s a las %s",
                now.format(FULL_FMT),
                person,
                cameraName,
                now.format(TIME_FMT)
        );

        history.add(entry);
        System.out.println(" " + entry);
    }

    /**
     * Retorna copia del historial completo de eventos registrados.
     */
    public List<String> getHistory() {
        return new ArrayList<>(history);
    }

    /**
     * Imprime todo el historial acumulado en consola.
     */
    public void printHistory() {
        System.out.println("\n===== HISTORIAL DE EVENTOS =====");
        history.forEach(e -> System.out.println("  " + e));
        System.out.println("================================\n");
    }
}
