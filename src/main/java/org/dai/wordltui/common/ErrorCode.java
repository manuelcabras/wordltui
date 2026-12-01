package org.dai.wordltui.common;

public enum ErrorCode {
    UNKNOWN_COMMAND(1, "Invalid command, type HELP to see the available commands"),
    WRONG_STATE(2, "This command is not valid now, type HELP to see the available commands"),
    EMPTY_USERNAME(3, "Username cannot be empty. Choose a username"),
    USERNAME_TAKEN(4, "This username has already been picked, choose another one"),
    INVALID_GUESS(5, "Invalid guess: enter a word with exactly 5 letters"),
    NOT_IN_DICTIONARY(6, "This word is not included in the dictionary. Try again"),
    HINT_ALREADY_USED(7, "You've already wasted your only hint for this game"),
    NO_LETTER_LEFT(8, "There are no other letters of this type in this word"),
    NO_SCORE(9, "There is no score yet"),
    INVALID_HINT_TYPE(10, "Invalid hint type, type HINT again and choose VOWEL or CONSONANT");

    private static final String PREFIX = "ERROR ";

    private final int code;
    private final String text;

    ErrorCode(int code, String text) {
        this.code = code;
        this.text = text;
    }

    @Override
    public String toString() {
        return PREFIX + code;
    }

    public static String translate(String line) {
        for (ErrorCode error : values()) {
            if (line.equals(error.toString())) {
                return line + " : " + error.text;
            }
        }
        return line;
    }
}
