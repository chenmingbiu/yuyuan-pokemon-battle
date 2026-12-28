package server;

import common.ui.Theme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

public class ServerFrame extends JFrame {

    private final ServerController controller = new ServerController();

    private final JTextField portField = new JTextField("8888");
    private final JLabel stateLabel = new JLabel("已停止");
    private final JLabel addressLabel = new JLabel(" ");
    private final JLabel onlineLabel = new JLabel("在线玩家：0");
    private final JTextArea logArea = new JTextArea();
    private final JButton startButton = new JButton("启动服务器");
    private final JButton stopButton = new JButton("停止服务器");

    public ServerFrame() {
        setTitle("芋圆物语 · 服务器");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(Theme.scale(880), Theme.scale(620));
        setLocationRelativeTo(null);
        getContentPane().setBackground(Theme.BG);
        setLayout(new BorderLayout());

        add(buildHeader(), BorderLayout.NORTH);
        add(buildBody(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        controller.setListener(new ServerController.Listener() {
            @Override
            public void onLog(final String message) {
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        appendLog(message);
                    }
                });
            }
        });

        String addresses = localAddresses();
        addressLabel.setText(addresses);
        addressLabel.setToolTipText("客户端在「服务器」一栏填写这个地址");
        appendLog("请确认端口后点击「启动服务器」");
        appendLog("客户端填写地址：" + addresses + "，端口与本窗口一致");

        Timer timer = new Timer(1000, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                onlineLabel.setText("在线玩家：" + controller.onlineCount());
            }
        });
        timer.start();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                controller.stop();
                dispose();
                System.exit(0);
            }
        });

        updateButtons();
    }

    // 布局

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.PANEL);
        header.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(14), Theme.scale(20), Theme.scale(14), Theme.scale(20)));

        JLabel title = new JLabel("芋圆物语 · 服务器");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT);

        stateLabel.setFont(Theme.FONT_BOLD);
        stateLabel.setForeground(Theme.MUTED);

        header.add(title, BorderLayout.WEST);
        header.add(stateLabel, BorderLayout.EAST);
        return header;
    }

    private JPanel buildBody() {
        JPanel panel = new JPanel(new BorderLayout(0, Theme.scale(10)));
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(12), Theme.scale(18), 0, Theme.scale(18)));
        panel.add(buildConfig(), BorderLayout.NORTH);
        panel.add(buildLog(), BorderLayout.CENTER);
        return panel;
    }

    private JPanel buildConfig() {
        JPanel card = new JPanel(new GridLayout(0, 1, 0, Theme.scale(8)));
        card.setBackground(Theme.CARD);
        card.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(12), Theme.scale(18), Theme.scale(12), Theme.scale(18)));

        portField.setFont(Theme.FONT);
        portField.setBackground(Theme.PANEL);
        portField.setForeground(Theme.TEXT);
        portField.setCaretColor(Theme.TEXT);
        portField.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(6), Theme.scale(10), Theme.scale(6), Theme.scale(10)));

        addressLabel.setFont(Theme.FONT_SMALL);
        addressLabel.setForeground(Theme.SUCCESS);

        onlineLabel.setFont(Theme.FONT_BOLD);
        onlineLabel.setForeground(Theme.TEXT);

        card.add(configRow("监听端口", portField));
        card.add(configRow("本机局域网地址", addressLabel));
        card.add(configRow("在线情况", onlineLabel));
        return card;
    }

    private JPanel configRow(String labelText, JComponent value) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.scale(10), 0));
        row.setBackground(Theme.CARD);

        JLabel label = new JLabel(labelText);
        label.setFont(Theme.FONT);
        label.setForeground(Theme.MUTED);
        label.setPreferredSize(new Dimension(Theme.scale(150), Theme.scale(30)));

        row.add(label);
        row.add(value);
        return row;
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
        scroll.setBorder(BorderFactory.createLineBorder(Theme.CARD));
        return scroll;
    }

    private JPanel buildFooter() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.scale(10), Theme.scale(8)));
        panel.setBackground(Theme.BG);
        panel.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(4), Theme.scale(14), Theme.scale(10), Theme.scale(14)));

        styleButton(startButton, true);
        styleButton(stopButton, false);

        startButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                startServer();
            }
        });
        stopButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                controller.stop();
                updateButtons();
            }
        });

        panel.add(startButton);
        panel.add(stopButton);
        return panel;
    }

    private void styleButton(JButton button, boolean primary) {
        button.setFont(Theme.FONT_BOLD);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setBorderPainted(false);
        button.setBackground(primary ? Theme.ACCENT : Theme.CARD);
        button.setForeground(primary ? Color.WHITE : Theme.TEXT);
        button.setBorder(BorderFactory.createEmptyBorder(
                Theme.scale(8), Theme.scale(22), Theme.scale(8), Theme.scale(22)));
    }

    // 行为

    private void startServer() {
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            appendLog("端口必须是数字");
            return;
        }
        if (port < 1 || port > 65535) {
            appendLog("端口范围是 1 - 65535");
            return;
        }

        boolean ok = controller.start(port);
        updateButtons();
        if (!ok) {
            stateLabel.setText("启动失败");
            stateLabel.setForeground(Theme.DANGER);
            appendLog("提示：端口可能已被占用，可以换一个端口重试，或先关闭占用该端口的程序");
        }
    }

    private void updateButtons() {
        boolean running = controller.isRunning();
        startButton.setEnabled(!running);
        stopButton.setEnabled(running);
        portField.setEnabled(!running);
        if (running) {
            stateLabel.setText("运行中");
            stateLabel.setForeground(Theme.SUCCESS);
        } else {
            stateLabel.setText("已停止");
            stateLabel.setForeground(Theme.MUTED);
        }
    }

    private void appendLog(String text) {
        logArea.append(text + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private String localAddresses() {
        StringBuilder builder = new StringBuilder();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface nic = interfaces.nextElement();
                if (!nic.isUp() || nic.isLoopback()) {
                    continue;
                }
                for (InterfaceAddress address : nic.getInterfaceAddresses()) {
                    InetAddress ip = address.getAddress();
                    if (ip instanceof Inet4Address) {
                        if (builder.length() > 0) {
                            builder.append("   ");
                        }
                        builder.append(ip.getHostAddress());
                    }
                }
            }
        } catch (Exception e) {
        }
        return builder.length() == 0 ? "127.0.0.1" : builder.toString();
    }
}
