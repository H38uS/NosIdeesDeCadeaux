package com.mosioj.ideescadeaux.core.model.entities;

import com.google.gson.annotations.Expose;
import java.util.Objects;

public class Priority {

    public int id;
    public String name;   // colonne nom
    public int order;     // colonne ordre
    @Expose
    public String image;

    public Priority() {}

    public String getName() { return name; }
    public int getId() { return id; }
    public int getOrder() { return order; }
    public String getImage() { return image; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        return id == ((Priority) o).id;
    }

    @Override
    public int hashCode() { return Objects.hash(id); }
}