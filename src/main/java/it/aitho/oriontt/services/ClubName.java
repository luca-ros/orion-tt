package it.aitho.oriontt.services;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// Confronta i nomi dei club senza badare a sigle, punti, accenti e maiuscole
public final class ClubName {

    // solo le forme giuridiche: non distinguono un club da un altro
    // "tt" e "pol" restano: "TT Catania" e "Pol. Catania" possono essere due club veri
    private static final Set<String> IGNORED = Set.of("as", "asd", "ssd", "acsdt", "cisd");

    private ClubName() {
    }

    // valore salvato nella colonna name_key: nome pulito + città pulita
    // "A.S.D. Pongistica-Messina", "Messina" → "pongistica messina|messina"
    public static String key(String name, String city) {
        return clean(name) + "|" + clean(city);
    }

    static String clean(String value) {
        String text = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")         // toglie gli accenti
                .toLowerCase()
                .replace(".", "")                 // a.s.d. → asd
                .replaceAll("[^a-z0-9]+", " ")    // trattini, virgolette, apostrofi → spazio
                .trim();

        // nome senza lettere latine: si confronta così com'è
        if (text.isEmpty()) {
            return value.trim().toLowerCase();
        }

        List<String> words = new ArrayList<>();
        for (String word : text.split(" ")) {
            if (!IGNORED.contains(word)) {
                words.add(word);
            }
        }
        // nome fatto solo di sigle: resta com'è
        return words.isEmpty() ? text : String.join(" ", words);
    }
}
