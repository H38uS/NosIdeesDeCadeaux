package com.mosioj.ideescadeaux.core.model.entities;

import com.google.gson.annotations.Expose;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;

public final class IsUpToDate {

    /** Internal id */
    @Expose
    private int id;

    /** The idea on which the user is asking */
    private Idee idea;

    /** The user who is asking */
    @Expose
    private User askedBy;
}
