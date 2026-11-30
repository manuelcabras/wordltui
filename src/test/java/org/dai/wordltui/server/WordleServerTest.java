package org.dai.wordltui.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import org.junit.jupiter.api.Test;

class WordleServerTest {
    @Test
    void guessingTheWordWins() {
        WordleServer server = new WordleServer();
        String word = server.startGame("alice");
        assertEquals("Won", server.handleGuess(word, "alice"));
    }

    @Test
    void guessingTheWordUpperWins() {
        WordleServer server = new WordleServer();
        String word = server.startGame("alice");
        assertEquals("Won", server.handleGuess(word.toUpperCase(), "alice"));
    }

    // "random " -> 3rd letter only but it's enough
    @Test
    void guessingTheWordUpperRandomWins() {
        WordleServer server = new WordleServer();
        startGameWithWord(server, "alice", "crane");
        assertEquals("Won", server.handleGuess("crAne", "alice"));
    }

    // those assert don't check the whole server output, just the relevan lines to
    // avoid breaking text blocks inadvertently
    @Test
    void goodLetterInRightPosition() {
        WordleServer server = new WordleServer();
        startGameWithWord(server, "alice", "crane");
        String response = server.handleGuess("could", "alice");
        assertTrue(response.contains("║c║ ║ ║ ║ ║"), response);
        assertTrue(response.contains("Contained in word, wrong position : []"), response);
        assertTrue(response.contains("Eliminated letters : [o, u, l, d]"), response);
    }

    @Test
    void goodLetterInWrongPosition() {
        WordleServer server = new WordleServer();
        startGameWithWord(server, "alice", "crane");
        String response = server.handleGuess("lucky", "alice");
        assertTrue(response.contains("║ ║ ║ ║ ║ ║"), response);
        assertTrue(response.contains("Contained in word, wrong position : [c]"), response);
        assertTrue(response.contains("Eliminated letters : [l, u, k, y]"), response);
    }

    @Test
    void wrongLetters() {
        WordleServer server = new WordleServer();
        startGameWithWord(server, "alice", "crane");
        String response = server.handleGuess("fuzzy", "alice");
        assertTrue(response.contains("║ ║ ║ ║ ║ ║"), response);
        assertTrue(response.contains("Contained in word, wrong position : []"), response);
        assertTrue(response.contains("Eliminated letters : [f, u, z, y]"), response);
    }

    @Test
    void tooShortGuessIsRejected() {
        WordleServer server = new WordleServer();
        server.startGame("alice");
        String guess = "";
        for (int length = 0; length < 5; length++) {
            assertEquals("Invalid guess: enter a word with exactly 5 letters", server.handleGuess(guess, "alice"));
            guess += " ";
        }
    }

    @Test
    void tooLongGuessIsRejected() {
        WordleServer server = new WordleServer();
        server.startGame("alice");
        String guess = "      ";
        for (int length = guess.length(); length <= 10; length++) {
            assertEquals("Invalid guess: enter a word with exactly 5 letters", server.handleGuess(guess, "alice"));
            guess += " ";
        }
    }

    @Test
    void nonExistingWordIsRejected() {
        WordleServer server = new WordleServer();
        server.startGame("alice");
        String guess = "aeiou";
        for (int length = guess.length(); length < 10; length++) {
            assertEquals("This word is not included in the dictionnary. Try again", server.handleGuess(guess, "alice"));
            guess += " ";
        }
    }

    @Test
    void hintProvided() {
        WordleServer server = new WordleServer();
        server.startGame("alice");
        String request = "HINT";
        for (int length = guess.length(); length < 10; length++) {
            assertEquals("This word is not included in the dictionnary. Try again", server.handleGuess(guess, "alice"));
            guess += " ";
        }
    }

    private static void startGameWithWord(WordleServer server, String clientName, String word) {
        for (int i = 0; i < 1000000; i++) {
            if (server.startGame(clientName).equals(word)) {
                return;
            }
        }
        fail(word + " was never picked");
    }
}
