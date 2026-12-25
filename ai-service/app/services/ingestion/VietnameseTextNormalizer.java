package services.ingestion;

import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Chuẩn hóa văn bản tiếng Việt để hỗ trợ tìm kiếm từ khóa (hybrid search).
 */
public final class VietnameseTextNormalizer {
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern NON_TOKEN = Pattern.compile("[^a-z0-9-]+");
    private static final Set<String> STOP_WORDS = Set.of(
            "va", "la", "cua", "cho", "trong", "khi", "voi", "cac", "nhung", "mot",
            "duoc", "khong", "co", "thi", "den", "tu", "tai", "theo", "hay", "hoac",
            "de", "ma", "nay", "kia", "do", "nhu", "se", "da", "dang", "lam", "sao",
            "the", "nao", "gi", "ai", "o", "ra", "vao", "tren", "duoi", "ve", "bi", "nen");

    private VietnameseTextNormalizer() {
    }

    public static String removeAccents(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String lowered = input.toLowerCase(Locale.ROOT)
                .replace('đ', 'd')
                .replace('Đ', 'd');
        String decomposed = Normalizer.normalize(lowered, Normalizer.Form.NFD);
        return COMBINING_MARKS.matcher(decomposed).replaceAll("");
    }

    public static Set<String> tokenize(String input) {
        String normalized = removeAccents(input);
        String[] rawTokens = NON_TOKEN.split(normalized);
        Set<String> tokens = new LinkedHashSet<>();
        for (String token : rawTokens) {
            if (token.isBlank()) {
                continue;
            }
            if (token.length() == 1 && !Character.isDigit(token.charAt(0))) {
                continue;
            }
            if (STOP_WORDS.contains(token)) {
                continue;
            }
            tokens.add(token);
        }
        return tokens;
    }

    public static String buildKeywords(String sectionTitle, String content) {
        Set<String> tokens = tokenize((sectionTitle == null ? "" : sectionTitle) + " " + (content == null ? "" : content));
        return String.join(" ", tokens);
    }
}
