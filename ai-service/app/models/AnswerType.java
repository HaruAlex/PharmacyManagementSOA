package models;

public enum AnswerType {
    GROUNDED,
    CLARIFICATION,
    OUT_OF_SCOPE,
    FORBIDDEN_ROLE,
    NO_INFO;

    public static AnswerType parseOrDefault(String raw, AnswerType fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return AnswerType.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
