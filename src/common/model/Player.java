package common.model;

import common.data.SpeciesData;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Player {

    public static final int TEAM_SIZE = 6;

    private final String account;
    private String passwordHash;
    private String salt;
    private String nickname;
    private int gold;
    private int area;
    private int[] team = new int[TEAM_SIZE];
    private final Map<Integer, PokemonRecord> box = new ConcurrentHashMap<Integer, PokemonRecord>();
    private final Map<String, Integer> inventory = new ConcurrentHashMap<String, Integer>();
    private int nextUid = 1;

    public Player(String account, String passwordHash, String salt, String nickname) {
        this.account = account;
        this.passwordHash = passwordHash;
        this.salt = salt;
        this.nickname = nickname;
    }

    public String account() {
        return account;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public String salt() {
        return salt;
    }

    public String nickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public int gold() {
        return gold;
    }

    public void setGold(int gold) {
        this.gold = gold;
    }

    public void addGold(int amount) {
        this.gold += amount;
    }

    public int area() {
        return area;
    }

    public void setArea(int area) {
        this.area = area;
    }

    public int[] team() {
        return team.clone();
    }

    public void setTeam(int[] team) {
        this.team = new int[TEAM_SIZE];
        for (int i = 0; i < TEAM_SIZE && i < team.length; i++) {
            this.team[i] = team[i];
        }
    }

    public Map<Integer, PokemonRecord> box() {
        return box;
    }

    public PokemonRecord findRecord(int uid) {
        return box.get(uid);
    }

    public int nextUid() {
        return nextUid;
    }

    public void setNextUid(int nextUid) {
        this.nextUid = nextUid;
    }

    public PokemonRecord addPokemon(int speciesNum, int exp) {
        PokemonRecord record = new PokemonRecord(nextUid, speciesNum, exp);
        nextUid++;
        box.put(record.uid(), record);
        return record;
    }

    public Pokemon makePokemon(int uid) {
        PokemonRecord record = box.get(uid);
        if (record == null) {
            throw new IllegalArgumentException("仓库中没有编号为 " + uid + " 的精灵");
        }
        return new Pokemon(SpeciesData.get(record.speciesNum()), record.exp());
    }

    public int teamSize() {
        int count = 0;
        for (int uid : team) {
            if (uid != 0) {
                count++;
            }
        }
        return count;
    }

    public int firstTeamUid() {
        for (int uid : team) {
            if (uid != 0) {
                return uid;
            }
        }
        return 0;
    }

    public Map<String, Integer> inventory() {
        return inventory;
    }

    public int itemCount(String itemId) {
        Integer count = inventory.get(itemId);
        return count == null ? 0 : count;
    }

    public void addItem(String itemId, int amount) {
        int current = itemCount(itemId);
        int next = Math.min(9999, current + amount);
        if (next > 0) {
            inventory.put(itemId, next);
        }
    }

    public void removeItem(String itemId, int amount) {
        int current = itemCount(itemId);
        if (current < amount) {
            throw new IllegalArgumentException("道具数量不足");
        }
        int next = current - amount;
        if (next > 0) {
            inventory.put(itemId, next);
        } else {
            inventory.remove(itemId);
        }
    }

    public Map<String, Integer> inventorySnapshot() {
        return new LinkedHashMap<String, Integer>(inventory);
    }
}
