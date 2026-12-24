package com.kathareel.video.adapter;

import com.kathareel.video.domain.Clip;
import com.kathareel.video.domain.Clip.Kind;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Draws the words of a clip on a see-through picture that is laid over the video. Drawing them in Java works with
 * every FFmpeg, also those without text support, and with every script this computer has a font for.
 */
final class WordCard {

    private static final int SIDE_MARGIN = 110;
    private static final int BOTTOM_MARGIN = 46;
    private static final int SUBTITLE_SIZE = 36;
    private static final int MIN_SUBTITLE_SIZE = 22;
    private static final int MAX_SUBTITLE_LINES = 2;
    private static final int SMALL_TITLE_SIZE = 38;
    private static final int BIG_TITLE_SIZE = 76;
    private static final Color SHADE = new Color(18, 8, 24, 165);
    private static final Color OUTLINE = new Color(0, 0, 0, 225);
    private static final Color YELLOW = new Color(255, 198, 46);

    private final int width;
    private final int height;

    WordCard(int width, int height) {
        this.width = width;
        this.height = height;
    }

    void draw(Clip clip, Path png) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D pen = image.createGraphics();
        pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (clip.kind() != Kind.SHOT) {
            drawTitle(pen, clip.text());
        } else if (!clip.text().isBlank()) {
            drawSubtitle(pen, clip.text());
        }
        pen.dispose();
        ImageIO.write(image, "png", png.toFile());
    }

    private void drawSubtitle(Graphics2D pen, String text) {
        int size = SUBTITLE_SIZE;
        List<String> lines = wrap(pen, text, size);
        while (lines.size() > MAX_SUBTITLE_LINES && size > MIN_SUBTITLE_SIZE) {
            size -= 2;
            lines = wrap(pen, text, size);
        }
        drawLines(pen, lines, height - BOTTOM_MARGIN - lineHeight(pen) * lines.size(), Color.WHITE);
    }

    /** The first line is small, such as "Episode 1", when a bigger one follows it. */
    private void drawTitle(Graphics2D pen, String text) {
        pen.setColor(SHADE);
        pen.fillRect(0, 0, width, height);
        String[] parts = text.split("\n", 2);
        List<String> big = wrap(pen, parts[parts.length - 1], BIG_TITLE_SIZE);
        int bigHeight = lineHeight(pen) * big.size();
        int top = (height - bigHeight) / 2;
        drawLines(pen, big, top, Color.WHITE);
        if (parts.length == 2) {
            List<String> small = wrap(pen, parts[0], SMALL_TITLE_SIZE);
            drawLines(pen, small, top - lineHeight(pen) - 8, YELLOW);
        }
    }

    private List<String> wrap(Graphics2D pen, String text, int size) {
        pen.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
        FontMetrics metrics = pen.getFontMetrics();
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.strip().split("\\s+")) {
            if (!line.isEmpty() && metrics.stringWidth(line + " " + word) > width - 2 * SIDE_MARGIN) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        lines.add(line.toString());
        return lines;
    }

    private void drawLines(Graphics2D pen, List<String> lines, int top, Color color) {
        FontMetrics metrics = pen.getFontMetrics();
        int y = top + metrics.getAscent();
        pen.setStroke(new BasicStroke(pen.getFont().getSize() / 6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (String line : lines) {
            TextLayout layout = new TextLayout(line, pen.getFont(), pen.getFontRenderContext());
            double x = (width - layout.getAdvance()) / 2;
            Shape letters = layout.getOutline(AffineTransform.getTranslateInstance(x, y));
            pen.setColor(OUTLINE);
            pen.draw(letters);
            pen.setColor(color);
            pen.fill(letters);
            y += lineHeight(pen);
        }
    }

    private static int lineHeight(Graphics2D pen) {
        return pen.getFontMetrics().getHeight();
    }
}
