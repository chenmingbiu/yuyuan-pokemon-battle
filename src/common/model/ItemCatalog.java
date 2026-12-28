package common.model;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ItemCatalog {

    private static final Map<String, Item> ITEMS = new LinkedHashMap<String, Item>();
    private static final Map<String, Integer> DEFAULT_INVENTORY;

    static {
        put(new Item("potion_s", "小血瓶", "恢复 200 点 HP", 50, 200, Item.Kind.RESTORE_HP));
        put(new Item("potion_m", "大血瓶", "恢复 500 点 HP", 100, 500, Item.Kind.RESTORE_HP));
        put(new Item("potion_l", "特大血瓶", "恢复 1000 点 HP", 250, 1000, Item.Kind.RESTORE_HP));
        put(new Item("ether_s", "小蓝瓶", "恢复 100 点 MP", 50, 100, Item.Kind.RESTORE_MP));
        put(new Item("ether_m", "中蓝瓶", "恢复 200 点 MP", 100, 200, Item.Kind.RESTORE_MP));
        put(new Item("ether_l", "大蓝瓶", "恢复 500 点 MP", 250, 500, Item.Kind.RESTORE_MP));
        put(new Item("ball_normal", "普通球", "小概率捕捉精灵", 200, 20, Item.Kind.BALL));
        put(new Item("ball_great", "高级球", "中概率捕捉精灵", 500, 50, Item.Kind.BALL));
        put(new Item("ball_master", "大师球", "必定捕捉精灵", 1000, 100, Item.Kind.BALL));

        Map<String, Integer> inventory = new LinkedHashMap<String, Integer>();
        inventory.put("potion_s", 3);
        inventory.put("potion_m", 2);
        inventory.put("potion_l", 1);
        inventory.put("ether_s", 3);
        inventory.put("ether_m", 2);
        inventory.put("ether_l", 1);
        inventory.put("ball_normal", 3);
        inventory.put("ball_great", 2);
        inventory.put("ball_master", 1);
        DEFAULT_INVENTORY = Collections.unmodifiableMap(inventory);
    }

    private ItemCatalog() {
    }

    private static void put(Item item) {
        ITEMS.put(item.id(), item);
    }

    public static Item get(String id) {
        Item item = ITEMS.get(id);
        if (item == null) {
            throw new IllegalArgumentException("未知道具：" + id);
        }
        return item;
    }

    public static Collection<Item> all() {
        return Collections.unmodifiableCollection(ITEMS.values());
    }

    public static Map<String, Integer> defaultInventory() {
        return new LinkedHashMap<String, Integer>(DEFAULT_INVENTORY);
    }
}
