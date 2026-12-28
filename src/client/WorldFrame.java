package client;

import common.Protocol;
import common.battle.BattleEngine;
import common.data.SpeciesData;
import common.model.Species;
import common.ui.Theme;
import common.model.Item;
import common.model.ItemCatalog;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ImageIcon;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WorldFrame extends JFrame {

    private final ClientConnection connection;
    private final String account;
    private String nickname;

    private int gold;
    private int area;
    private final Map<String, Integer> bag = new HashMap<String, Integer>();

    private final JLabel nicknameLabel = new JLabel();
    private final JLabel goldLabel = new JLabel();
    private final JLabel areaLabel = new JLabel();
    private final JLabel statusLabel = new JLabel(" ");
    private final JLabel[] teamLabels = new JLabel[6];
    private final DefaultListModel<BagEntry> bagModel = new DefaultListModel<BagEntry>();
    private final JList<BagEntry> bagList = new JList<BagEntry>(bagModel);
    private final DefaultListModel<PlayerEntry> playerModel = new DefaultListModel<PlayerEntry>();
    private final JList<PlayerEntry> playerList = new JList<PlayerEntry>(playerModel);
    private final JButton[] areaButtons = new JButton[6];
    private final OverlayDialog overlay;
    private final JPanel pageContainer = new JPanel(new BorderLayout());
    private String currentPage = "town";
    private BattlePanel battlePanel;
    private TeamPanel teamPanel;
    private String[] lastTeamParts;

    public WorldFrame(ClientConnection connection, String account, String nickname, int gold, int area) {
        this.connection = connection;
        this.account = account;
        this.nickname = nickname;
        this.gold = gold;
        this.area = area;

        setTitle("芋圆物语 · 世界");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(Theme.scale(900), Theme.scale(660));
        setLocationRelativeTo(null);
        getContentPane().setBackground(Theme.BG);
        setLayout(new BorderLayout());

        pageContainer.setBackground(Theme.BG);
        add(pageContainer, BorderLayout.CENTER);

        overlay = new OverlayDialog(this);

        connection.setHandler(new ClientConnection.MessageHandler() {
            @Override
            public void onMessage(String line) {
                handleMessage(line);
            }
        });
        connection.setDisconnectHandler(new ClientConnection.DisconnectHandler() {
            @Override
            public void onDisconnect() {
                status("与服务器的连接已断开", Theme.DANGER);
            }
        });

        showTownPage();
        updateGold();
        connection.send(Protocol.REFRESH);
        connection.send(Protocol.TEAM_GET);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                connection.close();
                System.exit(0);
            }
        });
    }

    // 页面切换

    private JPanel buildTownPage() {
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(Theme.BG);
        page.add(buildHeader(), BorderLayout.NORTH);
        page.add(buildAreas(), BorderLayout.WEST);
        page.add(buildCenter(), BorderLayout.CENTER);
        page.add(buildFooter(), BorderLayout.SOUTH);
        return page;
    }

    private void switchPage(String name, JPanel page) {
        currentPage = name;
        pageContainer.removeAll();
        pageContainer.add(page, BorderLayout.CENTER);
        pageContainer.revalidate();
        pageContainer.repaint();
    }

    void showTownPage() {
        switchPage("town", buildTownPage());
        updateAreaButtons();
        if (lastTeamParts != null) {
            updateTeamCard(lastTeamParts);
        }
    }

    void showShopPage() {
        switchPage("shop", new ShopPanel(this, connection, bag, gold));
    }

    void showTeamPage() {
        teamPanel = new TeamPanel(this, connection);
        switchPage("team", teamPanel);
        connection.send(Protocol.TEAM_GET);
    }

    private void showBattlePage(BattlePanel panel) {
        switchPage("battle", panel);
    }

    void finishBattle(BattlePanel panel, int gold) {
        if (panel != battlePanel) {
            return;
        }
        battlePanel = null;
        if (gold >= 0) {
            this.gold = gold;
        }
        showTownPage();
        updateGold();
        connection.send(Protocol.REFRESH);
        connection.send(Protocol.TEAM_GET);
    }

    // 布局

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.PANEL);
        header.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(12), Theme.scale(20), Theme.scale(12), Theme.scale(20)));

        nicknameLabel.setText(nickname);
        nicknameLabel.setFont(Theme.FONT_SUBTITLE);
        nicknameLabel.setForeground(Theme.TEXT);

        JButton rename = new JButton("修改昵称");
        rename.setFont(Theme.FONT_SMALL);
        rename.setFocusPainted(false);
        rename.setOpaque(true);
        rename.setBorderPainted(false);
        rename.setBackground(Theme.PANEL);
        rename.setForeground(Theme.MUTED);
        rename.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(4), Theme.scale(10), Theme.scale(4), Theme.scale(10)));
        rename.addActionListener(e -> renameNickname());

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.scale(12), 0));
        left.setBackground(Theme.PANEL);
        left.add(nicknameLabel);
        left.add(rename);
        areaLabel.setFont(Theme.FONT_SMALL);
        areaLabel.setForeground(Theme.MUTED);
        left.add(areaLabel);

        goldLabel.setFont(Theme.FONT_BOLD);
        goldLabel.setForeground(Theme.WARNING);

        header.add(left, BorderLayout.WEST);
        header.add(goldLabel, BorderLayout.EAST);
        return header;
    }

    private JPanel buildCenter() {
        JPanel center = new JPanel(new GridLayout(1, 2, Theme.scale(12), 0));
        center.setBackground(Theme.BG);
        center.add(buildPlayers());
        center.add(buildInfo());
        return center;
    }

    private JPanel buildInfo() {
        JPanel panel = new JPanel(new GridLayout(2, 1, 0, Theme.scale(10)));
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(16), 0, Theme.scale(16), Theme.scale(16)));
        panel.add(buildTeamCard());
        panel.add(buildBagCard());
        return panel;
    }

    private JPanel buildTeamCard() {
        JPanel card = new JPanel(new GridLayout(7, 1, 0, Theme.scale(2)));
        card.setBackground(Theme.CARD);
        card.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(10), Theme.scale(14), Theme.scale(10), Theme.scale(14)));

        JLabel title = new JLabel("出战队伍");
        title.setFont(Theme.FONT_BOLD);
        title.setForeground(Theme.TEXT);
        card.add(title);

        for (int i = 0; i < 6; i++) {
            JLabel label = new JLabel((i + 1) + ". —— 空 ——");
            label.setFont(Theme.FONT);
            label.setForeground(Theme.MUTED);
            teamLabels[i] = label;
            card.add(label);
        }
        return card;
    }

    private JPanel buildBagCard() {
        JPanel card = new JPanel(new BorderLayout(0, Theme.scale(4)));
        card.setBackground(Theme.CARD);
        card.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(10), Theme.scale(14), Theme.scale(10), Theme.scale(14)));

        JLabel title = new JLabel("背包");
        title.setFont(Theme.FONT_BOLD);
        title.setForeground(Theme.TEXT);

        bagList.setFont(Theme.FONT);
        bagList.setBackground(Theme.CARD);
        bagList.setForeground(Theme.TEXT);
        bagList.setSelectionBackground(Theme.ACCENT);
        bagList.setSelectionForeground(Color.WHITE);
        bagList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(
                        list, value, index, selected, focus);
                if (value instanceof BagEntry) {
                    BagEntry entry = (BagEntry) value;
                    label.setIcon(Assets.itemIcon(entry.item.id(), Theme.scale(22)));
                }
                label.setBorder(BorderFactory.createEmptyBorder(
                        Theme.scale(2), Theme.scale(6), Theme.scale(2), Theme.scale(6)));
                return label;
            }
        });

        JScrollPane scroll = new JScrollPane(bagList);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(Theme.CARD);
        Theme.styleScrollBar(scroll.getVerticalScrollBar());

        card.add(title, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildAreas() {
        JPanel panel = new JPanel(new GridLayout(7, 1, 8, 8));
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(16), Theme.scale(16), Theme.scale(16), Theme.scale(8)));
        panel.setPreferredSize(new Dimension(Theme.scale(150), 0));

        for (int i = 0; i <= 5; i++) {
            final int target = i;
            JButton button = new JButton(SpeciesData.areaName(i));
            button.setFont(Theme.FONT_BOLD);
            button.setFocusPainted(false);
            button.setOpaque(true);
            button.setBorderPainted(false);
            button.setBackground(Theme.CARD);
            button.setForeground(Theme.TEXT);
            button.addActionListener(e -> connection.send(Protocol.join(Protocol.MOVE, String.valueOf(target))));
            areaButtons[i] = button;
            panel.add(button);
        }
        JLabel hint = new JLabel("点击切换区域");
        hint.setFont(Theme.FONT_SMALL);
        hint.setForeground(Theme.MUTED);
        panel.add(hint);
        return panel;
    }

    private JPanel buildPlayers() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(16), Theme.scale(8), Theme.scale(16), Theme.scale(16)));

        JLabel title = new JLabel("同区域玩家");
        title.setFont(Theme.FONT_BOLD);
        title.setForeground(Theme.TEXT);
        title.setBorder(BorderFactory.createEmptyBorder(0, 0, Theme.scale(8), 0));

        playerList.setFont(Theme.FONT);
        playerList.setBackground(Theme.PANEL);
        playerList.setForeground(Theme.TEXT);
        playerList.setSelectionBackground(Theme.ACCENT);
        playerList.setSelectionForeground(Color.WHITE);
        playerList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JScrollPane scroll = new JScrollPane(playerList);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.CARD));

        panel.add(title, BorderLayout.NORTH);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildFooter() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(
                0, Theme.scale(16), Theme.scale(14), Theme.scale(16)));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        buttons.setBackground(Theme.BG);

        JButton explore = button("探索野生精灵", true);
        explore.addActionListener(e -> connection.send(Protocol.EXPLORE));
        JButton challenge = button("挑战选中玩家", false);
        challenge.addActionListener(e -> challengeSelected());
        JButton shop = button("商店", false);
        shop.addActionListener(e -> openShop());
        JButton team = button("精灵队伍", false);
        team.addActionListener(e -> openTeam());
        JButton logout = button("退出登录", false);
        logout.addActionListener(e -> logout());

        buttons.add(explore);
        buttons.add(challenge);
        buttons.add(shop);
        buttons.add(team);
        buttons.add(logout);

        statusLabel.setFont(Theme.FONT_SMALL);
        statusLabel.setForeground(Theme.MUTED);

        panel.add(buttons, BorderLayout.WEST);
        panel.add(statusLabel, BorderLayout.SOUTH);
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
                Theme.scale(8), Theme.scale(18), Theme.scale(8), Theme.scale(18)));
        return button;
    }

    // 消息

    private void handleMessage(String line) {
        if ("battle".equals(currentPage) && battlePanel != null
                && battlePanel.handleMessage(line)) {
            return;
        }

        String[] parts = line.split(Protocol.SPLIT);
        String command = parts[0];

        if (Protocol.AREA.equals(command)) {
            area = Integer.parseInt(parts[1]);
            updateAreaButtons();
            playerModel.clear();
            if (parts.length > 2 && !parts[2].isEmpty()) {
                for (String entry : parts[2].split(",")) {
                    String[] fields = entry.split(":");
                    if (!fields[0].equals(account)) {
                        playerModel.addElement(new PlayerEntry(fields[0], fields[1], Integer.parseInt(fields[2])));
                    }
                }
            }
        } else if (Protocol.JOIN.equals(command)) {
            if (!parts[1].equals(account)) {
                removePlayer(parts[1]);
                playerModel.addElement(new PlayerEntry(parts[1], parts[2], Integer.parseInt(parts[3])));
            }
        } else if (Protocol.LEAVE.equals(command)) {
            removePlayer(parts[1]);
        } else if (Protocol.WILD.equals(command)) {
            showWild(parts);
        } else if (Protocol.CHALLENGE_REQUEST.equals(command)) {
            showChallenge(parts);
        } else if (Protocol.BATTLE_START.equals(command)) {
            openBattle(parts);
        } else if (Protocol.CAPTURE_RESULT.equals(command)) {
            if ("1".equals(parts[1])) {
                status("捕捉成功：" + parts[2], Theme.SUCCESS);
            } else {
                status("捕捉失败：" + parts[2] + " 逃走了", Theme.DANGER);
            }
        } else if (Protocol.BAG.equals(command)) {
            updateBag(parts.length > 1 ? parts[1] : "");
            if ("shop".equals(currentPage)) {
                showShopPage();
            }
        } else if (Protocol.GOLD.equals(command)) {
            gold = Integer.parseInt(parts[1]);
            updateGold();
            if ("shop".equals(currentPage)) {
                showShopPage();
            }
        } else if (Protocol.TEAM.equals(command)) {
            lastTeamParts = parts;
            updateTeamCard(parts);
            if (teamPanel != null && "team".equals(currentPage)) {
                teamPanel.applyTeam(parts);
            }
        } else if (Protocol.OK.equals(command)) {
            if (parts.length > 1 && Protocol.NICKNAME.equals(parts[1])) {
                if (parts.length > 3) {
                    nickname = parts[3];
                    nicknameLabel.setText(nickname);
                }
                status(parts.length > 2 ? parts[2] : "昵称已更新", Theme.SUCCESS);
            } else if (parts.length > 2) {
                status(parts[2], Theme.SUCCESS);
            }
        } else if (Protocol.ERROR.equals(command)) {
            status(parts[1], Theme.DANGER);
        }
    }

    private int wildHp;
    private int wildHpMax;

    private void showWild(String[] parts) {
        String name = parts[2];
        int level = Integer.parseInt(parts[3]);
        wildHp = Integer.parseInt(parts[4]);
        wildHpMax = Integer.parseInt(parts[5]);
        int atk = parts.length > 6 ? Integer.parseInt(parts[6]) : 0;
        int def = parts.length > 7 ? Integer.parseInt(parts[7]) : 0;
        String element = parts.length > 8 ? parts[8] : "";

        String message = name + "    属性 " + element + "    Lv." + level
                + "\nHP " + wildHp + " / " + wildHpMax
                + "    攻击 " + atk + "    防御 " + def;

        Species species = SpeciesData.findByName(name);
        ImageIcon portrait = species == null ? null
                : Assets.portrait(species.num(), species.name(), Theme.scale(120));

        overlay.showImageOptions(portrait, "遭遇野生精灵", message,
                new String[]{"进入战斗", "投球捕捉", "再找一只", "离开"},
                new OverlayDialog.ChoiceHandler() {
                    @Override
                    public void onChoice(int index) {
                        if (index == 0) {
                            connection.send(Protocol.FIGHT);
                        } else if (index == 1) {
                            captureWild();
                        } else if (index == 2) {
                            connection.send(Protocol.EXPLORE);
                        }
                    }
                });
    }

    private void captureWild() {
        final List<String> ids = new ArrayList<String>();
        final List<String> options = new ArrayList<String>();
        for (Map.Entry<String, Integer> entry : bag.entrySet()) {
            Item item = ItemCatalog.get(entry.getKey());
            if (item.isBall() && entry.getValue() > 0) {
                int chance = BattleEngine.captureChance(item.amount(), wildHp, wildHpMax);
                ids.add(entry.getKey());
                options.add(item.name() + " × " + entry.getValue() + "（成功率 " + chance + "%）");
            }
        }
        if (options.isEmpty()) {
            status("背包里没有可用的精灵球", Theme.WARNING);
            return;
        }
        overlay.showList("选择精灵球", "选择要使用的精灵球", options.toArray(new String[0]),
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

    private void showChallenge(String[] parts) {
        final String challenger = parts[1];
        overlay.showOptions("挑战",
                parts[2] + " 向你发起挑战，是否接受？",
                new String[]{"接受", "拒绝"},
                new OverlayDialog.ChoiceHandler() {
                    @Override
                    public void onChoice(int index) {
                        if (index == 0) {
                            connection.send(Protocol.join(Protocol.ACCEPT, challenger));
                        } else {
                            connection.send(Protocol.join(Protocol.DECLINE, challenger));
                        }
                    }
                });
    }

    private void openBattle(String[] parts) {
        overlay.dismiss();
        battlePanel = new BattlePanel(connection, parts, this, overlay, bag);
        showBattlePage(battlePanel);
    }

    private void challengeSelected() {
        if (area == 0) {
            status("主城里不能发起挑战", Theme.WARNING);
            return;
        }
        PlayerEntry selected = playerList.getSelectedValue();
        if (selected == null) {
            status("请先选择一名玩家", Theme.WARNING);
            return;
        }
        if (selected.account.equals(account)) {
            status("不能挑战自己", Theme.WARNING);
            return;
        }
        connection.send(Protocol.join(Protocol.CHALLENGE, selected.account));
    }

    private void openShop() {
        if (area != 0) {
            status("请先回到主城再打开商店", Theme.WARNING);
            return;
        }
        showShopPage();
    }

    private void openTeam() {
        showTeamPage();
    }

    private void renameNickname() {
        overlay.prompt("修改昵称", "新的昵称（1-29 位）", nickname,
                new OverlayDialog.PromptHandler() {
                    @Override
                    public void onInput(String text) {
                        if (text == null) {
                            return;
                        }
                        if (text.isEmpty() || text.length() > 29) {
                            status("昵称需要 1-29 位", Theme.DANGER);
                            return;
                        }
                        connection.send(Protocol.join(Protocol.NICKNAME, text));
                    }
                });
    }

    private void logout() {
        overlay.dismiss();
        connection.send(Protocol.LOGOUT);
        connection.close();
        dispose();
        LoginFrame login = new LoginFrame();
        login.setVisible(true);
    }

    // 状态更新


    private void updateGold() {
        goldLabel.setText("金币 " + gold);
    }

    private void updateAreaButtons() {
        areaLabel.setText("当前区域：" + SpeciesData.areaName(area));
        for (int i = 0; i <= 5; i++) {
            if (areaButtons[i] == null) {
                continue;
            }
            areaButtons[i].setBackground(i == area ? Theme.ACCENT : Theme.CARD);
            areaButtons[i].setForeground(i == area ? Color.WHITE : Theme.TEXT);
        }
    }

    private void updateBag(String text) {
        bag.clear();
        if (text != null && !text.isEmpty()) {
            for (String entry : text.split(",")) {
                String[] fields = entry.split(":");
                bag.put(fields[0], Integer.parseInt(fields[1]));
            }
        }

        bagModel.clear();
        for (Item item : ItemCatalog.all()) {
            Integer count = bag.get(item.id());
            if (count != null && count > 0) {
                bagModel.addElement(new BagEntry(item, count));
            }
        }
    }

    private void updateTeamCard(String[] parts) {
        String[] slots = parts.length > 1 ? parts[1].split(";", -1) : new String[0];
        for (int i = 0; i < teamLabels.length; i++) {
            if (i < slots.length && !slots[i].isEmpty()) {
                String[] fields = slots[i].split(":");
                int speciesNum = Integer.parseInt(fields[1]);
                String name;
                ImageIcon icon = null;
                try {
                    Species species = SpeciesData.get(speciesNum);
                    name = species.name();
                    icon = Assets.speciesIcon(speciesNum, name, Theme.scale(22));
                } catch (RuntimeException e) {
                    name = "精灵 " + fields[1];
                }
                teamLabels[i].setText((i + 1) + ". #" + fields[0] + "  " + name + "  Lv." + fields[2]);
                teamLabels[i].setIcon(icon);
                teamLabels[i].setForeground(Theme.TEXT);
            } else {
                teamLabels[i].setText((i + 1) + ". —— 空 ——");
                teamLabels[i].setIcon(null);
                teamLabels[i].setForeground(Theme.MUTED);
            }
        }
    }

    private void removePlayer(String targetAccount) {
        for (int i = 0; i < playerModel.size(); i++) {
            if (playerModel.get(i).account.equals(targetAccount)) {
                playerModel.remove(i);
                return;
            }
        }
    }

    private void status(String text, Color color) {
        statusLabel.setText(text);
        statusLabel.setForeground(color);
    }

    void showStatus(String text, Color color) {
        status(text, color);
    }

    // 列表项

    private static final class BagEntry {
        final Item item;
        final int count;

        BagEntry(Item item, int count) {
            this.item = item;
            this.count = count;
        }

        @Override
        public String toString() {
            return item.name() + "  × " + count;
        }
    }

    private static final class PlayerEntry {
        final String account;
        final String nickname;
        final int level;

        PlayerEntry(String account, String nickname, int level) {
            this.account = account;
            this.nickname = nickname;
            this.level = level;
        }

        @Override
        public String toString() {
            return nickname + "  Lv." + level + "   (" + account + ")";
        }
    }
}
