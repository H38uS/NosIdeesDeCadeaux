package com.mosioj.ideescadeaux.core.model.entities.text;

import com.google.gson.annotations.Expose;
import com.mosioj.ideescadeaux.core.model.entities.User;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

import java.time.LocalDateTime;
import java.util.Optional;

public class Question extends EntityWithText {

    /** Internal id */
    @Expose
    public final int id;

    /** The idea on which this question is written */
    private final Idee idea;

    /** The user that have written this comment */
    private final User writtenBy;

    /** When this question was first created. */
    @Expose
    private LocalDateTime creationDate;

    /** Last time this question was updated. */
    public LocalDateTime updatedAt;

    public Question(int id, User writtenBy, Idee idea, LocalDateTime creationDate) {
        this.id = id;
        this.writtenBy = writtenBy;
        this.idea = idea;
        this.creationDate = creationDate;
    }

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

    /**
     * @return When this message was created.
     */
    public Optional<LocalDateTime> getCreationDate() {
        return Optional.ofNullable(creationDate);
    }

    /**
     * @return When this message was last updated.
     */
    public Optional<LocalDateTime> getUpdatedAt() {
        return Optional.ofNullable(updatedAt);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;

        if (o == null || getClass() != o.getClass()) return false;

        Question question = (Question) o;

        return new EqualsBuilder().append(id, question.id).isEquals();
    }

    @Override
    public int hashCode() {
        return new HashCodeBuilder(17, 37).append(id).toHashCode();
    }
}
