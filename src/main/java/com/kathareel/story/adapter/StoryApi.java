package com.kathareel.story.adapter;

import com.kathareel.story.application.CreateStories;
import com.kathareel.story.application.SelectStory;
import com.kathareel.story.application.StoryRepository;
import com.kathareel.story.domain.Idea;
import com.kathareel.story.domain.ScoredStory;
import com.kathareel.story.domain.StoryBatch;
import com.kathareel.web.Role;
import com.kathareel.web.Visitor;
import com.kathareel.web.WebFeature;
import com.kathareel.web.WebServer;
import java.util.List;
import java.util.UUID;

/** Offers the story use cases to the web screen. */
public final class StoryApi implements WebFeature {

    private static final int RECENT_LIMIT = 10;

    private final CreateStories createStories;
    private final SelectStory selectStory;
    private final StoryRepository repository;

    public StoryApi(CreateStories createStories, SelectStory selectStory, StoryRepository repository) {
        this.createStories = createStories;
        this.selectStory = selectStory;
        this.repository = repository;
    }

    @Override
    public void addTo(WebServer server) {
        server.getAs("/api/stories/recent", Role.VIEWER, this::recent);
        server.postAs("/api/stories/create", Role.CREATOR, CreateRequest.class, this::create);
        server.post("/api/stories/select", SelectRequest.class, this::select);
    }

    private List<BatchView> recent(Visitor visitor) {
        return repository.findRecent(visitor.id(), RECENT_LIMIT).stream().map(BatchView::of).toList();
    }

    private BatchView create(Visitor visitor, CreateRequest request) {
        return BatchView.of(createStories.from(Idea.by(visitor.id(), request.idea())));
    }

    private BatchView select(SelectRequest request) {
        if (request.batchId() == null || request.storyId() == null) {
            throw new IllegalArgumentException("Both batchId and storyId are needed to pick a story.");
        }
        return BatchView.of(selectStory.select(request.batchId(), request.storyId()));
    }

    record CreateRequest(String idea) {
    }

    record SelectRequest(UUID batchId, UUID storyId) {
    }

    /** What the screen receives. Kept apart from the domain so either can change alone. */
    record BatchView(UUID id, String idea, UUID selectedStoryId, List<StoryView> stories) {

        static BatchView of(StoryBatch batch) {
            return new BatchView(batch.id(), batch.idea().text(), batch.selectedStoryId(),
                    batch.stories().stream().map(StoryView::of).toList());
        }
    }

    record StoryView(UUID id, String title, String logline, String body,
                     double average, int hook, int arc, int ideaFit, String reason) {

        static StoryView of(ScoredStory scored) {
            return new StoryView(scored.story().id(), scored.story().title(), scored.story().logline(),
                    scored.story().body(), scored.score().average(), scored.score().hook(), scored.score().arc(),
                    scored.score().ideaFit(), scored.score().reason());
        }
    }
}
