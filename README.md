# KathaReel

Turns a one-line idea into a story, then episodes, then one video per episode.

**Working today (step A1):** a web screen where you type an idea, compare three scored stories and pick one. Everything is saved in `data/stories`.

## Run it

You need a Java 21 JDK and internet access. Maven downloads itself on the first run.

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

To stay in the terminal instead: `./mvnw -q compile exec:java -Dexec.args="A boy finds an old bat"`

In IntelliJ: open this folder, set the project SDK to 21, and run `Main`.

## If something fails

| You see | Do this |
|---|---|
| `Unable to find any JVMs matching version "21"` | Install a Java 21 JDK, or use the one IntelliJ downloaded |
| `release version 21 not supported` | `JAVA_HOME` points to an older Java; run the `export` line again |
| `Failed to fetch https://repo.maven.apache.org/...` | Your network blocks Maven Central; try without the VPN or office network |
| `answered 401` | The key in `.env` is wrong |
| `answered 429` | You reached the provider's limit; wait, then try again |

## Find your way around

```text
Main                     wires everything together
web                      a small local web server
story/domain             Idea, Story, Score: plain rules
story/application        StoryWriter, StoryJudge, CreateStories
story/adapter            web calls, saved files, terminal output
modelgateway/application TextModel, the interface every provider implements
modelgateway/adapter     Anthropic, Gemini, sample, retries
resources/prompts        the prompts, one versioned file each
resources/web            the web screen
```

- [Requirements](docs/REQUIREMENTS.md)
- [Plan](docs/PLAN.md)
- [Engineering rules](docs/ENGINEERING_RULES.md)
- [High-level design](https://claude.ai/artifact/DUhSgRE6VETxgyFqugoqTm) (private link)
