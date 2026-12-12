package com.mosioj.ideescadeaux.core.model.entities.text;

import com.google.gson.annotations.Expose;
import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.utils.date.MyDateFormatViewer;

import java.time.LocalDateTime;

public class SousReservation extends EntityWithText {

    /** Internal id */
    @Expose
    public int id;

    /** The idea on which this question is written */
    private final Idee idea;

    /** The user that have written this comment */
    @Expose
    private User user;

    /** When this question was first created. */
    @Expose
    private LocalDateTime creationDate;

    @Expose
    private String lastEditedOn;

    public SousReservation(Idee idea, User user,  LocalDateTime creationDate) {
        this.idea = idea;
        this.user = user;
        this.creationDate = creationDate;
        this.lastEditedOn = MyDateFormatViewer.formatMine(creationDate);
    }

    public int getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

}
