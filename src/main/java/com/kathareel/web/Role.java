package com.kathareel.web;

/** What a person may do. Each role can also do everything the roles before it can. */
public enum Role {
    /** Looks at everything, changes nothing. */
    VIEWER,
    /** Also creates and changes stories, pictures, voices and videos. */
    CREATOR,
    /** Also manages people and sees how the app is running. */
    ADMIN;

    public boolean covers(Role needed) {
        return compareTo(needed) >= 0;
    }
}
