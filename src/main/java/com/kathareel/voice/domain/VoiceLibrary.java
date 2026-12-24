package com.kathareel.voice.domain;

import com.kathareel.voice.domain.Voice.Kind;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** All voices of one language. */
public final class VoiceLibrary {

    private static final String AMERICAN = "en-us";
    private static final String BRITISH = "en-gb";
    private static final String HINDI = "hi";

    /**
     * The narrators come last, so a character gets one of their voices only when nothing else is left.
     * Children are spoken by raised women's voices, as in most cartoons.
     */
    private static final List<Voice> ENGLISH_VOICES = List.of(
            voice("boy-bright", "Boy, bright", "af_jessica", AMERICAN, 1.20, Kind.BOY),
            voice("boy-calm", "Boy, calm", "af_sarah", AMERICAN, 1.25, Kind.BOY),
            voice("boy-older", "Boy, older", "am_eric", AMERICAN, 1.22, Kind.BOY),
            voice("girl-bright", "Girl, bright", "af_bella", AMERICAN, 1.28, Kind.GIRL),
            voice("girl-calm", "Girl, calm", "af_aoede", AMERICAN, 1.28, Kind.GIRL),
            voice("man-friendly", "Man, friendly", "am_michael", AMERICAN, 1.0, Kind.MAN),
            voice("man-strong", "Man, strong", "am_fenrir", AMERICAN, 1.0, Kind.MAN),
            voice("man-british", "Man, British", "bm_george", BRITISH, 1.0, Kind.MAN, Kind.OLD_MAN),
            voice("man-old", "Older man, deep", "am_onyx", AMERICAN, 0.94, Kind.OLD_MAN),
            voice("woman-clear", "Woman, clear", "af_kore", AMERICAN, 1.0, Kind.WOMAN),
            voice("woman-british", "Woman, British", "bf_emma", BRITISH, 1.0, Kind.WOMAN),
            voice("woman-old", "Older woman", "bf_isabella", BRITISH, 0.92, Kind.OLD_WOMAN),
            voice("narrator-warm", "Narrator, warm", "af_heart", AMERICAN, 1.0, Kind.NARRATOR, Kind.WOMAN),
            voice("narrator-story", "Narrator, storyteller", "bm_fable", BRITISH, 1.0, Kind.NARRATOR, Kind.MAN));

    private static final List<Voice> HINDI_VOICES = List.of(
            voice("hindi-boy", "Boy", "hf_beta", HINDI, 1.20, Kind.BOY),
            voice("hindi-boy-calm", "Boy, calm", "hf_alpha", HINDI, 1.16, Kind.BOY),
            voice("hindi-girl", "Girl", "hf_alpha", HINDI, 1.22, Kind.GIRL),
            voice("hindi-man", "Man", "hm_omega", HINDI, 1.0, Kind.MAN),
            voice("hindi-man-calm", "Man, calm", "hm_psi", HINDI, 1.0, Kind.MAN),
            voice("hindi-man-old", "Older man", "hm_psi", HINDI, 0.92, Kind.OLD_MAN),
            voice("hindi-woman", "Woman", "hf_beta", HINDI, 1.0, Kind.WOMAN),
            voice("hindi-woman-old", "Older woman", "hf_beta", HINDI, 0.92, Kind.OLD_WOMAN),
            voice("hindi-narrator", "Narrator", "hf_alpha", HINDI, 1.0, Kind.NARRATOR, Kind.WOMAN));

    private final List<Voice> voices;

    private VoiceLibrary(List<Voice> voices) {
        this.voices = voices;
    }

    /** @throws IllegalArgumentException if there are no voices for this language */
    public static VoiceLibrary forLanguage(String language) {
        return switch (language.toLowerCase(Locale.ROOT)) {
            case "english" -> new VoiceLibrary(ENGLISH_VOICES);
            case "hindi" -> new VoiceLibrary(HINDI_VOICES);
            default -> throw new IllegalArgumentException("There are voices for English and Hindi, but not for "
                    + language + ". Change KATHAREEL_LANGUAGE in .env.");
        };
    }

    public List<Voice> all() {
        return voices;
    }

    public Voice get(String id) {
        return voices.stream().filter(voice -> voice.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("There is no voice " + id + "."));
    }

    public boolean has(String id) {
        return voices.stream().anyMatch(voice -> voice.id().equals(id));
    }

    /** The first voice that fits and that nobody else has yet. When all are taken, two people share one. */
    public Voice choose(Kind kind, Collection<String> takenIds) {
        List<Voice> fitting = voices.stream().filter(voice -> voice.suits().contains(kind)).toList();
        return fitting.stream()
                .filter(voice -> !takenIds.contains(voice.id()))
                .findFirst()
                .orElse(fitting.get(0));
    }

    private static Voice voice(String id, String description, String model, String language, double pitch,
                               Kind... suits) {
        return new Voice(id, description, List.of(suits), model, language, pitch);
    }
}
