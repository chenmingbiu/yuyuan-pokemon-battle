package client;

import common.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridBagLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class OverlayDialog extends JPanel {

    public interface ChoiceHandler {
        void onChoice(int index);
    }

    public interface PromptHandler {
        void onInput(String text);
    }

    private final JLabel titleLabel = new JLabel();
    private final JLabel portraitLabel = new JLabel();
    private final JTextArea messageArea = new JTextArea();
    private final DefaultListModel<String> listModel = new DefaultListModel<String>();
    private final JList<String> itemList = new JList<String>(listModel);
    private final JScrollPane listScroll;
    private final JTextField inputField = new JTextField();
    private final JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.scale(10), 0));
    private ChoiceHandler handler;
    private PromptHandler promptHandler;
    private ImageIcon nextPortrait;

    public OverlayDialog(JFrame owner) {
        setOpaque(false);
        setLayout(new GridBagLayout());

        JPanel card = new JPanel(new BorderLayout(0, Theme.scale(10)));
        card.setBackground(Theme.CARD);
        card.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(20), Theme.scale(24), Theme.scale(18), Theme.scale(24)));
        card.setPreferredSize(new Dimension(Theme.scale(560), Theme.scale(300)));

        titleLabel.setFont(Theme.FONT_SUBTITLE);
        titleLabel.setForeground(Theme.TEXT);

        messageArea.setEditable(false);
        messageArea.setOpaque(false);
        messageArea.setFont(Theme.FONT);
        messageArea.setForeground(Theme.TEXT);
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        messageArea.setFocusable(false);
        messageArea.setRows(2);
        messageArea.setMaximumSize(new Dimension(Integer.MAX_VALUE, Theme.scale(96)));

        itemList.setFont(Theme.FONT);
        itemList.setBackground(Theme.PANEL);
        itemList.setForeground(Theme.TEXT);
        itemList.setSelectionBackground(Theme.ACCENT);
        itemList.setSelectionForeground(Color.WHITE);
        itemList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        listScroll = new JScrollPane(itemList);
        listScroll.setBorder(BorderFactory.createLineBorder(Theme.PANEL));
        listScroll.setOpaque(false);
        listScroll.getViewport().setBackground(Theme.PANEL);
        itemList.setBorder(null);
        Theme.styleScrollBar(listScroll.getVerticalScrollBar());
        listScroll.setVisible(false);
        listScroll.setPreferredSize(new Dimension(Theme.scale(400), Theme.scale(140)));
        listScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, Theme.scale(140)));

        inputField.setFont(Theme.FONT);
        inputField.setBackground(Theme.PANEL);
        inputField.setForeground(Theme.TEXT);
        inputField.setCaretColor(Theme.TEXT);
        inputField.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(6), Theme.scale(10), Theme.scale(6), Theme.scale(10)));
        inputField.setVisible(false);
        inputField.setMaximumSize(new Dimension(Integer.MAX_VALUE, Theme.scale(36)));

        portraitLabel.setHorizontalAlignment(JLabel.CENTER);
        portraitLabel.setAlignmentX(CENTER_ALIGNMENT);
        portraitLabel.setVisible(false);

        JPanel center = new JPanel();
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.setOpaque(false);
        center.add(portraitLabel);
        center.add(messageArea);
        center.add(Box.createVerticalStrut(Theme.scale(8)));
        center.add(listScroll);
        center.add(Box.createVerticalStrut(Theme.scale(8)));
        center.add(inputField);

        buttonPanel.setOpaque(false);

        card.add(titleLabel, BorderLayout.NORTH);
        card.add(center, BorderLayout.CENTER);
        card.add(buttonPanel, BorderLayout.SOUTH);

        add(card);
        owner.getRootPane().setGlassPane(this);
    }

    public void showMessage(String title, String message, String buttonText) {
        showMessage(title, message, buttonText, null);
    }

    public void showMessage(String title, String message, String buttonText, ChoiceHandler onClose) {
        present(title, message, new String[]{buttonText}, null, onClose, false);
    }

    public void showOptions(String title, String message, String[] options, ChoiceHandler choice) {
        present(title, message, options, null, choice, false);
    }

    public void showList(String title, String message, String[] items, ChoiceHandler choice) {
        present(title, message, new String[]{"确定", "取消"}, items, choice, false);
    }

    public void showInfo(String title, String message, String[] items) {
        present(title, message, new String[]{"关闭"}, items, null, true);
    }

    public void showImageOptions(ImageIcon image, String title, String message,
                                 String[] options, ChoiceHandler choice) {
        nextPortrait = image;
        present(title, message, options, null, choice, false);
    }

    public void prompt(String title, String message, String defaultValue, PromptHandler handler) {
        this.handler = null;
        this.promptHandler = handler;
        titleLabel.setText(title);
        messageArea.setText(message);
        messageArea.setCaretPosition(0);
        listScroll.setVisible(false);

        inputField.setText(defaultValue == null ? "" : defaultValue);
        inputField.setVisible(true);

        buttonPanel.removeAll();
        JButton cancel = button("取消", false);
        cancel.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                finishPrompt(null);
            }
        });
        JButton ok = button("确定", true);
        ok.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                finishPrompt(inputField.getText().trim());
            }
        });
        buttonPanel.add(cancel);
        buttonPanel.add(ok);

        revalidate();
        repaint();
        setVisible(true);
        inputField.requestFocusInWindow();
        inputField.selectAll();
    }

    public void dismiss() {
        handler = null;
        promptHandler = null;
        inputField.setVisible(false);
        setVisible(false);
    }

    private void present(String title, String message, String[] options, String[] items,
                         ChoiceHandler choice, boolean infoMode) {
        this.handler = choice;
        this.promptHandler = null;
        inputField.setVisible(false);
        portraitLabel.setIcon(nextPortrait);
        portraitLabel.setVisible(nextPortrait != null);
        nextPortrait = null;
        titleLabel.setText(title);
        messageArea.setText(message);
        messageArea.setCaretPosition(0);

        boolean hasList = items != null;
        listScroll.setVisible(hasList);
        if (hasList) {
            listModel.clear();
            for (String item : items) {
                listModel.addElement(item);
            }
            if (!listModel.isEmpty()) {
                itemList.setSelectedIndex(0);
            }
        }

        buttonPanel.removeAll();
        if (hasList && infoMode) {
            JButton close = button(options[0], true);
            close.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    finish(-1);
                }
            });
            buttonPanel.add(close);
        } else if (hasList) {
            JButton cancel = button("取消", false);
            cancel.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    finish(-1);
                }
            });
            JButton ok = button("确定", true);
            ok.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    int index = itemList.getSelectedIndex();
                    if (index >= 0) {
                        finish(index);
                    }
                }
            });
            buttonPanel.add(cancel);
            buttonPanel.add(ok);
        } else {
            for (int i = 0; i < options.length; i++) {
                final int index = i;
                JButton option = button(options[i], i == 0);
                option.addActionListener(new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        finish(index);
                    }
                });
                buttonPanel.add(option);
            }
        }

        revalidate();
        repaint();
        setVisible(true);
    }

    private void finish(int index) {
        ChoiceHandler current = handler;
        handler = null;
        setVisible(false);
        if (current != null) {
            current.onChoice(index);
        }
    }

    private void finishPrompt(String text) {
        PromptHandler current = promptHandler;
        promptHandler = null;
        inputField.setVisible(false);
        setVisible(false);
        if (current != null) {
            current.onInput(text);
        }
    }

    private JButton button(String text, boolean primary) {
        JButton button = new JButton(text);
        button.setFont(Theme.FONT_BOLD);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setBorderPainted(false);
        button.setBackground(primary ? Theme.ACCENT : Theme.CARD_HOVER);
        button.setForeground(primary ? Color.WHITE : Theme.TEXT);
        button.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(8), Theme.scale(20), Theme.scale(8), Theme.scale(20)));
        return button;
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(new Color(0, 0, 0, 140));
        g.fillRect(0, 0, getWidth(), getHeight());
        super.paintComponent(g);
    }
}
