package common.model;

public enum Element {
    METAL("金"),
    MOOD("木"),
    WATER("水"),
    FIRE("火"),
    TERRA("土");

    private final String displayName;

    Element(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public boolean beats(Element other) {
        switch (this) {
            case METAL:
                return other == MOOD;
            case MOOD:
                return other == WATER;
            case WATER:
                return other == FIRE;
            case FIRE:
                return other == TERRA;
            case TERRA:
                return other == METAL;
            default:
                return false;
        }
    }

    public static double multiplier(Element attacker, Element defender) {
        if (attacker == defender) {
            return 1.0;
        }
        if (attacker.beats(defender)) {
            return 1.25;
        }
        if (defender.beats(attacker)) {
            return 0.75;
        }
        return 1.0;
    }
}
