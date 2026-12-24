package com.kathareel.web;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sends a file, or the part of it that a video or audio player asks for when someone jumps to another moment. */
final class FileSender {

    private static final Pattern RANGE = Pattern.compile("bytes=(\\d*)-(\\d*)");

    private FileSender() {
    }

    static void send(HttpExchange exchange, Path file, String contentType) throws IOException {
        long size = Files.size(file);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Accept-Ranges", "bytes");
        // A saved file never changes, because a new version gets a new name. So browsers may keep it.
        exchange.getResponseHeaders().set("Cache-Control", "private, max-age=31536000, immutable");

        String range = exchange.getRequestHeaders().getFirst("Range");
        Matcher asked = RANGE.matcher(range == null ? "" : range);
        if (!asked.matches() || asked.group(1).isEmpty() && asked.group(2).isEmpty()) {
            sendPart(exchange, file, 200, 0, size);
            return;
        }
        long start = asked.group(1).isEmpty()
                ? Math.max(0, size - number(asked.group(2)))
                : number(asked.group(1));
        long end = asked.group(1).isEmpty() || asked.group(2).isEmpty()
                ? size - 1
                : Math.min(size - 1, number(asked.group(2)));
        if (start > end) {
            exchange.getResponseHeaders().set("Content-Range", "bytes */" + size);
            exchange.sendResponseHeaders(416, -1);
            return;
        }
        exchange.getResponseHeaders().set("Content-Range", "bytes " + start + "-" + end + "/" + size);
        sendPart(exchange, file, 206, start, end - start + 1);
    }

    private static void sendPart(HttpExchange exchange, Path file, int status, long start, long length)
            throws IOException {
        exchange.sendResponseHeaders(status, length == 0 ? -1 : length);
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
            channel.position(start);
            InputStream from = Channels.newInputStream(channel);
            OutputStream to = exchange.getResponseBody();
            byte[] buffer = new byte[64 * 1024];
            long left = length;
            while (left > 0) {
                int read = from.read(buffer, 0, (int) Math.min(buffer.length, left));
                if (read < 0) {
                    break;
                }
                to.write(buffer, 0, read);
                left -= read;
            }
        }
    }

    private static long number(String digits) {
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("The Range header is not valid.");
        }
    }
}
