package com.kathareel.picture.application;

import java.nio.file.Path;
import java.util.List;

/**
 * One request for a picture.
 *
 * @param references pictures the model must follow, in the order the text calls them image 1, image 2 and so on
 * @param seed       the same prompt and seed give the same picture again
 */
public record ImagePrompt(String text, List<Path> references, Shape shape, long seed) {

    public ImagePrompt {
        references = List.copyOf(references);
    }

    /** Sizes are multiples of 16, which image models need. */
    public enum Shape {
        SQUARE(768, 768),
        WIDE(1024, 576);

        private final int width;
        private final int height;

        Shape(int width, int height) {
            this.width = width;
            this.height = height;
        }

        public int width() {
            return width;
        }

        public int height() {
            return height;
        }
    }
}
