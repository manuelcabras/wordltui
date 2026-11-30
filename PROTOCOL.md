# The WordlTUI protocol

## Section 1 - Overview

WordlTUI is a port of the famous word game in the terminal. 

The server selects a secret word of 5 letters, and the player has 6 attempts to find the word.

The WordlTUI protocol connects the clients to the server. A client uses it to start a game, send guesses, ask for a hint and read the best scores. 

The server supports multi-client connections. Each client plays its own game, with its own secret word. All clients share the best scores. When a player makes a new record, the server tells all the players.

The server keeps the secret word and applies the rules of the game. The client reads the commands of the player and shows the answers.

## Section 2 - Transport protocol

The WordlTUI protocol uses TCP as the order of the guesses impacts the result of the game and a lost guess changes the number of attempts.

The server listens on port 24069 by default.

### Message format

Each message is encoded in UTF-8. A message contains one or more lines, and each line ends with a newline character (`\n`). A program that runs on Windows can also end a line with `\r\n`. The receiver accepts the two forms.

A message from the client is always one line. It is a keyword, and some keywords have a parameter. One space separates the keyword and the parameter. Keywords are in capital letters and are case-sensitive. 

The username is an exception: it does not have a keyword.

An answer from the server is text for the player. It can have more than one line, and it can contain empty lines. The client shows the lines without changes, except the errors.

The end of an answer depends on the state of the client:

- Before the server accepts the username, each answer is one line.
- After the server accepts the username, each answer ends with the prompt. The prompt is a line that contains only the character `U+0000` (NUL). It tells the client that the server waits for a message. The client does not show this character, and shows `> ` to the player.
- After `QUIT`, the answer is one line without a prompt. The server then closes the connection.

The server can also send announcements via broadcast. Only one announcement exists at the moment: the new record (see [Announce a new record](#announce-a-new-record)).

### Connection

The client opens the connection. The server speaks first and sends a welcome message. The client then sends a username.

The server serves a maximum of 10 clients concurrently. From the 11th client on,  the next client waits. 
The server sends the welcome message to this client when a different client leaves.

The client sends `QUIT` from the menu to leave. The server answers and closes the connection. A client can also close the connection without `QUIT`. 

In both cases, the game of the client ends and the username becomes free. 

The best scores stay on the server until the server stops, it's not persistently stored.

### States

Each client is in one of these states:

| State  | Description                          | Permitted messages                |
| ------ | ------------------------------------ | --------------------------------- |
| `NEW`  | The client does not have a username. | a username                        |
| `MENU` | The client has a username.           | `PLAY`, `HIGHSCORE`, `HELP`, `QUIT` |
| `GAME` | The client plays a game.             | `GUESS`, `HINT`, `GIVEUP`, `HELP` |
| `HINT` | The client selects a type of hint.   | `VOWEL`, `CONSONANT`              |

A new client is in the state `NEW`. In this state, the server reads each line as a username.

In the state `HINT`, the server reads each line as a type of hint. The client always goes back to the state `GAME`.

In the states `NEW`, `MENU` and `GAME`, an error does not change the state.

### Errors

The server sends an error as one line:

```text
ERROR <code>
```

- `code`: the number of the error. A code has the same meaning in all the protocol.

The client translates the code into a text for the player. If the client does not know the code, it shows the line without changes.

In the states `MENU`, `GAME` and `HINT`, the prompt comes after the error. An empty line can come between the error and the prompt. The connection stays open after an error.

| Code | Meaning                                                                        |
| ---- | ------------------------------------------------------------------------------ |
| `1`  | The message is unknown.                                                        |
| `2`  | The message is known, but not permitted in the current state.                  |
| `3`  | The username is empty.                                                         |
| `4`  | A different client uses this username.                                         |
| `5`  | The guess is missing or does not have exactly 5 characters.                    |
| `6`  | The guess is not in the dictionary.                                            |
| `7`  | The player already used the hint of this game.                                 |
| `8`  | The word has no more letters of this type for a hint.                          |
| `9`  | There is no score.                                                             |
| `10` | The type of hint is not `VOWEL` or `CONSONANT`.                                |

The codes `1` and `2` apply only in the states `MENU` and `GAME`. An empty line is an unknown message. A keyword that has no parameter must be alone on the line, or the message is unknown. The commands of the states `MENU` and `GAME` are the known messages.

### Extensions

A new version can add commands, but it does not change the commands that exist. A new client that gets `ERROR 1` knows that the server does not have this command.

## Section 3 - Messages

The answers in this section do not show the prompt.

### Welcome

The server sends this message when it starts to serve a client.

#### Request

```text
WELCOME [HELP FOR COMMANDS]
Choose a username
```

#### Response

None. The client prints the two lines, and sends a username.

### Select a username

The client sends its username, without a keyword.

#### Request

```text
<username>
```

- `username`: a text with a minimum of one character. Usernames are case-sensitive. The server trims spaces.

#### Response

- The server accepts the username. The client goes to the state `MENU`. The prompt comes after this line.

  ```text
  Username accepted
  ```

- `ERROR 3`: the username is empty.
- `ERROR 4`: a different client uses this username.

After an error, the client can send a different username.

### Show the help

The client asks which commands the player can use.

#### Request

```text
HELP
```

#### Response

- In the state `MENU` (an empty line comes after the text):

  ```text
  ----------------------------------- General commands -----------------------------------
  HIGHSCORE        : Gives the best score over all games played
  HIGHSCORE <word> : Gives the best score for a given word if it's ever been registered
  PLAY             : Start a game of Wordle
  QUIT             : Close the connection with the server
  ```

- In the state `GAME`:

  ```text
  ------------------------------------------- Game commands -------------------------------------------
  GUESS <word>     : Guess a word
  GIVEUP           : You give up and instantly loose the game, the correct word is revealed
  HINT             : ask for a hint (you've the right to ask ONE hint per game, so make good use of it)
     => VOWEL      : Gives you a vowel from the correct word (if it contains any)
     => CONSONANT  : Gives you a consonant from the correct word (if it contains any)
  ```

### Start a game

The client starts a new game.

#### Request

```text
PLAY
```

#### Response

The server selects a secret word. The client goes to the state `GAME`.

```text
Welcome to Wordle ! Guess a random 5 letter word as fast and in the least amount of tries as possible

The game is on ! Good luck
```

### Guess a word

The client sends a word.

#### Request

```text
GUESS <word>
```

- `word`: 5 letters. It is everything after the first space of the line. The server ignores the difference between small and capital letters.

In the state `GAME`, the server reads each line that contains `GUESS` as a guess.

#### Response

- The word is not correct, and the game continues. An empty line comes before and after this text.

  ```text
  ╔═╦═╦═╦═╦═╗
  ║<1>║<2>║<3>║<4>║<5>║
  ╚═╩═╩═╩═╩═╝

  Eliminated letters : [<eliminated>]
  Contained in word, wrong position : [<misplaced>]
  Attempts left : <attempts>
  ```

  - `1` to `5`: one character for each position. The character is the letter if the player found it in this game. If not, the character is a space.
  - `eliminated`: the letters that the player used and that are not in the secret word.
  - `misplaced`: the letters that are in the secret word, but at a different position.
  - `attempts`: the number of attempts that remain, from `1` to `5`.

- The word is correct. The client goes to the state `MENU`.

  ```text
  You've won, you're score is + <score>
  ```

  - `score`: the score of the game, an integer.

  If the score is a new record, the announcement of the record comes after this line and before the prompt.

- The word is not correct, and it was the last of the 6 attempts. The client goes to the state `MENU`.

  ```text
  You've lost the game. The correct word was : <word>
  ```

  - `word`: the secret word.

- `ERROR 5`: the guess is missing or does not have exactly 5 characters.
- `ERROR 6`: the guess is not in the dictionary.

A guess with an error does not use one of the 6 attempts.

All letters in the answers are lowercase. 

The server updates the list `misplaced` in two steps after each guess:

1. For each position that becomes correct, the server removes the letter one time from the list.
2. The server counts each letter of the guess that is in the secret word at a different position. The list must contain this letter a minimum of `n` times. `n` is the smaller of these two numbers:
   - how many times the letter is at an incorrect position in the guess;
   - how many times the letter is in the secret word, less how many times the guess has it at a correct position.

The server calculates the score as follows. All divisions are integer divisions.

1. `duration` is the number of milliseconds between `PLAY` and the last guess. `attempts` is the number of guesses with 5 characters. It includes the guesses that are not in the dictionary.
2. `total` is `duration * attempts / 1000`.
3. `score` is `1000000 / total`.
4. If the player used the hint, the server subtracts `score / 4`.

The server keeps the best score of each word, with the username. If two players win at the same time, the server processes one score after the other.

### Ask for a hint

The client asks for a letter of the secret word. The player has one hint for each game. A hint does not use an attempt.

This action has two requests. The client first sends `HINT`, then the type of hint.

#### Request 1

```text
HINT
```

#### Response 1

- The client must select a type of hint. The client goes to the state `HINT`.

  ```text
  Choose between a vowel and a consonant from the correct word
  ```

- `ERROR 7`: the player already used the hint of this game.

#### Request 2

```text
VOWEL
```

or

```text
CONSONANT
```

The vowels are `a`, `e`, `i`, `o`, `u` and `y`.

#### Response 2

The client goes back to the state `GAME` after each of these answers.

- The server gives a letter. The hint is used. An empty line comes after this line.

  ```text
  => <letter>
  ```

  - `letter`: the first letter of this type in the secret word that is not in the list `misplaced`. The player can already know this letter. The server adds it to the list `misplaced`.

- `ERROR 10`: the type is not `VOWEL` or `CONSONANT`. The hint is not used.
- `ERROR 8`: the word has no more letters of this type. The hint is used.

### Stop a game

The client stops the game and loses.

#### Request

```text
GIVEUP
```

#### Response

The game is lost. The client goes to the state `MENU`.

```text
You've lost the game. The correct word was : <word>
```

- `word`: the secret word.

### Read the best score

The client asks for the best score of all words, or of one word.

#### Request

```text
HIGHSCORE
```

or

```text
HIGHSCORE <word>
```

- `word`: a word in small letters. It is everything after the first space of the line.

In the state `MENU`, the server reads each line that contains `HIGHSCORE` as a request for a score.

#### Response

- For `HIGHSCORE`, the best score of all words:

  ```text
  Best score so far: <score> points by <username>
  ```

- For `HIGHSCORE <word>`, the best score of this word:

  ```text
  Best score for <word> so far: <score> points by <username>
  ```

- `ERROR 9`: no player won a game, or no player found this word, since the server started.

If two scores are equal for one word, the first one stays. If two words have equal scores, the server can give one or the other.

### Announce a new record

The server sends this message when a player wins with a new record. A score is a new record if it is higher than the best score of all words, or if it is the first score since the server started. An equal score is not a new record.

The server sends it to all the clients that have a username, in the states `MENU`, `GAME` and `HINT`. The client of the winner also receives it.

#### Request

An empty line comes before and after this text.

```text
<---------------------->
<username> scored a new record high of <score> points
<---------------------->
```

- `username`: the player that made the record.
- `score`: the new record, an integer.

#### Response

None. The client shows the lines. The announcement does not change the state of the client, and it does not add a prompt: a client that waited for its player continues to wait.

### Leave the server

The client leaves the server. This message is permitted only in the state `MENU`.

#### Request

```text
QUIT
```

#### Response

The server closes the connection after this line. There is no prompt.

```text
Connection closed : BYE
```

## Section 4 - Examples

The secret word is `crane` in all the examples. `NUL` is the prompt. The diagrams do not show empty lines, or the lines `<---------------------->` of an announcement.

### Functional example

The player wins with three guesses and one hint, 40 seconds after `PLAY`. The total is `40000 * 3 / 1000 = 120`. The score is `1000000 / 120 = 8333`, less `8333 / 4 = 2083`, which is `6250`. It is the first score since the server started, thus it is a new record.

```mermaid
sequenceDiagram
    participant C as Client
    participant S as Server
    C->>S: open connection
    S->>C: WELCOME [HELP FOR COMMANDS]<br/>Choose a username
    C->>S: alice
    S-->>C: Username accepted<br/>NUL
    C->>S: PLAY
    S-->>C: Welcome to Wordle ! Guess a random 5 letter word<br/>as fast and in the least amount of tries as possible<br/>The game is on ! Good luck<br/>NUL
    C->>S: GUESS lucky
    S-->>C: ╔═╦═╦═╦═╦═╗<br/>║ ║ ║ ║ ║ ║<br/>╚═╩═╩═╩═╩═╝<br/>Eliminated letters : [l, u, k, y]<br/>Contained in word, wrong position : [c]<br/>Attempts left : 5<br/>NUL
    C->>S: GUESS could
    S-->>C: ╔═╦═╦═╦═╦═╗<br/>║c║ ║ ║ ║ ║<br/>╚═╩═╩═╩═╩═╝<br/>Eliminated letters : [l, u, k, y, o, d]<br/>Contained in word, wrong position : []<br/>Attempts left : 4<br/>NUL
    C->>S: HINT
    S-->>C: Choose between a vowel and a consonant from the correct word<br/>NUL
    C->>S: VOWEL
    S-->>C: => a<br/>NUL
    C->>S: GUESS crane
    S-->>C: You've won, you're score is + 6250<br/>alice scored a new record high of 6250 points<br/>NUL
    C->>S: HIGHSCORE crane
    S-->>C: Best score for crane so far: 6250 points by alice<br/>NUL
    C->>S: QUIT
    S-->>C: Connection closed : BYE
    S->>C: close connection
```

### New record

Two players have a username. Client 1 is in the state `GAME`, and client 2 is in the state `MENU`. The best score of all words is `5000`.

```mermaid
sequenceDiagram
    participant C1 as Client 1 (alice)
    participant S as Server
    participant C2 as Client 2 (bob)
    C1->>S: GUESS crane
    S-->>C1: You've won, you're score is + 6250
    par announcement
        S->>C1: alice scored a new record high of 6250 points
    and
        S->>C2: alice scored a new record high of 6250 points
    end
    S-->>C1: NUL
    Note over S,C2: Client 2 gets no prompt and stays in the state MENU
```

### Lost game

The client is in the state `GAME` and has one attempt left.

```mermaid
sequenceDiagram
    participant C as Client
    participant S as Server
    C->>S: GUESS fuzzy
    S-->>C: You've lost the game. The correct word was : crane<br/>NUL
    Note over C,S: The client is in the state MENU
```

### Username in use

```mermaid
sequenceDiagram
    participant C1 as Client 1
    participant S as Server
    participant C2 as Client 2
    C1->>S: open connection
    S->>C1: WELCOME [HELP FOR COMMANDS]<br/>Choose a username
    C1->>S: alice
    S-->>C1: Username accepted<br/>NUL
    C2->>S: open connection
    S->>C2: WELCOME [HELP FOR COMMANDS]<br/>Choose a username
    C2->>S: alice
    S-->>C2: ERROR 4
    C2->>S: bob
    S-->>C2: Username accepted<br/>NUL
```

### Invalid guesses and second hint

The client is in the state `GAME`.

```mermaid
sequenceDiagram
    participant C as Client
    participant S as Server
    C->>S: GUESS cat
    S-->>C: ERROR 5<br/>NUL
    C->>S: GUESS aeiou
    S-->>C: ERROR 6<br/>NUL
    C->>S: HINT
    S-->>C: Choose between a vowel and a consonant from the correct word<br/>NUL
    C->>S: LETTER
    S-->>C: ERROR 10<br/>NUL
    C->>S: HINT
    S-->>C: Choose between a vowel and a consonant from the correct word<br/>NUL
    C->>S: CONSONANT
    S-->>C: => c<br/>NUL
    C->>S: HINT
    S-->>C: ERROR 7<br/>NUL
```

### Unknown message and message in the incorrect state

The client is in the state `MENU`.

```mermaid
sequenceDiagram
    participant C as Client
    participant S as Server
    C->>S: HELLO
    S-->>C: ERROR 1<br/>NUL
    C->>S: GUESS crane
    S-->>C: ERROR 2<br/>NUL
    C->>S: HIGHSCORE
    S-->>C: ERROR 9<br/>NUL
```

### Client that closes the connection without QUIT

```mermaid
sequenceDiagram
    participant C1 as Client 1
    participant S as Server
    participant C2 as Client 2
    Note over C1,S: Client 1 uses the username alice
    C1->>S: close connection
    Note over S: the username alice becomes free
    C2->>S: alice
    S-->>C2: Username accepted<br/>NUL
```
