package jakarta.ecofarm_backend.common.enums;

public enum ReviewAction {
    APPROVE("APPROVED"),
    REJECT("REJECTED");

    private final String code;

    ReviewAction(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static ReviewAction fromCode(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String upper = value.trim().toUpperCase();
        for (ReviewAction action : values()) {
            if (action.code.equalsIgnoreCase(upper) || action.name().equalsIgnoreCase(upper)) {
                return action;
            }
        }
        return null;
    }
}
