package com.kathareel.voice.domain;

import com.kathareel.voice.domain.Voice.Kind;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Someone who speaks in the story.
 *
 * @param look how the character looks; empty for the narrator
 */
public record Speaker(String name, String look) {

    private static final int ADULT_AGE = 16;
    private static final int OLD_AGE = 58;
    private static final Pattern NARRATOR = Pattern.compile("narrator", Pattern.CASE_INSENSITIVE);
    private static final Pattern FEMALE = words("girl|woman|lady|female|she|her|mother|grandmother|aunt|sister");
    private static final Pattern CHILD = words("boy|girl|child|kid|toddler|schoolboy|schoolgirl");
    private static final Pattern OLD = words("elderly|old man|old woman|older man|older woman|grandfather|grandmother|"
            + "sixty|sixties|seventy|seventies|eighty|eighties");
    private static final Pattern AGE = Pattern.compile("\\b(\\d{1,2})(?:[- ]year| years)", Pattern.CASE_INSENSITIVE);

    /** Works out from the written look which kind of voice fits. The creator can always choose another. */
    public Kind kind() {
        if (NARRATOR.matcher(name).matches()) {
            return Kind.NARRATOR;
        }
        boolean female = FEMALE.matcher(look).find();
        Matcher age = AGE.matcher(look);
        int years = age.find() ? Integer.parseInt(age.group(1)) : -1;
        if (years >= 0 ? years < ADULT_AGE : CHILD.matcher(look).find()) {
            return female ? Kind.GIRL : Kind.BOY;
        }
        if (years >= OLD_AGE || OLD.matcher(look).find()) {
            return female ? Kind.OLD_WOMAN : Kind.OLD_MAN;
        }
        return female ? Kind.WOMAN : Kind.MAN;
    }

    private static Pattern words(String words) {
        return Pattern.compile("\\b(?:" + words + ")\\b", Pattern.CASE_INSENSITIVE);
    }
}
