# KathaReel

Turns a one-line idea into a story, then episodes, then one video per episode.

**Working today:** sign in, type an idea, compare three scored stories and pick one. KathaReel writes three episodes with scenes and shots, fixes the look of every character, place and prop, draws every shot, gives every character a voice, and makes one MP4 per episode. You can do it step by step, or click **Make all videos** once. Everything is saved, and long work goes on after a restart.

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

Sign in as **Chirag** (creates and changes stories) or **Admin** (also sees the Operations page and manages people). Both start with the password `123456`; click your name at the top to choose your own.

For real stories, open `.env`, set `KATHAREEL_PROVIDER` to `anthropic` or `gemini`, fill in that key, and run step 3 again. Press Ctrl+C to stop the app.

To also test the database code (it uses a temporary area, never your stories):
`KATHAREEL_TEST_DB_URL=jdbc:postgresql://localhost:5432/kathareel ./mvnw test`

To stay in the terminal instead: `./mvnw -q compile exec:java -Dexec.args="A boy finds an old bat"`

In IntelliJ: open this folder, set the project SDK to 21, and run `Main`.

## Real pictures

The app starts with sample pictures: coloured cards that show the text sent to the image model. For real pictures, drawn free on a Mac with an Apple chip and at least 16 GB of memory:

```bash
curl -LsSf https://astral.sh/uv/install.sh | sh      # 1. the installer tool, once
~/.local/bin/uv tool install mflux                   # 2. the image tool, once
~/.local/bin/mflux-generate-flux2 --model flux2-klein-4b --quantize 8 --steps 4 \
  --width 768 --height 768 --prompt "A cartoon boy with a cricket bat" --output ~/Desktop/test.png
```

The last command downloads the model the first time (several GB) and then draws a test picture on your Desktop. When it looks right, set `KATHAREEL_IMAGE_PROVIDER=local` in `.env` and restart the app.

### Online instead, with Cloudflare

The same model runs on Cloudflare Workers AI, free up to a daily limit (about 75 pictures). Pictures and their descriptions are sent to Cloudflare.

1. Create a free account at https://dash.cloudflare.com and open **Workers AI**.
2. Choose **Use REST API**, then **Create a Workers AI API Token**. Copy the token and the Account ID.
3. In `.env`, set `KATHAREEL_IMAGE_PROVIDER=cloudflare`, `CLOUDFLARE_ACCOUNT_ID` and `CLOUDFLARE_API_TOKEN`, and restart the app.

You can switch between `local` and `cloudflare` at any time. Finished pictures stay.

## Voices and video

Both are free and need only the tool `uv` from "Real pictures" above. Nothing else has to be installed:

- **Voices** come from the Kokoro model, which runs on this computer. The first line downloads it (about 120 MB, plus its Python packages), so it takes a minute or two. Later lines take a few seconds.
- **Video** is made by FFmpeg. If it is not installed, `uv` downloads a copy (about 21 MB) when you make the first video.

Characters get a voice that fits their look, and you can choose another on the **Voices** tab. A shot waits until its line is finished. The voices do not act out emotions yet.

To check the whole flow without voices, set `KATHAREEL_VOICE_PROVIDER=sample` in `.env`.

## Watching the app

| Where | What you find |
|---|---|
| **Operations** page (Admin) | Health, alerts, speed, quality checks of the agents, people, and every step of a trace |
| `data/logs/` | JSON log lines with trace IDs; old files are removed on their own |
| `/health/live`, `/health/ready` | For tools that check if the app is up; no sign-in needed |
| `/metrics` (Admin) | The same numbers in the format Prometheus reads |

When something fails, the message ends with a trace ID. Paste it under **Follow a trace** to see what happened.

After changing a prompt or model, click **Check the agents** and compare the result with the last one. It asks the text model about 8 times.

## If something fails

| You see | Do this |
|---|---|
| `Unable to find any JVMs matching version "21"` | Install a Java 21 JDK, or use the one IntelliJ downloaded |
| `release version 21 not supported` | `JAVA_HOME` points to an older Java; run the `export` line again |
| `Failed to fetch https://repo.maven.apache.org/...` | Your network blocks Maven Central; try without the VPN or office network |
| `Could not open the database` | Open Postgres.app and press Start |
| `database "kathareel" does not exist` | Run `/Applications/Postgres.app/Contents/Versions/latest/bin/createdb kathareel` |
| `The image tool is not installed` | Follow "Real pictures" above |
| `The tool uv ... is not installed` | Run the first command under "Real pictures" |
| `The line could not be spoken` | The first time needs internet access. To go on without voices, set `KATHAREEL_VOICE_PROVIDER=sample` |
| `Sign in first` after a restart | Your session ended after 7 days, or the password changed; sign in again |
| Forgot a password | In DBeaver, delete every row of the table `users` and restart: Chirag and Admin come back with the starting password |
| `is resting for a minute` | A model or tool failed three times in a row; wait a minute |
| `has no look yet` | The screenplay has a new name; click Find again under Characters and places |
| `Cloudflare answered 401` or `403` | The account ID or token in `.env` is wrong |
| `free Cloudflare pictures are used up` | Wait until 5:30 AM India time, or switch to `local` |
| `answered 401` | The key in `.env` is wrong |
| `Every model is busy or out of quota` | All free Gemini models refused; wait a minute. If it lasts, the daily limit is probably used up |

## Find your way around

```text
Main                     starts and stops the app
Features                 connects every agent, use case and adapter
Monitoring               connects health, metrics, alerts and traces

story, episode, screenplay, asset, frame, voice, video
                         one package per step, each with domain, application and adapter
picture                  the image tool that asset and frame share
production               one click: runs all steps as background jobs

account                  people, passwords, sessions
guard                    guardrails, tripwire, rate limits
job                      the queue in PostgreSQL and its workers
monitor                  health, metrics, alerts, saved spans
evaluation               quality checks of the agents
modelgateway             text models, retries, circuit breakers, switching models
web                      a small local web server
database, config, tool   connections and tables; settings, logs and traces; files and command line programs

resources/prompts        the prompts, one versioned file each
resources/evals          the fixed questions of the quality checks
resources/tools          the voice script
resources/web            the web screen
resources/db             the tables, one numbered file per change
```

- [Requirements](docs/REQUIREMENTS.md)
- [Plan](docs/PLAN.md)
- [Engineering rules](docs/ENGINEERING_RULES.md)
- [High-level design](https://claude.ai/artifact/DUhSgRE6VETxgyFqugoqTm) (private link)
