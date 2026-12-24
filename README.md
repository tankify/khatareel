# KathaReel

Turns a one-line idea into a story, then episodes, then one video per episode.

**Working today (steps A1 and A2):** a web screen where you type an idea, compare three scored stories, pick one, and turn it into three episodes, and write each episode's scenes and shots. Everything is saved in PostgreSQL.

## Run it

You need a Java 21 JDK, internet access, and [Postgres.app](https://postgresapp.com) running with a database named `kathareel`. The app creates its own tables. Maven downloads itself on the first run.

One time only, create the file that tells `mvnw` which Maven to download:

```bash
cd /Users/buggaji/Desktop/JIoSTar/kathareel
mkdir -p .mvn/wrapper
echo 'distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.10.2/apache-maven-3.10.2-bin.zip' > .mvn/wrapper/maven-wrapper.properties
```

Then:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)

./mvnw test                      # 1. build and run the tests
cp .env.example .env             # 2. create your settings (starts on canned sample stories)
./mvnw -q compile exec:java      # 3. run, then open http://localhost:8080
```

For real stories, open `.env`, set `KATHAREEL_PROVIDER` to `anthropic` or `gemini`, fill in that key, and run step 3 again. Press Ctrl+C to stop the app.

To also test the database code (it uses a temporary area, never your stories):
`KATHAREEL_TEST_DB_URL=jdbc:postgresql://localhost:5432/kathareel ./mvnw test`

To stay in the terminal instead: `./mvnw -q compile exec:java -Dexec.args="A boy finds an old bat"`

In IntelliJ: open this folder, set the project SDK to 21, and run `Main`.

## If something fails

| You see | Do this |
|---|---|
| `Unable to find any JVMs matching version "21"` | Install a Java 21 JDK, or use the one IntelliJ downloaded |
| `release version 21 not supported` | `JAVA_HOME` points to an older Java; run the `export` line again |
| `Failed to fetch https://repo.maven.apache.org/...` | Your network blocks Maven Central; try without the VPN or office network |
| `Could not open the database` | Open Postgres.app and press Start |
| `database "kathareel" does not exist` | Run `/Applications/Postgres.app/Contents/Versions/latest/bin/createdb kathareel` |
| `answered 401` | The key in `.env` is wrong |
| `Every model is busy or out of quota` | All free Gemini models refused; wait a minute. If it lasts, the daily limit is probably used up |

## Find your way around

```text
Main                     wires everything together
web                      a small local web server
story/domain             Idea, Story, Score: plain rules
story/application        StoryWriter, StoryJudge, CreateStories
story/adapter            web calls, database code, terminal output
database                 connection, transactions, table updates
episode                  the same three layers, for the series outline
screenplay               the same three layers, for scenes and shots
modelgateway/application TextModel, the interface every provider implements
modelgateway/adapter     Anthropic, Gemini, sample, retries, switching models
resources/prompts        the prompts, one versioned file each
resources/web            the web screen
resources/db             the tables, one numbered file per change
```

- [Requirements](docs/REQUIREMENTS.md)
- [Plan](docs/PLAN.md)
- [Engineering rules](docs/ENGINEERING_RULES.md)
- [High-level design](https://claude.ai/artifact/DUhSgRE6VETxgyFqugoqTm) (private link)
