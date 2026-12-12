package com.mosioj.ideescadeaux.core.model.entities;

import com.google.gson.annotations.Expose;

public class RelationSuggestion {

    /** The table's id. */
    @Expose
    public int id;

    @Expose
    public User suggestedBy;

    @Expose
    public User suggestedTo;

    @Expose
    public User suggestion;

    public RelationSuggestion(User userMakingSuggestion, User toUser, User suggestedUser) {
        this.suggestedBy = userMakingSuggestion;
        this.suggestedTo = toUser;
        this.suggestion = suggestedUser;
    }
}
