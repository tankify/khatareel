package com.kathareel.modelgateway.application;

/**
 * One request to a text model.
 *
 * @param name         prompt file name, used in logs and to choose sample replies
 * @param instructions what the agent must do
 * @param input        the creator's content the agent works on
 */
public record Prompt(String name, String instructions, String input) {
}
