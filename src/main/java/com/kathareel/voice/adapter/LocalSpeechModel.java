package com.kathareel.voice.adapter;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.tool.CommandLineTool;
import com.kathareel.tool.ToolException;
import com.kathareel.voice.application.SpeechModel;
import com.kathareel.voice.domain.Voice;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * Speaks on this computer with the free Kokoro model. The work is done by resources/tools/speak.py, which "uv" runs.
 * The first line downloads the model, about 120 MB. See https://github.com/thewh1teagle/kokoro-onnx
 */
final class LocalSpeechModel implements SpeechModel {

    /** Long, because the first line also waits for the download. */
    private static final Duration TIME_LIMIT = Duration.ofMinutes(10);
    private static final String SCRIPT = "/tools/speak.py";

    private final List<Path> commandFolders;
    private final Path modelFolder;

    LocalSpeechModel(List<Path> commandFolders, Path modelFolder) {
        this.commandFolders = List.copyOf(commandFolders);
        this.modelFolder = modelFolder.toAbsolutePath();
    }

    @Override
    public byte[] speak(String text, Voice voice) {
        Path uv = CommandLineTool.find(commandFolders, "uv").orElseThrow(() -> new ModelException(
                "The tool uv, which runs the voices, is not installed. See 'Voices and video' in README.md, or set "
                        + "KATHAREEL_VOICE_PROVIDER=sample in .env.", false));
        try {
            Path folder = Files.createTempDirectory("kathareel-voice");
            Path script = folder.resolve("speak.py");
            Path line = folder.resolve("line.txt");
            Path sound = folder.resolve("line.wav");
            try {
                copyScriptTo(script);
                Files.writeString(line, text);
                new CommandLineTool(uv, TIME_LIMIT).run(List.of("run", "--quiet", "--script", script.toString(),
                        "--text-file", line.toString(), "--output", sound.toString(),
                        "--model-folder", modelFolder.toString(),
                        "--voice", voice.model(), "--language", voice.language(),
                        "--pitch", String.valueOf(voice.pitch())));
                return Files.readAllBytes(sound);
            } finally {
                for (Path file : List.of(script, line, sound, folder)) {
                    Files.deleteIfExists(file);
                }
            }
        } catch (ToolException e) {
            throw new ModelException("The line could not be spoken. " + e.getMessage(), e.retryable(), e);
        } catch (IOException e) {
            throw new ModelException("The line could not be spoken: " + e.getMessage(), false, e);
        }
    }

    private static void copyScriptTo(Path file) throws IOException {
        try (InputStream script = LocalSpeechModel.class.getResourceAsStream(SCRIPT)) {
            if (script == null) {
                throw new IOException("Missing file resources" + SCRIPT);
            }
            Files.copy(script, file);
        }
    }
}
