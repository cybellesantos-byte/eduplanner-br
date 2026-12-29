package br.com.sistemaacademico.dto;

import java.net.URI;

/** Um material de uma disciplina: um link ({@code url}) ou um PDF enviado (sem {@code url}, com {@code tamanho}). */
public record Material(Long id, Long disciplinaId, String titulo, String url, Integer tamanho) {

    public boolean pdf() {
        return url == null;
    }

    /** "1,2 MB" ou "350 KB". */
    public static String tamanhoTexto(long bytes) {
        if (bytes < 1024 * 1024) {
            return Math.max(1, Math.round(bytes / 1024.0)) + " KB";
        }
        return String.format(new java.util.Locale("pt", "BR"), "%.1f MB", bytes / (1024.0 * 1024));
    }

    /** "youtube.com", "drive.google.com": mostra para onde o link leva. */
    public String site() {
        if (pdf()) {
            return "PDF · " + tamanhoTexto(tamanho);
        }
        String host = URI.create(url).getHost();
        if (host == null) {
            return url;
        }
        return host.startsWith("www.") ? host.substring(4) : host;
    }

    /** Ícone do Bootstrap conforme o tipo de site. */
    public String icone() {
        if (pdf()) {
            return "bi-file-earmark-pdf";
        }
        String site = site().toLowerCase();
        if (site.endsWith("youtube.com") || site.equals("youtu.be")) {
            return "bi-play-btn";
        }
        if (site.equals("drive.google.com") || site.equals("docs.google.com") || url.toLowerCase().endsWith(".pdf")) {
            return "bi-file-earmark-text";
        }
        return "bi-link-45deg";
    }
}
