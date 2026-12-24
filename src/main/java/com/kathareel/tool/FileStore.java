package com.kathareel.tool;

import java.nio.file.Path;

/** Keeps finished files of one kind: pictures, voices or videos. The database stores only the names returned here. */
public interface FileStore {

    /** @return the name of the saved file */
    String save(byte[] content);

    /** Moves a finished file into the store. Better than {@link #save} for big files. */
    String adopt(Path file);

    /** @throws IllegalArgumentException if there is no such file */
    Path locate(String name);
}
