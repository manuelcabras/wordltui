package org.dai.wordltui.server;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.Collections;

import org.dai.wordltui.common.ErrorCode;

public class WordleServer {

    private static final String INPUT_PROMPT = "\u0000";

    /**
     * The max attempts amount.
     */
    private final int MAX_ATTEMPTS = 6;

    /**
     * The length of words in the dictionary.
     */
    private int letterCount;

    /**
     * A collection of words to choose from.
     *
     * All words must be of the same length.
     */
    private static final ArrayList<String> dictionary = new ArrayList<String>();

    /**
     * A collection of the usernames already being used by oher clients
     */
    private static final CopyOnWriteArrayList<String> usernames = new CopyOnWriteArrayList<>();

    /*
     * An HashMap that associates every user to his own writer stream within the
     * server, in order to "broadcast" messages
     */

    private final ConcurrentHashMap<String, BufferedWriter> clientOutputs = new ConcurrentHashMap<>();

    /**
     * The word to guess. Keyed by client.
     */
    private final ConcurrentHashMap<String, String> wordToGuess = new ConcurrentHashMap<>();

    /**
     * The guessed characters that are not in the word. Keyed by client.
     */
    private final ConcurrentHashMap<String, ArrayList<Character>> wrongChars = new ConcurrentHashMap<>();

    /**
     * The guessed characters that are in the word but not in the right position.
     * Keyed by client.
     */
    private final ConcurrentHashMap<String, ArrayList<Character>> containedChars = new ConcurrentHashMap<>();

    /**
     * The correctly guessed chars. Keyed by client.
     *
     * Chars that have not been guessed are spaces (== ' ')
     */
    private final ConcurrentHashMap<String, char[]> correctChars = new ConcurrentHashMap<>();

    /**
     * The amount of attempts for the current game. Keyed by client.
     */
    private final ConcurrentHashMap<String, Integer> attempts = new ConcurrentHashMap<>();

    /**
     * The amount of points attributed to each
     */
    private record HighScore(String username, int points) {
    } // from
      // https://medium.com/@toimrank/java-records-the-end-of-boilerplate-code-37cd8b439b0a
      // and https://www.baeldung.com/java-record-keyword, to avoid multiple users by
      // word and only keep the user with the biggest score for each word

    private static final ConcurrentHashMap<String, HighScore> highscores = new ConcurrentHashMap<>();

    /**
     * Constructs a Server instance.
     *
     * @param pathToWords
     *                    A collection of same letter words, separated by newLine.
     * @param letterCount
     *                    The letter count for each word.
     */
    public WordleServer(String pathToWords, int letterCount) {
        // Populate dictionary from given included set of files.
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(WordleServer.class.getResourceAsStream(pathToWords), StandardCharsets.UTF_8))) {

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.length() != letterCount) {
                    System.out.println(
                            "[Skipped] Word" + line + " does not respect the given " + letterCount + " letter length");
                    continue;
                }

                dictionary.add(line);
            }
        } catch (IOException e) {
            throw new RuntimeException("The file you just submitted does not exist");
        }

        this.letterCount = letterCount;
    }

    /**
     * Constructs a Server instance with default values.
     */
    public WordleServer() {
        final String DEFAULT_FILE = "/words.txt";
        final int DEFAULT_WORD_LENGTH = 5;

        this(DEFAULT_FILE, DEFAULT_WORD_LENGTH);
    }

    private static synchronized HighScore getHighScore() {
        HighScore max = null;
        for (HighScore var : highscores.values()) {
            if (max == null || max.points() < var.points()) {
                max = var;
            }
        }
        return max;
    }

    private static synchronized boolean recordHighScore(String word, HighScore candidate) { // blocks method to be used
                                                                                            // by only one thread at a
                                                                                            // time, from
                                                                                            // https://www.w3schools.com/java/ref_keyword_synchronized.asp
        HighScore currentBest = getHighScore();
        boolean isNewGlobalRecord = currentBest == null || candidate.points() > currentBest.points();
        HighScore wordBest = highscores.get(word);
        if (wordBest == null || candidate.points() > wordBest.points()) {
            highscores.put(word, candidate);
        }
        return isNewGlobalRecord;
    }

    private void broadcast(String message) {
        for (var entry : clientOutputs.entrySet()) { // entrySet() returns all entries of the HashMap, from
                                                     // https://www.w3schools.com/java/ref_hashmap_entryset.asp
            BufferedWriter clientOut = entry.getValue();
            try {
                synchronized (clientOut) {
                    clientOut.write(message);
                    clientOut.newLine();
                    clientOut.flush();
                }
            } catch (IOException e) {
                System.out.println("[Server] Could not broadcast to " + entry.getKey() + ": " + e.getMessage());
            }
        }
    }

    private HighScore getHighScore(String word) {
        return highscores.get(word);
    }

    /**
     * Initializes a game.
     *
     * @return
     *         The new word to guess.
     */
    public String startGame(String clientName) {
        wordToGuess.put(clientName, dictionary.get((int) (Math.random() * dictionary.size())));
        attempts.put(clientName, 0);
        wrongChars.put(clientName, new ArrayList<>());
        containedChars.put(clientName, new ArrayList<>());
        correctChars.put(clientName, new char[letterCount]);
        Arrays.fill(correctChars.get(clientName), ' ');
        return wordToGuess.get(clientName);
    }

    /**
     * Handles a hint request.
     *
     * @param consonant
     *                  Whether the hint requested is a consonant.
     *
     * @return
     *         A character contained in the word or ' ' if none can be given.
     */
    public char handleHint(boolean consonant, String clientName) {
        for (char c : wordToGuess.get(clientName).toCharArray()) {
            if (containedChars.get(clientName).contains(c)) {
                continue;
            }

            if (consonant && isVowel(c)) {
                continue;
            }

            if (!consonant && !isVowel(c)) {
                continue;
            }

            containedChars.get(clientName).add(c);
            return c;
        }

        return ' ';
    }

    /**
     * Handles a guessed word.
     *
     * @param guess
     *              The guessed word to process.
     *
     * @return
     *         The full response string after a guess.
     */
    public String processGuessedWord(String guess, String clientName) {
        String targetWord = wordToGuess.get(clientName);
        if (guess != null) {
            guess = guess.toLowerCase();
        }

        if (guess == null || guess.length() != targetWord.length()) {
            return ErrorCode.INVALID_GUESS.toString();
        } else if (!dictionary.contains(guess)) {
            return ErrorCode.NOT_IN_DICTIONARY.toString();
        }

        attempts.put(clientName, attempts.get(clientName) + 1);
        int attemptNumber = attempts.get(clientName);
        if (guess.equalsIgnoreCase(targetWord)) {
            return "Won";
        }

        if (attemptNumber >= MAX_ATTEMPTS) {
            return "Lost";
        }

        // Process correctly placed letters.
        for (int i = 0; i < guess.length(); i++) {
            char c = guess.charAt(i);
            if (c == targetWord.charAt(i)) {
                markCorrect(c, i, clientName);
            }
        }

        // Process remaining characters.
        for (int i = 0; i < guess.length(); i++) {
            char c = guess.charAt(i);
            if (c == targetWord.charAt(i)) {
                continue; // already marked as correct
            }

            switch (isInWord(c, targetWord, i)) {
                case -1:
                    if (!wrongChars.get(clientName).contains(c)) {
                        wrongChars.get(clientName).add(c);
                    }
                    break;
                case 0:
                    addToContained(c, clientName, guess);
                    break;
            }
        }

        return buildAttemptString(correctChars.get(clientName), wrongChars.get(clientName),
                containedChars.get(clientName), MAX_ATTEMPTS - attemptNumber);
    }

    /**
     * Calculates a highscore.
     *
     * @param attempts
     *                 The number of attempts
     *
     * @param duration
     *                 The duration of the game in milliseconds.
     *
     * @return
     *         The calculated score.
     */
    public int calculateHighscore(int attempts, int duration, int hints) {
        AtomicInteger initialscore = new AtomicInteger(1000000 / (duration * attempts / 1000));
        return (hints > 0 ? initialscore.get() - initialscore.get() / 4 : initialscore.get());
    }

    /**
     * Adds correctly placed letters and removes them from containedChars when
     * possible.
     *
     * @param c
     *                   The correctly placed character.
     * @param index
     *                   The position of the character in the word.
     * @param clientName
     *                   The client whose game state is updated.
     */
    private void markCorrect(char c, int index, String clientName) {
        if (correctChars.get(clientName)[index] == c) {
            return; // already marked.
        }

        correctChars.get(clientName)[index] = c;

        // Remove from containedChars.
        containedChars.get(clientName).remove(Character.valueOf(c));
    }

    /**
     * Handles duplicates for contained characters.
     *
     * @param c
     *                   The misplaced character to record.
     * @param clientName
     *                   The client whose game state is updated.
     * @param guess
     *                   The full guess being processed.
     */
    private void addToContained(char c, String clientName, String guess) {
        String target = wordToGuess.get(clientName);

        int inTarget = 0; // occurences of c in wordToGuess.
        int greens = 0; // occurences of c in correctChars
        int misplaced = 0; // occurences of misplaced c in guess.

        for (int i = 0; i < target.length(); i++) {
            if (target.charAt(i) == c) {
                inTarget++;
            }

            if (guess.charAt(i) == c) {
                if (target.charAt(i) == c) {
                    greens++;
                } else {
                    misplaced++;
                }
            }
        }

        int yellows = Math.min(misplaced, inTarget - greens);
        int alreadyListed = Collections.frequency(containedChars.get(clientName), c);

        for (int k = alreadyListed; k < yellows; k++) {
            containedChars.get(clientName).add(c);
        }
    }

    /**
     * Checks if a char is in a word, gives a precision about the position.
     *
     * @param c
     *              The char to test for.
     * @param s
     *              The string to search in.
     * @param index
     *              The supposed index of the char.
     * @return
     *         Returns an int from {-1, 0, 1}
     *         -1: The char is not in the string
     *         0: The char is in the string at a different index
     *         1: The char is in the string at the given index
     */
    private int isInWord(char c, String s, int index) {
        if (s.indexOf(c) == -1) {
            return -1;
        }

        return c == s.charAt(index) ? 1 : 0;
    }

    /**
     * Checks whether a character is a vowel
     *
     * Found on
     * https://stackoverflow.com/questions/19160921/how-do-i-check-if-a-char-is-a-vowel
     *
     * @param c
     *          The character to check.
     * @return
     *         TRUE if c is a vowel.
     */
    private boolean isVowel(char c) {
        return "AEIOUYaeiouy".indexOf(c) != -1;
    }

    private void sendInputPrompt(BufferedWriter out) throws IOException {
        out.write(INPUT_PROMPT);
        out.newLine();
        out.flush();
    }

    private void sendError(BufferedWriter out, String username, ErrorCode error) throws IOException {
        System.out.println(username + " : " + error);
        out.write(error + "\n");
        out.flush();
    }

    private void playgame(BufferedReader in, BufferedWriter out, String username) throws IOException {
        try {
            String input;
            AtomicInteger hints = new AtomicInteger(0);
            AtomicInteger attempts = new AtomicInteger(0);
            long startTime = System.nanoTime(); // in nanoseconds
            out.write(
                    "Welcome to Wordle ! Guess a random 5 letter word as fast and in the least amount of tries as possible\n");
            out.write("\n");
            out.flush();
            out.write("The game is on ! Good luck\n");
            out.flush();
            String wordToGuess = startGame(username);
            System.out.println(username + " : started a game, word is " + wordToGuess);
            while (true) {
                sendInputPrompt(out);
                input = in.readLine();
                if (input == null) {
                    return;
                }
                switch (input) {
                    case "HELP" -> {
                        printHelp(out);
                    }
                    case "HINT" -> {
                        manageHint(in, out, hints, username);
                    }
                    case "PLAY", "QUIT" -> {
                        sendError(out, username, ErrorCode.WRONG_STATE);
                    }
                    case "GIVEUP" -> {
                        out.write("You've lost the game. The correct word was : " + wordToGuess + "\n");
                        out.flush();
                        return;
                    }
                    default -> {
                        if (input.contains("GUESS")) {
                            if (handleGuess(input, out, wordToGuess, username, attempts, hints, startTime)) {
                                return;
                            }
                        } else {
                            ErrorCode error = input.contains("HIGHSCORE") ? ErrorCode.WRONG_STATE
                                    : ErrorCode.UNKNOWN_COMMAND;
                            sendError(out, username, error);
                        }
                    }
                }
            }
        } catch (IOException e) {
            throw new IOException("[Server] Client connexion failed abruptly, " + e.getMessage());
        }
    }

    private void handle(Socket s) throws IOException {
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                BufferedWriter out = new BufferedWriter(
                        new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8))) {
            out.write("WELCOME [HELP FOR COMMANDS]\n");
            out.write("Choose a username\n");
            out.flush();
            String username = null;
            boolean usernameReserved = false;
            try {
                while (true) {
                    username = in.readLine();
                    if (username == null) {
                        return;
                    }
                    username = username.trim();
                    if (username.isEmpty()) {
                        sendError(out, "(no username)", ErrorCode.EMPTY_USERNAME);
                    } else if (usernames.addIfAbsent(username)) {
                        usernameReserved = true;
                        clientOutputs.put(username, out);
                        System.out.println(username + " : registered");
                        out.write("Username accepted\n");
                        out.flush();
                        break;
                    } else {
                        sendError(out, username, ErrorCode.USERNAME_TAKEN);
                    }
                    out.flush();
                }

                // main menu loop
                mainMenu(in, out, username);

                out.write("Connection closed : BYE\n");
                out.flush();
            } finally {
                if (usernameReserved) {
                    clientOutputs.remove(username, out);
                    usernames.remove(username);
                }
            }
        } catch (IOException e) {
            throw new IOException("[Server] Client connexion failed abruptly, " + e.getMessage());
        }
    }

    public void openConnection(int num_port, int max_threads) throws IOException {
        try (ServerSocket ss = new ServerSocket(num_port);
                ExecutorService pool = Executors.newFixedThreadPool(max_threads)) {
            while (!ss.isClosed()) {
                Socket s = ss.accept();
                pool.submit(() -> {
                    try {
                        handle(s);
                    } catch (IOException e) {
                        System.out.println("[Server] Client connection failed abruptly, " + e.getMessage());
                    }
                });
            }
        } catch (IOException e) {
            throw new IOException("[Server] Client connexion failed abruptly, " + e.getMessage());
        }
    }

    /**
     * Builds a failed attempt string.
     *
     * @param correctChars
     *                       The guessed characters in the word in the right order.
     * @param wrongChars
     *                       The guessed characters that are not in the word.
     * @param containedChars
     *                       The guessed characters that are in the word but not in
     *                       the right position.
     * @param attempts
     *                       The amount of attempts for the current game.
     *
     * @return
     *         The string to display to the user.
     */
    private String buildAttemptString(char[] correctChars, ArrayList<Character> wrongChars,
            ArrayList<Character> containedChars, int attempts) {
        return "\n" + this.buildGuessedWordString(correctChars) +
                "\nEliminated letters : " + wrongChars.toString() +
                "\nContained in word, wrong position : " + containedChars.toString() +
                "\nAttempts left : " + attempts;
    }

    /**
     * Builds guessed word display string.
     *
     * @param correctChars
     *                     The guessed characters.
     * @return
     *         The display string for the word to guess progress.
     */
    private String buildGuessedWordString(char[] correctChars) {
        StringBuilder topLine = new StringBuilder();
        StringBuilder letters = new StringBuilder();
        StringBuilder bottomLine = new StringBuilder();

        topLine.append("╔");
        letters.append("║");
        bottomLine.append("╚");

        for (int i = 0; i < (correctChars.length * 2) - 1; i++) {
            topLine.append(i % 2 == 0 ? "═" : "╦");
            bottomLine.append(i % 2 == 0 ? "═" : "╩");
            letters.append(i % 2 == 0 ? correctChars[i / 2] : "║");
        }

        topLine.append("╗\n");
        letters.append("║\n");
        bottomLine.append("╝\n");

        return topLine.append(letters.append(bottomLine)).toString();
    }

    private void printHelp(BufferedWriter out) throws IOException {
        out.write(
                """
                        ------------------------------------------- Game commands -------------------------------------------
                        GUESS <word>     : Guess a word
                        GIVEUP           : You give up and instantly loose the game, the correct word is revealed
                        HINT             : ask for a hint (you've the right to ask ONE hint per game, so make good use of it)
                           => VOWEL      : Gives you a vowel from the correct word (if it contains any)
                           => CONSONANT  : Gives you a consonant from the correct word (if it contains any)
                        """);
        out.flush();
    }

    private void printMenuHelp(BufferedWriter out) throws IOException {
        out.write(
                """
                        ----------------------------------- General commands -----------------------------------
                        HIGHSCORE        : Gives the best score over all games played
                        HIGHSCORE <word> : Gives the best score for a given word if it's ever been registered
                        PLAY             : Start a game of Wordle
                        QUIT             : Close the connection with the server

                        """);
        out.flush();
    }

    private void manageHint(BufferedReader in, BufferedWriter out, AtomicInteger hints, String username)
            throws IOException {
        if (hints.get() >= 1) {
            sendError(out, username, ErrorCode.HINT_ALREADY_USED);
        } else {
            out.write("Choose between a vowel and a consonant from the correct word\n");
            out.flush();
            sendInputPrompt(out);
            String hintType;
            if ((hintType = in.readLine()) == null) {
                return;
            }
            switch (hintType) {
                case "VOWEL", "CONSONANT" -> {
                    boolean consonant = hintType.equals("CONSONANT");
                    char hint = handleHint(consonant, username);
                    hints.incrementAndGet();
                    if (hint == ' ') {
                        sendError(out, username, ErrorCode.NO_LETTER_LEFT);
                    } else {
                        out.write("=> " + hint + "\n\n");
                    }
                }
                default -> sendError(out, username, ErrorCode.INVALID_HINT_TYPE);
            }
        }
        out.flush();

    }

    private void mainMenu(BufferedReader in, BufferedWriter out, String username) throws IOException {
        while (true) {
            sendInputPrompt(out);
            String input = in.readLine();
            if (input == null || input.equals("QUIT")) {
                return;
            }
            switch (input) {
                case "PLAY" -> playgame(in, out, username);
                case "HELP" -> {
                    printMenuHelp(out);
                }
                case "GUESS", "HINT", "GIVEUP" -> {
                    sendError(out, username, ErrorCode.WRONG_STATE);
                }
                case "HIGHSCORE" -> {
                    HighScore best = getHighScore();
                    if (best == null) {
                        sendError(out, username, ErrorCode.NO_SCORE);
                    } else {
                        out.write(
                                "Best score so far: " + best.points() + " points by " + best.username() + "\n");
                    }
                    out.flush();
                }
                default -> {
                    if (input.contains("HIGHSCORE")) {
                        String word = input.substring(input.indexOf(" ") + 1, input.length());
                        HighScore best = getHighScore(word);
                        if (best == null) {
                            sendError(out, username, ErrorCode.NO_SCORE);
                        } else {
                            out.write("Best score for " + word + " so far: " + best.points() + " points by "
                                    + best.username() + "\n");
                        }
                        out.flush();
                    } else {
                        ErrorCode error = input.contains("GUESS") ? ErrorCode.WRONG_STATE
                                : ErrorCode.UNKNOWN_COMMAND;
                        sendError(out, username, error);
                    }
                }
            }
        }
    }

    private boolean handleGuess(String input, BufferedWriter out, String wordToGuess, String username,
            AtomicInteger attempts, AtomicInteger hints, long startTime) throws IOException {
        String guess = input.contains(" ") ? input.substring(input.indexOf(" ") + 1, input.length())
                : null;
        if (guess == null || guess.length() != wordToGuess.length()) {
            sendError(out, username, ErrorCode.INVALID_GUESS);
            return false;
        }
        attempts.incrementAndGet();
        String line;
        switch (line = processGuessedWord(guess, username)) {
            case "Won" -> {
                int duration = (int) ((System.nanoTime() - startTime) / 1_000_000L); // in milliseconds
                AtomicInteger score = new AtomicInteger(
                        calculateHighscore(attempts.get(), duration, hints.get()));
                out.write("You've won, you're score is + " + score + "\n");
                out.flush();
                HighScore best = new HighScore(username, score.get());
                if (recordHighScore(wordToGuess, best)) {
                    broadcast("\n<---------------------->\n" + username + " scored a new record high of "
                            + score.get() + " points\n<---------------------->\n");
                }
                return true;
            }
            case "Lost" -> {
                out.write("You've lost the game. The correct word was : " + wordToGuess + "\n");
                out.flush();
                return true;
            }
            default -> {
                if (line.equals(ErrorCode.NOT_IN_DICTIONARY.toString())) {
                    sendError(out, username, ErrorCode.NOT_IN_DICTIONARY);
                } else {
                    out.write(line + "\n");
                }
                out.write("\n");
                out.flush();
                return false;
            }
        }
    }

}
