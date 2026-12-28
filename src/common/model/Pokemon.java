package common.model;

public class Pokemon {

    public static final int MAX_LEVEL = 100;
    public static final double BASE_DODGE = 0.1;

    private final Species species;
    private int exp;
    private int level;
    private int atk;
    private int def;
    private int hpMax;
    private int mpMax;
    private int hp;
    private int mp;

    public Pokemon(Species species, int exp) {
        if (exp < 0) {
            throw new IllegalArgumentException("经验值不能为负数");
        }
        this.species = species;
        this.exp = exp;
        applyLevel();
        this.hp = hpMax;
        this.mp = mpMax;
    }

    private void applyLevel() {
        this.level = levelFromExp(exp);
        this.atk = 10 + 5 * level;
        this.def = 5 + 4 * level;
        this.hpMax = 20 * level + 100;
        this.mpMax = 200 + 8 * level;
    }

    public static int levelFromExp(int exp) {
        int level = (int) Math.sqrt(exp);
        return Math.min(MAX_LEVEL, level);
    }

    // 只读视图

    public Species species() {
        return species;
    }

    public String name() {
        return species.name();
    }

    public Element element() {
        return species.element();
    }

    public int num() {
        return species.num();
    }

    public int exp() {
        return exp;
    }

    public int level() {
        return level;
    }

    public int atk() {
        return atk;
    }

    public int def() {
        return def;
    }

    public int hpMax() {
        return hpMax;
    }

    public int mpMax() {
        return mpMax;
    }

    public int hp() {
        return hp;
    }

    public int mp() {
        return mp;
    }

    public double dodge() {
        return BASE_DODGE;
    }

    public double hpRatio() {
        return hpMax == 0 ? 0.0 : (double) hp / hpMax;
    }

    public boolean isFainted() {
        return hp <= 0;
    }

    public Skill skill(int index) {
        return species.skill(index);
    }

    // 状态变更

    public int takeDamage(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("伤害值不能为负数");
        }
        int actual = Math.min(hp, amount);
        hp -= actual;
        return actual;
    }

    public int healHp(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("回复量不能为负数");
        }
        int before = hp;
        hp = Math.min(hpMax, hp + amount);
        return hp - before;
    }

    public int healMp(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("回复量不能为负数");
        }
        int before = mp;
        mp = Math.min(mpMax, mp + amount);
        return mp - before;
    }

    public void spendMp(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("消耗量不能为负数");
        }
        mp = Math.max(0, mp - amount);
    }

    public void restore() {
        hp = hpMax;
        mp = mpMax;
    }

    public boolean gainExp(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("经验值不能为负数");
        }
        int oldLevel = level;
        exp += amount;
        applyLevel();
        if (level == oldLevel) {
            return false;
        }
        restore();
        return true;
    }
}
