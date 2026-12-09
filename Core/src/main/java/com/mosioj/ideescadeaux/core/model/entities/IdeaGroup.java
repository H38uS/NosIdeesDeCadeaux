package com.mosioj.ideescadeaux.core.model.entities;

import com.google.gson.annotations.Expose;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class IdeaGroup {

    @Expose
    public int id;

    @Expose
    private double total;

    @Expose
    private Set<IdeaGroupContent> ideaGroupContents = new HashSet<>();

    @Expose
    private String formattedTotal;

    public IdeaGroup() {
        // For Hibernate
    }

    public IdeaGroup(int id, double total) {
        this.id = id;
        this.total = total;
        this.formattedTotal = String.format("%1$,.2f", total);
    }

    public int getId() {
        return id;
    }

    public Set<IdeaGroupContent> getShares() {
        return ideaGroupContents;
    }

    /**
     * @param user The user.
     * @return true if and only if one of the share contains this user.
     */
    public boolean contains(User user) {
        return getShares().stream().map(IdeaGroupContent::getUser).anyMatch(u -> u.equals(user));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        IdeaGroup ideaGroup = (IdeaGroup) o;
        return id == ideaGroup.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.valueOf(id);
    }

    public void setShares(List<IdeaGroupContent> shares) {
        this.ideaGroupContents = new HashSet<>(shares);
    }

    public double getTotal() {
        return total;
    }
}
