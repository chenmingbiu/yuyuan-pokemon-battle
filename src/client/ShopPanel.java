package client;

import common.Protocol;
import common.model.Item;
import common.model.ItemCatalog;
import common.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Map;

public class ShopPanel extends JPanel {

    private final WorldFrame world;
    private final ClientConnection connection;
    private final JLabel goldLabel = new JLabel();
    private final JLabel descriptionLabel = new JLabel(" ");
    private final JLabel tipLabel = new JLabel(" ");
    private final DefaultListModel<ItemEntry> model = new DefaultListModel<ItemEntry>();
    private final JList<ItemEntry> itemList = new JList<ItemEntry>(model);
    private final JSpinner countSpinner = new JSpinner(new SpinnerNumberModel(1, 1, 99, 1));
    private int gold;

    public ShopPanel(WorldFrame world, ClientConnection connection,
                     Map<String, Integer> bag, int gold) {
        this.world = world;
        this.connection = connection;
        this.gold = gold;

        setBackground(Theme.BG);
        setLayout(new BorderLayout());

        add(buildHeader(), BorderLayout.NORTH);
        add(buildList(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        updateBag(bag);
        updateGold(gold);
    }

    // 布局

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.PANEL);
        header.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(12), Theme.scale(20), Theme.scale(12), Theme.scale(20)));

        JLabel title = new JLabel("商店");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        goldLabel.setFont(Theme.FONT_BOLD);
        goldLabel.setForeground(Theme.WARNING);

        header.add(title, BorderLayout.WEST);
        header.add(goldLabel, BorderLayout.EAST);
        return header;
    }

    private JScrollPane buildList() {
        itemList.setFont(Theme.FONT);
        itemList.setBackground(Theme.PANEL);
        itemList.setForeground(Theme.TEXT);
        itemList.setSelectionBackground(Theme.ACCENT);
        itemList.setSelectionForeground(Color.WHITE);
        itemList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        itemList.addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {
                ItemEntry entry = itemList.getSelectedValue();
                descriptionLabel.setText(entry == null ? " " : entry.item.description());
            }
        });
        itemList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean selected, boolean focus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(
                        list, value, index, selected, focus);
                if (value instanceof ItemEntry) {
                    ItemEntry entry = (ItemEntry) value;
                    ImageIcon icon = Assets.itemIcon(entry.item.id(), Theme.scale(24));
                    label.setIcon(icon);
                }
                label.setBorder(BorderFactory.createEmptyBorder(
                        Theme.scale(2), Theme.scale(6), Theme.scale(2), Theme.scale(6)));
                return label;
            }
        });

        JScrollPane scroll = new JScrollPane(itemList);
        scroll.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(10), Theme.scale(18), Theme.scale(6), Theme.scale(18)));
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(Theme.PANEL);
        itemList.setBorder(null);
        Theme.styleScrollBar(scroll.getVerticalScrollBar());
        return scroll;
    }

    private JPanel buildFooter() {
        JPanel panel = new JPanel(new BorderLayout(0, Theme.scale(6)));
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(
                0, Theme.scale(18), Theme.scale(12), Theme.scale(18)));

        descriptionLabel.setFont(Theme.FONT_SMALL);
        descriptionLabel.setForeground(Theme.MUTED);
        descriptionLabel.setBorder(BorderFactory.createEmptyBorder(0, Theme.scale(4), 0, 0));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.scale(10), 0));
        controls.setBackground(Theme.BG);

        JLabel countLabel = new JLabel("数量");
        countLabel.setFont(Theme.FONT);
        countLabel.setForeground(Theme.MUTED);

        countSpinner.setFont(Theme.FONT);
        JSpinner.DefaultEditor editor = (JSpinner.DefaultEditor) countSpinner.getEditor();
        editor.getTextField().setFont(Theme.FONT);
        editor.getTextField().setBackground(Theme.CARD);
        editor.getTextField().setForeground(Theme.TEXT);
        editor.getTextField().setCaretColor(Theme.TEXT);

        JButton buy = button("购买", true);
        buy.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                buy();
            }
        });

        JButton back = button("返回主城", false);
        back.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                world.showTownPage();
            }
        });

        controls.add(countLabel);
        controls.add(countSpinner);
        controls.add(buy);
        controls.add(back);

        tipLabel.setFont(Theme.FONT_SMALL);
        tipLabel.setForeground(Theme.MUTED);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(Theme.BG);
        bottom.add(controls, BorderLayout.WEST);
        bottom.add(tipLabel, BorderLayout.SOUTH);

        panel.add(descriptionLabel, BorderLayout.NORTH);
        panel.add(bottom, BorderLayout.CENTER);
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

    // 行为

    private void buy() {
        ItemEntry entry = itemList.getSelectedValue();
        if (entry == null) {
            tip("请先选择要购买的道具", Theme.WARNING);
            return;
        }
        int count = (Integer) countSpinner.getValue();
        int cost = entry.item.price() * count;
        if (cost > gold) {
            tip("金币不足，需要 " + cost + " 金币", Theme.DANGER);
            return;
        }
        connection.send(Protocol.join(Protocol.SHOP_BUY, entry.item.id(), String.valueOf(count)));
        tip("正在购买...", Theme.MUTED);
    }

    public void updateBag(Map<String, Integer> bag) {
        int selected = itemList.getSelectedIndex();
        model.clear();
        for (Item item : ItemCatalog.all()) {
            Integer count = bag.get(item.id());
            model.addElement(new ItemEntry(item, count == null ? 0 : count));
        }
        if (selected >= 0 && selected < model.size()) {
            itemList.setSelectedIndex(selected);
        }
    }

    public void updateGold(int gold) {
        this.gold = gold;
        goldLabel.setText("金币 " + gold);
    }

    private void tip(String text, Color color) {
        tipLabel.setText(text);
        tipLabel.setForeground(color);
    }

    // 列表项 

    private static final class ItemEntry {
        final Item item;
        final int count;

        ItemEntry(Item item, int count) {
            this.item = item;
            this.count = count;
        }

        @Override
        public String toString() {
            return item.name() + "    " + item.price() + " 金币    持有 " + count;
        }
    }
}
