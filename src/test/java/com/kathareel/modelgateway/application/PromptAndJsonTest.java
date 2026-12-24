package com.kathareel.modelgateway.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class PromptAndJsonTest {

    private static final Prompt PROMPT = new Prompt("test", "instructions", "input");

    record Reply(String title) {
    }

    @Test
    void readsJsonInsideACodeFence() {
        JsonModel model = new JsonModel(prompt -> "Here you go:\n```json\n{\"title\": \"Hello\"}\n```");

        assertEquals("Hello", model.ask(PROMPT, Reply.class).title());
    }

    @Test
    void explainsAReplyWithoutJson() {
        JsonModel model = new JsonModel(prompt -> "Sorry, no.");

        assertThrows(ModelException.class, () -> model.ask(PROMPT, Reply.class));
    }

    @Test
    void treatsPlaceholdersInTheIdeaAsPlainText() {
        Prompt prompt = PromptTemplate.load("story-writer-v1")
                .fill(Map.of("idea", "costs $1 {{storyCount}}", "storyCount", "3"));

        assertTrue(prompt.input().contains("costs $1 {{storyCount}}"));
    }
}
