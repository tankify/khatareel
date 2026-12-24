package com.kathareel.screenplay.adapter;

import com.kathareel.screenplay.application.EditShot;
import com.kathareel.screenplay.application.ScreenplayRepository;
import com.kathareel.screenplay.application.WriteScreenplay;
import com.kathareel.screenplay.domain.Scene;
import com.kathareel.screenplay.domain.Screenplay;
import com.kathareel.screenplay.domain.Shot;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.util.List;
import java.util.UUID;

/** Offers the screenplay use cases to the web screen. */
public final class ScreenplayApi implements WebFeature {

    private final WriteScreenplay writeScreenplay;
    private final EditShot editShot;
    private final ScreenplayRepository repository;

    public ScreenplayApi(WriteScreenplay writeScreenplay, EditShot editShot, ScreenplayRepository repository) {
        this.writeScreenplay = writeScreenplay;
        this.editShot = editShot;
        this.repository = repository;
    }

    @Override
    public void addTo(WebServer server) {
        server.getById("/api/screenplay", "episodeId", this::find);
        server.post("/api/screenplay/write", WriteRequest.class, this::write);
        server.post("/api/screenplay/edit-shot", EditRequest.class, this::edit);
    }

    private ScreenplayView find(UUID episodeId) {
        return repository.findByEpisode(episodeId).map(ScreenplayView::of)
                .orElse(new ScreenplayView(episodeId, 0, List.of()));
    }

    private ScreenplayView write(WriteRequest request) {
        requireId(request.episodeId(), "episodeId");
        return ScreenplayView.of(writeScreenplay.forEpisode(request.episodeId()));
    }

    private ScreenplayView edit(EditRequest request) {
        requireId(request.episodeId(), "episodeId");
        requireId(request.shotId(), "shotId");
        return ScreenplayView.of(editShot.edit(request.episodeId(), request.shotId(), new EditShot.Change(
                request.action(), request.speaker(), request.line(), request.emotion(), request.seconds())));
    }

    private static void requireId(UUID id, String name) {
        if (id == null) {
            throw new IllegalArgumentException("The request needs a " + name + ".");
        }
    }

    record WriteRequest(UUID episodeId) {
    }

    record EditRequest(UUID episodeId, UUID shotId, String action, String speaker, String line,
                       String emotion, int seconds) {
    }

    record ScreenplayView(UUID episodeId, int totalSeconds, List<SceneView> scenes) {

        static ScreenplayView of(Screenplay screenplay) {
            return new ScreenplayView(screenplay.episodeId(), screenplay.totalSeconds(),
                    screenplay.scenes().stream().map(SceneView::of).toList());
        }
    }

    record SceneView(UUID id, int number, String place, String timeOfDay, List<ShotView> shots) {

        static SceneView of(Scene scene) {
            return new SceneView(scene.id(), scene.number(), scene.place(), scene.timeOfDay(),
                    scene.shots().stream().map(ShotView::of).toList());
        }
    }

    record ShotView(UUID id, int number, String action, List<String> characters, String speaker, String line,
                    String emotion, int seconds) {

        static ShotView of(Shot shot) {
            return new ShotView(shot.id(), shot.number(), shot.action(), shot.characters(), shot.speaker(),
                    shot.line(), shot.emotion(), shot.seconds());
        }
    }
}
