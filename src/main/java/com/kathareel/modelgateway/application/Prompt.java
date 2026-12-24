package com.kathareel.modelgateway.application;

/**
 * One request to a text model.
 *
 * @param name         prompt file name, used in logs and to choose sample replies
 * @param instructions what the agent must do
 * @param input        the creator's content the agent works on
 */
public record Prompt(String name, String instructions, String input) {

    /** Shows the model its own reply, so that it mends that one instead of making new mistakes in a new one. */
    public Prompt withCorrection(String lastReply, String problem) {
        return new Prompt(name,
                instructions + "\n\nYour last reply is in <last_reply>. It was rejected: " + problem
                        + "\nFix exactly these problems, keep everything else as it is, and send the whole JSON again.",
                input + "\n\n<last_reply>\n" + lastReply + "\n</last_reply>");
    }
}
