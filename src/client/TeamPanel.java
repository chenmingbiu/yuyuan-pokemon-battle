package client;

import common.Protocol;
import common.data.SpeciesData;
import common.model.Species;
import common.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;

public class TeamPanel extends JPanel {

    private static final int TEAM_SIZE = 6;

    private final WorldFrame world;
    private final ClientConnection connection;
    private final DefaultListModel<Entry> boxModel = new DefaultListModel<Entry>();
    private final JList<Entry> boxList = new JList<Entry>(boxModel);
    private final JButton[] slotButtons = new JButton[TEAM_SIZE];
    private final JLabel hintLabel = new JLabel(" ");
    private final List<Entry> allEntries = new ArrayList<Entry>();
    private final int[] teamUids = new int[TEAM_SIZE];
    private int activeSlot = 0;
    private boolean refreshing;

    public TeamPanel(WorldFrame world, ClientConnection connection) {
        this.world = world;
        this.connection = connection;

        setBackground(Theme.BG);
        setLayout(new BorderLayout());

        add(buildHeader(), BorderLayout.NORTH);
        add(buildBody(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
        refreshSlots();
    }

    // 布局

    private JPanel buildHeader() {
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.scale(16), 0));
        header.setBackground(Theme.BG);
        header.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(16), Theme.scale(28), Theme.scale(8), Theme.scale(28)));

        JLabel title = new JLabel("精灵队伍");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        JLabel hint = new JLabel("先点击右侧栏位，再点击左侧仓库中的精灵放入");
        hint.setFont(Theme.FONT_SMALL);
        hint.setForeground(Theme.MUTED);

        header.add(title);
        header.add(hint);
        return header;
    }

    private JPanel buildBody() {
        JPanel body = new JPanel(new GridLayout(1, 2, Theme.scale(16), 0));
        body.setBackground(Theme.BG);
        body.setBorder(BorderFactory.createEmptyBorder(
                0, Theme.scale(28), 0, Theme.scale(28)));
        body.add(buildBoxCard());
        body.add(buildTeamCard());
        return body;
    }

    private JPanel buildBoxCard() {
        JPanel card = new JPanel(new BorderLayout(0, Theme.scale(6)));
        card.setBackground(Theme.CARD);
        card.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(12), Theme.scale(14), Theme.scale(12), Theme.scale(14)));

        JLabel title = new JLabel("仓库");
        title.setFont(Theme.FONT_BOLD);
        title.setForeground(Theme.TEXT);

        boxList.setFont(Theme.FONT);
        boxList.setBackground(Theme.PANEL);
        boxList.setForeground(Theme.TEXT);
        boxList.setSelectionBackground(Theme.ACCENT);
        boxList.setSelectionForeground(Color.WHITE);
        boxList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        boxList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !refreshing) {
                boxClicked();
            }
        });
        boxList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(
                        list, value, index, selected, focus);
                if (value instanceof Entry) {
                    Entry entry = (Entry) value;
                    label.setIcon(Assets.speciesIcon(entry.speciesNum, entry.name, Theme.scale(28)));
                }
                label.setBorder(BorderFactory.createEmptyBorder(
                        Theme.scale(2), Theme.scale(6), Theme.scale(2), Theme.scale(6)));
                return label;
            }
        });

        JScrollPane scroll = new JScrollPane(boxList);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BG));
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(Theme.PANEL);
        boxList.setBorder(null);
        Theme.styleScrollBar(scroll.getVerticalScrollBar());

        card.add(title, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildTeamCard() {
        JPanel card = new JPanel(new BorderLayout(0, Theme.scale(6)));
        card.setBackground(Theme.CARD);
        card.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(12), Theme.scale(14), Theme.scale(12), Theme.scale(14)));

        JLabel title = new JLabel("出战队伍（6 个位置）");
        title.setFont(Theme.FONT_BOLD);
        title.setForeground(Theme.TEXT);

        JPanel slots = new JPanel(new GridLayout(TEAM_SIZE, 1, 0, Theme.scale(4)));
        slots.setBackground(Theme.CARD);
        for (int i = 0; i < TEAM_SIZE; i++) {
            final int index = i;
            JButton button = new JButton();
            button.setFont(Theme.FONT);
            button.setFocusPainted(false);
            button.setOpaque(true);
            button.setBorderPainted(false);
            button.setHorizontalAlignment(JButton.LEFT);
            button.setBackground(Theme.PANEL);
            button.setForeground(Theme.TEXT);
            button.setBorder(BorderFactory.createEmptyBorder(
                    Theme.scale(6), Theme.scale(10), Theme.scale(6), Theme.scale(10)));
            button.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    activeSlot = index;
                    refreshSlots();
                }
            });
            slotButtons[i] = button;
            slots.add(button);
        }

        card.add(title, BorderLayout.NORTH);
        card.add(slots, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildFooter() {
        JPanel panel = new JPanel(new BorderLayout(0, Theme.scale(4)));
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(8), Theme.scale(28), Theme.scale(14), Theme.scale(28)));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.scale(10), 0));
        buttons.setBackground(Theme.BG);

        JButton clear = button("清空当前栏位", false);
        clear.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                clearSlot();
            }
        });

        JButton save = button("保存并返回", true);
        save.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                save();
            }
        });

        JButton back = button("返回主城", false);
        back.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                world.showTownPage();
            }
        });

        buttons.add(clear);
        buttons.add(save);
        buttons.add(back);

        hintLabel.setFont(Theme.FONT_SMALL);
        hintLabel.setForeground(Theme.MUTED);

        panel.add(buttons, BorderLayout.CENTER);
        panel.add(hintLabel, BorderLayout.SOUTH);
        return panel;
    }

    private JButton button(String text, boolean primary) {
        JButton button = new JButton(text);
        button.setFont(Theme.FONT_BOLD);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setBorderPainted(false);
        button.setBackground(primary ? Theme.ACCENT : Theme.CARD);
        button.setForeground(primary ? Color.WHITE : Theme.TEXT);
        button.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(7), Theme.scale(18), Theme.scale(7), Theme.scale(18)));
        return button;
    }

    // 消息

    public void applyTeam(String[] parts) {
        allEntries.clear();
        for (int i = 0; i < TEAM_SIZE; i++) {
            teamUids[i] = 0;
        }

        String[] team = parts.length > 1 ? parts[1].split(";", -1) : new String[0];
        for (int i = 0; i < TEAM_SIZE; i++) {
            if (i < team.length && !team[i].isEmpty()) {
                teamUids[i] = Integer.parseInt(team[i].split(":")[0]);
            }
        }

        if (parts.length > 2 && !parts[2].isEmpty()) {
            for (String raw : parts[2].split(";")) {
                if (!raw.isEmpty()) {
                    allEntries.add(Entry.parse(raw));
                }
            }
        }

        refreshSlots();
        refreshBox();
    }

    // 交互

    private void boxClicked() {
        Entry entry = boxList.getSelectedValue();
        if (entry == null) {
            return;
        }
        if (isInTeam(entry.uid)) {
            tip("该精灵已经在出战队伍里了", Theme.WARNING);
            return;
        }
        teamUids[activeSlot] = entry.uid;
        advanceActiveSlot();
        refreshSlots();
        refreshBox();
    }

    private void advanceActiveSlot() {
        for (int offset = 1; offset <= TEAM_SIZE; offset++) {
            int candidate = (activeSlot + offset) % TEAM_SIZE;
            if (teamUids[candidate] == 0) {
                activeSlot = candidate;
                return;
            }
        }
    }

    private void clearSlot() {
        teamUids[activeSlot] = 0;
        refreshSlots();
        refreshBox();
    }

    private void save() {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < TEAM_SIZE; i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(teamUids[i]);
        }
        connection.send(Protocol.join(Protocol.TEAM_SET, builder.toString()));
        world.showTownPage();
        world.showStatus("队伍已保存", Theme.SUCCESS);
    }

    // 刷新

    private void refreshSlots() {
        for (int i = 0; i < TEAM_SIZE; i++) {
            Entry found = findEntry(teamUids[i]);
            String marker = i == activeSlot ? "> " : "  ";
            if (found == null) {
                slotButtons[i].setText("  " + marker + (i + 1) + ". —— 空 ——");
                slotButtons[i].setIcon(null);
            } else {
                slotButtons[i].setText("  " + marker + (i + 1) + ". #" + found.uid
                        + "  " + found.name + "  Lv." + found.level);
                slotButtons[i].setIcon(
                        Assets.speciesIcon(found.speciesNum, found.name, Theme.scale(26)));
            }
            if (i == activeSlot) {
                slotButtons[i].setBackground(Theme.ACCENT);
                slotButtons[i].setForeground(Color.WHITE);
            } else {
                slotButtons[i].setBackground(Theme.PANEL);
                slotButtons[i].setForeground(Theme.TEXT);
            }
        }
        hintLabel.setText("当前操作：第 " + (activeSlot + 1) + " 栏位");
    }

    private void refreshBox() {
        refreshing = true;
        try {
            boxModel.clear();
            for (Entry entry : allEntries) {
                entry.inTeam = isInTeam(entry.uid);
                boxModel.addElement(entry);
            }
        } finally {
            refreshing = false;
        }
    }

    private boolean isInTeam(int uid) {
        if (uid == 0) {
            return false;
        }
        for (int value : teamUids) {
            if (value == uid) {
                return true;
            }
        }
        return false;
    }

    private Entry findEntry(int uid) {
        if (uid == 0) {
            return null;
        }
        for (Entry entry : allEntries) {
            if (entry.uid == uid) {
                return entry;
            }
        }
        return null;
    }

    private void tip(String text, Color color) {
        hintLabel.setText(text);
        hintLabel.setForeground(color);
    }

    // 列表项 

    private static final class Entry {
        final int uid;
        final int speciesNum;
        final int level;
        final String name;
        final String element;
        boolean inTeam;

        private Entry(int uid, int speciesNum, int level, String name, String element) {
            this.uid = uid;
            this.speciesNum = speciesNum;
            this.level = level;
            this.name = name;
            this.element = element;
        }

        static Entry parse(String raw) {
            String[] fields = raw.split(":");
            int uid = Integer.parseInt(fields[0]);
            int speciesNum = Integer.parseInt(fields[1]);
            int level = Integer.parseInt(fields[2]);
            String name = "精灵 " + speciesNum;
            String element = "";
            try {
                Species species = SpeciesData.get(speciesNum);
                name = species.name();
                element = species.element().displayName();
            } catch (RuntimeException ignored) {
            }
            return new Entry(uid, speciesNum, level, name, element);
        }

        @Override
        public String toString() {
            String suffix = inTeam ? "  · 已上阵" : "";
            return "#" + uid + "  " + name + "  Lv." + level + "  " + element + suffix;
        }
    }
}
