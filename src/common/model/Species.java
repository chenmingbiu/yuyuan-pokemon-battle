package common.model;

public final class Species {

    public static final int SKILL_COUNT = 6;

    private final int num;
    private final String name;
    private final Element element;
    private final Skill[] skills;

    public Species(int num, String name, Element element, Skill[] skills) {
        if (skills == null || skills.length != SKILL_COUNT) {
            throw new IllegalArgumentException(name + " 必须有 6 个技能");
        }
        this.num = num;
        this.name = name;
        this.element = element;
        this.skills = skills.clone();
    }

    public int num() {
        return num;
    }

    public String name() {
        return name;
    }

    public Element element() {
        return element;
    }

    public Skill skill(int index) {
        if (index < 0 || index >= SKILL_COUNT) {
            throw new IndexOutOfBoundsException("技能序号无效：" + index);
        }
        return skills[index];
    }

    public Skill[] skills() {
        return skills.clone();
    }
}
