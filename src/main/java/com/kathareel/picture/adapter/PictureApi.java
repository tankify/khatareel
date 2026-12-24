package com.kathareel.picture.adapter;

import com.kathareel.tool.FileStore;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;

/** Shows saved pictures on the web screen. */
public final class PictureApi implements WebFeature {

    private final FileStore store;

    public PictureApi(FileStore store) {
        this.store = store;
    }

    @Override
    public void addTo(WebServer server) {
        server.getFile("/api/pictures", "image/png", store::locate);
    }
}
