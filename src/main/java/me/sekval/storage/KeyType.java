package me.sekval.storage;

public enum KeyType {
    UUID,
    NAME;

    public static KeyType fromString(String s) {
        if (s == null) return UUID;
        try {
            return KeyType.valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return UUID;
        }
    }
}
