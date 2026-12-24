package com.kathareel.voice.adapter;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.tool.FileCache;
import com.kathareel.voice.domain.Voice;
import com.kathareel.voice.domain.VoiceLibrary;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Replaces "uv" with a small script that writes down how it was called. */
class LocalSpeechModelTest {

    private static final String FAKE_UV = """
            #!/bin/sh
            here="$(dirname "$0")"
            printf '%s\\n' "$@" > "$here/arguments.txt"
            while [ $# -gt 0 ]; do
              case "$1" in
                --script) cp "$2" "$here/script.py";;
                --text-file) cp "$2" "$here/line.txt";;
                --output) printf 'WAV' > "$2";;
              esac
              shift
            done
            """;
    private static final Voice VOICE = VoiceLibrary.forLanguage("English").get("boy-bright");

    @Test
    void givesTheLineUnchangedAndTheRightVoice() throws IOException {
        Path folder = Files.createTempDirectory("tool");
        assertTrue(Files.writeString(folder.resolve("uv"), FAKE_UV).toFile().setExecutable(true));
        String line = "\"Sir\" & $HOME, it's `me`! नमस्ते";

        byte[] wav = new LocalSpeechModel(List.of(folder), folder.resolve("model")).speak(line, VOICE);

        assertArrayEquals("WAV".getBytes(), wav);
        assertEquals(line, Files.readString(folder.resolve("line.txt")));
        assertTrue(Files.readString(folder.resolve("script.py")).contains("def main()"));
        List<String> arguments = Files.readAllLines(folder.resolve("arguments.txt"));
        assertEquals(List.of("--voice", "af_jessica", "--language", "en-us", "--pitch", "1.2"),
                arguments.subList(arguments.indexOf("--voice"), arguments.size()));
    }

    @Test
    void explainsWhatToInstall() {
        ModelException e = assertThrows(ModelException.class,
                () -> new LocalSpeechModel(List.of(), Path.of("model")).speak("Hello", VOICE));

        assertTrue(e.getMessage().contains("README"));
    }

    @Test
    void speaksTheSameLineOnlyOnce() throws IOException {
        AtomicInteger calls = new AtomicInteger();
        CachingSpeechModel model = new CachingSpeechModel((text, voice) -> {
            calls.incrementAndGet();
            return text.getBytes();
        }, new FileCache(Files.createTempDirectory("voices"), "wav"));

        model.speak("One tip", VOICE);
        assertArrayEquals("One tip".getBytes(), model.speak("One tip", VOICE));
        model.speak("One tip", VoiceLibrary.forLanguage("English").get("boy-calm"));

        assertEquals(2, calls.get());
    }
}
