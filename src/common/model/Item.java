package common.model;

public final class Item {

    public enum Kind {
        RESTORE_HP, RESTORE_MP, BALL
    }

    private final String id;
    private final String name;
    private final String description;
    private final int price;
    private final int amount;
    private final Kind kind;

    public Item(String id, String name, String description, int price, int amount, Kind kind) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.price = price;
        this.amount = amount;
        this.kind = kind;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public int price() {
        return price;
    }

    public int amount() {
        return amount;
    }

    public Kind kind() {
        return kind;
    }

    public boolean isBall() {
        return kind == Kind.BALL;
    }

    public boolean isRestore() {
        return kind == Kind.RESTORE_HP || kind == Kind.RESTORE_MP;
    }
}
