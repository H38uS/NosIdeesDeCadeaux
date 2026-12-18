package com.mosioj.ideescadeaux.core.model.entities;

import com.google.gson.annotations.Expose;

public final class IsUpToDate {

    /** Internal id */
    @Expose
    private int id;

    /** The user who is asking */
    @Expose
    private User askedBy;

    /**
     * @param user The user who is asking
     * @return The new created request.
     */
    public static IsUpToDate getIt(User user) {
        IsUpToDate request = new IsUpToDate();
        request.askedBy = user;
        return request;
    }
}
