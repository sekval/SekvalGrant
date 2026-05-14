package me.sekval.storage;

public enum StorageType {
    YAML,
    SQL;

    public static StorageType fromString(String s) {
        if (s == null) return YAML;
        try {
            return StorageType.valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return YAML;
        }
    }
}
