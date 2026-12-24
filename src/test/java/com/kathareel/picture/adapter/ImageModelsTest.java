package com.kathareel.picture.adapter;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.kathareel.modelgateway.application.ModelException;
import com.kathareel.picture.application.ImagePrompt;
import com.kathareel.picture.application.ImagePrompt.Shape;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Replaces the real image tool with a small script that writes down how it was called. */
class ImageModelsTest {

    /** Saves its arguments, then writes "PNG" to the file after --output. */
    private static final String WORKING_TOOL = """
            #!/bin/sh
            printf '%s\\n' "$@" > "$(dirname "$0")/arguments.txt"
            while [ "$1" != "--output" ]; do shift; done
            printf 'PNG' > "$2"
            """;
    private static final String FAILING_TOOL = """
            #!/bin/sh
            echo "not enough memory"
            exit 1
            """;
    /** Would come out changed if a shell ever read it. */
    private static final String TEXT_WITH_SYMBOLS = "A \"red\" bat & a $HOME run; it's *great*";

    @Test
    void drawsWithoutReferencesAndPassesTheTextUnchanged() throws IOException {
        Path folder = folderWith(LocalImageModel.DRAW_COMMAND, WORKING_TOOL);

        byte[] png = new LocalImageModel(List.of(folder))
                .draw(new ImagePrompt(TEXT_WITH_SYMBOLS, List.of(), Shape.SQUARE, 7));

        assertArrayEquals("PNG".getBytes(), png);
        List<String> arguments = Files.readAllLines(folder.resolve("arguments.txt"));
        assertEquals(List.of("--model", "flux2-klein-4b", "--quantize", "8", "--steps", "4",
                "--width", "768", "--height", "768", "--seed", "7", "--output"), arguments.subList(0, 13));
        assertEquals(TEXT_WITH_SYMBOLS, arguments.get(arguments.size() - 1));
    }

    @Test
    void givesReferencesInOrder() throws IOException {
        Path folder = folderWith(LocalImageModel.DRAW_WITH_REFERENCES_COMMAND, WORKING_TOOL);

        new LocalImageModel(List.of(folder)).draw(
                new ImagePrompt("A scene", List.of(Path.of("/a boy.png"), Path.of("/park.png")), Shape.WIDE, 7));

        List<String> arguments = Files.readAllLines(folder.resolve("arguments.txt"));
        int start = arguments.indexOf("--image-paths");
        assertEquals(List.of("/a boy.png", "/park.png", "--width", "1024", "--height", "576"),
                arguments.subList(start + 1, start + 7));
    }

    @Test
    void explainsAFailureAndAMissingTool() throws IOException {
        ImagePrompt prompt = new ImagePrompt("A scene", List.of(), Shape.WIDE, 7);
        Path folder = folderWith(LocalImageModel.DRAW_COMMAND, FAILING_TOOL);

        ModelException failed = assertThrows(ModelException.class,
                () -> new LocalImageModel(List.of(folder)).draw(prompt));
        ModelException missing = assertThrows(ModelException.class,
                () -> new LocalImageModel(List.of()).draw(prompt));

        assertTrue(failed.getMessage().contains("not enough memory"));
        assertTrue(missing.getMessage().contains("not installed"));
    }

    @Test
    void sampleModelMakesARealPngOfTheRightSize() throws IOException {
        byte[] png = new SampleImageModel().draw(new ImagePrompt("word ".repeat(300), List.of(), Shape.WIDE, 7));

        assertEquals(1024, ImageIO.read(new ByteArrayInputStream(png)).getWidth());
    }

    private static Path folderWith(String command, String script) throws IOException {
        Path folder = Files.createTempDirectory("tool");
        Path file = Files.writeString(folder.resolve(command), script);
        assertTrue(file.toFile().setExecutable(true));
        return folder;
    }
}
