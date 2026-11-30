# WordlTUI

A Wordle alternative to play whenever you want

## Build and publish

> [!NOTE]
> To push to the Github Registry, you need a PAT Token with at least `packages:write` permission. [Click here to obtain yours](https://github.com/settings/tokens/new) 

### Easy way 
1. Copy .env.example as .env and fill the personal access token obtained by github as well as your username 
2. run `chmod +x docker-deploy.sh && ./docker-deploy.sh` from the root of this repo

### Manual way
- Run the image build : `docker image build -t ghcr.io/[username]/wordltui-java-jar:latest .`
- Login to the docker registry : `docker login ghcr.io -u [username] --password-stdin [pat_token]`
- Push the image to the registry : `docker push ghcr.io/[username]/wordltui-java-jar:latest`

## Run docker image

#### Pull the latest image from ghcr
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

#### todo 
## Game display
```
WELCOME [HELP FOR COMMANDS]
Choose a username
> Test-user
Type HELP for commands or PLAY to begin a game of Wordle.
> HELP
------------------------------------------- Game commands -------------------------------------------
GUESS <word>     : Guess a word
GIVEUP           : You give up and instantly loose the game, the correct word is revealed
HINT             : ask for a hint (you've the right to ask ONE hint per game, so make good use of it)
   => VOWEL      : Gives you a vowel from the correct word (if it contains any)
   => CONSONANT  : Gives you a consonant from the correct word (if it contains any)
> PLAY
Welcome to Wordle ! Guess a random 5 letter word as fast and in the least amount of tries as possible

The game is on ! Good luck
> GUESS super

╔═╦═╦═╦═╦═╗
║ ║ ║ ║e║r║
╚═╩═╩═╩═╩═╝

Eliminated letters : [s, p]
Contained in word, wrong position : [u]
Attempts left : 5
```

## Commands

> general commands

S : WELCOME - HELP FOR COMMANDS

C : PLAY : start a game

C: QUIT
S: BYE

C: HELP
S: 
PLAY 
QUIT
HINT []
GUESS []
etc

C : HIGHSCORE [word]
S : if word -> highscore; else "no highscore for this word"

> game commands

C : HINT : ask a hint once
    S  : vowel or consonant
    C: V / C
    S: [letter]

C : GUESS [word]
S : main interface

C: FF // GIVEUP
S: YOU LOST THE GAME. WORD WAS [XXXX]

##  CODES :
200 : ok

## Error types :
- Game commands outside a game
- Guess invalid input (not a word, outside of dictionary etc.) 
- ask for hint twice
- invalid command / parameter
