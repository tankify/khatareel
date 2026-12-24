package com.kathareel.frame.application;

import com.kathareel.frame.domain.Frame;
import java.util.List;
import java.util.UUID;

/** Where the pictures of shots are recorded. */
public interface FrameRepository {

    /** Saves the frame as the shot's only picture. */
    void save(Frame frame);

    List<Frame> findByShots(List<UUID> shotIds);
}
