package server;

import javax.swing.SwingUtilities;

public final class ServerMain {

    public static final int DEFAULT_PORT = 8888;

    private ServerMain() {
    }

    public static void main(String[] args) {
        if (args.length > 0) {
            runConsole(Integer.parseInt(args[0]));
            return;
        }
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                new ServerFrame().setVisible(true);
            }
        });
    }

    private static void runConsole(int port) {
        final ServerController controller = new ServerController();
        if (!controller.start(port)) {
            System.exit(1);
        }
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                controller.stop();
            }
        }));

        while (true) {
            try {
                Thread.sleep(60000L);
            } catch (InterruptedException e) {
                return;
            }
        }
    }
}
