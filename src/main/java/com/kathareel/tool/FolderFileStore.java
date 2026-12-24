package com.kathareel.tool;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.regex.Pattern;

/** Keeps files in a folder on this computer. S3 can replace it behind the same interface. */
public final class FolderFileStore implements FileStore {

    private final Path folder;
    private final String extension;
    /** Only names we made ourselves, so a request can never reach another file. */
    private final Pattern ownNames;

    public FolderFileStore(Path folder, String extension) {
        this.folder = folder.toAbsolutePath();
        this.extension = extension;
        this.ownNames = Pattern.compile("[0-9a-f-]{36}\\." + Pattern.quote(extension));
    }

    @Override
    public String save(byte[] content) {
        String name = newName();
        try {
            Files.createDirectories(folder);
            Files.write(folder.resolve(name), content);
            return name;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save a file in " + folder, e);
        }
    }

    @Override
    public String adopt(Path file) {
        String name = newName();
        try {
            Files.createDirectories(folder);
            Files.move(file, folder.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            return name;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not move a file into " + folder, e);
        }
    }

    @Override
    public Path locate(String name) {
        Path file = ownNames.matcher(name).matches() ? folder.resolve(name) : null;
        if (file == null || !Files.exists(file)) {
            throw new IllegalArgumentException("File " + name + " was not found.");
        }
        return file;
    }

    private String newName() {
        return UUID.randomUUID() + "." + extension;
    }
}
