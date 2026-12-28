package common.battle;

import common.model.Element;
import common.model.Pokemon;
import common.model.Skill;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class BattleEngine {

    public enum Outcome {
        ONGOING, A_WIN, B_WIN, ESCAPED, CAPTURED
    }

    public static final int ESCAPE_RATE = 70;

    private static final int[][] AI_WEIGHTS = {
            {25, 25, 25, 10, 5, 10},
            {18, 18, 18, 18, 18, 10},
            {10, 10, 10, 25, 25, 20}
    };

    private final Pokemon a;
    private final Pokemon b;
    private final Random rng;
    private final List<String> log = new ArrayList<String>();

    private Outcome outcome = Outcome.ONGOING;
    private int turn;

    public BattleEngine(Pokemon a, Pokemon b, Random rng) {
        this.a = a;
        this.b = b;
        this.rng = rng;
    }

    public Pokemon a() {
        return a;
    }

    public Pokemon b() {
        return b;
    }

    public Outcome outcome() {
        return outcome;
    }

    public int turn() {
        return turn;
    }

    public List<String> log() {
        return log;
    }

    public boolean isOver() {
        return outcome != Outcome.ONGOING;
    }

    // 公式

    public static int calcDamage(int atk, double atkRate, int defense, double defRate, double elementMult) {
        if (atk < 0 || defense < 0 || atkRate < 0 || defRate < 0) {
            throw new IllegalArgumentException("伤害参数不能为负数");
        }
        double effectiveDef = defense * defRate;
        double reduction = effectiveDef / (45 + effectiveDef);
        double raw = atk * atkRate * (1 - reduction) * elementMult;
        return Math.max(0, (int) raw);
    }

    public static int dodgeChance(double base, double skill) {
        return Math.max(0, Math.min(100, (int) ((base + skill) * 100)));
    }

    public static int captureChance(int ballBonus, int hp, int hpMax) {
        double ratio = hpMax == 0 ? 0.0 : (double) hp / hpMax;
        return Math.min(100, ballBonus + (int) (ratio * 30));
    }

    public static Skill chooseAiSkill(Pokemon pokemon, Random rng) {
        double ratio = pokemon.hpRatio();
        int[] weights;
        if (ratio >= 0.7) {
            weights = AI_WEIGHTS[0];
        } else if (ratio >= 0.3) {
            weights = AI_WEIGHTS[1];
        } else {
            weights = AI_WEIGHTS[2];
        }

        List<Integer> indices = new ArrayList<Integer>();
        List<Integer> chances = new ArrayList<Integer>();
        for (int i = 0; i < 6; i++) {
            Skill skill = pokemon.skill(i);
            if (skill.isAvailable(pokemon.level(), pokemon.mp())) {
                indices.add(i);
                chances.add(weights[i]);
            }
        }
        if (indices.isEmpty()) {
            return pokemon.skill(0);
        }

        int total = 0;
        for (int chance : chances) {
            total += chance;
        }
        int roll = rng.nextInt(total);
        int acc = 0;
        for (int i = 0; i < indices.size(); i++) {
            acc += chances.get(i);
            if (roll < acc) {
                return pokemon.skill(indices.get(i));
            }
        }
        return pokemon.skill(indices.get(indices.size() - 1));
    }

    // 回合结算

    public TurnResult resolveTurn(Skill skillA, Skill skillB) {
        if (isOver()) {
            throw new IllegalStateException("战斗已经结束");
        }
        List<String> logs = new ArrayList<String>();

        a.spendMp(skillA.mpCost());
        logs.add(a.name() + " 使用了「" + skillA.name() + "」");
        if (skillB != null) {
            b.spendMp(skillB.mpCost());
            logs.add(b.name() + " 使用了「" + skillB.name() + "」");
        }

        resolveAttack(a, b, skillA, skillB, logs);
        int healedA = a.healHp((int) (skillA.healRate() * a.hpMax()));
        if (healedA > 0) {
            logs.add(a.name() + " 恢复了 " + healedA + " 点 HP");
        }
        if (b.isFainted()) {
            outcome = Outcome.A_WIN;
            logs.add(b.name() + " 倒下了");
            log.addAll(logs);
            turn++;
            return snapshot(logs);
        }

        if (skillB == null) {
            logs.add(b.name() + " 没有可用的技能");
        } else {
            resolveAttack(b, a, skillB, skillA, logs);
            int healedB = b.healHp((int) (skillB.healRate() * b.hpMax()));
            if (healedB > 0) {
                logs.add(b.name() + " 恢复了 " + healedB + " 点 HP");
            }
            if (a.isFainted()) {
                outcome = Outcome.B_WIN;
                logs.add(a.name() + " 倒下了");
            }
        }

        log.addAll(logs);
        turn++;
        return snapshot(logs);
    }

    private void resolveAttack(Pokemon attacker, Pokemon defender, Skill atkSkill, Skill defSkill, List<String> logs) {
        double skillDodge = defSkill == null ? 0.0 : defSkill.dodgeRate();
        int chance = dodgeChance(defender.dodge(), skillDodge);
        if (rng.nextInt(100) + 1 <= chance) {
            logs.add(defender.name() + " 闪避了攻击");
            return;
        }
        double defRate = defSkill == null ? 0.0 : defSkill.defRate();
        int damage = calcDamage(
                attacker.atk(), atkSkill.atkRate(), defender.def(),
                defRate, Element.multiplier(attacker.element(), defender.element()));
        int actual = defender.takeDamage(damage);
        logs.add(attacker.name() + " 对 " + defender.name() + " 造成了 " + actual + " 点伤害");
    }

    private TurnResult snapshot(List<String> logs) {
        return new TurnResult(logs, a.hp(), b.hp(), a.mp(), b.mp(), isOver(), outcome);
    }

    // 捕捉与逃跑

    public boolean tryCapture(int ballBonus) {
        if (isOver()) {
            throw new IllegalStateException("战斗已经结束");
        }
        int chance = captureChance(ballBonus, b.hp(), b.hpMax());
        int roll = rng.nextInt(100) + 1;
        log.add(a.name() + " 投出了精灵球（成功率 " + chance + "%）");
        if (roll <= chance) {
            outcome = Outcome.CAPTURED;
            log.add("捕捉成功！" + b.name() + " 加入了队伍");
            return true;
        }
        log.add("捕捉失败");
        return false;
    }

    public boolean tryEscape() {
        if (isOver()) {
            throw new IllegalStateException("战斗已经结束");
        }
        if (rng.nextInt(100) + 1 <= ESCAPE_RATE) {
            outcome = Outcome.ESCAPED;
            log.add(a.name() + " 成功逃跑了");
            return true;
        }
        log.add("逃跑失败");
        Skill enemySkill = chooseAiSkill(b, rng);
        if (enemySkill != null) {
            log.add(b.name() + " 使用了「" + enemySkill.name() + "」");
            resolveAttack(b, a, enemySkill, null, log);
            if (a.isFainted()) {
                outcome = Outcome.B_WIN;
                log.add(a.name() + " 倒下了");
            }
        }
        return false;
    }

    public static final class TurnResult {
        private final List<String> logs;
        private final int hpA;
        private final int hpB;
        private final int mpA;
        private final int mpB;
        private final boolean finished;
        private final Outcome outcome;

        TurnResult(List<String> logs, int hpA, int hpB, int mpA, int mpB, boolean finished, Outcome outcome) {
            this.logs = logs;
            this.hpA = hpA;
            this.hpB = hpB;
            this.mpA = mpA;
            this.mpB = mpB;
            this.finished = finished;
            this.outcome = outcome;
        }

        public List<String> logs() {
            return logs;
        }

        public int hpA() {
            return hpA;
        }

        public int hpB() {
            return hpB;
        }

        public int mpA() {
            return mpA;
        }

        public int mpB() {
            return mpB;
        }

        public boolean finished() {
            return finished;
        }

        public Outcome outcome() {
            return outcome;
        }
    }
}
