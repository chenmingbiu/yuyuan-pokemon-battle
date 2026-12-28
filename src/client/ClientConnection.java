package client;

import javax.swing.SwingUtilities;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ClientConnection {

    public interface MessageHandler {
        void onMessage(String line);
    }

    public interface DisconnectHandler {
        void onDisconnect();
    }

    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private volatile MessageHandler handler;
    private volatile DisconnectHandler disconnectHandler;
    private volatile boolean running;
    private Thread readThread;

    public void connect(String host, int port) throws IOException {
        socket = new Socket(host, port);
        socket.setTcpNoDelay(true);
        reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        running = true;
        readThread = new Thread(new Runnable() {
            @Override
            public void run() {
                readLoop();
            }
        }, "client-reader");
        readThread.setDaemon(true);
        readThread.start();
    }

    private void readLoop() {
        try {
            String line;
            while (running && (line = reader.readLine()) != null) {
                final String message = line;
                final MessageHandler current = handler;
                if (current != null) {
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            current.onMessage(message);
                        }
                    });
                }
            }
        } catch (IOException e) {
        } finally {
            running = false;
            final DisconnectHandler current = disconnectHandler;
            if (current != null) {
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        current.onDisconnect();
                    }
                });
            }
        }
    }

    public synchronized void send(String message) {
        if (writer != null && !socket.isClosed()) {
            writer.println(message);
        }
    }

    public void setHandler(MessageHandler handler) {
        this.handler = handler;
    }

    public void setDisconnectHandler(DisconnectHandler handler) {
        this.disconnectHandler = handler;
    }

    public boolean isConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }

    public void close() {
        running = false;
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }
}
