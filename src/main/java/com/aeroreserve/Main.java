package com.aeroreserve;

import com.aeroreserve.ui.LoginFrame;
import com.aeroreserve.ui.Theme;
import com.aeroreserve.web.WebServer;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;

/**
 * Application entry point.
 *
 * <p>Java 17+, Swing and SQLite. Run the packaged jar with no arguments for the desktop UI,
 * with {@code --web} for the browser console on port 8085, or with {@code --smoke-test} to verify
 * the database and booking workflow from the console.</p>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        if (Arrays.stream(args).anyMatch("--smoke-test"::equalsIgnoreCase)) {
            System.exit(new SmokeTest().run());
        }
        if (Arrays.stream(args).anyMatch("--help"::equalsIgnoreCase)) {
            printHelp();
            return;
        }
        if (webRequested(args)) {
            startWeb(args);
            return;
        }

        Theme.install();
        SwingUtilities.invokeLater(() -> {
            try {
                AppContext context = Bootstrap.initialize();
                LoginFrame.showLogin(context);
            } catch (Throwable error) {
                error.printStackTrace();
                JOptionPane.showMessageDialog(null,
                        "AeroReserve could not start:\n" + error.getMessage()
                                + "\n\nCheck that the application folder is writable.",
                        "AeroReserve", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    private static boolean webRequested(String[] args) {
        return Arrays.stream(args).anyMatch(argument ->
                "--web".equalsIgnoreCase(argument)
                        || "--server".equalsIgnoreCase(argument)
                        || argument.toLowerCase().startsWith("--port"));
    }

    private static void startWeb(String[] args) {
        int port = port(args);
        try {
            AppContext context = Bootstrap.initialize();
            WebServer server = WebServer.start(context, port);
            Runtime.getRuntime().addShutdownHook(new Thread(server::stop, "aeroreserve-web-shutdown"));
            System.out.println();
            System.out.println("AeroReserve web console: " + server.url());
            System.out.println("Demo passenger: demo@aeroreserve.com / User@123");
            System.out.println("Administrator:  admin@aeroreserve.com / Admin@123");
            System.out.println("Press Ctrl+C to stop the server.");
            new CountDownLatch(1).await();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (Exception error) {
            System.err.println("AeroReserve web server could not start: " + error.getMessage());
            System.err.println("If port " + port + " is busy, run: java -jar aeroreserve.jar --web --port 8086");
            System.exit(1);
        }
    }

    private static int port(String[] args) {
        for (int i = 0; i < args.length; i++) {
            String argument = args[i];
            if (argument.equalsIgnoreCase("--port") && i + 1 < args.length) {
                return parsePort(args[i + 1]);
            }
            if (argument.toLowerCase().startsWith("--port=")) {
                return parsePort(argument.substring("--port=".length()));
            }
        }
        return 8085;
    }

    private static int parsePort(String value) {
        try {
            int port = Integer.parseInt(value);
            if (port < 1 || port > 65535) {
                throw new NumberFormatException();
            }
            return port;
        } catch (NumberFormatException error) {
            System.err.println("Invalid port: " + value + ". Using 8085.");
            return 8085;
        }
    }

    private static void printHelp() {
        System.out.println("AeroReserve " + com.aeroreserve.config.AppConfig.version());
        System.out.println("  java -jar aeroreserve.jar                     Launch the desktop UI");
        System.out.println("  java -jar aeroreserve.jar --web               Browser console on http://localhost:8085");
        System.out.println("  java -jar aeroreserve.jar --web --port 8086   Browser console on another port");
        System.out.println("  java -jar aeroreserve.jar --smoke-test        Run a console workflow check");
    }
}
