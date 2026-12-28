package client;

import common.Protocol;
import common.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class LoginFrame extends JFrame {

    private final ClientConnection connection = new ClientConnection();

    private final JTextField hostField = new JTextField("127.0.0.1");
    private final JTextField portField = new JTextField("8888");
    private final JTextField accountField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final JTextField nicknameField = new JTextField();
    private final JLabel statusLabel = new JLabel(" ", SwingConstants.CENTER);

    public LoginFrame() {
        setTitle("芋圆物语 · 登录");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(Theme.scale(460), Theme.scale(480));
        setLocationRelativeTo(null);
        setResizable(false);
        getContentPane().setBackground(Theme.BG);
        setLayout(new BorderLayout());

        add(buildHeader(), BorderLayout.NORTH);
        add(buildForm(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                connection.close();
                System.exit(0);
            }
        });
    }

    private JPanel buildHeader() {
        JPanel panel = new JPanel();
        panel.setBackground(Theme.BG);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(28), Theme.scale(20), Theme.scale(12), Theme.scale(20)));

        JLabel title = new JLabel("芋圆物语 · 精灵对战", SwingConstants.CENTER);
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);
        title.setAlignmentX(CENTER_ALIGNMENT);

        JLabel subtitle = new JLabel("局域网多人对战", SwingConstants.CENTER);
        subtitle.setFont(Theme.FONT_SMALL);
        subtitle.setForeground(Theme.MUTED);
        subtitle.setAlignmentX(CENTER_ALIGNMENT);

        panel.add(title);
        panel.add(Box.createVerticalStrut(Theme.scale(4)));
        panel.add(subtitle);
        return panel;
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.setBackground(Theme.PANEL);
        form.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(20), Theme.scale(28), Theme.scale(12), Theme.scale(28)));

        form.add(label("服务器"));
        form.add(style(hostField));
        form.add(label("端口"));
        form.add(style(portField));
        form.add(label("账号"));
        form.add(style(accountField));
        form.add(label("密码"));
        form.add(style(passwordField));
        form.add(label("昵称（注册用）"));
        form.add(style(nicknameField));

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(Theme.BG);
        wrapper.setBorder(BorderFactory.createEmptyBorder(
                0, Theme.scale(28), 0, Theme.scale(28)));
        wrapper.add(form, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel buildFooter() {
        JPanel panel = new JPanel();
        panel.setBackground(Theme.BG);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        statusLabel.setFont(Theme.FONT_SMALL);
        statusLabel.setForeground(Theme.MUTED);
        statusLabel.setAlignmentX(CENTER_ALIGNMENT);

        JPanel buttons = new JPanel();
        buttons.setBackground(Theme.BG);
        buttons.setBorder(BorderFactory.createEmptyBorder(
                0, 0, Theme.scale(24), 0));

        JButton login = button("登录", true);
        JButton register = button("注册", false);
        login.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                login();
            }
        });
        register.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                register();
            }
        });
        buttons.add(login);
        buttons.add(register);

        panel.add(statusLabel);
        panel.add(buttons);
        return panel;
    }

    private JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT);
        label.setForeground(Theme.MUTED);
        return label;
    }

    private JTextField style(JTextField field) {
        field.setFont(Theme.FONT);
        field.setBackground(Theme.CARD);
        field.setForeground(Theme.TEXT);
        field.setCaretColor(Theme.TEXT);
        field.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(6), Theme.scale(8), Theme.scale(6), Theme.scale(8)));
        return field;
    }

    private JButton button(String text, boolean primary) {
        JButton button = new JButton(text);
        button.setFont(Theme.FONT_BOLD);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(8), Theme.scale(22), Theme.scale(8), Theme.scale(22)));
        button.setBackground(primary ? Theme.ACCENT : Theme.CARD);
        button.setForeground(primary ? Color.WHITE : Theme.TEXT);
        return button;
    }

    // 行为

    private void login() {
        String account = accountField.getText().trim();
        String password = new String(passwordField.getPassword());
        if (account.isEmpty() || password.isEmpty()) {
            status("请输入账号和密码", Theme.DANGER);
            return;
        }
        if (!ensureConnected()) {
            return;
        }
        connection.send(Protocol.join(Protocol.LOGIN, account, password));
        status("正在登录...", Theme.MUTED);
    }

    private void register() {
        String account = accountField.getText().trim();
        String password = new String(passwordField.getPassword());
        String nickname = nicknameField.getText().trim();
        if (account.isEmpty() || password.isEmpty() || nickname.isEmpty()) {
            status("注册需要账号、密码和昵称", Theme.DANGER);
            return;
        }
        if (!ensureConnected()) {
            return;
        }
        connection.send(Protocol.join(Protocol.REGISTER, account, password, nickname));
        status("正在注册...", Theme.MUTED);
    }

    private boolean ensureConnected() {
        if (connection.isConnected()) {
            return true;
        }
        String host = hostField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            status("端口必须是数字", Theme.DANGER);
            return false;
        }
        try {
            connection.connect(host, port);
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
            return true;
        } catch (Exception e) {
            status("连接失败：" + e.getMessage(), Theme.DANGER);
            return false;
        }
    }

    private void handleMessage(String line) {
        String[] parts = line.split(Protocol.SPLIT);
        if (Protocol.OK.equals(parts[0])) {
            if ("LOGIN".equals(parts[1])) {
                String nickname = parts[2];
                int gold = Integer.parseInt(parts[3]);
                int area = Integer.parseInt(parts[4]);
                openWorld(accountField.getText().trim(), nickname, gold, area);
            } else if ("REGISTER".equals(parts[1])) {
                status("注册成功，请登录", Theme.SUCCESS);
            }
        } else if (Protocol.ERROR.equals(parts[0])) {
            status(parts[1], Theme.DANGER);
        }
    }

    private void openWorld(String account, String nickname, int gold, int area) {
        WorldFrame world = new WorldFrame(connection, account, nickname, gold, area);
        world.setVisible(true);
        dispose();
    }

    private void status(String text, Color color) {
        statusLabel.setText(text);
        statusLabel.setForeground(color);
    }
}
