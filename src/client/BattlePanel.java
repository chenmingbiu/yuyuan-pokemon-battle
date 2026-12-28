package client;

import common.Protocol;
import common.battle.BattleEngine;
import common.data.SpeciesData;
import common.model.Item;
import common.model.ItemCatalog;
import common.model.Skill;
import common.model.Species;
import common.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class BattlePanel extends JPanel {

    private final ClientConnection connection;
    private final WorldFrame world;
    private final OverlayDialog overlay;
    private final Map<String, Integer> bag;
    private final String mode;
    private final boolean isA;

    private final String myPokemonName;
    private final int myLevel;
    private final Species mySpecies;
    private int myHp;
    private final int myHpMax;
    private final int myMpMax;
    private int myMp;

    private final String oppName;
    private final String oppPokemonName;
    private final Species oppSpecies;
    private final int oppLevel;
    private int oppHp;
    private final int oppHpMax;

    private final JLabel oppLabel = new JLabel();
    private final JLabel myLabel = new JLabel();
    private final JProgressBar oppBar = new JProgressBar(0, 100);
    private final JProgressBar myBar = new JProgressBar(0, 100);
    private final JProgressBar myMpBar = new JProgressBar(0, 100);
    private final JTextArea logArea = new JTextArea();
    private final List<JButton> skillButtons = new ArrayList<JButton>();
    private final JLabel skillInfoLabel = new JLabel();
    private final JLabel selectionLabel = new JLabel(" ");
    private int selectedSkill = -1;
    private boolean finished;

    public BattlePanel(ClientConnection connection, String[] parts,
                       WorldFrame world, OverlayDialog overlay, Map<String, Integer> bag) {
        this.connection = connection;
        this.world = world;
        this.overlay = overlay;
        this.bag = bag;
        this.mode = parts[1];

        String nameA = parts[2];
        String pokemonA = parts[3];
        int levelA = Integer.parseInt(parts[4]);
        int hpA = Integer.parseInt(parts[5]);
        int hpMaxA = Integer.parseInt(parts[6]);
        String nameB = parts[7];
        String pokemonB = parts[8];
        int levelB = Integer.parseInt(parts[9]);
        int hpB = Integer.parseInt(parts[10]);
        int hpMaxB = Integer.parseInt(parts[11]);
        this.isA = "1".equals(parts[12]);

        if (isA) {
            myPokemonName = pokemonA;
            myLevel = levelA;
            myHp = hpA;
            myHpMax = hpMaxA;
            oppName = nameB;
            oppLevel = levelB;
            oppHp = hpB;
            oppHpMax = hpMaxB;
        } else {
            myPokemonName = pokemonB;
            myLevel = levelB;
            myHp = hpB;
            myHpMax = hpMaxB;
            oppName = nameA;
            oppLevel = levelA;
            oppHp = hpA;
            oppHpMax = hpMaxA;
        }
        myMpMax = 200 + 8 * myLevel;
        myMp = myMpMax;
        mySpecies = SpeciesData.findByName(myPokemonName);
        oppPokemonName = isA ? pokemonB : pokemonA;
        oppSpecies = SpeciesData.findByName(oppPokemonName);

        setBackground(Theme.BG);
        setLayout(new BorderLayout());

        add(buildOpponent(), BorderLayout.NORTH);
        add(buildLog(), BorderLayout.CENTER);
        add(buildBottom(), BorderLayout.SOUTH);

        String oppDisplay = "PVE".equals(mode)
                ? oppPokemonName : oppName + " 的 " + oppPokemonName;
        appendLog("战斗开始：" + myPokemonName + " vs " + oppDisplay);
        refreshBars();
        refreshSkills();
    }

    // 布局

    private JPanel buildOpponent() {
        JPanel panel = new JPanel(new BorderLayout(Theme.scale(12), 0));
        panel.setBackground(Theme.CARD);
        panel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(10), Theme.scale(16), Theme.scale(10), Theme.scale(16)));

        JLabel portrait = new JLabel();
        ImageIcon image = oppSpecies == null ? null
                : Assets.portrait(oppSpecies.num(), oppSpecies.name(), Theme.scale(105));
        if (image != null) {
            portrait.setIcon(image);
            panel.add(portrait, BorderLayout.WEST);
        }

        JPanel info = new JPanel(new BorderLayout(0, Theme.scale(6)));
        info.setBackground(Theme.CARD);

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.scale(10), 0));
        titleRow.setBackground(Theme.CARD);

        oppLabel.setText("PVE".equals(mode) ? oppPokemonName : oppName + " · " + oppPokemonName);
        oppLabel.setFont(Theme.FONT_SUBTITLE);
        oppLabel.setForeground(Theme.TEXT);
        titleRow.add(oppLabel);

        if (oppSpecies != null) {
            JLabel element = new JLabel(oppSpecies.element().displayName());
            element.setFont(Theme.FONT_BOLD);
            element.setForeground(Theme.elementColor(oppSpecies.element()));
            titleRow.add(element);
        }

        JLabel level = new JLabel("Lv." + oppLevel);
        level.setFont(Theme.FONT);
        level.setForeground(Theme.MUTED);
        titleRow.add(level);

        styleBar(oppBar);
        info.add(titleRow, BorderLayout.NORTH);
        info.add(oppBar, BorderLayout.CENTER);

        panel.add(info, BorderLayout.CENTER);
        return panel;
    }

    private JScrollPane buildLog() {
        logArea.setEditable(false);
        logArea.setBackground(Theme.PANEL);
        logArea.setForeground(Theme.TEXT);
        logArea.setFont(Theme.FONT_SMALL);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        logArea.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(8), Theme.scale(10), Theme.scale(8), Theme.scale(10)));
        JScrollPane scroll = new JScrollPane(logArea);
        scroll.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(8), Theme.scale(12), Theme.scale(8), Theme.scale(12)));
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(Theme.PANEL);
        Theme.styleScrollBar(scroll.getVerticalScrollBar());
        return scroll;
    }

    private JPanel buildBottom() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(
                0, Theme.scale(16), Theme.scale(12), Theme.scale(16)));

        panel.add(buildMyCard(), BorderLayout.NORTH);
        panel.add(buildSkills(), BorderLayout.CENTER);
        panel.add(buildUtilities(), BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildMyCard() {
        JPanel panel = new JPanel(new BorderLayout(Theme.scale(12), 0));
        panel.setBackground(Theme.CARD);
        panel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(10), Theme.scale(16), Theme.scale(10), Theme.scale(16)));

        JLabel portrait = new JLabel();
        ImageIcon image = mySpecies == null ? null
                : Assets.portrait(mySpecies.num(), mySpecies.name(), Theme.scale(105));
        if (image != null) {
            portrait.setIcon(image);
            panel.add(portrait, BorderLayout.WEST);
        }

        JPanel info = new JPanel(new BorderLayout(0, Theme.scale(4)));
        info.setBackground(Theme.CARD);

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.scale(10), 0));
        titleRow.setBackground(Theme.CARD);

        myLabel.setText(myPokemonName);
        myLabel.setFont(Theme.FONT_SUBTITLE);
        myLabel.setForeground(Theme.TEXT);
        titleRow.add(myLabel);

        if (mySpecies != null) {
            JLabel element = new JLabel(mySpecies.element().displayName());
            element.setFont(Theme.FONT_BOLD);
            element.setForeground(Theme.elementColor(mySpecies.element()));
            titleRow.add(element);
        }

        JLabel level = new JLabel("Lv." + myLevel);
        level.setFont(Theme.FONT);
        level.setForeground(Theme.MUTED);
        titleRow.add(level);

        JPanel bars = new JPanel(new GridLayout(2, 1, 0, Theme.scale(4)));
        bars.setBackground(Theme.CARD);
        styleBar(myBar);
        styleBar(myMpBar);
        myMpBar.setForeground(Theme.ACCENT);
        bars.add(myBar);
        bars.add(myMpBar);

        info.add(titleRow, BorderLayout.NORTH);
        info.add(bars, BorderLayout.CENTER);

        panel.add(info, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildSkills() {
        JPanel panel = new JPanel(new GridLayout(1, 3, 8, 8));
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(10), 0, Theme.scale(8), 0));

        String[] titles = {"攻击", "防御", "闪避"};
        int[][] groups = {{0, 1, 2}, {3, 4}, {5}};

        for (int g = 0; g < 3; g++) {
            JPanel column = new JPanel(new BorderLayout(0, Theme.scale(4)));
            column.setBackground(Theme.BG);

            JLabel title = new JLabel(titles[g]);
            title.setFont(Theme.FONT_SMALL);
            title.setForeground(Theme.MUTED);
            title.setPreferredSize(new Dimension(0, Theme.scale(20)));
            column.add(title, BorderLayout.NORTH);

            JPanel skills = new JPanel(
                    new GridLayout(groups[g].length, 1, 0, Theme.scale(4)));
            skills.setBackground(Theme.BG);
            for (int index : groups[g]) {
                final int skillIndex = index;
                JButton button = new JButton();
                button.setFont(Theme.FONT);
                button.setFocusPainted(false);
                button.setOpaque(true);
                button.setBorderPainted(false);
                button.setBackground(Theme.CARD);
                button.setForeground(Theme.TEXT);
                button.setMargin(new Insets(0, Theme.scale(8), 0, Theme.scale(8)));
                button.setPreferredSize(new Dimension(0, Theme.scale(30)));
                button.addActionListener(e -> useSkill(skillIndex));
                button.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        showSkillInfo(skillIndex);
                    }
                });
                button.addFocusListener(new FocusAdapter() {
                    @Override
                    public void focusGained(FocusEvent e) {
                        showSkillInfo(skillIndex);
                    }
                });
                skillButtons.add(button);
                skills.add(button);
            }
            column.add(skills, BorderLayout.CENTER);
            panel.add(column);
        }
        return panel;
    }

    private JPanel buildUtilities() {
        JPanel panel = new JPanel(new BorderLayout(0, Theme.scale(4)));
        panel.setBackground(Theme.BG);

        skillInfoLabel.setFont(Theme.FONT_SMALL);
        skillInfoLabel.setForeground(Theme.MUTED);
        skillInfoLabel.setOpaque(true);
        skillInfoLabel.setBackground(Theme.PANEL);
        skillInfoLabel.setVerticalAlignment(JLabel.TOP);
        skillInfoLabel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(8), Theme.scale(12), Theme.scale(8), Theme.scale(12)));
        skillInfoLabel.setPreferredSize(new Dimension(0, Theme.scale(50)));
        skillInfoLabel.setText("<html>将鼠标移到技能上查看详细信息<br>&nbsp;</html>");
        panel.add(skillInfoLabel, BorderLayout.NORTH);

        JPanel middle = new JPanel(new BorderLayout());
        middle.setOpaque(false);

        selectionLabel.setFont(Theme.FONT_SMALL);
        selectionLabel.setForeground(Theme.MUTED);
        selectionLabel.setBorder(BorderFactory.createEmptyBorder(
                0, Theme.scale(4), Theme.scale(2), 0));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        buttons.setBackground(Theme.BG);

        JButton item = utilityButton("使用道具");
        item.addActionListener(e -> useItem());
        buttons.add(item);

        if ("PVE".equals(mode)) {
            JButton capture = utilityButton("投球捕捉");
            capture.addActionListener(e -> capture());
            buttons.add(capture);
        }

        JButton escape = utilityButton("认输 / 逃跑");
        escape.addActionListener(e -> escape());
        buttons.add(escape);

        middle.add(selectionLabel, BorderLayout.NORTH);
        middle.add(buttons, BorderLayout.CENTER);
        panel.add(middle, BorderLayout.CENTER);
        return panel;
    }

    private void showSkillInfo(int index) {
        if (mySpecies == null) {
            return;
        }
        Skill skill = mySpecies.skill(index);
        skillInfoLabel.setText("<html>" + skill.name()
                + "&nbsp;&nbsp;&nbsp;&nbsp;需 Lv." + skill.requiredLevel()
                + "&nbsp;&nbsp;&nbsp;&nbsp;MP " + skill.mpCost()
                + "<br>攻击 " + percent(skill.atkRate())
                + "&nbsp;&nbsp;&nbsp;&nbsp;防御 " + percent(skill.defRate())
                + "&nbsp;&nbsp;&nbsp;&nbsp;回复 " + percent(skill.healRate())
                + "&nbsp;&nbsp;&nbsp;&nbsp;闪避 " + percent(skill.dodgeRate())
                + "</html>");
        skillInfoLabel.setForeground(Theme.TEXT);
    }

    private String percent(double rate) {
        return ((int) Math.round(rate * 100)) + "%";
    }

    private JButton utilityButton(String text) {
        JButton button = new JButton(text);
        button.setFont(Theme.FONT_BOLD);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setBorderPainted(false);
        button.setBackground(Theme.CARD);
        button.setForeground(Theme.TEXT);
        button.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(6), Theme.scale(14), Theme.scale(6), Theme.scale(14)));
        return button;
    }

    private void styleBar(JProgressBar bar) {
        bar.setStringPainted(true);
        bar.setBackground(Theme.PANEL);
        bar.setForeground(Theme.SUCCESS);
        bar.setFont(Theme.FONT_SMALL);
        bar.setBorderPainted(false);
        bar.setPreferredSize(new Dimension(0, Theme.scale(20)));
    }

    // 消息

    boolean handleMessage(String line) {
        String[] parts = line.split(Protocol.SPLIT);
        String command = parts[0];
        if (Protocol.TURN_RESULT.equals(command)) {
            applyTurnResult(parts);
            return true;
        } else if (Protocol.BATTLE_END.equals(command)) {
            applyBattleEnd(parts);
            return true;
        } else if (Protocol.STATUS.equals(command)) {
            applyStatus(parts);
            return true;
        } else if (Protocol.ERROR.equals(command)) {
            appendLog("[提示] " + parts[1]);
            resetSelection();
            return true;
        } else if (Protocol.BAG.equals(command)) {
            applyBag(parts.length > 1 ? parts[1] : "");
            return true;
        }
        return false;
    }

    private void applyBag(String text) {
        bag.clear();
        if (text == null || text.isEmpty()) {
            return;
        }
        for (String entry : text.split(",")) {
            String[] fields = entry.split(":");
            bag.put(fields[0], Integer.parseInt(fields[1]));
        }
    }

    private void applyTurnResult(String[] parts) {
        String logs = parts[1];
        int hpA = Integer.parseInt(parts[2]);
        int hpB = Integer.parseInt(parts[3]);
        int mpA = Integer.parseInt(parts[4]);
        int mpB = Integer.parseInt(parts[5]);

        myHp = isA ? hpA : hpB;
        oppHp = isA ? hpB : hpA;
        myMp = isA ? mpA : mpB;

        for (String log : logs.split(";")) {
            if (!log.isEmpty()) {
                appendLog(log);
            }
        }
        resetSelection();
        refreshBars();
        refreshSkills();
    }

    private void applyStatus(String[] parts) {
        String logs = parts[1];
        int hpA = Integer.parseInt(parts[2]);
        int hpB = Integer.parseInt(parts[3]);
        int mpA = Integer.parseInt(parts[4]);
        int mpB = Integer.parseInt(parts[5]);
        myHp = isA ? hpA : hpB;
        oppHp = isA ? hpB : hpA;
        myMp = isA ? mpA : mpB;
        for (String log : logs.split(";")) {
            if (!log.isEmpty()) {
                appendLog(log);
            }
        }
        refreshBars();
        refreshSkills();
    }

    private void applyBattleEnd(String[] parts) {
        finished = true;
        final String result = parts[1];
        final String detail = parts[2];
        final int gold = parts.length > 3 ? Integer.parseInt(parts[3]) : -1;
        appendLog("—— " + detail + " ——");
        disableAll();

        String title;
        if ("WIN".equals(result)) {
            title = "战斗胜利";
        } else if ("CAPTURED".equals(result)) {
            title = "捕捉成功";
        } else if ("ESCAPED".equals(result)) {
            title = "逃跑成功";
        } else {
            title = "战斗失败";
        }
        overlay.showMessage(title, detail, "确定", new OverlayDialog.ChoiceHandler() {
            @Override
            public void onChoice(int index) {
                world.finishBattle(BattlePanel.this, gold);
            }
        });
    }

    // 操作

    private void useSkill(int index) {
        if (finished || index == selectedSkill) {
            return;
        }
        connection.send(Protocol.join(Protocol.SKILL, String.valueOf(index)));
        selectedSkill = index;
        String name = mySpecies != null ? mySpecies.skill(index).name() : ("技能 " + index);
        selectionLabel.setText("已选择：" + name + "，等待对手出招（可改选）");
        selectionLabel.setForeground(Theme.WARNING);
        refreshSkills();
    }

    private void resetSelection() {
        selectedSkill = -1;
        selectionLabel.setText(" ");
        selectionLabel.setForeground(Theme.MUTED);
        refreshSkills();
    }

    private void useItem() {
        if (finished) {
            return;
        }
        final List<String> ids = new ArrayList<String>();
        final List<String> options = new ArrayList<String>();
        for (Item item : ItemCatalog.all()) {
            if (!item.isRestore()) {
                continue;
            }
            Integer count = bag.get(item.id());
            if (count == null || count <= 0) {
                continue;
            }
            ids.add(item.id());
            options.add(item.name() + " × " + count + "（" + item.description() + "）");
        }
        if (options.isEmpty()) {
            appendLog("[提示] 背包里没有可用的道具");
            return;
        }
        overlay.showList("使用道具", "选择要使用的道具", options.toArray(new String[0]),
                new OverlayDialog.ChoiceHandler() {
                    @Override
                    public void onChoice(int index) {
                        if (index < 0) {
                            return;
                        }
                        connection.send(Protocol.join(Protocol.ITEM, ids.get(index)));
                    }
                });
    }

    private void capture() {
        if (finished) {
            return;
        }
        final List<String> ids = new ArrayList<String>();
        final List<String> options = new ArrayList<String>();
        for (Item item : ItemCatalog.all()) {
            if (!item.isBall()) {
                continue;
            }
            Integer count = bag.get(item.id());
            if (count == null || count <= 0) {
                continue;
            }
            int chance = BattleEngine.captureChance(item.amount(), oppHp, oppHpMax);
            ids.add(item.id());
            options.add(item.name() + " × " + count + "（成功率 " + chance + "%）");
        }
        if (options.isEmpty()) {
            appendLog("[提示] 背包里没有可用的精灵球");
            return;
        }
        overlay.showList("投球", "选择精灵球", options.toArray(new String[0]),
                new OverlayDialog.ChoiceHandler() {
                    @Override
                    public void onChoice(int index) {
                        if (index < 0) {
                            return;
                        }
                        connection.send(Protocol.join(Protocol.CAPTURE, ids.get(index)));
                    }
                });
    }

    private void escape() {
        if (finished) {
            return;
        }
        overlay.showOptions("确认", "确定要认输或逃跑吗？", new String[]{"确定", "取消"},
                new OverlayDialog.ChoiceHandler() {
                    @Override
                    public void onChoice(int index) {
                        if (index == 0) {
                            connection.send(Protocol.ESCAPE);
                        }
                    }
                });
    }

    // 刷新

    private void refreshBars() {
        updateBar(myBar, myHp, myHpMax);
        updateBar(oppBar, oppHp, oppHpMax);
        int mpPercent = myMpMax == 0 ? 0 : myMp * 100 / myMpMax;
        myMpBar.setValue(mpPercent);
        myMpBar.setString("MP " + myMp + " / " + myMpMax);
    }

    private void updateBar(JProgressBar bar, int hp, int max) {
        int percent = max == 0 ? 0 : Math.max(0, hp) * 100 / max;
        bar.setValue(percent);
        bar.setString(hp + " / " + max);
        if (percent <= 25) {
            bar.setForeground(Theme.DANGER);
        } else if (percent <= 50) {
            bar.setForeground(Theme.WARNING);
        } else {
            bar.setForeground(Theme.SUCCESS);
        }
    }

    private void refreshSkills() {
        if (mySpecies == null) {
            return;
        }
        for (int i = 0; i < skillButtons.size(); i++) {
            Skill skill = mySpecies.skill(i);
            JButton button = skillButtons.get(i);
            boolean chosen = i == selectedSkill;
            button.setText((chosen ? "【已选】" : "") + skill.name() + "  MP " + skill.mpCost());
            boolean usable = !finished && skill.requiredLevel() <= myLevel && skill.mpCost() <= myMp;
            button.setEnabled(usable);
            if (chosen) {
                button.setBackground(Theme.ACCENT_DARK);
                button.setForeground(Color.WHITE);
            } else {
                button.setBackground(Theme.CARD);
                button.setForeground(Theme.TEXT);
            }
        }
    }

    private void disableAll() {
        for (JButton button : skillButtons) {
            button.setEnabled(false);
        }
    }

    private void appendLog(String text) {
        logArea.append(text + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }
}
