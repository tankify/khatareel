package com.kathareel.modelgateway.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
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
    void tellsTheModelWhichRuleItBrokeAndAsksOnceMore() {
        List<Prompt> sent = new ArrayList<>();
        JsonModel model = new JsonModel(prompt -> {
            sent.add(prompt);
            return sent.size() == 1 ? "{\"title\": \"too long\"}" : "{\"title\": \"ok\"}";
        });

        assertEquals("ok", model.askWithRules(PROMPT, Reply.class, PromptAndJsonTest::shortTitle));
        assertTrue(sent.get(1).instructions().contains("The title is too long"));
    }

    @Test
    void givesUpAfterTheSecondBrokenRule() {
        JsonModel model = new JsonModel(prompt -> "{\"title\": \"too long\"}");

        ModelException e = assertThrows(ModelException.class,
                () -> model.askWithRules(PROMPT, Reply.class, PromptAndJsonTest::shortTitle));
        assertTrue(e.getMessage().contains("The title is too long"));
    }

    private static String shortTitle(Reply reply) {
        if (reply.title().length() > 5) {
            throw new IllegalArgumentException("The title is too long");
        }
        return reply.title();
    }

    @Test
    void treatsPlaceholdersInTheIdeaAsPlainText() {
        Prompt prompt = PromptTemplate.load("story-writer-v1")
                .fill(Map.of("idea", "costs $1 {{storyCount}}", "storyCount", "3"));

        assertTrue(prompt.input().contains("costs $1 {{storyCount}}"));
    }
}
