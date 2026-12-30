package it.aitho.oriontt.services;

// Una notifica da mandare ai telefoni di UN account
// record: classe con soli dati, Java scrive da solo costruttore e metodi di lettura (title(), body()...)
// path = pagina da aprire al tocco, es. "/?match=44"
// tag  = nome della notifica: una nuova con lo stesso tag sostituisce la vecchia sul telefono
public record PushEvent(Long accountId, String title, String body, String path, String tag) {
}
