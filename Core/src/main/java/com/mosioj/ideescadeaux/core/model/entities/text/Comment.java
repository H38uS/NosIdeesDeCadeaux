package com.mosioj.ideescadeaux.core.model.entities.text;

import com.google.gson.annotations.Expose;
import com.mosioj.ideescadeaux.core.model.entities.User;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

import java.time.LocalDateTime;

public class Comment extends EntityWithText {

    public int id;
    public Idee idea;

    @Expose
    public User writtenBy;

    @Expose
    public LocalDateTime creationDate;
    public LocalDateTime updatedAt;

    @Expose
    public String lastEditedOn;

    /**
     * @return The question identifier.
     */
    public int getId() {
        return id;
    }

    /**
     * @return The user who wrote this message.
     */
    public User getWrittenBy() {
        return writtenBy;
    }

    /**
     * @return The question's idea.
     */
    public Idee getIdea() {
        return idea;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;

        if (o == null || getClass() != o.getClass()) return false;

        Comment comment = (Comment) o;

        return new EqualsBuilder().append(id, comment.id).isEquals();
    }

    @Override
    public int hashCode() {
        return new HashCodeBuilder(17, 37).append(id).toHashCode();
    }

    public void setIdea(Idee idee) {
        this.idea = idee;
    }

    public void setWrittenBy(User user) {
        this.writtenBy = user;
    }
}
