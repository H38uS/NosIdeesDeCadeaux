package com.mosioj.ideescadeaux.core.model.entities;

import com.google.gson.annotations.Expose;

import java.time.LocalDateTime;

public class RelationRequest {

    /** The table's id. */
    public int id;

    @Expose
    public User sent_by;

    @Expose
    public User sent_to;

    @Expose
    public LocalDateTime request_date;

    public RelationRequest(User sendBy, User sentTo) {
        this.sent_by = sendBy;
        this.sent_to = sentTo;
    }
}
