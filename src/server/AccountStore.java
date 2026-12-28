package server;

import common.model.ItemCatalog;
import common.model.Player;
import common.model.PokemonRecord;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class AccountStore {

    private static final Pattern ACCOUNT_PATTERN = Pattern.compile("[A-Za-z0-9_]{3,20}");
    private static final int MAX_NAME_LENGTH = 29;
    private static final int INITIAL_GOLD = 1000;
    private static final int INITIAL_EXP = 25; // 5 级

    private final Path dataDir;
    private final Map<String, Player> players = new ConcurrentHashMap<String, Player>();
    private final SecureRandom secureRandom = new SecureRandom();
    private final Random random = new Random();

    public AccountStore(Path dataDir) {
        this.dataDir = dataDir;
        try {
            Files.createDirectories(dataDir);
        } catch (IOException e) {
            throw new IllegalStateException("无法创建存档目录：" + dataDir, e);
        }
        loadAll();
    }

    // 加载与保存

    private void loadAll() {
        try {
            Files.list(dataDir).forEach(path -> {
                if (!path.toString().endsWith(".txt")) {
                    return;
                }
                try {
                    Player player = read(path);
                    players.put(player.account(), player);
                } catch (Exception e) {
                    System.err.println("跳过损坏的存档：" + path + "（" + e.getMessage() + "）");
                }
            });
        } catch (IOException e) {
            System.err.println("读取存档目录失败：" + e.getMessage());
        }
    }

    private Player read(Path path) throws IOException {
        Map<String, String> values = new java.util.LinkedHashMap<String, String>();
        List<String> boxLines = new ArrayList<String>();
        List<String> itemLines = new ArrayList<String>();

        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            if (line.isEmpty()) {
                continue;
            }
            int idx = line.indexOf('=');
            if (idx <= 0) {
                continue;
            }
            String key = line.substring(0, idx);
            String value = line.substring(idx + 1);
            if (key.startsWith("box.")) {
                boxLines.add(line);
            } else if (key.startsWith("item.")) {
                itemLines.add(line);
            } else {
                values.put(key, value);
            }
        }

        String account = values.get("account");
        if (account == null || account.isEmpty()) {
            throw new IOException("缺少 account 字段");
        }

        Player player = new Player(
                account,
                valueOrEmpty(values.get("passwordHash")),
                valueOrEmpty(values.get("salt")),
                valueOrEmpty(values.get("nickname")));
        player.setGold(parseInt(values.get("gold"), 1000));
        player.setArea(parseInt(values.get("area"), 1));
        player.setNextUid(parseInt(values.get("nextUid"), 1));

        int[] team = new int[Player.TEAM_SIZE];
        String teamText = values.get("team");
        if (teamText != null && !teamText.isEmpty()) {
            String[] parts = teamText.split(",");
            for (int i = 0; i < team.length && i < parts.length; i++) {
                team[i] = parts[i].isEmpty() ? 0 : Integer.parseInt(parts[i].trim());
            }
        }
        player.setTeam(team);

        for (String line : boxLines) {
            int idx = line.indexOf('=');
            int uid = Integer.parseInt(line.substring(4, idx));
            String[] parts = line.substring(idx + 1).split(",");
            player.box().put(uid, new PokemonRecord(uid,
                    Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())));
        }
        for (String line : itemLines) {
            int idx = line.indexOf('=');
            player.inventory().put(line.substring(5, idx), Integer.parseInt(line.substring(idx + 1).trim()));
        }
        return player;
    }

    private static String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    private static int parseInt(String value, int fallback) {
        if (value == null || value.isEmpty()) {
            return fallback;
        }
        return Integer.parseInt(value.trim());
    }

    public synchronized void save(Player player) {
        List<String> lines = new ArrayList<String>();
        lines.add("account=" + player.account());
        lines.add("passwordHash=" + player.passwordHash());
        lines.add("salt=" + player.salt());
        lines.add("nickname=" + player.nickname());
        lines.add("gold=" + player.gold());
        lines.add("area=" + player.area());
        lines.add("nextUid=" + player.nextUid());

        StringBuilder team = new StringBuilder();
        int[] uids = player.team();
        for (int i = 0; i < uids.length; i++) {
            if (i > 0) {
                team.append(',');
            }
            team.append(uids[i]);
        }
        lines.add("team=" + team);

        for (PokemonRecord record : player.box().values()) {
            lines.add("box." + record.uid() + "=" + record.speciesNum() + "," + record.exp());
        }
        for (Map.Entry<String, Integer> entry : player.inventory().entrySet()) {
            lines.add("item." + entry.getKey() + "=" + entry.getValue());
        }

        try {
            Files.write(dataDir.resolve(player.account() + ".txt"), lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("保存存档失败：" + player.account() + "（" + e.getMessage() + "）");
        }
    }

    // 账号操作

    public boolean exists(String account) {
        return players.containsKey(account);
    }

    public Player find(String account) {
        return players.get(account);
    }

    public Player register(String account, String password, String nickname) {
        validateAccount(account);
        validatePassword(password);
        validateNickname(nickname);
        if (exists(account)) {
            throw new IllegalArgumentException("该账号已注册");
        }

        String salt = newSalt();
        String hash = hash(salt, password);
        Player player = new Player(account, hash, salt, nickname);
        player.setGold(INITIAL_GOLD);
        player.setArea(1);

        Map<String, Integer> inventory = ItemCatalog.defaultInventory();
        for (Map.Entry<String, Integer> entry : inventory.entrySet()) {
            player.inventory().put(entry.getKey(), entry.getValue());
        }

        int speciesNum = random.nextInt(10) + 1;
        PokemonRecord starter = player.addPokemon(speciesNum, INITIAL_EXP);
        int[] team = new int[Player.TEAM_SIZE];
        team[0] = starter.uid();
        player.setTeam(team);

        players.put(account, player);
        save(player);
        return player;
    }

    public Player login(String account, String password) {
        Player player = players.get(account);
        if (player == null) {
            throw new IllegalArgumentException("该账号不存在");
        }
        if (!player.passwordHash().equals(hash(player.salt(), password))) {
            throw new IllegalArgumentException("密码错误");
        }
        return player;
    }

    private static void validateAccount(String account) {
        if (account == null || !ACCOUNT_PATTERN.matcher(account).matches()) {
            throw new IllegalArgumentException("账号只能包含字母、数字和下划线，长度 3-20 位");
        }
    }

    private static void validatePassword(String password) {
        if (password == null || password.isEmpty() || password.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("密码长度必须为 1-29 位");
        }
    }

    private static void validateNickname(String nickname) {
        if (nickname == null || nickname.isEmpty() || nickname.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("昵称长度必须为 1-29 位");
        }
    }

    // 密码哈希

    private String newSalt() {
        byte[] bytes = new byte[16];
        secureRandom.nextBytes(bytes);
        return toHex(bytes);
    }

    public static String hash(String salt, String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] result = digest.digest((salt + password).getBytes(StandardCharsets.UTF_8));
            return toHex(result);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("当前环境不支持 SHA-256", e);
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            builder.append(String.format("%02x", b));
        }
        return builder.toString();
    }
}
