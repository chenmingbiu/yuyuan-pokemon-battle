package common.model;

public final class Skill {

    private final String name;
    private final int requiredLevel;
    private final int mpCost;
    private final double atkRate;
    private final double defRate;
    private final double healRate;
    private final double dodgeRate;

    public Skill(String name, int requiredLevel, int mpCost,
                 double atkRate, double defRate, double healRate, double dodgeRate) {
        this.name = name;
        this.requiredLevel = requiredLevel;
        this.mpCost = mpCost;
        this.atkRate = atkRate;
        this.defRate = defRate;
        this.healRate = healRate;
        this.dodgeRate = dodgeRate;
    }

    public String name() {
        return name;
    }

    public int requiredLevel() {
        return requiredLevel;
    }

    public int mpCost() {
        return mpCost;
    }

    public double atkRate() {
        return atkRate;
    }

    public double defRate() {
        return defRate;
    }

    public double healRate() {
        return healRate;
    }

    public double dodgeRate() {
        return dodgeRate;
    }

    public boolean isAvailable(int level, int mp) {
        return level >= requiredLevel && mp >= mpCost;
    }
}
