package org.dai.wordltui;

import java.util.concurrent.Callable;

import org.dai.wordltui.client.WordleClient;
import org.dai.wordltui.server.WordleServer;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "wordlTUI", mixinStandardHelpOptions = true, version = "wordlTUI 1.0", description = "Play Wordle in your terminle", subcommands = {
        Main.Client.class, Main.Server.class })
public class Main implements Runnable {

    /**
     * The default port for the application.
     */
    private final static int DEFAULT_PORT = 42069;

    @Override
    public void run() {
        // Invoked when no subcommand is given: show usage instead of doing nothing.
        new CommandLine(this).usage(System.out);
    }

    @Command(name = "client", mixinStandardHelpOptions = true, version = "wordlTUI 1.0", description = "Launches a client for wordlTUI")
    static class Client implements Callable<Integer> {

        @Option(names = { "-p", "--port" }, description = "The port to send a connection request to.")
        private int port = DEFAULT_PORT;

        @Option(names = { "-h", "--host" }, description = "The host name or address to connect to.")
        private String host = "localhost";

        @Override
        public Integer call() throws Exception {
            System.out.println("Connecting to '" + host + "' on port " + port);
            new WordleClient().openConnection(host, port);
            return 0;
        }
    }

    @Command(name = "server", mixinStandardHelpOptions = true, version = "wordlTUI 1.0", description = "Launches a wordlTUI server")
    static class Server implements Callable<Integer> {

        @Option(names = { "-p", "--port" }, description = "The port to listen for connections on.")
        private int port = DEFAULT_PORT;

        @Override
        public Integer call() throws Exception {
            System.out.println("Listening on port " + port);
            WordleServer s = new WordleServer();
            s.openConnection(port, 10);
            return 0;
        }
    }

    public static void main(String... args) {
        int exitCode = new CommandLine(new Main()).execute(args);
        System.exit(exitCode);
    }
}