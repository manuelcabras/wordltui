package org.dai.wordltui.client;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.dai.wordltui.common.ErrorCode;

public class WordleClient {

    private static final String INPUT_PROMPT = "\u0000";

    /**
     * Constructs a client instance.
     */
    public WordleClient() {
    }

    public void openConnection(String host, int num_port) throws IOException {
        try (Socket socket = new Socket(host, num_port);
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                BufferedWriter out = new BufferedWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
                BufferedReader commands = new BufferedReader(
                        new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String welcome = in.readLine();
            if (welcome == null) {
                throw new IOException("[Client] Server closed the connection before sending its welcome message");
            }
            System.out.println(welcome);

            String usernamePrompt = in.readLine();
            if (usernamePrompt == null) {
                throw new IOException("[Client] Server closed the connection before requesting a username");
            }
            System.out.println(usernamePrompt);

            String username;
            while (true) {
                System.out.print("> ");
                System.out.flush();
                username = commands.readLine();
                if (username == null) {
                    return;
                }
                if (!username.isBlank()) {
                    out.write(username);
                    out.newLine();
                    out.flush();

                    String usernameResponse = in.readLine();
                    if (usernameResponse == null) {
                        throw new IOException("[Client] Server closed the connection while validating the username");
                    }
                    if (usernameResponse.equals("Username accepted")) {
                        break;
                    }
                    System.out.println(ErrorCode.translate(usernameResponse));
                } else {
                    System.out.println("Username cannot be empty.");
                }
            }
            System.out.println("Type HELP for commands or PLAY to begin a game of Wordle.");

            Thread outputThread = new Thread(() -> {
                try {
                    String output;
                    while ((output = in.readLine()) != null) {
                        if (output.equals(INPUT_PROMPT)) {
                            System.out.print("> ");
                            System.out.flush();
                        } else {
                            System.out.println(ErrorCode.translate(output));
                        }
                    }
                } catch (IOException e) {
                    System.err.println(
                            "[Client] Connexion failed abruptly while reading server output: " + e.getMessage());
                }
            }, "wordltui-server-output");
            outputThread.setDaemon(true); // from https://www.geeksforgeeks.org/java/daemon-thread-java/
            outputThread.start();

            String input;
            while (true) {
                input = commands.readLine();
                if (input == null || input.equals("QUIT")) {
                    out.write("QUIT");
                    out.newLine();
                    out.flush();
                    break;
                }
                if (input.isBlank()) {
                    System.out.print("> ");
                    System.out.flush();
                    continue;
                }

                out.write(input);
                out.newLine();
                out.flush();
            }

            // Close connection without throwing IOException
            try {
                outputThread.join(); // pauses main thread until the end of readLine()
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("[Client] Interrupted while waiting for the server to close the connection", e);
            }
        } catch (IOException e) {
            throw new IOException("[Client] Connexion failed abruptly, " + e.getMessage());
        }
    }

}
