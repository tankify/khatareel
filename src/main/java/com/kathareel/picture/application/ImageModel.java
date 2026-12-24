package com.kathareel.picture.application;

import com.kathareel.modelgateway.application.ModelException;

/** Any model that draws. AssetDesigner and FrameAgent share it. */
public interface ImageModel {

    /**
     * @return the picture as PNG
     * @throws ModelException if the model cannot draw it
     */
    byte[] draw(ImagePrompt prompt);
}
