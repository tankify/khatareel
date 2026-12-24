package com.kathareel.voice.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.kathareel.voice.domain.Voice.Kind;
import java.util.List;
import org.junit.jupiter.api.Test;

class CastingTest {

    @Test
    void readsTheKindOfVoiceFromTheLook() {
        assertEquals(Kind.BOY, kind("the boy in the blue shirt. A slim ten-year-old boy with curly hair"));
        assertEquals(Kind.GIRL, kind("the girl with braids. A 9 years old girl"));
        assertEquals(Kind.MAN, kind("the man in cricket whites. A fit man of about forty with grey at the sides"));
        assertEquals(Kind.WOMAN, kind("the woman in the green sari. A tall woman of thirty"));
        assertEquals(Kind.OLD_MAN, kind("the coach. A heavy man of about sixty with a grey moustache"));
        assertEquals(Kind.OLD_WOMAN, kind("the lady with the cane. A 72-year-old woman"));
        assertEquals(Kind.BOY, kind("the runner. A 14-year-old with short hair in a red vest"));
        assertEquals(Kind.NARRATOR, new Speaker("Narrator", "").kind());
    }

    @Test
    void everyLanguageHasAVoiceForEveryKind() {
        for (String language : List.of("English", "hindi")) {
            VoiceLibrary library = VoiceLibrary.forLanguage(language);
            for (Kind kind : Kind.values()) {
                assertEquals(library.choose(kind, List.of()), library.get(library.choose(kind, List.of()).id()));
            }
            assertEquals(library.all().size(), library.all().stream().map(Voice::id).distinct().count());
        }
        assertThrows(IllegalArgumentException.class, () -> VoiceLibrary.forLanguage("Klingon"));
    }

    @Test
    void twoBoysSoundDifferentWhileVoicesLast() {
        VoiceLibrary library = VoiceLibrary.forLanguage("English");
        Voice first = library.choose(Kind.BOY, List.of());

        assertFalse(first.equals(library.choose(Kind.BOY, List.of(first.id()))));
        List<String> all = library.all().stream().map(Voice::id).toList();
        assertEquals(first, library.choose(Kind.BOY, all));
    }

    @Test
    void charactersDoNotGetTheNarratorsVoiceWhileOthersAreFree() {
        VoiceLibrary library = VoiceLibrary.forLanguage("English");

        assertFalse(library.choose(Kind.MAN, List.of()).suits().contains(Kind.NARRATOR));
        assertFalse(library.choose(Kind.WOMAN, List.of()).suits().contains(Kind.NARRATOR));
    }

    private static Kind kind(String look) {
        return new Speaker("Somebody", look).kind();
    }
}
