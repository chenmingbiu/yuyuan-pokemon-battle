package server;

import common.Protocol;
import common.battle.BattleEngine;
import common.model.Player;
import common.model.Pokemon;
import common.model.PokemonRecord;
import common.model.Skill;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class BattleSession {

    public enum Mode {
        PVP, PVE
    }

    private static final int TURN_TIMEOUT_SECONDS = 30;

    private final Mode mode;
    private final ClientHandler playerA;
    private final ClientHandler playerB;
    private final int uidA;
    private final int uidB;
    private final Pokemon pokemonA;
    private final Pokemon pokemonB;
    private final BattleEngine engine;
    private final BattleManager manager;
    private final AccountStore accountStore;
    private final ScheduledExecutorService scheduler;
    private final Random rng = new Random();

    private final Map<String, Integer> pending = new HashMap<String, Integer>();
    private ScheduledFuture<?> timeoutTask;
    private boolean finished;

    public BattleSession(Mode mode, ClientHandler playerA, int uidA, Pokemon pokemonA,
                         ClientHandler playerB, int uidB, Pokemon pokemonB,
                         BattleManager manager, AccountStore accountStore) {
        this.mode = mode;
        this.playerA = playerA;
        this.uidA = uidA;
        this.pokemonA = pokemonA;
        this.playerB = playerB;
        this.uidB = uidB;
        this.pokemonB = pokemonB;
        this.manager = manager;
        this.accountStore = accountStore;
        this.scheduler = manager.scheduler();
        this.engine = new BattleEngine(pokemonA, pokemonB, rng);
    }

    public Mode mode() {
        return mode;
    }

    public boolean involves(String account) {
        return account.equals(playerA.account())
                || (playerB != null && account.equals(playerB.account()));
    }

    public boolean isFinished() {
        return finished;
    }

    // 开始

    public void start() {
        playerA.send(battleStartMessage(playerA));
        if (playerB != null) {
            playerB.send(battleStartMessage(playerB));
        }
        scheduleTimeout();
    }

    private String battleStartMessage(ClientHandler receiver) {
        boolean receiverIsA = receiver == playerA;
        String modeText = mode == Mode.PVE ? "PVE" : "PVP";
        return Protocol.join(Protocol.BATTLE_START, modeText,
                playerA.player().nickname(), pokemonA.name(), String.valueOf(pokemonA.level()),
                String.valueOf(pokemonA.hp()), String.valueOf(pokemonA.hpMax()),
                opponentName(), pokemonB.name(), String.valueOf(pokemonB.level()),
                String.valueOf(pokemonB.hp()), String.valueOf(pokemonB.hpMax()),
                receiverIsA ? "1" : "0");
    }

    private String opponentName() {
        return playerB == null ? "野生精灵" : playerB.player().nickname();
    }

    // 指令

    public synchronized void submitSkill(String account, int index) {
        if (finished) {
            return;
        }
        if (!involves(account)) {
            return;
        }
        if (index < 0 || index >= 6) {
            return;
        }
        Pokemon pokemon = account.equals(playerA.account()) ? pokemonA : pokemonB;
        Skill skill = pokemon.skill(index);
        if (!skill.isAvailable(pokemon.level(), pokemon.mp())) {
            sendTo(account, Protocol.join(Protocol.ERROR, "该技能当前无法使用"));
            return;
        }
        pending.put(account, index);
        if (mode == Mode.PVE || pending.size() == 2) {
            resolveTurn();
        }
    }

    public synchronized void onTimeout() {
        if (finished) {
            return;
        }
        if (!pending.containsKey(playerA.account())) {
            pending.put(playerA.account(), defaultSkillIndex(pokemonA));
        }
        if (mode == Mode.PVP && !pending.containsKey(playerB.account())) {
            pending.put(playerB.account(), defaultSkillIndex(pokemonB));
        }
        resolveTurn();
    }

    public synchronized void onDisconnect(String account) {
        if (finished) {
            return;
        }
        finish(account.equals(playerA.account()) ? BattleEngine.Outcome.B_WIN : BattleEngine.Outcome.A_WIN);
    }

    // 结算

    private void resolveTurn() {
        cancelTimeout();
        Skill skillA = skillOf(pokemonA, pending.get(playerA.account()));
        Skill skillB;
        if (mode == Mode.PVE) {
            skillB = BattleEngine.chooseAiSkill(pokemonB, rng);
        } else {
            skillB = skillOf(pokemonB, pending.get(playerB.account()));
        }

        BattleEngine.TurnResult result = engine.resolveTurn(skillA, skillB);
        broadcastTurnResult(result);
        pending.clear();

        if (result.finished()) {
            finish(result.outcome());
        } else {
            scheduleTimeout();
        }
    }

    public synchronized void tryCapture(String account, int ballBonus) {
        if (finished || mode != Mode.PVE || !account.equals(playerA.account())) {
            return;
        }
        int before = engine.log().size();
        boolean success = engine.tryCapture(ballBonus);
        List<String> recent = engine.log().subList(before, engine.log().size());
        sendSnapshot(recent);
        if (success) {
            finish(BattleEngine.Outcome.CAPTURED);
        }
    }

    public synchronized void playerEscape() {
        if (finished || mode != Mode.PVE) {
            return;
        }
        int before = engine.log().size();
        boolean escaped = engine.tryEscape();
        List<String> recent = engine.log().subList(before, engine.log().size());
        sendSnapshot(recent);
        if (escaped || engine.isOver()) {
            finish(engine.outcome());
        }
    }

    public synchronized void surrender(String account) {
        if (finished) {
            return;
        }
        finish(account.equals(playerA.account())
                ? BattleEngine.Outcome.B_WIN : BattleEngine.Outcome.A_WIN);
    }

    public synchronized void useItem(String account, common.model.Item item) {
        if (finished) {
            return;
        }
        Pokemon target;
        String userName;
        if (account.equals(playerA.account())) {
            target = pokemonA;
            userName = playerA.player().nickname();
        } else if (playerB != null && account.equals(playerB.account())) {
            target = pokemonB;
            userName = playerB.player().nickname();
        } else {
            return;
        }

        int healed;
        if (item.kind() == common.model.Item.Kind.RESTORE_HP) {
            healed = target.healHp(item.amount());
        } else {
            healed = target.healMp(item.amount());
        }

        broadcastStatus(userName + " 使用了「" + item.name() + "」，恢复 " + healed + " 点");
    }

    private void broadcastStatus(String log) {
        String message = Protocol.join(Protocol.STATUS, log,
                String.valueOf(pokemonA.hp()), String.valueOf(pokemonB.hp()),
                String.valueOf(pokemonA.mp()), String.valueOf(pokemonB.mp()));
        playerA.send(message);
        if (playerB != null) {
            playerB.send(message);
        }
    }

    private void sendSnapshot(List<String> logs) {
        String message = Protocol.join(Protocol.TURN_RESULT, String.join(";", logs),
                String.valueOf(pokemonA.hp()), String.valueOf(pokemonB.hp()),
                String.valueOf(pokemonA.mp()), String.valueOf(pokemonB.mp()),
                finished ? "1" : "0", engine.outcome().name());
        playerA.send(message);
        if (playerB != null) {
            playerB.send(message);
        }
    }

    private void broadcastTurnResult(BattleEngine.TurnResult result) {
        String logs = String.join(";", result.logs());
        String message = Protocol.join(Protocol.TURN_RESULT, logs,
                String.valueOf(result.hpA()), String.valueOf(result.hpB()),
                String.valueOf(result.mpA()), String.valueOf(result.mpB()),
                result.finished() ? "1" : "0",
                result.outcome().name());
        playerA.send(message);
        if (playerB != null) {
            playerB.send(message);
        }
    }

    private void finish(BattleEngine.Outcome outcome) {
        finished = true;
        cancelTimeout();

        String resultA;
        String resultB = null;
        String detailA;
        String detailB = "战斗结束";

        if (outcome == BattleEngine.Outcome.A_WIN) {
            int enemyLevel = pokemonB.level();
            boolean levelUp = award(playerA, pokemonA, uidA, enemyLevel);
            resultA = "WIN";
            detailA = "获得 " + (10 * enemyLevel) + " 金币" + (levelUp ? "，精灵升级了！" : "");
            if (playerB != null) {
                resultB = "LOSE";
                detailB = "你的精灵倒下了";
            }
        } else if (outcome == BattleEngine.Outcome.B_WIN) {
            resultA = "LOSE";
            detailA = "你的精灵倒下了";
            if (playerB != null) {
                int enemyLevel = pokemonA.level();
                boolean levelUp = award(playerB, pokemonB, uidB, enemyLevel);
                resultB = "WIN";
                detailB = "获得 " + (10 * enemyLevel) + " 金币" + (levelUp ? "，精灵升级了！" : "");
            }
        } else if (outcome == BattleEngine.Outcome.CAPTURED) {
            PokemonRecord record = playerA.player().addPokemon(pokemonB.num(), pokemonB.exp());
            autoJoinTeam(playerA.player(), record.uid());
            resultA = "CAPTURED";
            detailA = pokemonB.name() + " 已加入仓库" + (isTeamJoined(playerA.player(), record.uid()) ? "并自动上阵" : "");
        } else {
            resultA = "ESCAPED";
            detailA = "你成功逃跑了";
            resultB = playerB == null ? null : "LOSE";
        }

        String resultText;
        if (outcome == BattleEngine.Outcome.A_WIN) {
            resultText = playerA.player().nickname() + " 获胜";
        } else if (outcome == BattleEngine.Outcome.B_WIN) {
            resultText = playerB != null
                    ? playerB.player().nickname() + " 获胜"
                    : "野生 " + pokemonB.name() + " 获胜";
        } else if (outcome == BattleEngine.Outcome.CAPTURED) {
            resultText = playerA.player().nickname() + " 捕捉了 " + pokemonB.name();
        } else {
            resultText = playerA.player().nickname() + " 逃跑";
        }
        manager.log("对战结束：" + resultText);

        playerA.send(Protocol.join(Protocol.BATTLE_END, resultA, detailA,
                String.valueOf(playerA.player().gold())));
        if (playerB != null && resultB != null) {
            playerB.send(Protocol.join(Protocol.BATTLE_END, resultB, detailB,
                    String.valueOf(playerB.player().gold())));
        }

        try {
            accountStore.save(playerA.player());
            if (playerB != null) {
                accountStore.save(playerB.player());
            }
        } finally {
            manager.remove(this);
        }
    }

    private boolean award(ClientHandler handler, Pokemon pokemon, int uid, int enemyLevel) {
        boolean levelUp = pokemon.gainExp(enemyLevel);
        Player player = handler.player();
        PokemonRecord record = player.findRecord(uid);
        if (record != null) {
            record.setExp(pokemon.exp());
        }
        player.addGold(10 * enemyLevel);
        return levelUp;
    }

    private void autoJoinTeam(Player player, int uid) {
        int[] team = player.team();
        for (int i = 0; i < team.length; i++) {
            if (team[i] == 0) {
                team[i] = uid;
                player.setTeam(team);
                return;
            }
        }
    }

    private boolean isTeamJoined(Player player, int uid) {
        for (int value : player.team()) {
            if (value == uid) {
                return true;
            }
        }
        return false;
    }

    // 工具

    private Skill skillOf(Pokemon pokemon, Integer index) {
        if (index == null) {
            return pokemon.skill(defaultSkillIndex(pokemon));
        }
        Skill skill = pokemon.skill(index);
        if (!skill.isAvailable(pokemon.level(), pokemon.mp())) {
            return pokemon.skill(defaultSkillIndex(pokemon));
        }
        return skill;
    }

    private int defaultSkillIndex(Pokemon pokemon) {
        for (int i = 0; i < 6; i++) {
            if (pokemon.skill(i).isAvailable(pokemon.level(), pokemon.mp())) {
                return i;
            }
        }
        return 0;
    }

    private void sendTo(String account, String message) {
        if (account.equals(playerA.account())) {
            playerA.send(message);
        } else if (playerB != null && account.equals(playerB.account())) {
            playerB.send(message);
        }
    }

    private void scheduleTimeout() {
        timeoutTask = scheduler.schedule(new Runnable() {
            @Override
            public void run() {
                onTimeout();
            }
        }, TURN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    private void cancelTimeout() {
        if (timeoutTask != null) {
            timeoutTask.cancel(false);
            timeoutTask = null;
        }
    }
}
