package com.mosioj.ideescadeaux.core.model.entities;

import com.google.gson.annotations.Expose;
import com.mosioj.ideescadeaux.core.utils.date.MyDateFormatViewer;
import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

import java.time.LocalDateTime;

public class IdeaGroupContent {

    public int id_content;

    private IdeaGroup group;

    @Expose
    private User user;

    private double amount;

    @Expose
    private LocalDateTime joinDate;

    @Expose
    private String formattedAmount;

    @Expose
    private String formattedDate;

    public IdeaGroupContent() {
    }

    public IdeaGroupContent(IdeaGroup group, User user, double amount) {
        this.group = group;
        this.user = user;
        setAmount(amount);
    }

    /**
     * @return The user that holds this group participation.
     */
    public User getUser() {
        return user;
    }

    /**
     * @return The amount of this group participation.
     */
    public double getAmount() {
        return amount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;

        if (o == null || getClass() != o.getClass()) return false;

        IdeaGroupContent that = (IdeaGroupContent) o;

        return new EqualsBuilder().append(group, that.group)
                .append(user, that.user)
                .isEquals();
    }

    @Override
    public int hashCode() {
        return new HashCodeBuilder(17, 37).append(group).append(user).toHashCode();
    }

    public void setAmount(double newAmount) {
        amount = newAmount;
        this.formattedAmount = String.format("%1$,.2f", amount);
    }

    public void setJoinDate(LocalDateTime joinDate) {
        this.joinDate = joinDate;
        this.formattedDate = MyDateFormatViewer.formatMine(joinDate);
    }

}