package com.kathareel.picture.adapter;

import com.kathareel.picture.application.ImageModel;
import com.kathareel.picture.application.ImagePrompt;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Draws a coloured card with the prompt on it, so the whole flow can be tried in seconds. */
final class SampleImageModel implements ImageModel {

    private static final int MARGIN = 40;

    @Override
    public byte[] draw(ImagePrompt prompt) {
        int width = prompt.shape().width();
        int height = prompt.shape().height();
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D pen = image.createGraphics();
        pen.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        pen.setColor(Color.getHSBColor((prompt.seed() % 360) / 360f, 0.35f, 0.95f));
        pen.fillRect(0, 0, width, height);
        pen.setColor(Color.DARK_GRAY);
        pen.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 34));
        pen.drawString("Sample picture", MARGIN, 70);
        pen.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 21));
        drawWrapped(pen, "References: " + prompt.references().size() + ". " + prompt.text(), width, height);
        pen.dispose();
        try {
            return Images.toPng(image);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not make the sample picture", e);
        }
    }

    private static void drawWrapped(Graphics2D pen, String text, int width, int height) {
        FontMetrics metrics = pen.getFontMetrics();
        StringBuilder line = new StringBuilder();
        int y = 115;
        for (String word : text.split("\\s+")) {
            if (metrics.stringWidth(line + " " + word) > width - 2 * MARGIN) {
                pen.drawString(line.toString(), MARGIN, y);
                line.setLength(0);
                y += metrics.getHeight();
                if (y > height - MARGIN) {
                    return;
                }
            }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        pen.drawString(line.toString(), MARGIN, y);
    }
}
