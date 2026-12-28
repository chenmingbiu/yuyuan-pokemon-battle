package server;

import common.Protocol;
import common.battle.BattleEngine;
import common.data.SpeciesData;
import common.model.Item;
import common.model.ItemCatalog;
import common.model.Player;
import common.model.Pokemon;
import common.model.PokemonRecord;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class ClientHandler implements Runnable {

    private final Socket socket;
    private final WorldState world;
    private final AccountStore accountStore;
    private final BattleManager battleManager;
    private final ServerController server;
    private final Random random = new Random();

    private BufferedReader reader;
    private PrintWriter writer;
    private String account;
    private Player player;
    private Pokemon pendingWild;
    private volatile boolean running = true;

    public ClientHandler(Socket socket, WorldState world, AccountStore accountStore,
                         BattleManager battleManager, ServerController server) {
        this.socket = socket;
        this.world = world;
        this.accountStore = accountStore;
        this.battleManager = battleManager;
        this.server = server;
    }

    public String account() {
        return account;
    }

    public Player player() {
        return player;
    }

    @Override
    public void run() {
        try {
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            String line;
            while (running && (line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                try {
                    handle(line.trim());
                } catch (IllegalArgumentException e) {
                    send(Protocol.join(Protocol.ERROR, e.getMessage()));
                } catch (Exception e) {
                    send(Protocol.join(Protocol.ERROR, "操作失败：" + e.getMessage()));
                }
            }
        } catch (IOException e) {
        } finally {
            cleanup();
        }
    }

    public synchronized void send(String message) {
        if (writer != null && !socket.isClosed()) {
            writer.println(message);
        }
    }

    public void disconnect() {
        running = false;
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    // 指令分发

    private void handle(String line) {
        String[] parts = line.split(Protocol.SPLIT);
        String command = parts[0];

        if (Protocol.REGISTER.equals(command)) {
            handleRegister(parts);
            return;
        }
        if (Protocol.LOGIN.equals(command)) {
            handleLogin(parts);
            return;
        }
        if (account == null) {
            send(Protocol.join(Protocol.ERROR, "请先登录"));
            return;
        }

        switch (command) {
            case Protocol.MOVE:
                handleMove(parts);
                break;
            case Protocol.REFRESH:
                sendAreaSnapshot();
                sendBag();
                break;
            case Protocol.EXPLORE:
                handleExplore();
                break;
            case Protocol.FIGHT:
                handleFight();
                break;
            case Protocol.CAPTURE:
                handleCapture(parts);
                break;
            case Protocol.ITEM:
                handleItem(parts);
                break;
            case Protocol.SHOP_BUY:
                handleShopBuy(parts);
                break;
            case Protocol.TEAM_GET:
                sendTeam();
                break;
            case Protocol.TEAM_SET:
                handleTeamSet(parts);
                break;
            case Protocol.NICKNAME:
                handleNickname(parts);
                break;
            case Protocol.CHALLENGE:
                requireParts(parts, 2);
                battleManager.challenge(this, parts[1]);
                break;
            case Protocol.ACCEPT:
                requireParts(parts, 2);
                battleManager.accept(this, parts[1]);
                break;
            case Protocol.DECLINE:
                requireParts(parts, 2);
                battleManager.decline(this, parts[1]);
                break;
            case Protocol.SKILL:
                handleSkill(parts);
                break;
            case Protocol.ESCAPE:
                handleEscape();
                break;
            case Protocol.LOGOUT:
                running = false;
                break;
            default:
                send(Protocol.join(Protocol.ERROR, "未知指令：" + command));
        }
    }

    private static void requireParts(String[] parts, int expected) {
        if (parts.length < expected) {
            throw new IllegalArgumentException("参数不足");
        }
    }

    // 账号

    private void handleRegister(String[] parts) {
        requireParts(parts, 4);
        accountStore.register(parts[1], parts[2], parts[3]);
        send(Protocol.join(Protocol.OK, "REGISTER", "注册成功，请登录"));
    }

    private void handleLogin(String[] parts) {
        requireParts(parts, 3);
        Player loaded = accountStore.login(parts[1], parts[2]);
        if (world.isOnline(loaded.account())) {
            send(Protocol.join(Protocol.ERROR, "该账号已在线"));
            return;
        }
        this.account = loaded.account();
        this.player = loaded;
        world.enter(this, loaded.area());
        send(Protocol.join(Protocol.OK, "LOGIN", loaded.nickname(),
                String.valueOf(loaded.gold()), String.valueOf(loaded.area())));
        sendBag();
        sendAreaSnapshot();
        world.broadcastArea(loaded.area(),
                Protocol.join(Protocol.JOIN, loaded.account(), loaded.nickname(),
                        String.valueOf(teamLevel(loaded))), loaded.account());
        server.log("用户登录：" + loaded.account() + "（" + loaded.nickname() + "） " + remoteAddress());
    }

    // 移动与探索

    private void handleMove(String[] parts) {
        requireParts(parts, 2);
        int toArea = Integer.parseInt(parts[1]);
        if (!SpeciesData.isArea(toArea)) {
            throw new IllegalArgumentException("未知区域");
        }
        if (battleManager.inBattle(account)) {
            throw new IllegalArgumentException("战斗中不能移动");
        }
        pendingWild = null;
        int fromArea = world.move(this, toArea);
        if (fromArea != toArea) {
            world.broadcastArea(fromArea, Protocol.join(Protocol.LEAVE, account), null);
            world.broadcastArea(toArea,
                    Protocol.join(Protocol.JOIN, account, player.nickname(),
                            String.valueOf(teamLevel(player))), account);
        }
        sendAreaSnapshot();
    }

    private void handleExplore() {
        if (battleManager.inBattle(account)) {
            throw new IllegalArgumentException("你已经在战斗中了");
        }
        if (!SpeciesData.hasWild(player.area())) {
            throw new IllegalArgumentException("主城里没有野生精灵");
        }
        pendingWild = generateWild(player.area());
        send(Protocol.join(Protocol.WILD,
                String.valueOf(pendingWild.num()), pendingWild.name(),
                String.valueOf(pendingWild.level()),
                String.valueOf(pendingWild.hp()), String.valueOf(pendingWild.hpMax()),
                String.valueOf(pendingWild.atk()), String.valueOf(pendingWild.def()),
                pendingWild.element().displayName()));
    }

    private void handleFight() {
        if (pendingWild == null) {
            throw new IllegalArgumentException("没有遇到野生精灵");
        }
        Pokemon wild = pendingWild;
        pendingWild = null;
        battleManager.createPve(this, wild);
    }

    private void handleCapture(String[] parts) {
        requireParts(parts, 2);
        Item ball = ItemCatalog.get(parts[1]);
        if (!ball.isBall()) {
            throw new IllegalArgumentException("这不是捕捉球");
        }
        if (player.itemCount(ball.id()) <= 0) {
            throw new IllegalArgumentException("没有该精灵球");
        }

        BattleSession session = battleManager.sessionOf(account);
        if (session != null) {
            player.removeItem(ball.id(), 1);
            sendBag();
            session.tryCapture(account, ball.amount());
            return;
        }

        if (pendingWild == null) {
            throw new IllegalArgumentException("当前没有可捕捉的目标");
        }
        Pokemon wild = pendingWild;
        player.removeItem(ball.id(), 1);
        int chance = BattleEngine.captureChance(ball.amount(), wild.hp(), wild.hpMax());
        int roll = random.nextInt(100) + 1;
        if (roll <= chance) {
            PokemonRecord record = player.addPokemon(wild.num(), wild.exp());
            autoJoinTeam(record.uid());
            accountStore.save(player);
            pendingWild = null;
            sendBag();
            send(Protocol.join(Protocol.CAPTURE_RESULT, "1", wild.name(), String.valueOf(record.uid())));
        } else {
            pendingWild = null;
            sendBag();
            send(Protocol.join(Protocol.CAPTURE_RESULT, "0", wild.name(), ""));
        }
    }

    private void handleItem(String[] parts) {
        requireParts(parts, 2);
        Item item = ItemCatalog.get(parts[1]);
        BattleSession session = battleManager.sessionOf(account);
        if (session == null || !item.isRestore()) {
            throw new IllegalArgumentException("只能在战斗中使用回复道具");
        }
        if (player.itemCount(item.id()) <= 0) {
            throw new IllegalArgumentException("没有该道具");
        }
        player.removeItem(item.id(), 1);
        sendBag();
        session.useItem(account, item);
    }

    // 商店与队伍

    private void handleShopBuy(String[] parts) {
        requireParts(parts, 3);
        Item item = ItemCatalog.get(parts[1]);
        int count = Integer.parseInt(parts[2]);
        if (count <= 0 || count > 99) {
            throw new IllegalArgumentException("购买数量不合法");
        }
        int cost = item.price() * count;
        if (player.gold() < cost) {
            throw new IllegalArgumentException("金币不足，需要 " + cost + " 金币");
        }
        player.setGold(player.gold() - cost);
        player.addItem(item.id(), count);
        accountStore.save(player);
        send(Protocol.join(Protocol.OK, "SHOP", "购买了 " + item.name() + " ×" + count));
        send(Protocol.join(Protocol.GOLD, String.valueOf(player.gold())));
        sendBag();
    }

    private void sendTeam() {
        StringBuilder team = new StringBuilder();
        int[] uids = player.team();
        for (int i = 0; i < uids.length; i++) {
            if (i > 0) {
                team.append(';');
            }
            if (uids[i] == 0) {
                continue;
            }
            PokemonRecord record = player.findRecord(uids[i]);
            if (record != null) {
                team.append(record.uid()).append(':')
                        .append(record.speciesNum()).append(':')
                        .append(Pokemon.levelFromExp(record.exp()));
            }
        }

        StringBuilder box = new StringBuilder();
        for (PokemonRecord record : player.box().values()) {
            if (box.length() > 0) {
                box.append(';');
            }
            box.append(record.uid()).append(':')
                    .append(record.speciesNum()).append(':')
                    .append(Pokemon.levelFromExp(record.exp()));
        }
        send(Protocol.join(Protocol.TEAM, team.toString(), box.toString()));
    }

    private void handleTeamSet(String[] parts) {
        requireParts(parts, 2);
        String[] raw = parts[1].split(",", -1);
        int[] team = new int[Player.TEAM_SIZE];
        Set<Integer> seen = new HashSet<Integer>();
        for (int i = 0; i < team.length && i < raw.length; i++) {
            if (raw[i].isEmpty()) {
                continue;
            }
            int uid = Integer.parseInt(raw[i]);
            if (uid == 0) {
                continue;
            }
            if (player.findRecord(uid) == null) {
                throw new IllegalArgumentException("精灵不存在");
            }
            if (!seen.add(uid)) {
                throw new IllegalArgumentException("同一只精灵不能重复上阵");
            }
            team[i] = uid;
        }
        player.setTeam(team);
        accountStore.save(player);
        send(Protocol.join(Protocol.OK, "TEAM", "队伍已保存"));
        sendTeam();
    }

    private void handleNickname(String[] parts) {
        requireParts(parts, 2);
        String nickname = parts[1].trim();
        if (nickname.isEmpty() || nickname.length() > 29) {
            throw new IllegalArgumentException("昵称需要 1-29 位");
        }
        player.setNickname(nickname);
        accountStore.save(player);
        send(Protocol.join(Protocol.OK, "NICKNAME", "昵称已更新", nickname));
        world.broadcastArea(player.area(),
                Protocol.join(Protocol.JOIN, account, nickname, String.valueOf(teamLevel(player))), account);
    }

    private void sendBag() {
        StringBuilder builder = new StringBuilder();
        for (java.util.Map.Entry<String, Integer> entry : player.inventory().entrySet()) {
            if (builder.length() > 0) {
                builder.append(',');
            }
            builder.append(entry.getKey()).append(':').append(entry.getValue());
        }
        send(Protocol.join(Protocol.BAG, builder.toString()));
    }

    // 战斗

    private void handleSkill(String[] parts) {
        requireParts(parts, 2);
        BattleSession session = battleManager.sessionOf(account);
        if (session == null) {
            return;
        }
        session.submitSkill(account, Integer.parseInt(parts[1]));
    }

    private void handleEscape() {
        BattleSession session = battleManager.sessionOf(account);
        if (session == null) {
            return;
        }
        if (session.mode() == BattleSession.Mode.PVE) {
            session.playerEscape();
        } else {
            session.surrender(account);
        }
    }

    // 工具

    private void sendAreaSnapshot() {
        List<String> accounts = world.accountsIn(player.area());
        StringBuilder players = new StringBuilder();
        for (String acc : accounts) {
            ClientHandler handler = world.handlerOf(acc);
            if (handler == null) {
                continue;
            }
            if (players.length() > 0) {
                players.append(',');
            }
            players.append(acc).append(':')
                    .append(handler.player().nickname()).append(':')
                    .append(teamLevel(handler.player()));
        }
        send(Protocol.join(Protocol.AREA, String.valueOf(player.area()), players.toString()));
    }

    private int teamLevel(Player owner) {
        int uid = owner.firstTeamUid();
        if (uid == 0) {
            return 0;
        }
        try {
            return owner.makePokemon(uid).level();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private Pokemon generateWild(int area) {
        int roll = random.nextInt(14) + 1;
        int speciesNum;
        if (roll <= 10) {
            speciesNum = roll;
        } else {
            int[] pair = SpeciesData.areaSpecies(area);
            speciesNum = roll % 2 == 1 ? pair[0] : pair[1];
        }
        int baseLevel = Math.max(1, teamLevel(player));
        int level = baseLevel + random.nextInt(9) - 4;
        level = Math.max(1, Math.min(100, level));
        return new Pokemon(SpeciesData.get(speciesNum), level * level);
    }

    private void autoJoinTeam(int uid) {
        int[] team = player.team();
        for (int i = 0; i < team.length; i++) {
            if (team[i] == 0) {
                team[i] = uid;
                player.setTeam(team);
                return;
            }
        }
    }

    private String remoteAddress() {
        SocketAddress address = socket.getRemoteSocketAddress();
        return address == null ? "未知地址" : address.toString();
    }

    private void cleanup() {
        running = false;
        if (account != null) {
            BattleSession session = battleManager.sessionOf(account);
            if (session != null) {
                session.onDisconnect(account);
            }
            int area = player == null ? 0 : player.area();
            world.leave(this);
            if (area != 0) {
                world.broadcastArea(area, Protocol.join(Protocol.LEAVE, account), null);
            }
            server.log("连接断开：" + account + "（" + player.nickname() + "） " + remoteAddress());
        } else {
            server.log("连接断开：" + remoteAddress());
        }
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
