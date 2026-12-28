package server;

import common.Protocol;
import common.model.Player;
import common.model.Pokemon;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

public class BattleManager {

    private final Map<String, BattleSession> active = new ConcurrentHashMap<String, BattleSession>();
    private final Map<String, String> pendingChallenges = new ConcurrentHashMap<String, String>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final WorldState world;
    private final AccountStore accountStore;
    private ServerController server;

    public BattleManager(WorldState world, AccountStore accountStore) {
        this.world = world;
        this.accountStore = accountStore;
    }

    public void setServer(ServerController server) {
        this.server = server;
    }

    void log(String message) {
        if (server != null) {
            server.log(message);
        }
    }

    public ScheduledExecutorService scheduler() {
        return scheduler;
    }

    public void shutdown() {
        scheduler.shutdownNow();
    }

    public BattleSession sessionOf(String account) {
        return active.get(account);
    }

    public boolean inBattle(String account) {
        return active.containsKey(account);
    }

    void remove(BattleSession session) {
        for (Map.Entry<String, BattleSession> entry : active.entrySet()) {
            if (entry.getValue() == session) {
                active.remove(entry.getKey(), session);
            }
        }
    }

    private void register(BattleSession session, String... accounts) {
        for (String account : accounts) {
            active.put(account, session);
        }
    }

    // 挑战

    public void challenge(ClientHandler from, String targetAccount) {
        if (from.account().equals(targetAccount)) {
            error(from, "不能挑战自己");
            return;
        }
        if (inBattle(from.account())) {
            error(from, "你已经在战斗中了");
            return;
        }
        if (from.player().area() == 0) {
            error(from, "主城里不能发起挑战");
            return;
        }
        ClientHandler target = world.handlerOf(targetAccount);
        if (target == null) {
            error(from, "该玩家不在线");
            return;
        }
        if (target.player().area() != from.player().area()) {
            error(from, "对方不在同一区域");
            return;
        }
        if (inBattle(targetAccount)) {
            error(from, "对方正在战斗中");
            return;
        }
        pendingChallenges.put(targetAccount, from.account());
        target.send(Protocol.join(Protocol.CHALLENGE_REQUEST, from.account(), from.player().nickname()));
        from.send(Protocol.join(Protocol.OK, "CHALLENGE", "已向 " + target.player().nickname() + " 发起挑战"));
    }

    public void accept(ClientHandler responder, String challengerAccount) {
        String expected = pendingChallenges.get(responder.account());
        if (expected == null || !expected.equals(challengerAccount)) {
            error(responder, "没有等待处理的挑战");
            return;
        }
        pendingChallenges.remove(responder.account());

        ClientHandler challenger = world.handlerOf(challengerAccount);
        if (challenger == null) {
            error(responder, "对方已离线");
            return;
        }
        if (inBattle(responder.account()) || inBattle(challengerAccount)) {
            error(responder, "有一方正在战斗中");
            return;
        }

        Player playerA = challenger.player();
        Player playerB = responder.player();
        int uidA = playerA.firstTeamUid();
        int uidB = playerB.firstTeamUid();
        if (uidA == 0 || uidB == 0) {
            error(responder, "队伍中没有可出战的精灵");
            return;
        }

        Pokemon pokemonA = playerA.makePokemon(uidA);
        Pokemon pokemonB = playerB.makePokemon(uidB);
        BattleSession session = new BattleSession(BattleSession.Mode.PVP,
                challenger, uidA, pokemonA, responder, uidB, pokemonB, this, accountStore);
        register(session, challengerAccount, responder.account());
        log("对战开始：PvP " + playerA.nickname() + " vs " + playerB.nickname());
        session.start();
    }

    public void decline(ClientHandler responder, String challengerAccount) {
        pendingChallenges.remove(responder.account());
        ClientHandler challenger = world.handlerOf(challengerAccount);
        if (challenger != null) {
            challenger.send(Protocol.join(Protocol.CHALLENGE_DECLINED, responder.account()));
        }
    }

    // PvE

    public BattleSession createPve(ClientHandler player, Pokemon wild) {
        if (inBattle(player.account())) {
            error(player, "你已经在战斗中了");
            return null;
        }
        int uid = player.player().firstTeamUid();
        if (uid == 0) {
            error(player, "队伍中没有可出战的精灵");
            return null;
        }
        if (wild == null) {
            return null;
        }
        Pokemon mine = player.player().makePokemon(uid);
        BattleSession session = new BattleSession(BattleSession.Mode.PVE,
                player, uid, mine, null, 0, wild, this, accountStore);
        register(session, player.account());
        log("对战开始：PvE " + player.player().nickname() + " vs 野生 "
                + wild.name() + " Lv." + wild.level());
        session.start();
        return session;
    }

    private void error(ClientHandler handler, String message) {
        handler.send(Protocol.join(Protocol.ERROR, message));
    }
}
