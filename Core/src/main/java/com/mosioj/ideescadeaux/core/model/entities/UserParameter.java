package com.mosioj.ideescadeaux.core.model.entities;

import com.mosioj.ideescadeaux.core.model.entities.notifications.NType;

public class UserParameter {

    /** The table's id. */
    public int id;

    /** The user's id. Cannot be null or empty. */
    public User user;

    public String parameterName;

    public String parameterValue;

    public UserParameter() {
        // Hibernate one
    }

    public UserParameter(User user, String parameterName, String parameterValue) {
        this.user = user;
        this.parameterName = parameterName;
        this.parameterValue = parameterValue;
    }

    public int getId() {
        return id;
    }

    public String getParameterName() {
        return parameterName;
    }

    public String getParameterValue() {
        return parameterValue;
    }

    public String getParameterDescription() {
        return NType.valueOf(parameterName).getDescription();
    }

}
