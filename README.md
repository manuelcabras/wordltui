# WordlTUI

### Play Wordle in your terminle.

This project is built following the [The WordlTUI protocol](./PROTOCOL.md)

```
WELCOME [HELP FOR COMMANDS]
Choose a username
> Test-user
Type HELP for commands or PLAY to begin a game of Wordle.
> PLAY
Welcome to Wordle ! Guess a random 5 letter word as fast and in the least amount of tries as possible

The game is on ! Good luck
> HELP
------------------------------------------- Game commands -------------------------------------------
GUESS <word>     : Guess a word
GIVEUP           : You give up and instantly loose the game, the correct word is revealed
HINT             : ask for a hint (you've the right to ask ONE hint per game, so make good use of it)
   => VOWEL      : Gives you a vowel from the correct word (if it contains any)
   => CONSONANT  : Gives you a consonant from the correct word (if it contains any)
> GUESS super

╔═╦═╦═╦═╦═╗
║ ║ ║ ║e║r║
╚═╩═╩═╩═╩═╝

Eliminated letters : [s, p]
Contained in word, wrong position : [u]
Attempts left : 5
```


## Build from source

Build from the Maven Wrapper : 
```
./mvnw clean package
```
## Running 
### Server
```
java -jar target/WordlTUI-1.0-SNAPSHOT.jar server
```

### Client
```
java -jar target/WordlTUI-1.0-SNAPSHOT.jar client
```

### Options 

You can customize the following parameters 
```
# server on another port (default: 24069)
java -jar target/WordlTUI-1.0-SNAPSHOT.jar server -p 25000

# client on another host and port (default: localhost, 24069)
java -jar target/WordlTUI-1.0-SNAPSHOT.jar client -h 192.168.1.10 -p 25000
```


## Docker 

### Build and publish

> [!NOTE]
> To push to the Github Registry, you need a PAT Token with at least `packages:write` permission. [Click here to obtain yours](https://github.com/settings/tokens/new) 

### Easy way 
1. Copy .env.example as .env and fill the personal access token obtained by github as well as your username 
2. run `chmod +x docker-deploy.sh && ./docker-deploy.sh` from the root of this repo

### Manual way
- Build the application : `./mvnw clean package`
- Run the image build : `docker image build -t ghcr.io/[username]/wordltui-java-jar:latest .`
- Login to the docker registry : `echo "[pat_token]" | docker login ghcr.io -u [username] --password-stdin`
- Push the image to the registry : `docker push ghcr.io/[username]/wordltui-java-jar:latest`

## Run the application with docker

#### Pull the latest image from the GitHub container registry
```
docker pull ghcr.io/manuelcabras/wordltui-java-jar:latest
```
#### Create a local network for client-server communication
```
docker network create wordltui
```
#### Run the server in detached mode
```
docker run -d --network wordltui --name server ghcr.io/manuelcabras/wordltui-java-jar:latest
```
#### Connect with a client
```
docker run -it --network wordltui ghcr.io/manuelcabras/wordltui-java-jar:latest client -h server
```
## Libraries

Network communication only uses the Java classes seen in the course (`Socket`, `ServerSocket`, readers and writers).

| Library | Version | Why |
|---|---|---|
| [picocli](https://picocli.info/) | 4.7.7 | Parses the command line: `server` and `client` subcommands, options and help |
| [JUnit Jupiter](https://junit.org/) | 5.13.4 | Unit tests (`./mvnw test`) |

The [Maven Shade Plugin](https://maven.apache.org/plugins/maven-shade-plugin/) (3.6.0) packages the application and its dependencies in one JAR file.

## Sources, use of AI 

### Sources

- The game is inspired by [Wordle](https://www.nytimes.com/games/wordle/index.html)
- Java records: [Medium](https://medium.com/@toimrank/java-records-the-end-of-boilerplate-code-37cd8b439b0a) and [Baeldung](https://www.baeldung.com/java-record-keyword)
- Vowel check: [Stack Overflow](https://stackoverflow.com/questions/19160921/how-do-i-check-if-a-char-is-a-vowel)
- Daemon threads: [GeeksforGeeks](https://www.geeksforgeeks.org/java/daemon-thread-java/)
- `synchronized` keyword: [W3Schools](https://www.w3schools.com/java/ref_keyword_synchronized.asp)
- `entrySet()` method: [W3Schools](https://www.w3schools.com/java/ref_hashmap_entryset.asp)

### Use of AI

- GitHub Copilot: co-author of the commit `018e221` (first version of the connection handling)
- Claude: presentation slides, relecture and conforming the Protocol in ASD-STE100 standard english, assistance during refactoring (mostly checking when a parenthesis went away or a chunk of code has been deleted by mistake)/


## Authors 
Hayslip Corwin - Cabras Manuel - Da Luz João
