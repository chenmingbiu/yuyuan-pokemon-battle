package server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ServerController {

    public interface Listener {
        void onLog(String message);
    }

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final List<ClientHandler> handlers = new CopyOnWriteArrayList<ClientHandler>();

    private ServerSocket serverSocket;
    private Thread acceptThread;
    private AccountStore accountStore;
    private WorldState world;
    private BattleManager battleManager;
    private volatile boolean running;
    private Listener listener;

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public synchronized boolean start(int port) {
        if (running) {
            log("服务器已经在运行中");
            return false;
        }
        try {
            serverSocket = new ServerSocket(port);
        } catch (IOException e) {
            log("端口 " + port + " 启动失败：" + e.getMessage());
            return false;
        }

        accountStore = new AccountStore(Paths.get("data", "accounts"));
        world = new WorldState();
        battleManager = new BattleManager(world, accountStore);
        battleManager.setServer(this);
        running = true;

        acceptThread = new Thread(new Runnable() {
            @Override
            public void run() {
                acceptLoop();
            }
        }, "server-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();

        log("服务器已启动，端口 " + port + "，等待客户端连接...");
        return true;
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                log("新连接：" + socket.getRemoteSocketAddress());
                ClientHandler handler = new ClientHandler(socket, world, accountStore, battleManager, this);
                handlers.add(handler);
                Thread thread = new Thread(handler, "client-" + socket.getRemoteSocketAddress());
                thread.setDaemon(true);
                thread.start();
            } catch (IOException e) {
                if (running) {
                    log("接受连接失败：" + e.getMessage());
                }
            }
        }
    }

    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        try {
            serverSocket.close();
        } catch (IOException ignored) {
        }
        for (ClientHandler handler : handlers) {
            handler.disconnect();
        }
        handlers.clear();
        if (battleManager != null) {
            battleManager.shutdown();
        }
        log("服务器已停止");
    }

    public boolean isRunning() {
        return running;
    }

    public int onlineCount() {
        WorldState snapshot = world;
        return snapshot == null ? 0 : snapshot.onlineCount();
    }

    void log(String message) {
        String line = "[" + LocalDateTime.now().format(TIME_FORMAT) + "] " + message;
        Listener current = listener;
        if (current != null) {
            current.onLog(line);
        } else {
            System.out.println(line);
        }
    }
}
