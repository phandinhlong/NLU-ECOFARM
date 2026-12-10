package jakarta.ecofarm_backend.common.enums;

public enum GreenhouseStatus {
    ACTIVE,
    INACTIVE,
    MAINTENANCE;

    public static GreenhouseStatus fromString(String v) {
        if (v == null || v.isBlank()) {
            return null;
        }
        try {
            return GreenhouseStatus.valueOf(v.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
